# 固定标准 content 入口 burst v2

v1 的 SystemContext 探针已真实返回 snapshot_0 SecurityException、零健康回包。原源码、3445-byte JAR 和 FAIL 回执保持冻结；本版本是独立验收程序，由手机协调者发起新的固定只读请求，不是 v1 的权限绕过或自动 fallback。

## 入口及身份依据

手机原生只读观察确认 SDK36；/system/bin/content 的完整脚本通过 /system/framework/content.jar 启动 com.android.commands.content.Content。原始请求/回包已保存到原 change 的 standard-content-platform-observation.json，SHA-256 ff492a9fd9b77eef0c6d00436fda609eb7db1bd2cd115f4b81c7f292d4ae6fc1。构建配方验证原请求摘要、原生 exit0、未截断及实际 launcher/JAR 字节身份。

[AOSP Content.java 固定提交](https://android.googlesource.com/platform/frameworks/base/+/6589d834619d/cmds/content/src/com/android/commands/content/Content.java) 的公开 main 解析后返回；内部执行获取并释放 Provider 引用，按实际进程 UID 选择调用归属，异常写 stderr。该源码说明标准入口设计；不假定 OEM JAR 内部逐字等同。v2 直接复用手机原有平台 JAR 的公开 main，保持实际 UID0，不自建 AttributionSource、不设置包身份、不修改权限/平台文件或豁免。平台是否允许这次调用仍须实际结果证明。

## 固定运行契约

唯一手机协调者先核设备、boot、1983 APK、本版本 JAR 和已观察的平台 launcher/JAR 摘要，再执行：

    /system/bin/env CLASSPATH=/system/framework/content.jar:<verified-private-jar> \
      /system/bin/app_process -Xmx64m /system/bin \
      com.arthur.roottools.validation.RootToolsHealthContentBurst

入口不接收参数，强制现有 UID0 和 SDK36。程序只调用已装平台 Content.main，固定四次相同参数：

    call --uri content://com.arthur.roottools.health --method snapshot

每次在内存捕获 stdout/stderr，记录 Android elapsed 起止；stdout 上限 132096 bytes、stderr 上限 32768 bytes。平台 CLI 会捕获自身异常，因此 main 正常返回不是业务成功。每次必须无 stderr、无截断、恰好一份单行 Result Bundle，完整 JSON 无尾随内容，并符合既有 owner/package/schema。异常、输出不合约或权限拒绝即停止，不重试。前面已完成的结果和当前失败调用的原始输出都留在最终报告。

原 stderr/异常可能包含平台诊断；只作为该次固定工程调用证据保留。系统直接写文件描述符的输出仍由外部原生工具捕获，协调者同时检查外部 stderr 和最终 envelope。

最后只输出一次 JSON；ok 仅表示四次健康响应返回，包括合法 unavailable。缓存复用须核原始 wireJson、不可变 observedAtMs/elapsedRealtimeMs/sampleDurationMs、状态及有效窗口；失败冷却仅按实际出现的 unavailable 重复结果判断。两者都不由程序自动宣布通过。

不使用 sleep、wake lock、强制休眠、设置/网络/账本写入或额外 helper 进程。已有 Provider 仍可按原授权启动 App/RootShell。Binder/平台入口没有由本程序强制实现的 wall timeout；外部协调者设置有界调用、保留未知结果且禁止自动重放。执行后的身份核验应输出独立成功标记；单独 exit1 无法证明后验 guard 完成。

## 构建与验证

只用现有 JDK17、SDK35 android.jar 与 D8；Java 编译 API35，目标观察设备 SDK36，二者分别记录。源码、host-only framing fixture、构建配方和平台原观察一并进入 sourceInputs；构建前后逐个摘要相等。host fixture 验证边界输出、CLI stderr、零/重复 Bundle、UTF-8与截断，调用 Android/平台 main 次数均为 0，不冒充 Binder 验收。

    python3 scripts/validation/roottools-health-content-burst-v2/build.py \
      --jdk-root /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
      --sdk-root /Users/ai/Library/Android/sdk \
      --output <new-absolute-private-directory>

builder 拒绝覆盖已有输出，固定单线程 D8 与有界 JVM 内存，产出仅含本探针 classes.dex 的小 JAR；平台 content.jar 不复制、不打包。构建完成不代表实机通过，也不完成原 2.1/2.2 或 24/72 小时验收。
