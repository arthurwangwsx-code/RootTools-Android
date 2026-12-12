# Android RootTools 本地 master 整理

2026-12-12。仅 Android canonical 工程，起点 `6d8fab6`。

## 范围与验收

用户要求审核现有代码、完成提交，最终仅保留本地 master 与 canonical checkout。所有原有产品 iSpec 待办继续按真实证据保留；本次不执行设备变更或公共发布。

## 初始状态

- master 相对已查询的 GitHub main 领先 15 个提交；三个其他本地分支均已合入 master。
- 三个既有历史 worktree，其中两个存在未提交改动。
- 原始 Git bundle、全部目录逐文件归档与未提交差异仅在本机私有证据目录保留，不加入源码仓库。

## 审核与处理

| 范围 | 审核结论与处理 |
|---|---|
| origin/main 后的 15 个提交 | 保留全部提交；覆盖 CI 候选复用/发行门、健康快照/解析/缓存、Capability UI、Root 授权诊断、Tailscale 生命周期、Shadow 会话身份/剪贴板取消与并发保护及相关测试。 |
| Agent Session 旧副本 9 个文件 | 其中 5 个文件与当前代码一致；旧 Receiver 已被带会话身份和共享剪贴板事务的新版替代，3 份历史文档不覆盖更晚的真实验收边界。原始差异完整私有保全。 |
| Device MCP 救援试验 | 固定旧 daemon 摘要的一次性跨项目安装路径，缺少产品级版本选择、回滚及完整验证；独立 Java 试验读取流程也缺少完整有界退出保证。保留全部源码/APK，不加入日常 App。 |
| 空闲干净旧副本 | 提交已存在主历史，保全后正常退役。 |
| CI master 监听缺口 | 已补充 push/master，保留原有 main 兼容；不删除或重命名云端分支。 |

审查重点包括导出组件权限与 typed 入口、动态输入校验、Root/Framework 路由、PID/会话身份、取消与并发、日志脱敏、缓存时钟与边界、i18n 及原有功能回归。未发现本次差异中需要额外修改的阻断项；这不是对整个 App 的形式化安全证明。

## 已执行的历史退役

- 删除 3 个已合入 master 的本地分支：main、fix/samsung-shadow-display、chore/shadow-agent-acceptance-20261211。
- 删除 3 个既有 DevSpace worktree；执行前检查进程、打开文件、原目录内容与归档摘要，使用普通 git worktree remove。
- 保留原始 Git bundle、3 份完整归档、逐文件 SHA-256、原补丁和真实执行收据；校验覆盖 1,258 个文件记录（含 Git/tar 硬链接读取处理），恢复材料只保存在本机。
- 原始 v0.4.0-beta.1 / v0.5.0-beta.1 标签保持不变。旧分支提交均为 master 祖先，没有改写历史。

## 验证状态

| 检查 | 结果 |
|---|---|
| 本次 iSpec strict | PASS |
| 本次 quality_guard / security_guard | PASS；保留既有大文件与硬编码文案债务警告，未放宽阈值 |
| 本次 Python 脚本测试 | 9 PASS |
| 本次 CI YAML / master push | PASS；master/main 兼容 |
| 原完整 scripts/build.sh 门禁 | 2026-12-11 15:17 UTC 完成，exit 0；覆盖主 App、privilege core、network inspection、companion 的所需测试、lint、Debug/Release、Kover 与 coverage guard |
| 现有完整门禁与当前输入一致性 | 本次在共享门禁内逐项复核全部 572 个受控非治理输入；51 个原变更文件 SHA-256 完全匹配，其余文件与原 sourceBase Git blob 一致；原完整日志 SHA 和现存 Debug APK SHA 均匹配 |
| 原门禁测试结果 | 344 tests，0 failures / errors；其中 App JVM 271 项。本次复用同产品输入的原始结果，没有将其计作新执行 |
| 本次完整构建尝试 | BLOCKED_HOST_LOAD：exit 76，项目负载保护在 Gradle 启动前拒绝；完整保留失败测量回执，没有放宽门槛或绕过 wrapper |
| 历史归档回读及正常退役 | PASS；3 个 worktree、3 个本地分支 |
| 本地最终结构 | master 唯一本地分支、canonical 唯一 worktree，最终提交后复核干净状态 |

原始完整门禁 `run-8b7a179d2cf6421c90675b77cc9ee1fa`；本次输入核验 `run-3fbf78ab63d949299ab59aa16f8349ac`。具体回读与源身份见本 change 的 `same-input-validation.json`；原始完整门禁仍归其原 change 所有，没有伪造本次构建成功记录。

CI 修复提交 `7d52d05`，初步治理提交 `a88e330`。本次只修改 CI 和治理文档，没有新增或变更产品特权行为。当前代码的完整门禁覆盖由全量输入一致性验证保留；不声称新工具链或当前高负载环境的重新编译验收。

## 验收边界与恢复

本地审查、源码提交不等于 GitHub 同步或物理设备验收。没有推送、删除远端分支、修改 default branch、发布安装包或操作实体设备。现有三项产品 change 的 12 个未完成任务保持原状，包括背景文本、接管/断线、重启与长期运行边界。

