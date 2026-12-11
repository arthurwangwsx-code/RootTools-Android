# Root Tailscale 与 Android VPN 共存

## 1. 用户场景

RootTools 运行在长期在线的 Root Android 设备上。设备同时需要：

- Hiddify / 其它 Android `VpnService` 作为日常代理出口；
- Tailscale 私网作为远程管理平面；
- Root TCP ADB `:5555` / Device MCP 继续通过 tailnet 可达。

Android 同一用户下只有一个常规 `VpnService` 槽位，因此官方 Tailscale Android App 与 Hiddify
不能作为两个系统 VPN 同时占用该槽位。RootTools 的目标不是绕过 Android 安全模型，而是把 Tailscale
改为 **Root 管理的 Linux sidecar**：

```text
Hiddify / other VPN app
        ↓ Android VpnService
      Internet

RootTools-managed tailscaled
        ├─ userspace Serve: tailnet TCP 5555 / 8765 -> localhost
        └─ optional root Linux TUN: tailscale0 / tailnet routes
                           ↓
                 Mac / trusted tailnet peers
                           ↓
                 ADB 5555 / Device MCP
```

## 2. 产品边界

RootTools 负责：

1. 探测 Root Tailscale runtime / daemon / socket / `tailscale0` / tailnet IPv4；
2. 安装一个 **固定版本 + 固定 SHA-256** 的官方 ARM64 Tailscale runtime；
3. 用 userspace 模式完成一次性登录并返回官方认证 URL；
4. 优先启用 userspace Serve，只把 tailnet TCP `5555` 转发到本机 ADB，存在 MCP listener 时再转发 `8765`；
5. 需要完整 tailnet 连通时，显式切换到 root kernel TUN 模式，并以 Tailscale 原生路由 / netfilter 为真值源；
6. 只在管理链路已验证时开放“停止官方 Tailscale App”单独操作，永不作为启用过程的自动步骤；
7. 可选写入 RootTools 自己拥有的 Magisk `service.d` 启动脚本，恢复当前已验证模式；
8. 提供停用、修复、状态、审计和明确的回滚信息。

RootTools **不**：

- 修改 Hiddify 私有配置 / shared preferences；
- 自动填写第三方账号密码；
- 从 UI 接受任意 shell、URL 或安装路径；
- 在 root overlay 尚未可用时主动停止官方 Tailscale App；
- 在启用、修复或开机恢复时自动停止任何第三方 VPN App；
- 把所有互联网流量改成走 `tailscale0`；
- 默认启用开机常驻。

## 3. 运行时形态

固定目录：

```text
/data/adb/tailscale/
├── bin/
│   ├── tailscale
│   └── tailscaled
├── run/
│   ├── tailscaled.sock
│   ├── tailscaled.pid
│   ├── auth.pid              # boot-id:pid:start-time receipt
│   ├── auth-watch.pid        # boot-id:pid:start-time receipt
│   ├── auth.out
│   ├── userspace.log
│   ├── kernel.log
│   └── boot.log              # rotated before each bounded boot attempt
└── state/
    ├── tailscaled.state
    └── authenticated.marker
```

启动恢复脚本只允许写：

```text
/data/adb/service.d/99-roottools-tailscale.sh
```

因此禁用开机恢复时可以精确删除 RootTools 自己拥有的文件，不扫描或修改其它 Magisk 脚本。
为兼容早期 RootTools 设备，页面还会识别固定旧路径
`/data/adb/service.d/99-tailscale-root.sh`。标记匹配仅用于诊断，不能证明整文件所有权。
存在旧路径（包括禁用文件或符号链接）时，enableBoot/disableBoot在任何写入前拒绝，保留原件。
没有确认原文和独立恢复副本前，不自动删除或迁移旧脚本；这项迁移仍BLOCKED。

### 后台服务控制语义

Root Tailscale 页面把“后台进程生命周期”和“Tailnet 联网健康”拆成两个状态：

- Root 私网主开关控制受管 tailscaled 当前是否运行；
- 打开主开关只要求 runtime 可执行、socket 能创建，不要求当下已经完成 Tailnet 登录；
- Tailnet 健康单独显示“在线 / 未连接 / 未运行”；
- 关闭主开关会停止受管 daemon、清理 RootTools 自有 socket/临时 PID/旧路由，但保留 state 文件；
- 开机恢复是独立开关，不因当前进程 Stop 自动改变；
- 页面额外显示开机自启来源：RootTools 管理 / 旧版 service.d / 关闭。

这样即使控制面暂时不可达或节点需要重新登录，用户仍能在 App 里明确停止后台进程，而不是被
“未在线”状态阻止生命周期操作。

## 4. 状态机

