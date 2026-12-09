## Context

Parent: ~/project/_workspace/ispec/changes/android-platform-boundaries-20261209 tasks 2.1, 2.2, 3.1 and 3.3. Source baseline: 2d1a232, legacy main with unrelated WIP. Local master was created at the identical HEAD; no historical worktrees or remote branches were changed. RootTools had no iSpec workflow; native init and changes new established this owner change.

## Decisions

Reuse DeviceHealthCollector, StorageRepository, ThermalProbeParser and shared RootShell. Extend collection with fixed sysfs reads; no input becomes shell text. Keep metric absence as null. UFS lifetime codes are estimated consumed-life buckets, never a precise remaining-life percentage or promised TBW. Block counters cover current boot, 512-byte sectors and physical whole devices only; neither NAND lifetime writes nor partitions/dm/zram are aggregated.

Provider authority is com.arthur.roottools.health. The only call is snapshot with no argument/extras and a single Bundle string json. Manifest DUMP permission and own/root/shell UID validation protect access. Device MCP must retain its own grants; RootTools does not grant remote control.

Usable cache lifetime is the complete collection duration plus age after completion, at most five seconds, with immutable completion timestamps and at most one collector. Concurrent cold requests return probe_busy without spawning work. Fixed shell timeout is six seconds plus existing transport grace; the coroutine deadline is five seconds. Android elapsedRealtime start/finish is checked after collection because cooperative timers can pause across suspend. Over-budget or invalid-clock results clear metrics, explicitly become unavailable, and cannot be reused as fresh observations. Unavailable results alone have a five-second failure cooldown retaining their original timestamps; invalid clocks are not cached. No polling, wake locks, background jobs or persistent history are added. Consumers use a twenty-second outer deadline because blocking transport can outlast the freshness budget; freshness is not an IPC latency guarantee.

## Contract

schemaVersion 1; owner roottools; sourcePackage com.arthur.roottools; observedAtMs and elapsedRealtimeMs at collection completion; bootId nullable; sampleDurationMs; maxAgeMs 5000; status available/partial/unavailable; reason nullable; metrics storage/ufs/battery/power/thermal. Sensor timestamps inside OEM HAL are not independently verified. Measurements may come from different moments within sampleDurationMs.

Source schema/semantics are in docs/32-device-health-snapshot.md and generated JSON tests. RootTools leaves external device/session/route identity to Device MCP.

## Risks and validation

JVM tests cover UFS zero/reserved/exceeded buckets, missing/invalid/overflow values, physical-only I/O, capacity and power units, monotonic cache invalidation, concurrent cold requests, fixed methods and caller rejection. Existing quality/security checks plus targeted tests, lint and assembly validate integration. Installation and independent Xiaomi comparisons require the parent device coordinator; source success is not phone success.

## 同进程 burst 验证设计

验证入口为 scripts/validation/roottools-health-cache-burst/RootToolsHealthCacheBurst.java。固定 URI、snapshot/null/null 与四次同步调用；每次只在内存保存原始 JSON 和 elapsedRealtime 起止，最后输出一个 envelope。初始化只复用 ActivityThread.currentActivityThread/systemMain/getSystemContext；拒绝时不添加 API 豁免、不伪造 package attribution、不换其他 IPC 入口。

JDK17/SDK35/D8 构建独立 dex-only JAR，单线程与有界内存，记录源码/配方/工具及产物摘要，保留原 APK 与所有 WIP。验证程序接受的结果仍由 RootTools 原 DUMP/UID gate 授权；ok 只描述四次 IPC 返回。缓存验收须离线核对原始快照未重置时间戳；失败冷却未出现即保留未测。进程内连续调用减少 content CLI 启动间隔，但不是硬 IPC 延迟或零 I/O/功耗保证。

## 独立 v2 标准 content 入口

已冻结的 v1 不变。v2 位于 scripts/validation/roottools-health-content-burst-v2，使用固定手机平台 JAR 的公开 Content.main；不新建 ContentResolver/AttributionSource，不传入 caller-selected 参数。手机 SDK36 与系统 launcher/JAR 身份来自 standard-content-platform-observation.json，构建前校验真实请求摘要、原回包和终态；启动时仍须由手机协调者重新核验。

四次参数均为 call/--uri/content://com.arthur.roottools.health/--method/snapshot。stdout 每次最多保留132096 bytes，stderr最多32768 bytes；每次调用 finally 恢复原流，再验证 stderr 空、输出未截断、单 Bundle、JSON 完整消费及来源合同。出现错误立即结束，不重复调用。记录原 stdout/stderr、wireJson及elapsed起止；ok只代表完整四响应，不判断cache、freshness或数据精度。

JVM fixture仅测试捕获边界与framing，不调用Android/平台入口；SDK35编译与设备SDK36要求分别记录。OEM main若自行退出、原生文件描述符输出或调用卡住，外层必须以完整envelope、原生stderr/退出码和独立后验标记判断，不能把exit0当成业务成功；外层timeout不是本探针的强Binder deadline。
