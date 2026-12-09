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
