# Capability Center：统一权限、特权后端与受管 Runtime

## 1. Problem / User Story

RootTools 同时依赖 Android runtime permission、Special Access、Root/SU、Shizuku/Sui、Magisk
以及 Root Tailscale 这类 root-owned runtime。它们的授权模型、生命周期和失败方式不同，如果每个
Feature 自己判断和申请，会出现三个问题：

1. 用户不知道“为什么现在要这个权限”；
2. NO ROOT 会把 Magisk 未授权、SuList 隐藏 su、magiskd 掉线等完全不同的问题混在一起；
3. “权限”“Runtime 是否安装”“当前是否运行”“是否开机恢复”混成一个开关，难以安全恢复。

成功标准：

- 一个页面能解释 RootTools 当前依赖的所有关键 Capability；
- 敏感权限默认不在冷启动时申请，而是在用户明确选择能力后申请；
- Root / SU、Magisk、Shizuku/Sui、Android permission、Special Access、受管 Runtime 分层展示；
- 所有 Feature 依赖语义 Capability，而不是各自判断某个 App、文件或 OEM；
- Root Tailscale 的“当前运行”和“开机恢复”必须是两个独立开关；
- 失败状态必须给出可恢复路径，不能只显示 NO ROOT。

## 2. Scope

### In scope

- ROOT / SU
- Magisk manager/runtime presence
- Shizuku / Sui Binder + permission
- POST_NOTIFICATIONS
- SYSTEM_ALERT_WINDOW
- Root Tailscale verified runtime
- Root Tailscale boot persistence / legacy boot preservation
- Capability 状态、操作、说明和恢复入口
- Feature 进入前后的 capability gating 基础模型

### Out of scope

- 自动修改 Magisk Superuser policy 绕过用户授权；
- 绕过 Android runtime permission / Special Access 确认；
- 为未来功能提前申请麦克风、相机、定位、Accessibility；
- 把 Root Tailscale 的登录凭据交给 RootTools；
- 自动重启手机或 Zygote 来“修复”权限。

## 3. Current State

已有真值源：

- RootAuthorizationManager：Root 授权状态和显式申请；
- ShizukuBridge：Binder / permission / backend UID；
- RootTailscaleRepository：runtime / daemon / route / boot 状态；
- ToolRegistry.requiredCapabilities：Feature 所需 Capability；
- Settings.canDrawOverlays()：悬浮窗；
- Android PackageManager permission：通知；
- RootTools AppContainer：进程级依赖组合。

2026-09-18 Xiaomi 14 已观察到两个必须长期支持的 Root 故障：

~~~text
Cannot run program "su": error=13, Permission denied
~~~

表示 App 进程在进入 Magisk 授权之前就看不到/不能执行 su，常见于 SuList / mount namespace 策略。

~~~text
Cannot connect to daemon: Connection refused
~~~

表示 Magisk daemon 不可用，不应误报为“用户拒绝 Root”。

## 4. Capability / Permission

| Capability | Backend | Permission / truth source | Fallback | Failure UI |
|---|---|---|---|---|
| Root / SU | Magisk RootShell | explicit su authorization | none for Linux root-only work | request / SuList repair / daemon repair |
| Magisk | Package + root runtime | manager presence | future multi-root backend | installed / missing |
| Shizuku / Sui | Binder UserService | Shizuku permission | RootShell for allowed Framework ops | request / open manager |
| Notifications | Android runtime permission | POST_NOTIFICATIONS | feature-specific foreground limitation | explain then request |
| Floating window | Android Special Access | SYSTEM_ALERT_WINDOW | ongoing notification | optional + settings deep link |
| Tailscale runtime | root-owned files/process | verified runtime + repository probe | none | open Root Tailscale |
| Tailscale boot | Magisk service.d | current/legacy boot script | current runtime remains independent | refuse legacy changes pending exact review |

### Sensitive-permission rule

RootTools 当前不声明：

- RECORD_AUDIO
- CAMERA
- location runtime permissions

如果未来 Feature 需要这些权限，必须新增对应 Capability，并满足：

~~~text
user enters feature
  -> explain concrete purpose
  -> user taps enable
  -> Android permission dialog
  -> read-back verification
  -> denied state keeps feature fallback / explanation
~~~

禁止只因为“以后可能用到”就在 App 启动时申请。

## 5. Architecture

~~~text
Android / Root / Runtime signals
        ↓
CapabilityCenterInput
        ↓
CapabilityCenterPolicy        # Android-free decision
        ↓
CapabilityCenterSnapshot
        ↓
CapabilityCenterViewModel
        ↓
Capability Center UI
        ├─ Request Root
        ├─ Open Magisk
        ├─ Request Shizuku
        ├─ Request notification
        ├─ Open overlay settings
        └─ Open Root Tailscale
~~~

Capability Center 不执行任意 privileged shell。系统写操作继续由已有 typed Controller 负责。

Feature 依赖关系保持：

~~~text
ToolRegistry.requiredCapabilities
        ↓