原目录均已移除；恢复时在新 staging 读取私有归档，不覆盖 canonical 工程。Git bundle 保留整理前 refs/OID；3 份完整归档及其逐文件 SHA-256、原补丁和真实执行收据位于本次私人证据目录。Git/tar 硬链接已经按内容回读验证。此为本机恢复保全，不声明独立云备份。

## 2026-12-12 补充复核：整体未完成，历史隐私 HOLD

前文保留整理阶段的历史结论，不代表后续所有发布条件已满足。随后 master 曾正常推送并通过 GitHub Verify；本次更严格的复核发现历史图片语义审查存在遗漏。

- 本地 Git 结构：PASS，仍仅 master 和 canonical worktree。
- 产品输入/既有功能回归证据：保留前述精确输入复用边界；本次没有新增产品行为，也没有执行新设备回归。不得据此宣称全部产品待办或全部真实场景已验收。
- 历史隐私：HOLD。复核 18 个唯一 PNG 对象和一份小型编译器日志；部分截图显示设备网络端点、运营商环境和受信任主机名称，应用清单截图也需要去个人化审核。PNG 未发现文本/EXIF 元数据块；日志未发现邮箱、私网地址或用户路径候选，但这不能替代图片语义审查。
- 涉及图像包括 2026-08-30-suite 的 background-server/network-inspection，以及 navigation-2026-08-24 的 deeplink-adb/device/apps-detail。此处只记录类别和文件名，不复述具体值。
- 这些材料早已在历史中存在，不因此豁免隐私要求。原图完整保留在受保护的本地检查区；本次没有删除原件或修改云端历史。仅删除当前文件不能消除历史版本，历史处置和发布兼容性需要单独的具体方案。
- 后续推送与发行停止，直至 Git 整合、功能证据和历史隐私三项分别通过。密钥扫描通过和命名 refs 保存均不等于整体整理完成。


<a id="privacy-curation-2026-12-12"></a>
## 本次脱敏处理（2026-12-12）

50 份原始验收截图、编译器日志和原生测量/设备记录已移出 Git 索引并显式忽略。
原件没有删除或修改，仍在本机原路径，另有经过校验的私有 Git bundle 和逐文件
SHA-256 恢复副本。公开图片引用改为本节说明；文本中的真实网络地址、设备序列号
及个人主目录已替换为合成样例或主目录别名。相关测试只替换观测地址，保留
Tailnet 范围及拒绝恶意输入的断言；验收/安装脚本要求显式指定设备或配置
ROOTTOOLS_DEVICE_SERIAL，不再默认连接个人设备。

这里是脱敏摘要，不是修改后的原生验收凭据。原始 PASS/PARTIAL/BLOCKED、既有
设备限制与产品待办不因此变化；新 clone 不附带私有记录，需要合法取得原证据
才能重跑历史物理验收。缺失证据不能记为通过。App、特权模块及 companion 的
生产源码、资源、构建配置均保持逐字节一致。本次测试与脚本验证另行记录。

历史提交和 GitHub 上已存在的对象仍在 HOLD 范围；本次提交不会擦除旧版本。
正在独立的无工作目录 Git 制品中准备历史清理预览，canonical refs 和远端保持不变。

### 本次验证结果
质量、安全、9 项 Python 脚本测试、iSpec strict 均通过。两份脚本的语法与未指定设备时的拒绝行为通过；没有接触实体设备。4 个改动测试类的 JVM 重测被现有 host-load guard 在 Gradle 启动前拒绝（exit 76），未绕过；因此当前功能验证保持 PARTIAL，不能推送或声明新的完整门禁通过。生产模块共 421 个文件的 Git blob 与整理前完全一致。


## 已执行的历史整改与云端回归（2026-12-12）

- 用户授权后，RootTools 2 个分支与 2 个标签已按精确旧 OID lease 原子更新并逐项回读；发行 workflow 在标签变更期间临时停用，随后恢复 active，原 10 个附件和摘要保持一致，没有新增发行任务。
- canonical 已接管脱敏 master f16083b7，完整 tree/index 与接管前逐字节一致；仍仅一个本地 master、一个 worktree，50 份原始验收材料保持私有保全。旧 legacy remote 的自动 fetch 已冻结，原 URL 和禁用 push 的绑定保留。
- GitHub Verify 48980297119 在精确源码 1217b7f 上完整 SUCCESS：quality/security、9 项 Python 脚本测试、所声明 Gradle 单测/lint/Debug、Kover 和 coverage guard。当前 master 与该源码的 548 个受控输入完全一致（含 102 个测试源文件）；复用的是该 CI 实际执行结果，不将“测试文件数”当成用例数。
- 两树只有治理资料和安装脚本 Usage 文案等差异，未发现 Git HEAD 注入产品构建字段。此次普通源码同步没有改动特权或产品运行逻辑。
- 本机 Gradle 的 host-load 拒绝仍为真实 BLOCKED；本次云端结果不覆盖新的 Release 编译/签名、APK 逐字节复现、安装身份或真机全场景。既有原始 Release/真机证据及原产品待办保持其原边界。
- 已发布命名 refs 的可达历史完成已知隐私整改；GitHub 保留的旧对象/缓存及他人 clone 仍需平台后续处置，不声称已从服务器彻底擦除。

原始恢复包、独立语义检查、CAS 接管、workflow 状态和附件回读、548 输入清单及云端执行收据保存在本次受保护的本地证据区。没有上传原图、原始账号或主机观测。
