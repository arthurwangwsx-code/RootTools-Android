# Device health snapshot

RootTools owns the interpretation of hardware and Android health observations. Device MCP consumes this optional producer; it must not recreate system policies or infer availability from the package name.

## Read interface

Run as an already-authorized Android root/shell identity:

```sh
content call --uri content://com.arthur.roottools.health --method snapshot
```

The result is one Bundle string named json. The provider enforces android.permission.DUMP explicitly in call(), plus own/root/shell UID and exact method/argument validation. No URI grants, write methods, caller-selected commands or permanent sampler are exposed. Device MCP applies its existing principal/grant/session authorization before reaching this local interface.

## Version 1 contract

| Field | Meaning |
| --- | --- |
| schemaVersion / owner / sourcePackage | 1 / roottools / com.arthur.roottools |
| observedAtMs / elapsedRealtimeMs | Completion wall clock and Android elapsedRealtime clock; neither field is changed to the start time |
| bootId | Current Linux boot UUID when readable, otherwise null |
| sampleDurationMs | Width of the collection interval; different sources need not be simultaneous |
| maxAgeMs | 5000; no claim that OEM HAL sensor internals carry fresh timestamps |
| status | available / partial / unavailable |
| reason | null, probe_unavailable, probe_busy, probe_timeout or probe_clock_invalid |
| metrics.storage.data | Total, used and available bytes for /data, or null |
| metrics.storage.io | Physical whole-device I/O; scope current_boot and sectorBytes 512; null totals when absent/overflow |
| metrics.ufs | Raw pre-EOL code/status and A/B lifetime estimates |
| metrics.battery | Cycle count, full/design capacity in microAh, estimated capacity %, level %, temperature C, charging status |
| metrics.power | Instantaneous USB input watts and signed battery watts; battery sign convention remains device-dependent |
| metrics.thermal | Existing ThermalProbeParser interpretation, nullable status/AP/skin/battery C, sensorTimestampVerified false |

UFS code 0/reserved/missing means unknown. Codes 1–10 are estimated consumed-life buckets 0–10% through 90–100%; code 11 means exceeded estimated endurance. This does not predict failure time, guaranteed TBW or an exact remaining-life percentage. Pre-EOL 1/2/3 are normal/warning/urgent; other values remain unknown.

Battery capacity ratio is the gauge's full/design estimate, not a diagnosis or promised battery life. USB input includes power supplied to charging and the device; signed battery power is not total device draw. No energy-total extrapolation is exposed. Block counters reset with the kernel/device and are not lifetime NAND writes; dm, zram and partitions are excluded.

## Bounds and behavior

The implementation extends DeviceHealthCollector and reuses StorageRepository and ThermalProbeParser. Fixed sysfs fields are capped at 128 bytes, thermal output at 160 lines, UFS descriptor discovery at 32 candidates. RootShell retains its serialized bounded executor with six-second command deadline and existing transport grace. A five-second coroutine deadline covers acquisition of the shared shell. Coroutine and process timers can pause across suspend, so the complete Android elapsedRealtime interval is checked again after collection. A duration above 5000 ms, timeout or invalid elapsed clock clears all measurements and returns unavailable with an explicit reason. A blocking subprocess may consume its remaining bounded transport interval; this is not a five-second IPC latency guarantee. Consumers retain a twenty-second outer deadline.

One provider repository serves requests. Usable immutable cache entries require nowElapsed - elapsedRealtimeMs + sampleDurationMs <= 5000; the completion timestamps remain unchanged. A 4405-ms sample can therefore be reused for at most another 595 ms. Clock rollback rejects reuse. Concurrent cold queries return probe_busy instead of adding collectors. Failures receive a separate five-second cooldown after completion to limit repeated root work: only unavailable snapshots with empty metrics are reused, with their original timestamps and diagnostic duration. An invalid elapsed clock is not cached. No wake lock, scheduled poll, history writes or additional background service is introduced. Invocation can start the application process and requires existing root authorization; denied access is never bypassed.

## Verification and delivery

JVM fixtures cover units, UFS codes, invalid/overflow readings, boot I/O scope, cache/single-flight and access policy, plus the real 16330-ms suspend overrun, 5000/5001-ms boundary, full-window cache expiry, failure cooldown and invalid clocks. Existing quality/security checks, app unit tests, lint and APK assembly cover source integration. See the owning change roottools-bounded-health-snapshot-20261209 for actual status and receipts.

Installation, caller identity, independent Xiaomi comparisons and observed query overhead are separate parent-coordinator acceptance. Passing source fixtures does not imply the installed phone contains this provider. Remove the provider declaration/producer to roll back source; no device settings or user records are changed by observation.

## 2026-12-09 实机缓存窗口

新1983 APK在标准content入口的同进程四次实际读取中返回逐字相同的available快照，采样窗口1122ms，调用elapsed1158/7/3/4ms；返回时完整有效年龄1128/1136/1139/1143ms，时间戳未刷新。这是本次窗口的物理缓存观察，来源、独立后验身份marker及原始回包见[验证报告](validation/2026-12-09-bounded-health-snapshot.md)和原change的physical-burst-v2目录。

先前SystemContext v1的SecurityException/零响应仍单独保留，不能视为已解决的根因；v2直接复用平台自身命令及实际UID授权，不修改权限。此次全部响应available，未观察失败冷却；不从有限样本推导通用IPC硬截止、增量I/O/能耗或24/72小时稳定性。
