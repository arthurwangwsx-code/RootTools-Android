# Samsung Android14 熄屏影子屏实机验收（2026-12-11）

本次结论：**影子屏范围 PASS；RootTools 全工具箱未作全量验收。** 已实际安装修复版，完成副屏启动、截图、点击、滑动、完整ASCII/中英文输入、主屏熄屏短测和停止恢复。未修改内核、启动分区、SELinux、锁屏凭据或Magisk授权数据库。

## 设备、产物与现场条件

| 项目 | 本轮实际值 |
| --- | --- |
| 设备 | Samsung Galaxy S22 Ultra / SM-S908E / b0q / identifier retained privately |
| Android / boot | 14 / [private boot identity] |
| Root / SELinux | Magisk root；Enforcing |
| 已安装版本 | com.arthur.roottools / 6 / 0.6.0-beta.1（Debug，同签名覆盖） |
| 最终APK SHA256 | 934d432070ae029935c973a6d038441adffeedcdf6ff38800c1e8e96d683eeb6 |
| APK bytes / appId | 78032606 / 原10461保持 |
| 签名SHA256 | 93aa0931f802929b88c3825bcb8a3bd0e984bf1017b8b5c903dade1fe447a877 |
| 副屏 | Display7，720×1600，320dpi；本轮daemon PID29047 |
| 连接与供电 | Mac USB ADB，USB充电，电池约79%；36.1°C起，后续37.5°C、结束37.4°C |
| 源码 | master 0411a62 基线派生 fix/samsung-shadow-display；其他Agent的50个既有变更文件逐SHA保持，index未暂存 |

已有Release APK签名与三星原Debug签名不同，因此复用同签名Debug构建正常 install -r，没有卸载或清除数据。原APK cc632b39…已保存在本轮私有目录。安装成功后独立回读最终APK摘要、appId与Enforcing，并实际冷启动，不能用构建成功代替安装验收。

## 实际发现、修复与复验

1. 原候选 b68af3b1…可创建副屏，但静态页面连续三次截图均失败，daemon明确记录 `Buffer not large enough for pixels`。Bitmap读取推进了保留Image plane的ByteBuffer位置。新增纯buffer-view helper，每次duplicate并rewind，不消耗保留源；两项JVM回归覆盖同一帧双读与已读完的只读plane，先真实失败后通过。
2. 原ASCII请求 `RootToolsSamsungProbe` 仅显示 `R`；完整中英文粘贴已实际通过。有效非空文本统一复用既有clipboard-paste路径，并将现有处理移至共享typed helper，供UI和Automation复用。控制字符/长度检查保持，空输入保持原路径，无未知派发后的后端重试。目标字段在主屏熄屏期间，截图与accessibility回读均严格等于完整ASCII和 `三星Agent验收`。
3. 修复版在同一静态App信息页多次截图：三个间隔样本JPEG均为27516 bytes，SHA256均为 `b069ac55fab0cc894fb7c80c2adc4777c36e98e704c016c58e3ea183deeca764`。单独的干净熄屏观察为62.579778秒，各样本物理Display0报告DOZE/DOZE_SUSPEND，虚拟Display7保持ON、App仍resumed。输入前另有Display0=OFF的独立快照。
4. 点击搜索图标真正打开SearchActivity；熄屏时点击结果真正打开InstalledAppDetails；滑动前后截图显示页面从顶部应用信息移至存储/悬浮窗等下部条目。主屏正常运行时仍为RootTools，副屏动作未把主屏带入设置页。
5. 原版Stop曾报告timeout，后验已停止，原失败保留。修复版Stop实际返回success/root_shell，独立确认原PID已不存在、仅剩Display0；audit对应start/launch/stop成功，主屏正常恢复。未修改Stop预算，不把原失败重写为PASS。
6. 应用正常能力中心的“申请Root授权”实际得到UID0，页面显示RootShell就绪；影子屏页面实际显示已停止及Root app_process后端，启动按钮可用。没有修改Magisk策略或伪造授权状态。

## 检查与证据

- 9项聚焦回归在修复前4项失败，修复后全部通过。
- 应用262项单测、core privilege7项测试均零失败；quality/security guard、lintDebug、assembleDebug通过。
- 门禁：初验 `run-5ffc1b4e8e40452aafb8b5fb74b26920`，修复/构建/安装/复验 `run-2e6512cdb10842bd9ee07aa5037178a7`，同一三星runtime独占，无资源规则绕行。
- 历史结构化验收、源码清单与原始物理记录均保留本机私有证据；公开SHA见下方索引。
- 完整私有原始截图、UI树、前后APK、命令回执及失败日志：`~/Documents/Codex/2026-12-10/14-ai-14-ai-android-linux/samsung-roottools-20261211/`。未上传或发布。

## 限制与后续

- 这是物理主屏OFF/Doze/AOD、虚拟屏ON的工作模式，整机仍Awake。未证明AOD完全无发光、深度整机休眠、拔USB续航或功耗；一分钟不是长稳。
- 一轮修复后静态截图期间出现正常Samsung MTP文件访问询问，主屏被唤醒；该轮只完成静态截图，不算持续熄屏通过。后续独立62秒显示状态断言通过。关闭文件访问询问时USB短暂重新枚举，随后同serial/boot恢复，未重投未知点击、未修改ADB授权。
- 能力中心另一条Magisk Runtime“未检测到管理器”的提示仍与RootShell已就绪并存；相关代码是原有未交接WIP，本次保持原样。不能把这项显示问题解释成已经验证无Root，亦不能宣称全工具箱验收完成。
- 文本临时使用系统剪贴板并沿用原finally尽力恢复；本次串行验证，未验收与用户同时修改剪贴板的竞争。UI与Agent共用修复代码，本轮完整文本实机回读走typed Automation；未额外完成UI逐字段输入验收。
- Android安全锁屏、重启恢复、所有第三方App、远程脱离Mac、24/72小时稳定性未验收。三星Android14结果不直接接受小米14 Android16。

## 使用与回退

在RootTools“设备 → 影子屏”可查看状态、创建/停止副屏及操作App。Agent沿现有授权ADB shell的SHADOW_* typed接口；不新增root shell服务或新任务账本。App不能保证第三方App不会把已有task移到副屏，先选合成/可恢复场景。

修复版已留在三星；测试副屏已停止，手机保持正常亮屏。需要软件回退时，核对精确三星serial/boot及原Debug signer，再正常install -r私有before.apk并独立验摘要与启动；同签名覆盖保留数据，数据恢复能力没有因此被验证。不要替换为不同签名Release、卸载、擦数据或刷内核。历史现场结束时未commit/push/合并。2026-12-11后续已按用户授权将全部功能WIP纳入独立审查与工程验证；最新受测源码另见Agent集成记录，不能用旧APK验收代表新APK。


原始设备标识与未脱敏回执不提交，公开摘要见[历史验收SHA索引](2026-12-11-samsung-shadow-display-index.json)。
