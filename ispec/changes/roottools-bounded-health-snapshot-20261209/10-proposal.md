## Why

Android platform task 3.1 requires RootTools-owned health observations. Current DeviceHealthCollector and StorageRepository serve the app only; no external health IPC exists. Device MCP must consume RootTools data without copying its OS policies.

## What Changes

Add a bounded, read-only durability snapshot using the existing collectors and root executor, nullable measurements, explicit UFS wear buckets and current-boot physical I/O. Add a permission-gated snapshot ContentProvider with a five-second cache and single in-flight collection. Preserve unrelated RootTools work and installed-version acceptance separately.

## Capabilities

### New Capabilities

- roottools-health-snapshot: versioned, bounded health observation for trusted local callers.

### Modified Capabilities

None.

## Impact

RootTools owns collection and interpretation. Device MCP owns its external identity, authorization and capability wrapper. No new background service, policy writes, flash actions or task ledger. Remote/read-only queries may start the RootTools application process and request already-authorized root execution.

## 物理验收补充：同进程 burst

1983 APK 的四次实际 content CLI 查询均产生新时间戳，尚不能验证缓存复用。增加仅用于验收的固定 Java app_process 程序，在同一进程通过现有 SystemContext / ContentResolver 连续读取四次原有 snapshot，并在结束时一次输出原始 JSON 与 Android elapsed 起止时间。

只新增验证源码和本地 SDK35/javac/D8 构建配方，不改变 App 生产代码、接口或权限。无参数、无 sleep/wake lock/后台循环/设备写入，平台拒绝明确失败。构建产物摘要与实机执行结果分开保存，cache 和失败冷却只按实际观察判定，不制造缺失情形。

## 标准平台入口的独立 v2 验收

v1 实机已确认第一次调用 SecurityException、零响应；失败证据已归档且原因未确诊。手机标准 content 命令此前能够返回健康快照，因此另建 v2 调用手机原有 /system/framework/content.jar 的公开 Content.main，固定相同 URI/method，保持同一实际 root UID 和平台自身授权检查。

手机只读证据记录 SDK36、launcher 内容及两文件身份；工程构建绑定此原记录。v2 不复制平台实现或伪造包归属；双流有界捕获可识别标准 CLI 吞掉异常后的错误输出，最后一次输出完整记录。它有独立源码、产物和执行意图，v1 不增加豁免或自动重试；无生产 App 修改。
