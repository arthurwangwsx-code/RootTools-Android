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

完整本地门禁等待运行结果；未通过之前不得宣称最终交付。物理设备、本地编译、源码提交与云端同步分别记账。本次不重新执行设备操作，原有产品 iSpec 待办继续保留。
