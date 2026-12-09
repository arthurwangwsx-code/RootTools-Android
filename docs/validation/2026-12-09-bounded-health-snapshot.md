# Bounded health snapshot verification — 2026-12-09

最新状态：后续标准 content v2 已在同一已核身份的1983 APK上观察到真实缓存复用及不可变时间戳，详见文末“标准 content v2”段。以下来源构建、首次四查询和v1失败保留历史语义；本次没有量化增量I/O、证明通用wall deadline或完成长期验收。

## Scope and source

This local candidate implements the RootTools producer for the Android platform health boundary. The contract is in ../32-device-health-snapshot.md and the owning native iSpec change is roottools-bounded-health-snapshot-20261209. Its existing apply attempt is edbb8bb1-9973-4d56-8a75-b86b6fb62e17.

The first normal-release candidate was built from canonical master at health commit 572ca7d64055499fe7a3e821fd56df8b1c7d75bd (baseline 2d1a23222f7e9b7c18e35a8cb2bd9624880b5586) plus preserved pre-existing UI, capability-center and Tailscale work. The health commit contains 23 exact task paths, preserves the contents of 33 unrelated modified files and leaves the original empty index unchanged. This is working-tree build evidence, not a claim that the entire APK is reproducible from the health commit alone.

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

## First normal install candidate (historical)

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

## Suspend-window correction after first physical validation

The coordinator subsequently installed the first normal candidate 35628245c889c87c1c58777fd4e9f4580ce9f3d73890e32f1ade5701bd950da3 and recorded independent Xiaomi comparisons in ~/Documents/Codex/android-platform-20261209-root/roottools-live-validation-20261209.json. That original device evidence is preserved. It contains sample durations 510, 4405, 4405 and 16330 ms under the same boot; the repeated 4405-ms result proves cache reuse. The 16330-ms result was incorrectly available with maxAgeMs 5000, exposing a real suspend-window defect. The observed battery/UFS/storage facts remain observations, but this candidate does not pass bounded-freshness acceptance.

Seven deterministic JVM regressions were run against the old source first: all seven failed in scheduler receipt run-f2887c8321e44e628eb7134363e914ca. The retained report is ~/.local/state/roottools-health-20261209/76-suspend-red-report.json. The fixtures cover the real 16330-ms jump without waiting for a coroutine timer, exact 5000/5001-ms validity, 4405+595/596-ms cache boundaries, failure cooldown with immutable timestamps, negative/backwards elapsed clocks and wall-clock changes that cannot extend monotonic validity.

The minimal repository correction retains observedAtMs and elapsedRealtimeMs as completion times. Usable age is completion age plus sampleDurationMs; neither producer nor consumer switches the fields to start-time semantics. The coroutine deadline is now five seconds, and the Android elapsedRealtime start/finish window independently rejects over-budget collection after resume. Rejected results clear every metric and bootId, with probe_timeout or probe_clock_invalid. A failed result may only be cached as unavailable for five seconds after its original completion; it does not regain a fresh timestamp or usable thermal data. Invalid elapsed clocks are not cached. No wake lock or background sampler was added. Blocking root transport can still outlast the freshness budget, so this is not a claim that every IPC reply completes within five elapsed seconds.

The Device MCP owner independently reviewed the repository and all seven tests without finding a blocker. Its additive sampleWindowIncluded marker means bridge age already includes duration; DevSpace adds duration only for old unmarked wrappers, preventing double counting. A valid sample exactly at the 5000-ms boundary can correctly fail consumer freshness after transport delay.

### Replacement source verification and artifact

The complete gate passed quality/security guards, :app:testDebugUnitTest (259 tests, zero failures/errors/skips), both Debug and Release lint, and both APK assemblies. Gradle reported BUILD SUCCESSFUL in 5m18s. The normal release uses the same existing signing configuration, default arm64-v8a/x86_64 support and no android.injected.* settings.

Native measurement c4c14ca2-f693-44ba-a795-9412f3fea1a8 belongs to the original apply attempt edbb8bb1-9973-4d56-8a75-b86b6fb62e17; duration 322525.732458 ms, exit 0. Its receipt suspend-window-gate.measure.json has SHA-256 8ca92294e6a330d41dba3b803fc096c8e0f5b772e3d77a4518979d2fb9e8888c. The enclosing scheduler receipt is run-65ec00bc0478417798b941ae91447e38.

