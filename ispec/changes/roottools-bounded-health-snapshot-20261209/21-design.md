## Context

Parent: ~/project/_workspace/ispec/changes/android-platform-boundaries-20261209 tasks 2.1, 2.2, 3.1 and 3.3. Source baseline: 2d1a232, legacy main with unrelated WIP. Local master was created at the identical HEAD; no historical worktrees or remote branches were changed. RootTools had no iSpec workflow; native init and changes new established this owner change.

## Decisions

Reuse DeviceHealthCollector, StorageRepository, ThermalProbeParser and shared RootShell. Extend collection with fixed sysfs reads; no input becomes shell text. Keep metric absence as null. UFS lifetime codes are estimated consumed-life buckets, never a precise remaining-life percentage or promised TBW. Block counters cover current boot, 512-byte sectors and physical whole devices only; neither NAND lifetime writes nor partitions/dm/zram are aggregated.

Provider authority is com.arthur.roottools.health. The only call is snapshot with no argument/extras and a single Bundle string json. Manifest DUMP permission and own/root/shell UID validation protect access. Device MCP must retain its own grants; RootTools does not grant remote control.

Cache is five seconds, immutable response state, at most one collector. Concurrent cold requests return probe_busy without spawning work. Fixed shell timeout is six seconds plus existing transport grace; waiting on shared RootShell is bounded by the collector coroutine deadline. No polling, wake locks, background jobs or persistent history are added. Consumers should use a twenty-second outer deadline and not blindly retry a busy/unavailable result.

## Contract

schemaVersion 1; owner roottools; sourcePackage com.arthur.roottools; observedAtMs and elapsedRealtimeMs at collection completion; bootId nullable; sampleDurationMs; maxAgeMs 5000; status available/partial/unavailable; reason nullable; metrics storage/ufs/battery/power/thermal. Sensor timestamps inside OEM HAL are not independently verified. Measurements may come from different moments within sampleDurationMs.

Source schema/semantics are in docs/32-device-health-snapshot.md and generated JSON tests. RootTools leaves external device/session/route identity to Device MCP.

## Risks and validation

JVM tests cover UFS zero/reserved/exceeded buckets, missing/invalid/overflow values, physical-only I/O, capacity and power units, monotonic cache invalidation, concurrent cold requests, fixed methods and caller rejection. Existing quality/security checks plus targeted tests, lint and assembly validate integration. Installation and independent Xiaomi comparisons require the parent device coordinator; source success is not phone success.
