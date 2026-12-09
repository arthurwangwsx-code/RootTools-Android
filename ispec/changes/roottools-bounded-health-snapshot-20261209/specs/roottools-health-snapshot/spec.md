## ADDED Requirements

### Requirement: Bounded read-only durability observation
RootTools SHALL return a versioned health snapshot through its existing read-only collection boundary without changing device configuration or starting a resident sampler.

#### Scenario: Successful observation
- **WHEN** an authorized caller requests snapshot
- **THEN** the response SHALL include collection timestamps, duration, version, provenance and nullable storage, UFS, battery, power and thermal measurements.

#### Scenario: Repeated or concurrent query
- **WHEN** a cached snapshot is younger than five seconds or another collection is active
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