The build started from master 6effb2e9cce30362bf83c102619eb6fb328f9f84 plus the reviewed repository fix, new tests and preserved pre-existing work. The full source fingerprint, using the method above, is 8cf161a343e89cd1383e3869b30957fe9cf310e3f86353757bdd661e7f9e228b across 547 files. It was identical before and after assembly. All 50 originally modified/untracked regular-file preimages and the original index were checked unchanged. This remains a working-tree build; it is not a claim that unrelated WIP was committed.

| Replacement property | Verified value |
| --- | --- |
| Frozen APK | ~/.local/state/roottools-health-20261209/roottools-suspend-fix-release-19837a0e4bd7.apk |
| APK bytes / SHA-256 | 6956580 / 19837a0e4bd71218f18431a95e1696917b12966d4b73f2e82b9b095854635127 |
| Deterministic gzip | Same frozen path with .gz suffix; empty original filename and mtime 0 |
| Gzip bytes / SHA-256 | 4334217 / a971dd272411a0491dca05f2017e5dac79421f10511626a178b96145d90d2113 |
| Package / version | com.arthur.roottools / 6 / 0.6.0-beta.1 |
| Certificate SHA-256 | 58b74dbdf47a6a8035be42395c29fd9345af3d112f4c7dfee447e101968e186e |
| Java Signature hash | 982b67f8 |
| Manifest | Health provider and DUMP present; testOnly and debuggable absent (false) |
| ABIs | arm64-v8a and x86_64 |

The gzip was decompressed and its payload hash compared with the frozen APK. Full local metadata is in ~/.local/state/roottools-health-20261209/79-suspend-build-result.json; binary manifest proof is 80-suspend-release-manifest.txt in the same directory. The previous normal candidate was preserved there as roottools-before-suspend-fix-35628245c889.apk, with its original hash independently checked. The coordinator's original 4f097 backup and the old anomalous device evidence were not modified.

The replacement is handed to the sole phone coordinator. Source PASS does not mark physical tasks 2.1/2.2 complete: the exact new APK still requires normal installation and repeated/suspend-window checks through the live caller. No phone command, restart, permission change or production Core activation was performed by this source task.

## 1983 版本的实际四次采样与独立离线复核

2026-12-09，Asia/Kuala_Lumpur。总协调线程取得了新 APK 的四次真实 `content call` 回包；工程归档位于 [原 change 的 physical-1983 证据目录](../../ispec/changes/roottools-bounded-health-snapshot-20261209/physical-1983/README.md)。

本轮没有再次安装。其他会话已安装 SHA-256 为 `19837a0e4bd71218f18431a95e1696917b12966d4b73f2e82b9b095854635127` 的 APK；实际采样请求在 `set -eu` 下，先核对当时安装包摘要、Android boot 和 root 身份，再执行固定的四次 snapshot。原始工具回包包含 RootTools UID 10404，并在同一会话最终返回结构化 exit 0。该原生命令约束支持“当时正在调用已核对的 1983 产物”，不把记录中的协调摘要单独当作安装证明，也不归功于本协调者安装。

| 顺序 | sampleDurationMs | 返回状态 / reason | 指标及 boot |
| --- | ---: | --- | --- |
| 1 | 32677 | unavailable / probe_timeout | 所有测量值为空，bootId=null |
| 2 | 1035 | available / null | 保留原始读数，boot 与请求固定身份一致 |
| 3 | 1131 | available / null | 保留原始读数，boot 与请求固定身份一致 |
| 4 | 14145 | unavailable / probe_timeout | 所有测量值为空，bootId=null |

超窗结果保留真实采样窗口，但不保留旧指标。固定 `sectorBytes=512`、范围/来源标签及 unknown 状态仍存在，它们不是测量读数。两次正常结果仍包含不确定性，例如第二个正常样本的 USB 输入功率为 null，不能替换成零。此结果支持新版本在这两次实际超窗情形下拒绝陈旧数据；没有刻意制造 suspend，不推断具体超时成因。

原始 `observation.json` SHA-256 为 `f20e0b468731edfa5bd41d836cf99319faa804db1a7fa910faf63a2eb2fb2406`。对应实际资源门禁 `run-05293e3f20bd4914ac96eb1933cd0663` 已为 PASS / returnCode 0，原始 gate JSON SHA-256 为 `c7faed283ae9a6e38332b410461819f7c01171d02df57972bfab24c2377eee6e`。只读验收脚本验证以下链条：原始 requestPlan 的排序紧凑 JSON 摘要与 connector identity/completion 相等；gate 与 connector 属于同一 run；原始工具分页未截断且终态 exit 0；从实际 Bundle 重解析的四个对象与 nativeSamples 逐字段相等；超窗清空语义符合原合同。

