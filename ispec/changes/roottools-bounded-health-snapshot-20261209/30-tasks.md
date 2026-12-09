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

- [x] 2.3 原样归档新 1983 APK 的四次原生回包、独立 gate 终态和只读验收脚本；确认超窗清空与正常采样，明确未观察到新版缓存复用。

历史 35628245 APK 的独立读数对照与 16330-ms available 缺陷证据保持不变。2026-12-09 追加证据见 physical-1983/README.md：其他会话已安装新 19837a0e4bd7，本轮真实请求先核安装摘要和 boot 再采样。32677/14145 ms 两次超窗返回 unavailable/probe_timeout 且清空指标，1035/1131 ms 两次正常返回 available。本次归档不冒认执行了安装，也未新增独立硬件对照；四次时间戳均不同，2.1 完整对照和 2.2 新版缓存复用、端到端开销仍待实机证据，原 apply 保持未完成。

## 3. 同进程缓存验收补充

- [x] 3.1 构建固定四次只读 Java burst probe，冻结来源、SDK35/D8 工具链和 dex/JAR 摘要；不改 App 生产源码。
- [ ] 3.2 唯一手机协调者核对设备/boot/1983 APK/JAR 后执行一次，按原始四次时间戳及 elapsed 窗口分别判断缓存复用与失败冷却；平台拒绝或缺失情形明确保留。

3.1 的构建回执不完成原 2.2；也不声称本程序验证了 I/O、能耗或长期稳定性。执行配方和输出语义见 scripts/validation/roottools-health-cache-burst/README.md。

- [x] 3.3 原样归档 v1 实机 snapshot_0 SecurityException、零健康回包及 FAIL/exit 1；离线核对通过不等于缓存通过。

v1 原 JAR/源码保持冻结。3.2 仍未完成：本次没有观察到缓存复用或失败冷却；后验 APK/boot guard 缺少独立完成标记，归档明确保留边界。参见 physical-burst-v1/README.md。

- [x] 3.4 固定手机原标准 content launcher/JAR 证据，在独立目录构建 v2；通过 host-only framing 边界测试并冻结新来源/工具/产物，不改 v1 或 App。
- [x] 3.5 手机协调者重新核对平台/JAR/APK/boot 后单次执行 v2，归档真实四次原始输出；仅对实际观察到的 cache/cooldown 分别作结论。

v2 复用手机原有 Content.main 的正常 UID 归属与权限检查；它是独立请求，不是 v1 的 fallback。任何权限拒绝、缺失完整结果、stderr 或输出超界均明确保留，不自动重试。

v2归档结论：本次已观察1983 APK缓存复用，四wireJson完全相同且有效年龄1128/1136/1139/1143ms；实际调用窗口1158/7/3/4ms。3.5完成固定执行及原样归档，失败冷却因没有unavailable样本而未观察。2.2的增量I/O/一般时延边界仍未测；2.1新硬件对照和长期验收不由此完成。v1不再重放，保留其原失败及后验限制。
