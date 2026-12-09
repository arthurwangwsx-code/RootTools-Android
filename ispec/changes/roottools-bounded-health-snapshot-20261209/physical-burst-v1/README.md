# SystemContext burst 首次真机失败

原始观察文件 SHA-256：`4e3b55e59ca7a370a855dfaa1158f20651badbb3500752c23a0de0ee7f30450c`，13779 bytes。
原始资源门禁 `run-99b4f028ab9a4bf8a97e996e332f6af1` 的完整回执为 `gate.json`，4009 bytes，SHA-256 `e09a1420e66cbecc72506a2d60c0e4105952c031943b1eb885628d5fd3be0d4c`；原结果是 **FAIL / returnCode 1**，不能改写。

手机协调者只执行了一次已冻结的 3445-byte JAR（SHA-256 `2703033665f0abdc1e119f20a919eace38abde2d43dbae93d0d1391b1a9b9c4b`）。原 Java、构建配方、JAR、DEX 和构建回执全部保留，构建时的 `deviceExecuted=false` 仍描述当时事实。

实际报告为 callerUid 0、`snapshot_0` 阶段 `java.lang.SecurityException`，完成调用数 0，无任何健康快照。Android elapsed 起点 725005354、burst 起点 725006153、结束 725006154 ms。不能把 1 ms 差值解释为 Provider 采样耗时，也不能由该失败确认具体 attribution 或权限层根因。

请求在启动前核对设备、boot、1983 APK 和 JAR 摘要，实际探针输出证明执行已到达该入口。命令还包含 APK/boot 后验 guard；但其自身失败也可能 exit 1，而原探针已 exit 1，回包没有独立后验成功标记。故归档保留“已请求后验，未独立确认”的准确边界。

`verify.py` 只读检查冻结原文件、构建回执、真实请求摘要、connector/gate 绑定、原工具回包与报告一致性；不连接手机、不重新执行或改变权限。`verification.json` 中 PASS 指 **失败证据验证通过**，不是实机缓存通过。

原任务 2.2 和 3.2 仍未完成；本轮没有缓存复用、失败冷却、I/O 或能耗/长期稳定性证据。任何后续标准 content 入口探针必须作为独立版本、独立产物和新请求，原 v1 不增加豁免或自动 fallback。
