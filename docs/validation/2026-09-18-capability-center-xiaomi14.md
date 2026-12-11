# Capability Center / Root Tailscale — Xiaomi 14 验证报告

## 1. Scope

- Feature / Change：Capability Center、just-in-time 权限申请、Root Tailscale 双开关主控、legacy boot migration
- Commit / Branch：main working tree（本轮尚未提交）
- APK / Version：本地正式签名 0.6.0-beta.1 / versionCode 6
- 安装时间：2026-09-18 23:08（UTC+8）

## 2. Environment

- Device：Xiaomi 14 / 23127PN0CC / houji
- Android：当前设备 build，USB ADB 在线
- Root runtime：Magisk Alpha + Zygisk Next
- Magisk：ccb264f3-alpha (30600)
- Zygisk Next：1.3.1
- LSPosed：lspd 运行中
- Connection：USB ADB
- Root Tailscale：设备上旧版 tailscaled 仍运行

## 3. Automated Verification

| Check | Result | Notes |
|---|---|---|
| git diff --check | PASS | 无 whitespace error |
| quality_guard.py | PASS | 仅保留既有 legacy debt warning |
| Unit tests | PASS | 包含 Capability policy、navigation、Root auth、Root Tailscale |
| Lint | PASS | :app:lintDebug |
| Debug build | PASS | :app:assembleDebug |
| Release build | PASS | :app:assembleRelease + R8/lintVital |
| Release signature | PASS | SHA-256 58b74dbdf47a6a8035be42395c29fd9345af3d112f4c7dfee447e101968e186e |

Mac 在最终增量构建时 Spotlight / CrashReporter 导致 load guard 触发。确认无活跃 Gradle 重载后，
使用工程显式支持的 ROOTTOOLS_FORCE_BUILD=1 完成本轮唯一一次最终增量门禁；构建成功后未继续执行
额外重型构建。

## 4. Device Verification

| Case | Expected | Actual | Result |
|---|---|---|---|
| signed APK 覆盖安装 | 保留数据、同签名升级 | adb install -r Success | PASS |
| 冷启动通知 | 不自动弹通知 permission | 未出现 RootTools 发起的 permission dialog | PASS |
| 冷启动 Root | 不主动触发 Magisk Root | 无 RootToolsRootAuth probe log | PASS |
| Capability Center passive open | 只读展示，不申请权限 | 页面打开，无 Root probe | PASS |
| Root / SU 卡 | 未授权时提供显式申请 | 显示“申请 Root 授权” | PASS |
| Magisk 卡 | 可识别 manager | 显示 Magisk Runtime 就绪 | PASS |
| Shizuku 卡 | Binder 不可用时给修复入口 | 显示 manager 已安装 / Service 未连接 | PASS |
| Notification 卡 | 已授权设备显示 Ready | 显示“就绪” | PASS |
| Overlay 卡 | 未授权不阻断 Agent fallback | 显示“可选” + 系统设置入口 | PASS |
| 敏感权限说明 | 不预申请 microphone/camera/location | 页面明确说明当前未声明这些权限 | PASS |
| Tailscale runtime 无 Root | 不把不可观测误报为未安装 | 显示“必须先完成 Root 授权” | PASS |
| Tailscale boot 无 Root | 不把不可观测误报为关闭 | 显示“Root 授权后才能读取真实状态” | PASS |
| Root Tailscale top control | 运行 / boot 两个独立主控 | “Root 私网” + “开机恢复”分离 | PASS |
| 后台服务状态 | 显示进程 / 联网 / 自启来源 | 页面已增加三项独立状态 | PASS |
| 后台生命周期底层 | Stop 与 Start 可独立执行 | PID 12550 停止，socket 消失；随后 PID 3083 启动，socket 恢复 | PASS |
| 后台生命周期与 boot 隔离 | Stop/Start 不改 boot script | legacy boot script SHA-256 前后均为 ad155060b66a66a2d939ff89140b6d943b1934732e4f5d7e6140bc46d5e3b318 | PASS |
| Root Tailscale health 无 Root | 状态未知而不是 Runtime missing | “等待 Root 授权 / Root 授权后才能确认” | PASS |
| validation 稳定性 | 不 reboot / 不 restart zygote | 本轮最终验收只读，无重启或 Zygote mutation | PASS |

## 5. Mutation / Rollback

