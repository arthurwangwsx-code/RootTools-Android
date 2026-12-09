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