```text
RUNTIME_MISSING
      │ install verified runtime
      ▼
STOPPED
      │ begin auth
      ▼
NEEDS_LOGIN  ── browser auth ──► AUTHENTICATED_USERSPACE
                                      │
                       ┌─ userspace Serve ─► MANAGEMENT_READY
                       └─ explicit Root TUN ─► KERNEL_READY
                                                        │
                                      optional, separately confirmed stop
                                                        ▼
                                            official Tailscale App OFF
```

UI 不用“VPN 开关”描述 Root Tailscale，因为它不是 Android `VpnService`。统一叫：

- Root Tailscale；
- Management relay / Root Overlay；
- `tailscale0`。

## 5. 安装策略

第一版使用经过设备验证的固定 runtime：

- version: `1.102.3`；
- architecture: `arm64`；
- package: `https://pkgs.tailscale.com/stable/tailscale_1.102.3_arm64.tgz`；
- SHA-256: `a0fa1b154af8c61f862a2259f559f7396d96c0225f4a863eae2333e1546bbe25`。

App 通过普通 Android 网络栈下载到自身 cache，校验完整 SHA-256，只解包 tar 中精确命名的
`tailscale` / `tailscaled`。Root Controller 再以临时文件 + 原子替换方式安装到 `/data/adb/tailscale/bin`。

不做“永远下载 latest”，因为 Root runtime 更新属于特权供应链边界；新版本必须随 RootTools 发布更新
runtime manifest/hash 并重新验证。

## 6. 认证

认证阶段使用：

```text
tailscaled --tun=userspace-networking
tailscale up --accept-dns=false --hostname=<RootTools generated hostname>
```

RootTools 只读取 `https://login.tailscale.com/a/...` URL 并交给系统浏览器。认证状态保存在 root-owned
state file；密码、OAuth cookie 和第三方账号信息不进入 RootTools。

回到 App 后自动刷新；只有 `BackendState=Running` 且拿到合法 tailnet IPv4 才算本机在线。
仅存在缓存 IP 但 backend 为 `Stopped` / `NeedsLogin` 不得误报可用。
`tailscaled.state` 在未授权时也可能已存在，因此不得单独当作已保存身份。RootTools 只在
backend + tailnet IP 已验证后写入无凭据内容的 `authenticated.marker`；用户取消登录时仍可重试认证。

认证完成后删除包含一次性登录 URL 的 `auth.out`；UI 技术详情也会把该 URL 脱敏，实际 URL 只通过
类型化的认证结果交给系统浏览器。

后台认证任务不再只记录裸 PID。RootTools 保存当前 kernel boot ID、PID 和 `/proc/<pid>/stat`
启动时间；停止时三者必须同时匹配且 PID 大于 1 才允许发送 signal。旧版本裸 PID 或重启后失效
receipt 只会被清理，不会据此 kill，避免 PID 复用误伤其它 Root 进程。

## 7. Userspace Serve 与 Root TUN

首选管理模式：

```text
tailscaled --tun=userspace-networking ...
tailscale serve --bg --tcp=5555 tcp://127.0.0.1:5555
tailscale serve --bg --tcp=8765 tcp://127.0.0.1:8765  # 仅本机 listener 存在时
```

该模式不创建 `tailscale0`、不写 Android 路由、不占 `VpnService`，只暴露固定管理端口。
启用前必须已有 adbd `:5555` listener，而且这个前置检查发生在停止当前 daemon 之前；MCP `:8765`
不存在时会主动删除可能由旧状态保留的 Serve 配置，而不是留下空转发。

Kernel 模式：

```text
tailscaled --tun=tailscale0 ...
```

RootTools 不再新增自定义 table / fwmark。成功判定使用 Tailscale 原生路由结果：
`BackendState=Running`、`tailscale0` 存在，且 `ip route get 100.100.100.100` 实际命中
`tailscale0`。启停时仅额外清理 RootTools 早期版本遗留的 table `1099` / fwmark 规则。
默认 DNS 保持 `--accept-dns=false`，避免 MagicDNS 与 Android VPN DNS 冲突。普通 Internet 路由仍由
Android / Surfboard / Hiddify 等系统 VPN 管理。

## 8. 官方 Tailscale App 迁移安全

如果 `com.tailscale.ipn` 当前拥有 Android VPN：

1. RootTools 先在后台启动并验证 userspace Serve 或 root TUN；
2. **启用、修复、模式切换、开机恢复都不停止官方 App**；
3. 只有当前管理模式已强验证时，UI 才开放单独的“停止官方 Tailscale App”操作；
4. 该操作再次显示确认对话框，并提示先从外部 peer 验证管理链路；
5. 停止后再次确认当前管理模式仍 ready；
6. RootTools 不自动启停 Surfboard / Hiddify，避免依赖第三方私有实现。

这保证“停止官方 App”是一个后置动作，而不是拿当前远程管理链路做赌博。

## 9. Boot persistence

开机常驻是显式 opt-in。

脚本：