Capability availability
        ↓
Feature available / guided repair
~~~

## 6. Domain Model / API

核心模型：

- CapabilityId
- CapabilityState
- CapabilityDetail
- CapabilityAction
- CapabilityCenterInput
- CapabilityCenterSnapshot

状态语义：

- READY：已就绪；
- ACTION_REQUIRED：用户可直接完成授权；
- DEGRADED：已有组件但需要修复；
- OPTIONAL：不影响基础能力；
- UNAVAILABLE：前置能力不存在。

动作是固定语义枚举，不接受任意命令文本。

## 7. Safety / Rollback

### Root

- Root 只通过明确按钮触发；
- RootTools 不自动写 Magisk policies 表授予自己永久 Root；
- SuList / namespace 问题只给修复说明和 Magisk 入口；
- magiskd 不可用时不自动 reboot。

### Android permission

- 不在冷启动自动弹权限；
- 通知/未来麦克风等都采用 just-in-time request；
- Special Access 通过系统设置页；
- 用户拒绝后保留功能降级路径。

### Root Tailscale

- 当前运行与 boot persistence 分开；
- Disable runtime 保留认证状态；
- Disable boot 不停止当前 runtime；
- 只操作RootTools自有脚本；旧路径存在时先拒绝，保留未知内容，不自动迁移。

## 8. UI / UX

Capability Center 迁移到「系统」领域，页面分三组：

1. 特权后端：Root / Magisk / Shizuku；
2. 体验权限：通知 / 悬浮窗；
3. 受管 Runtime：Root Tailscale runtime / boot restore。

每张卡必须回答：

- 这是什么；
- 当前状态；
- 为什么需要；
- 用户下一步做什么。

Root Tailscale 顶部主控区固定为：

~~~text
Root 私网       ON / OFF
开机恢复       ON / OFF
健康           已连接 / 运行中·异常 / 已停止
后台进程       运行中 / 已停止
Tailnet 健康   在线 / 未连接 / 未运行
自启来源       RootTools / 旧版 service.d / 关闭
~~~

高级认证、安装、Repair、VPN 共存、Diagnostics 继续放在下方。

Root 私网是进程生命周期控制，不和 Tailnet 登录状态绑定。只要 verified runtime 存在，用户就可以
启动/停止后台 daemon；登录、在线和路由健康由独立状态表达。

## 9. Test Matrix

JVM：

- Root granted；
- Root authorization pending；
- SuList / su visibility blocked；
- Magisk daemon unavailable；
- Shizuku binder ready but permission missing；
- notification denied；
- overlay denied but optional；
- Tailscale runtime missing；
- legacy boot preservation（自动迁移BLOCKED）；
- complete Capability catalog。

Build：

~~~bash
python3 scripts/quality_guard.py
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
~~~

Xiaomi 14：

- App 冷启动不自动弹通知权限；
- App 冷启动不主动触发新的 Root prompt；
- Capability Center 能显示 Root/SU 真实故障类别；
- Magisk / Shizuku 设置入口可达；
- Root 恢复后 Capability Center 刷新；
- Root Tailscale 主控能区分 daemon running 与 management ready；
- 运行开关与 boot 开关互不隐式修改。

## 10. Implementation Plan

1. Capability model + pure policy；
2. Capability Center ViewModel；
3. 独立 Compose Screen；
4. 导航从 Apps/Permissions 迁移到 System/Capabilities；
5. 通知权限从 cold-start 改为 just-in-time；
6. Root cold-start 自动请求改为显式能力申请；
7. Root Tailscale 双开关主控；
8. JVM / lint / build；
9. Xiaomi 14 低风险真机验证。

## 11. Acceptance Criteria

- [x] Capability Center 有独立 Feature package；
- [x] Root / Magisk / Shizuku / Notification / Overlay / Tailscale 统一建模；
- [x] App 冷启动不再自动申请通知；
- [x] bootstrap 不再自动发起 Root 请求；
- [x] Root Tailscale 当前运行与开机恢复为两个独立主开关；
- [x] 麦克风/相机/定位未被提前声明或申请；
- [x] Xiaomi 14 冷启动无自动 Root/通知申请、Capability Center 与状态语义完成只读真机验收；
- [x] Xiaomi 14 Root Tailscale 双开关与 Root-unavailable unknown state 完成只读真机验收；
- [ ] Xiaomi 14 App-side Root/SU visibility 恢复并完成 Root 写操作真机验收；
- [ ] Xiaomi 14 Root Tailscale enable/disable/boot 三条路径完成最终写操作验收。

## 12. Open Questions

- 当前 Xiaomi 14 的 Magisk Alpha + Zygisk Next 组合仍存在 App mount namespace 看不到 su
  的设备侧问题；Capability Center 会准确呈现该状态，但不应通过 RootTools 内部 hack 绕过。
- 后续若接入 KernelSU / APatch，应新增 backend adapter，不扩散 if (Magisk) 判断。

真机证据见 validation/2026-09-18-capability-center-xiaomi14.md。
