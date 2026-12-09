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
