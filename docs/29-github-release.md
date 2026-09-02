# GitHub Android Release

## 1. Repository identity

The Android application is published from `RootTools-Android` so the repository name stays
unambiguous next to the iOS `RootTools` project.

The old generic Android repository can remain as historical compatibility; new Android releases
and tags belong to `RootTools-Android`.

## 2. Release artifact

GitHub Releases publish the complete signed suite plus one SHA-256 sidecar per APK:

```text
RootTools-Android-v<version>.apk
RootTools-Background-Server-v<version>.apk
RootTools-HyperOS-Credential-Fix-v<version>.apk
RootTools-NFC-Lab-v<version>.apk
<each APK>.sha256
```

NFC Lab remains optional and HyperOS Credential Fix remains device-specific. Publishing them with
the suite preserves their existing capabilities without implying that every device should install
every APK.

The release APK uses a persistent Android signing key. The keystore is never committed. A backup
is kept in the operator's private configuration directory and the CI copy is stored only in GitHub
Actions Secrets.

Required repository secrets:

```text
ROOTTOOLS_KEYSTORE_B64
ROOTTOOLS_KEYSTORE_PASSWORD
ROOTTOOLS_KEY_ALIAS
```

The current PKCS#12 keystore uses the store password as the private-key password, which avoids a
second credential that PKCS#12 does not portably support.

The root `build.gradle.kts` applies the signing contract to every Android application module and
reads signing values only from environment variables. Child modules may not define independent
release signing. Ordinary local debug builds therefore do not need release credentials.

### Validation candidate

Root Tailscale physical acceptance must run against the exact signed APK that will later be
published. `.github/workflows/candidate-android.yml` is therefore a manual, non-publishing workflow:

1. it checks out the selected workflow ref and records the exact commit and Actions run ID;
2. it runs quality, security, script, JVM, lint, release build, and coverage gates;
3. it signs and verifies all four suite APKs with the shared certificate;
4. it uploads the APKs, portable SHA-256 sidecars, and `candidate-metadata.json` as the
   `roottools-suite-candidate` Actions artifact;
5. it never creates a tag or GitHub Release.

The artifact is retained for 90 days. If it expires or any APK-affecting source changes, generate a
new candidate and repeat Redmi acceptance; evidence from an older candidate cannot be transferred.
GitHub requires the `workflow_dispatch` file to exist on the default branch before it can be run.
After that prerequisite is pushed, the operator path is
`gh workflow run candidate-android.yml --ref <branch>`, followed by
`gh run watch <run-id>` and `gh run download <run-id> --name roottools-suite-candidate`; verify the
downloaded sidecars from that new directory before installing anything.

## 3. Release workflow

`.github/workflows/release-android.yml` runs for every pushed `v*` tag. It:

1. checks out the exact tag;
2. requires a complete Redmi-first receipt with candidate commit, Actions run ID, APK SHA-256,
   external-peer evidence, rollback, stability, network-transition, and reboot cases;
3. proves that the candidate commit is an ancestor and that only the receipt/report changed later;
4. runs the repository quality, privileged-security, tests, lint, and coverage gates;
5. verifies the referenced Actions run succeeded in this repository with the expected workflow and
   exact candidate commit;
6. downloads the immutable `roottools-suite-candidate` artifact instead of rebuilding APKs;
7. rechecks all portable hashes, versions, signatures, shared certificate, and the RootTools APK
   hash recorded by the Redmi receipt;
8. creates or updates the GitHub Release with those exact validated bytes.

Tags containing `-`, for example `v0.4.0-beta.1`, are published as GitHub prereleases.

## 4. Versioning

The suite has one product version. `rootToolsVersionCode` and `rootToolsVersionName` live only in
the root `gradle.properties` and are applied to every Android application module.

Before a new release:

1. increment `versionCode` monotonically;
2. set the intended `versionName` in the same root file;
3. run the local quality/security/test/lint/assemble gate;
4. commit and push the release-ready source;
5. manually run `candidate-android.yml` at that exact commit and download its artifact;
6. verify the sidecars, install the signed RootTools APK on Redmi, and complete every required
   physical receipt against that exact APK;
7. record `candidateCommit`, `candidateRunId`, RootTools APK SHA-256, timestamp, and evidence links
   in `docs/validation/root-tailscale-release-gate.json`;
8. commit only the machine receipt and its validation report after the candidate commit;
9. create and push a matching `v<versionName>` tag; CI rejects version drift, source drift, a stale
   run, a different APK, or any incomplete receipt.

The first complete-suite prerelease uses `0.5.0-beta.1` / versionCode `5`.

## 5. Tester loop

The owner downloads the appropriate APKs from GitHub Releases and installs them over the previous
builds. The main APK is required; NFC Lab is optional; HyperOS Credential Fix is installed only on
matching Xiaomi/HyperOS environments. If a
privileged operation fails, collect the visible action result plus relevant RootTools audit/log
output. Do not delete `/data/adb/tailscale` before diagnosis because its bounded logs and preserved
Tailscale state are useful evidence.

For Root Tailscale specifically, useful evidence includes:

- Root Tailscale screen screenshot/state;
- current Android VPN owner;
- runtime version and mode;
- whether `tailscale0` exists;
- tailnet IPv4;
- route readiness;
- ADB `:5555` listener state;
- the most recent RootTools audit result.

No password, Tailscale credential, GitHub signing secret, or private key should be included in a
bug report.
