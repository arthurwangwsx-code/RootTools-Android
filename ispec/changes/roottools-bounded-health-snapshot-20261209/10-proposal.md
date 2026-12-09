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
