# 同进程健康快照 burst 验证

这是一次性工程验证程序，不是 App 功能、常驻服务或新的远程接口。固定使用已授权 Android root 身份，在同一 `app_process` 中经 SystemContext 的 ContentResolver 连续调用四次：

```text
content://com.arthur.roottools.health
method=snapshot, arg=null, extras=null
```

程序不接受参数。四次之间只保留内存中的原始 JSON 和 Android elapsedRealtime 起止时间，结束后打印一份 JSON 并退出。没有 sleep、wake lock、子进程、文件/设置/屏幕/网络/账本写入，也不请求权限、添加 hidden-API 豁免或在拒绝后切换通路。SystemContext 初始化复用 Linux Host 已有 ManagementCli 的公开反射调用顺序；平台拒绝时保留失败阶段和异常类型并以非零退出，不绕过拒绝。调用既有 Provider 仍可能启动 RootTools App 进程并使用其原有、已授权的采集实现。

## 构建

使用已经安装的 JDK 17、Android SDK 35 与 Build Tools 35.0.0。在共享资源门禁内运行：

```sh
python3 scripts/validation/roottools-health-cache-burst/build.py \
  --jdk-root /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
  --sdk-root /Users/ai/Library/Android/sdk \
  --output /Users/ai/.local/state/roottools-health-20261209/health-cache-burst-20261209
```

输出目录必须尚不存在。配方用 javac 的 Java 8 target、严格编译诊断，以及 D8 的单线程/API 28 下限构建。JAR 仅有固定时间戳的 `classes.dex`，回读验证后记录 Java/配方、SDK/D8/JDK 文件、DEX、JAR 摘要和真实命令日志。不会构建或安装 App APK，也不下载工具。

原生 iSpec build 回执、严格 change 验证回执和构建清单放在原 change 的 `health-cache-burst-*.json`。冻结产物本身与日志保留在上述输出目录。构建成功仅表示 `BUILT_NOT_DEVICE_EXECUTED`。

## 手机执行入口（由唯一手机协调者执行）

本目录的构建不执行下面的命令。协调者应先固定设备/boot、当前已安装的 1983 APK 摘要、已传输 JAR 的完整摘要及 root 身份，再从本次私有 artifact 路径运行：

```sh
/system/bin/env CLASSPATH=<已核对的私有JAR绝对路径> \
  /system/bin/app_process -Xmx64m /system/bin \
  com.arthur.roottools.validation.RootToolsHealthCacheBurst
```

程序没有额外参数。它不提供 binder 取消或跨 suspend 的硬 IPC 截止保证；外层使用既有有界原生执行通道。若出现超时/丢回包，保留原会话和未知结果，不能为取得漂亮样本自动重放。此只读验证不改变网络通道、生产 daemon 或 RootTools 设置。

## 结果含义与验收

`ok=true` / exit 0 仅说明四次固定调用均返回了有界 schema-1 RootTools JSON，**不表示缓存已验收**。`calls[].wireJson` 保存未重排的原始单次 JSON。后续离线解析须拒绝重复键，并将它与各次 `startedElapsedRealtimeMs` / `finishedElapsedRealtimeMs` 对照。

- 可用缓存：若出现重复的完整快照，observedAtMs、elapsedRealtimeMs、sampleDurationMs、status/reason、boot 和 metrics 都必须保持；根据实际调用起止时间记录剩余有效窗口，不能用新请求时间替换旧快照完成时间。
- 失败冷却：若恰好观察到 probe_timeout/probe_unavailable，短间隔的重复响应只能保持 unavailable、空测量值和原时间戳/诊断 duration。没有遇到该情形则记为未观察到，不能制造 suspend 或 wake lock。
- 若四次都是新时间戳、probe_busy、平台拒绝或超窗，记录实际结果，不自动再执行。缓存复用与失败冷却分别判断，不要求一次运行凭空覆盖两种状态。
- 各次 elapsed 起止能描述这次真实 Binder 调用窗口；程序不采集 block-I/O 计数、能耗或长期稳定性，不能据此完成全部任务 2.2 或 24/72 小时验收。
- Provider 接受时新鲜而回传时已过期的结果，仍需按接收时完整年龄判断可用性；响应时间戳不变并不免除消费者的 freshness 校验。

原任务 3.2 由真实手机结果闭环；当前编译/打包不能勾选它。