本次原生 iSpec 回执为原 change 根目录的 `physical-1983-archive.measure.json` 与 `physical-1983-strict.measure.json`，继续归属原 apply attempt `edbb8bb1-9973-4d56-8a75-b86b6fb62e17`。离线脚本输出保存在证据目录的 `verification.json`。这里没有重跑 Gradle、重建 APK 或操作手机；它是对已有物理回包的独立工程验收，不能代替新的实机调用。

### 仍未成立的验收项

四次 observedAtMs 和 elapsedRealtimeMs 均不同，故本轮 **没有观察到新 1983 版本的缓存复用**。截至本次读取，项目 docs/ispec 及已知 `~/.local/state/roottools-health-20261209` 产物目录未发现另一份新 1983 缓存复用物理回执。历史 35628245 的重复 4405-ms 样本保持原状，不能移用成新版通过证据。

真实请求曾保存每次 before/after uptime、stderr 和 exit 文件，但这些文件内容没有包含在本次工具输出归档中。MCP 分页的 wallTimeMs 也不是各次 Android 采样的端到端时延。因而本轮不声明严格 IPC 时限、I/O 或能耗上限；20 秒 shell timeout 同样不能被当作跨 suspend 的绝对返回保证。

本轮没有新增独立硬件参考值对照，也没有执行强制唤醒/休眠、24 小时或 72 小时稳定性验收。原任务 2.1 的完整硬件对照、2.2 的新版缓存复用与开销测量继续保留；源码及本次两类采样通过不等于全部物理验收完成。

## SystemContext burst 的首次实际拒绝

固定 v1 探针在唯一设备协调者的真实调用中失败：`snapshot_0` 抛出 `java.lang.SecurityException`，完成调用数为 0，未返回任何健康快照。原始回包和 FAIL/exit 1 门禁已归档至 [physical-burst-v1 目录](../../ispec/changes/roottools-bounded-health-snapshot-20261209/physical-burst-v1/README.md)。同目录只读验收器检查原请求/构建产物/回包摘要一致性；其 PASS 仅描述失败证据完整。

原 3445-byte JAR、源码和构建回执保持冻结，未修改 App、权限或调用身份，也未自动重放。报告没有异常 message，SystemContext attribution 是待验证推测，不能写成已查明根因。实际请求的启动前身份 guard 已先于探针执行；末尾 APK/boot guard 虽存在，单独 exit 1 无法区分它们是否完成，因此不据此增加后验通过声明。

本次不完成原 2.2/3.2 的缓存验收。后续若复用系统原有 content 入口，应新增独立版本并记录平台契约及实际设备入口，继续由同一授权 UID 调用，不增加豁免、假包身份或权限修改。

## 标准 content v2：新 1983 版本缓存复用已观察

2026-12-09 后续单次真机执行已补齐“新版缓存复用”的物理证据，见 [physical-burst-v2 归档](../../ispec/changes/roottools-bounded-health-snapshot-20261209/physical-burst-v2/README.md)。原始观察文件 SHA-256 d65c2e9cc493acf1efb612b6182b74fd6d76b5bfb6b5a534cffa57cef97d631f；原设备 gate run-d534c5c935074f6b9682cb350961b116 为 PASS / returnCode0，原始工具退出0且未截断。APK、平台JAR、探针JAR和boot/SDK的前后guard之后，实际输出了独立成功marker。

v2复用手机原有 Content.main，以同一实际UID0连续四次调用。四份wireJson完全相同，均available、sampleDurationMs1122、elapsedRealtimeMs725983257、observedAtMs1796813904440；调用elapsed为1158/7/3/4ms，返回时快照年龄6/14/17/21ms。包含采样区间的年龄为1128/1136/1139/1143ms，均在5000ms有效期内；总burst窗口1174ms。因此本窗口观察到真实缓存复用及未刷新时间戳。

该结论取代“尚无任何新版cache观察”的当前状态，但不改变前述四查询和v1各自的历史事实。v1原SecurityException/零回包和原FAIL不被覆盖。只读验收器逐字校验原平台stdout对应wireJson、原始工具与报告/marker相等、请求与connector摘要一致，拒绝额外输出或缺失终态。实际观察与构建回执分别保存，未重复采样、重建或修改App生产代码。

本次四响应均available，**未观察失败冷却**。记录的是这一固定进程内的实际调用窗口，不是任意时刻可用、全平台硬wall deadline或零I/O/能耗证明。增量I/O开销、新独立硬件对照及24/72小时稳定性仍未完成。原任务3.5的固定执行/归档完成；2.2的综合time/I/O目标仍保留未完成部分，原apply不标整体完成。