- 等待 `sys.boot_completed=1`；
- 有界等待 socket / backend / 模式就绪；
- 恢复用户显式选择且已验证的 userspace Serve 或 root TUN；
- 绝不停止官方 Tailscale、Surfboard、Hiddify 或其它 VPN App；
- 不做无限重试 / 高频轮询；
- 安装时先写同目录 `.new`、用 Android shell 做语法检查，再以 `mv` 原子替换；失败时保留旧脚本；
- `boot.log` 每次启动前截断到最近 64 KiB，runtime 日志使用覆盖写入。

App 中的 `Locally ready / 本机检查就绪` 只表示 daemon、backend、listener、Serve 或原生路由的本机
回读通过，不等于 Mac 已真实连接。GitHub Release 还要通过
`scripts/root_tailscale_release_gate.py`，其机器可读 receipt 固定要求 Redmi 先完成 Serve、Root TUN、
外部 ping/ADB、普通出口与 DNS、回滚、网络切换、熄屏/force-stop 和 reboot 验收。签名候选由手动
`candidate-android.yml` 生成但不发布；receipt 绑定 candidate commit、Actions run ID 和 APK SHA-256。
正式 Release 只下载并复用该 run 的不可变 artifact，不重新构建；任何来源或字节不匹配都会拒绝发布。

## 10. UI

独立详情页放在「设备」领域，避免继续扩张 legacy `DashboardScreen.kt`。

页面结构：

1. Overview：runtime/version、daemon mode、IP、Android VPN owner；
2. Management relay：优先启用 userspace Serve；
3. Root Overlay：以高风险确认切换 root TUN，可停用 / 修复；
4. Authentication：需要登录时展示“打开 Tailscale 认证”；
5. Runtime：安装 / 更新固定已验证版本；
6. Coexistence：明确显示 Android VPN owner，官方 App 停止保持独立确认；
7. Boot：只允许对当前 ready 模式显式开启；
8. Diagnostics：backend、ADB 5555、Serve 5555/8765、route、socket、VPN active 与最近动作。

## 11. 测试矩阵

JVM：

- tailnet IPv4 `100.64.0.0/10` 边界；
- hostname canonicalization；
- probe parser：missing runtime / needs login / offline cached IP / userspace Serve / kernel TUN / malformed input；
- Android VPN parser：AOSP / OEM owner 缺失 / disconnected / request-only / hostile owner fixture；
- action policy：runtime missing、needs login、backend offline、mode-specific ready、official VPN owner、boot persistence；
- shell contract：Serve 只映射固定本地端口，新流程不写 table `1099` / 全覆盖 fwmark，不自动 force-stop；
- shell safety：PID receipt 必须匹配 boot ID + start time、Boot 脚本原子替换、登录 URL 删除与日志上限；
- runtime package metadata/hash contract。
- release gate：版本、candidate commit/run、Redmi-first 角色与十项真机 receipt 缺一即拒绝 tag；
  candidate 之后只允许 receipt/report 变化，正式发布 APK SHA-256 必须与 Redmi 验证文件完全相同。

真机：

- Surfboard / Hiddify ON + userspace Serve ON；
- Surfboard / Hiddify ON + root TUN ON；
- 官方 Tailscale App OFF；
- `tailscale0` 存在且 100.x 地址稳定；
- Mac `tailscale ping`；
- Mac `adb connect <root-ip>:5555`；
- Wi-Fi / mobile 切换；
- 屏幕熄灭；
- App force-stop；
- reboot 后 root overlay / Hiddify / ADB 真实恢复。

## 12. 验收条件

功能只有同时满足以下条件才标记完整：

1. 用户不再需要 Termux 手敲 Tailscale daemon 命令；
2. Hiddify 可以保持 Android VPN；
3. Root Tailscale 独立显示 IP / mode / backend / Serve / route / auth 状态；
4. Enable / Disable / Repair 都可从 App 完成；
5. 安装包严格 hash 校验；
6. 任何启用 / 修复 / 启动恢复都不自动停止 VPN App，官方 Tailscale App 只能在 ready 后被单独确认停止；
7. 开机恢复可显式关闭并完全删除 RootTools 自有脚本；
8. Root TCP ADB 能通过 root tailnet IP 真实远程连接；
9. reboot 验收通过后再把该路径作为远程 reboot 的可信前置条件；
10. 机器可读 release receipt 与当前 `versionCode` / `versionName` / 最终 APK SHA-256 一致，发布门 PASS。


## 2026-12-11 审查修复边界

后台启动预算45秒覆盖25秒socket等待及正常停止观察。停止仅对当前boot、PID/startTicks、精确exe和固定socket参数核验匹配的daemon发TERM；不使用KILL兜底。固定socket匹配但exe变成(deleted)或身份未知时返回未确认，保留socket/state并不启动第二daemon。历史auth收据继续核验原身份。真实网络/开机变更未在本次三星Agent接入任务执行，不据JVM或构建门禁声称通过。
