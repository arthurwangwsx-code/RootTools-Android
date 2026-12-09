## 1. Contract and implementation

- [x] 1.1 Inspect existing collectors, unrelated WIP and native workflow; establish the owning change.
- [x] 1.2 Agree schema version, provenance, nullable units, freshness and transport with Device MCP.
- [x] 1.3 Implement pure parsing, explicit uncertainty and bounded cached repository.
- [x] 1.4 Expose the fixed read-only provider with local permission and UID checks.
- [x] 1.5 Verify focused tests, repository checks, lint and assembly; record exact source evidence in docs/validation/2026-12-09-bounded-health-snapshot.md.
- [x] 1.6 Reproduce the real suspend/cache defect, reject over-budget complete sample windows, clear stale metrics and freeze a normally signed replacement after full validation.

## 2. Physical acceptance

- [ ] 2.1 Parent coordinator installs the exact reviewed candidate and independently compares Xiaomi 14 readings.
- [ ] 2.2 Verify repeated queries reuse observations and record bounded time/I/O overhead; do not claim full energy or stability acceptance from short samples.

The coordinator installed historical candidate 35628245c889 and independently confirmed the device readings, but repeated queries exposed a 16330-ms sample incorrectly marked available. Original physical evidence remains unchanged. The 19837a0e4bd7 replacement has passed source verification; installation and post-fix suspend/cache acceptance remain coordinator-owned and are not inferred from these fixtures.
