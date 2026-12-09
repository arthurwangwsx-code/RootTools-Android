## ADDED Requirements

### Requirement: Bounded read-only durability observation
RootTools SHALL return a versioned health snapshot through its existing read-only collection boundary without changing device configuration or starting a resident sampler.

#### Scenario: Successful observation
- **WHEN** an authorized caller requests snapshot
- **THEN** the response SHALL include collection timestamps, duration, version, provenance and nullable storage, UFS, battery, power and thermal measurements.

#### Scenario: Repeated or concurrent query
- **WHEN** a cached usable snapshot has collection duration plus completion age at most five seconds, or another collection is active
- **THEN** RootTools SHALL reuse the immutable cache or return probe_busy without starting an additional collector.

### Requirement: Correct uncertainty and counter scope
RootTools SHALL report UFS estimates as consumed-life buckets and block I/O as current-boot physical-device counters with explicit units.

#### Scenario: Missing or malformed source
- **WHEN** a source is missing, reserved, invalid or overflows
- **THEN** its measurement SHALL remain null or unknown rather than being interpreted as healthy zero.

#### Scenario: Layered block devices
- **WHEN** dm, zram or partition counters are present
- **THEN** they SHALL NOT be added to physical whole-device I/O totals.

### Requirement: Narrow local access
The health provider SHALL enforce DUMP permission, a trusted UID gate and a fixed argument-free read method.

#### Scenario: Unsupported caller or method
- **WHEN** an untrusted UID, mutable operation, unexpected method or extra arguments reach the provider
- **THEN** the provider SHALL reject the request without executing a privileged command.

### Requirement: Suspend-aware bounded freshness
RootTools SHALL retain completion timestamp semantics and verify the entire Android elapsedRealtime collection window against the fixed 5000-ms freshness budget, independently of coroutine timer behavior.

#### Scenario: Collection resumes after a long suspend
- **WHEN** collection completes with elapsed duration above 5000 ms, including the observed 16330-ms case
- **THEN** the response SHALL be unavailable with probe_timeout and empty measurements while retaining the actual duration for diagnosis.

#### Scenario: Nearly exhausted cache budget
- **WHEN** a usable collection took 4405 ms
- **THEN** the immutable observation SHALL be reusable only through another 595 ms after completion and SHALL NOT receive refreshed timestamps.

#### Scenario: Invalid elapsed clock or failed probe
- **WHEN** elapsed time is negative or moves backwards during collection
- **THEN** RootTools SHALL return probe_clock_invalid with empty measurements and SHALL NOT cache that result.
- **WHEN** a valid-clock collection fails or exceeds its budget
- **THEN** only the unavailable empty result MAY be reused for a five-second failure cooldown with its original diagnostic window, never as a usable observation.

### Requirement: 固定同进程只读缓存验收
第一版 SystemContext 工程验证程序 SHALL 使用既有授权 root 身份和同一个 ContentResolver，对固定健康 URI 连续执行四次 snapshot/null/null，不接收 caller-selected 操作或参数，也不改变 App 生产实现。

#### Scenario: 同进程重复读取
- **WHEN** 唯一设备协调者执行已核对源码与产物摘要的验证程序
- **THEN** 程序 SHALL 在内存保存每次原始 JSON 和 Android elapsed 起止，只在结束时输出一次；缓存成功仅由实际重复快照、未重置时间戳及有效窗口证据判定。

#### Scenario: 平台拒绝或情形未出现
- **WHEN** SystemContext 或 Provider 权限被拒绝，或者实际结果没有观察到缓存复用/失败冷却
- **THEN** 验收 SHALL 明确记录失败或未观察到，不增加权限豁免、不切换通路、不自动重试、不借助 sleep、wake lock 或强制 suspend 制造结果。

### Requirement: 独立标准平台 CLI 缓存验收
第二版工程验证程序 SHALL 复用已观察手机的原有 Content.main 入口，以实际进程 UID 执行四次固定健康 snapshot，不构造调用包身份、不改变权限或平台实现。

#### Scenario: 标准 CLI 返回或吞掉异常
- **WHEN** 固定平台入口在同一进程内返回
- **THEN** 程序 SHALL 保留有界 stdout/stderr 和 elapsed 窗口，仅在 stderr 为空、输出未截断且完整单个健康 JSON 合同通过时计为一次响应；四响应成功 SHALL NOT 自动声明缓存验收通过。

#### Scenario: 平台拒绝、提前退出或输出缺失
- **WHEN** 平台拒绝、输出超界、非预期错误流或最终报告缺失
- **THEN** 本次验收 SHALL 失败或保持未确认，不增加豁免、不自动重放；已冻结的 v1 源码、产物和失败回执 SHALL 保持不变。