- 修改前状态：RootTools 0.6.0-beta.1，同一 release signing identity；
- 执行动作：仅 adb install -r 覆盖安装最终本地签名 APK；
- 修改后状态：RootTools 仍为 0.6.0-beta.1 / 6，新代码生效；
- 本轮最终验收没有修改 Magisk policy、Zygisk policy、Tailscale runtime、boot script 或 Android VPN；
- 本轮没有 reboot / zygote restart。

## 6. Evidence

冷启动后：

~~~text
RootTools
Android · Auto
NO ROOT
需要完成设备配置
~~~

同时没有新的 RootToolsRootAuth 日志，证明 bootstrap 不再隐式发起 Root。

Capability Center 受管 Runtime：

~~~text
Root Tailscale Runtime
必须先完成 Root 授权，RootTools 才能检查和管理 root-owned Tailscale Runtime。
不可用

Tailscale 开机恢复
必须先完成 Root 授权，RootTools 才能读取开机恢复的真实状态。
不可用
~~~

Root Tailscale：

~~~text
私网状态
等待 Root 授权

运行模式
Root 授权后才能确认

Root Tailscale 控制
Root 私网
开机恢复 Root Tailscale
~~~

设备只读状态：

~~~text
magiskd    running
tailscaled running
sys.boot_completed=1
~~~

这证明页面没有把“RootTools 暂时读不到 root-owned 状态”错误解释为“设备上不存在 runtime”。

后台服务生命周期验证：

~~~text
BEFORE_PID=12550
BEFORE_SOCKET=1
STOPPED_PID=
STOPPED_SOCKET=0
AFTER_PID=3083
AFTER_SOCKET=1
BACKEND=NoState
~~~

开机脚本校验：

~~~text
BEFORE_BOOT_SHA=ad155060b66a66a2d939ff89140b6d943b1934732e4f5d7e6140bc46d5e3b318
AFTER_BOOT_SHA=ad155060b66a66a2d939ff89140b6d943b1934732e4f5d7e6140bc46d5e3b318
~~~

因此“当前后台进程生命周期”和“开机自启策略”已在设备上证明互不隐式修改。

## 7. Regression

- Root Tailscale 原有认证、userspace Serve、kernel TUN、Repair、Runtime install、VPN coexistence、
  Diagnostics 入口仍保留；
- Root Tailscale legacy boot 兼容逻辑仍通过 JVM contract test；
- 主导航、legacy Toolbox route 均统一进入新 Capability Center；
- Tool capability gate 已集中到 ToolCapabilityResolver，不再依赖 legacy Dashboard helper；
- 默认 values / zh-rCN 资源完整，quality guard 报告 0 missing zh-rCN。

## 8. Residual Risk / Known Issues

### Xiaomi 14 App-side Root/SU visibility

ADB 侧 su -c id 可得到 root，但 RootTools App 进程的 mount namespace 当前看不到可执行
/product/bin/su，此前明确观察到：

~~~text
Cannot run program "su": error=13, Permission denied
~~~

因此本轮不把 Root Tailscale 实际 enable/disable 写操作标记为真机 PASS。Capability Center 已能将
此类问题与“手机没有 Root”区分，但不会通过改写 Magisk Superuser policy、反复 restart Zygote 或
自动 reboot 来绕过。

### Earlier diagnostic state

Zygisk Next 的 denylist policy 在更早的 Root 排障过程中曾从 whitelist 切换到 default。因用户已遇到
多次软重启体验，本轮 Capability Center 验收没有再修改或重载该配置；后续应作为单独的 Root runtime
兼容性任务处理，而不是和产品权限引导混在一起。

### Shizuku fallback

曾尝试用设备现有 Shizuku 13.6.0 作为 root typed backend 的候选，但该安装当前启动时缺少
librish.so，shizuku_server 会立即退出。没有把这个不健康后端接入 Root Tailscale 控制链。

## 9. Conclusion

**PARTIAL**

Capability Center、just-in-time permission、Root Tailscale 双开关 UI、legacy boot 兼容、状态语义、
文档、自动测试、signed APK 安装与只读 Xiaomi 14 验收均通过。

剩余 blocker 是 Xiaomi 14 当前 Magisk/Zygisk 组合下 RootTools App-side su visibility。只有恢复该
设备能力后，才能安全完成 Root Tailscale enable/disable/boot 的真实写操作验收。
