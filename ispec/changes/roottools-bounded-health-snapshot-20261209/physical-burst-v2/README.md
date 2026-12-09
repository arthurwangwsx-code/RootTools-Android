# 1983 版本的标准 content 同进程缓存观察

本次已真实观察到同一快照复用。原始文件 observation.json 为 72348 bytes，SHA-256 d65c2e9cc493acf1efb612b6182b74fd6d76b5bfb6b5a534cffa57cef97d631f。原设备 gate run-d534c5c935074f6b9682cb350961b116 已 PASS / returnCode0；完整 gate.json 为4012 bytes，SHA-256 5d49bb12e3b78ec59c7cc15dd94d605e53007b9686fb18b00421bbb5de13d5e3。

## 真实来源和窗口

单次执行冻结的5257-byte v2 JAR，SHA-256 105191ccd97df3b4d4ba6db0a4e52f06b04b8d4c0f11a8aa2cd8f8c4fdb95961。外层请求先后核对实际UID、设备、boot、SDK36、系统launcher/JAR、1983 APK及探针JAR；实际输出含独立 ROOTTOOLS_BURST_V2_POST_VERIFICATION 成功标记及 probeExitCode0。该 marker 位于真实后验 guard 之后，修复了v1的“同为exit1而不能区分后验完成”证据缺口，v1本身仍保持原失败记录。

| 调用 | 平台调用窗口 ms | 返回时快照年龄 ms | 含采样窗口的年龄 ms |
| --- | ---: | ---: | ---: |
| 1 | 1158 | 6 | 1128 |
| 2 | 7 | 14 | 1136 |
| 3 | 3 | 17 | 1139 |
| 4 | 4 | 21 | 1143 |

四份完整 wireJson 字符串逐字相同：available、reason=null、sampleDurationMs=1122、elapsedRealtimeMs=725983257、observedAtMs=1796813904440。所有响应 boot 与固定设备一致。总burst窗口1174ms；这组有限窗口的年龄均小于maxAgeMs5000，支持已安装1983 APK本次重复读取复用快照且不刷新时间戳。

平台Content.main的stdout逐个重解析为同一份JSON；四次stderr均空、无截断；原生工具的终态包含恰好报告和后验marker两份JSON，exit0、未截断。原始构建回执的 BUILT_NOT_DEVICE_EXECUTED 保留其构建时语义；本物理观察是单独记录。

## 验证和限制

verify.py只离线核对冻结bytes/SHA、实际请求摘要、connector/gate绑定、原工具回包、前后guard次序、完整双流/Bundle/wireJson、不可变时间戳与完整有效期。verification.json及原change的两份native measure记录此次验收器与strict验证。脚本不连接设备，不再采样。

原任务3.5完成这一固定执行与归档；原2.2只补齐新版缓存观察和该次平台调用elapsed值。未量化增量I/O或能耗，也未建立所有场景的IPC硬截止或持续可用性。全部四响应available，因此本轮**没有观察失败冷却**；此前两次实际超窗清空证据保持在physical-1983，不拼接为本轮cooldown。

未重复v1、不增加权限豁免/包身份、不强制休眠/唤醒、不改App或系统设置。原生包装器写入私有验证产物/日志属于工程记录，不能据此说整次验证没有任何文件I/O。没有新增独立硬件参考对照、24/72小时或长期稳定性验收，原apply不宣称整体完成。

## 同一资源回执的后续记账更新

归档收尾时，宿主活路径的同一已终态 receipt 从原4012-byte记录变成3957 bytes。新增 gate-after-metadata-update.json 原样保存第二次读取，SHA-256 c5a7f800dbd82bb4a318a1f2ada04297bb906f6807cf5b620bc5f2b55a64aedb；首次gate.json及其5d49摘要保持不变。两份JSON仅heartbeatAt与scratchCleanup不同，run、原生exit、PASS、finishedAt、source及其余执行字段完全相等。这里只记录实际变化，不推断哪个会话写入。

verify-gate-update.py只读比较这两份冻结数据，独立native measure与gate-update-verification.json保留结果。活路径的记账字段会变化，因此后续复核以冻结原文及原生完成事实为依据，不要求它永久逐byte等于首次快照。此前收尾gate run-818c3e78cc0f46b7b63634ba0014b484据旧严格前提拒绝并保留，没有修改原观察、覆盖原receipt或再次执行探针。
