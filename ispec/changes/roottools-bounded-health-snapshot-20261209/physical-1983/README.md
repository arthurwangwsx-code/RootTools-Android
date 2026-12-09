# 1983 版本的四次实机健康观察

本目录原样保存总协调线程取得的实际 Android 工具回包和对应资源门禁终态。本目录的归档、离线核验不执行手机命令，也不重新安装 APK。

- `observation.json`：原始 26,332 bytes，SHA-256 `f20e0b468731edfa5bd41d836cf99319faa804db1a7fa910faf63a2eb2fb2406`。
- `gate.json`：原始 4,173 bytes，SHA-256 `c7faed283ae9a6e38332b410461819f7c01171d02df57972bfab24c2377eee6e`。
- `verify.py`：只读重解析原始 Bundle、核对 frozen request 摘要、工具真实终态、四次样本逐字段相等及超窗指标清空。
- `verification.json`：此次原生 iSpec measure 内执行核验脚本的输出。

原始观察来自 `~/Documents/Codex/personal-ai-overview-patch.j67cMj/roottools-1983-live-health-observation.json`。原始 gate 来自 `~/.local/state/personal-build-storage/receipts/run-05293e3f20bd4914ac96eb1933cd0663.json`。后者包含执行时工程状态，它是实际 gate 记录，不表示本归档提交包含该工作区的未提交变更。

可复查命令（仅本地文件）：

```sh
python3 ispec/changes/roottools-bounded-health-snapshot-20261209/physical-1983/verify.py
```

采样前的真实请求严格核对 APK SHA 与 Android boot；四次 `content call` 原始返回与最终结构化 exit 0 均保留。记录的 32,677 / 14,145 ms 超窗结果返回 `unavailable/probe_timeout`，bootId 和全部测量值清空；1,035 / 1,131 ms 两次返回 `available`。固定单位与范围标签仍存在，不是测量值。

四组完成时间戳均不同，本目录不能证明新 APK 的缓存复用。手机上曾写入的每次 before/after uptime 和 stderr 文件未包含于这份回包，不能用 MCP 分页的 wallTimeMs 或 shell 的 timeout 20 声明严格 IPC 时延/I/O 上限。没有执行强制唤醒、休眠、后台采样或长期功耗/24–72 小时稳定性验收。

新 APK 的安装由其他会话完成；本轮原生请求确认它当时已安装并可调用，不冒认本协调者执行了安装。硬件读数对照仍引用此前原始记录，本次未新增独立 sysfs/服务对照。原任务 2.1/2.2 保留未完成边界。
