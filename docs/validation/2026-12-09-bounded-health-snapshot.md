# Bounded health snapshot verification — 2026-12-09

## Scope and source

This local candidate implements the RootTools producer for the Android platform health boundary. The contract is in ../32-device-health-snapshot.md and the owning native iSpec change is roottools-bounded-health-snapshot-20261209. Its existing apply attempt is edbb8bb1-9973-4d56-8a75-b86b6fb62e17.

The final normal-release candidate was built from canonical master at health commit 572ca7d64055499fe7a3e821fd56df8b1c7d75bd (baseline 2d1a23222f7e9b7c18e35a8cb2bd9624880b5586) plus preserved pre-existing UI, capability-center and Tailscale work. The health commit contains 23 exact task paths, preserves the contents of 33 unrelated modified files and leaves the original empty index unchanged. This is working-tree build evidence, not a claim that the entire APK is reproducible from the health commit alone.

The full candidate source fingerprint is b78ee29342ce6388b479c8c5c1d37e0467416ff6b37cc482163021fde51d2c7c across 546 regular files. It hashes sorted unique git ls-files -co --exclude-standard paths, excluding docs/, ispec/, .codex/, .agents/ and *.md; each path is followed by a NUL, raw file bytes and a NUL. The same fingerprint was independently rechecked after assembly.

## Source verification

| Gate | Observed result |
| --- | --- |
| scripts/quality_guard.py | PASS |
| scripts/security_guard.py | PASS |
| Native iSpec strict change validation | PASS, 1 change |
| :app:testDebugUnitTest | PASS, 252 tests, 0 failures, 0 errors, 0 skipped |
| :app:lintDebug and :app:assembleDebug | PASS |
| :app:lintRelease and :app:assembleRelease | PASS |
| Release APK signature and binary manifest | PASS; exact provider and DUMP permission present |

The six new JVM tests cover UFS consumed-life buckets and unknown codes, physical current-boot I/O scope without stacked-device or partition double counting, units, missing/invalid/overflow readings, immutable monotonic cache and concurrent cold-request behavior, cached probe failure, and fixed caller/method admission.

The main debug test/lint/assembly receipt is run-1c7f3e50c1d4426697656c47d9e65249. The final normal-release lint/assembly and artifact qualification receipt is run-dee18af1f2bd4ec9a6d05992779edd3a; Gradle completed in 2m45s. The earlier IDE release receipt run-c6f3f44267554d8ba30b00d7f2fe75b7 is source-build evidence only; its test-only APK was withdrawn. These scheduler receipts are in ~/.local/state/personal-build-storage/receipts/.

Both builds used the shared scheduler with canonical source read access, an exclusive build/roottools/gradle resource, at most two Gradle workers and bounded JVM memory. Existing CMake caches had build.ninja references to missing rules.ninja; invoking the configured SDK CMake generator against the existing canonical build directories repaired those generated files without deleting source, caches or unrelated work.

The debug APK uses a different local debug certificate from the installed app. The release candidate uses the documented persistent release signing configuration. Credentials were consumed by local tooling without being printed or copied into source.

## Exact install candidate

| Property | Value |
| --- | --- |
| APK | ~/project/mobile-android/RootTools/app/build/outputs/apk/release/app-release.apk |
| Bytes | 6957872 |
| APK SHA-256 | 35628245c889c87c1c58777fd4e9f4580ce9f3d73890e32f1ade5701bd950da3 |
| Application ID | com.arthur.roottools |
| Version | 6 / 0.6.0-beta.1 |
| Certificate SHA-256 | 58b74dbdf47a6a8035be42395c29fd9345af3d112f4c7dfee447e101968e186e |
| Public Java Signature hash | 982b67f8 |
| Provider | com.arthur.roottools.automation.HealthSnapshotProvider |
| Authority | com.arthur.roottools.health |
| Permission | android.permission.DUMP |
| URI grants | false |
| android:testOnly | absent; false by default |
| android:debuggable | absent; false by default |
| Packaged native ABIs | arm64-v8a and x86_64 |

Two previous artifact references are explicitly withdrawn. Before the normal rebuild, outputs/apk/release/app-release.apk was the September artifact with SHA-256 4f097f4449915cca641923bbbd15a35f70d06889d0ebf7a40042a6673dcc68ba and no health provider. The coordinator independently found the same hash on the pre-existing phone backup. The injected IDE build then produced intermediates/apk/release/app-release.apk with SHA-256 bdcb0c3af42d029dc1dd76dacf8e5e27e62eaac9189c5dd0eb35ee875f322afc, but its binary manifest had android:testOnly=true. Normal pm install -r rejected that candidate with INSTALL_FAILED_TEST_ONLY, leaving the existing phone package unchanged.

The final build uses the unchanged standard release configuration, existing release signer and default ABI support, with no android.injected.* property and no installation exemption. Its fresh output-metadata identifies the table's output path, replacing the historical file there. Binary-manifest checks assert the health provider is present and testOnly/debuggable are not true before handoff. One rebuild was refused by the existing severe-load preflight at 20.94 versus its 20.00 guard; no override was used. After other compilation finished, the same bounded normal build passed.

The public certificate hash agrees with the coordinator's observation of the installed signing identity. The short Java hash is not itself proof of certificate equality; Android's normal same-package update verification remains authoritative. No uninstall, signature bypass or package-data reset is part of this change.

## Contract review and acceptance boundary

The Device MCP consumer was reviewed against the fixed content call and single json Bundle field. Its 20-second deadline, 128-KiB bound, owner/package/schema validation, boot identity and conservative wall/monotonic age checks agree with the producer. Missing values remain null and current-boot writes are never presented as lifetime NAND writes.

The health producer has no available-memory metric. Container memory limits must not be interpreted as free RAM by subsequent scheduler admission.

At the time of this source receipt, installation and physical acceptance are still pending with the parent coordinator. Source tests do not prove the phone has this version, that DUMP/root permission is available to the live caller, or that UFS and battery readings are accurate for every OEM. Physical acceptance must independently compare the exact installed snapshot, verify five-second cache reuse, and record bounded query time/I/O. Short observations do not establish total-device energy consumption or 24–72-hour stability.
