## ADDED Requirements

### Requirement: 本地单一 master 与 canonical checkout
系统 SHALL 在整理完成后仅保留 canonical Android checkout 与 refs/heads/master，且 master 包含原本所有本地分支提交。

#### Scenario: 整理已合入历史分支
- **WHEN** 分支祖先关系和恢复材料已经验证
- **THEN** 删除本地多余分支，保留历史标签和远端分支不变

### Requirement: 历史工作材料可恢复
系统 SHALL 在退役历史 worktree 之前保存并校验完整原字节、Git 历史、未提交补丁和审核结论，拒绝活动或发生变化的目录。

#### Scenario: 历史未提交改动
- **WHEN** 改动已被 master 整合、被后续实现替代或是本次不应引入的临时救援代码
- **THEN** 记录逐项处理结论，并通过已验证的私有归档保留原件

### Requirement: 验证与状态准确
系统 SHALL 验证项目质量、安全、脚本单元测试与相关 Gradle 测试、lint、构建，并将源码提交、云端同步和物理设备验收分别报告。

#### Scenario: 本地整理完成
- **WHEN** 检查与本次提交完成
- **THEN** 重新检查工作树、唯一分支、唯一工作目录与恢复记录，不以 Git 成功替代设备验收

### Requirement: Functional and semantic privacy acceptance before publication
The project SHALL keep publication on hold until local master consolidation, required functional evidence and semantic privacy review of current and reachable historical artifacts are accepted independently.

#### Scenario: Historical screenshots contain device observations
- **WHEN** a screenshot shows device network endpoints or a trusted-host identity
- **THEN** its publication remains blocked even if a secret scanner reports no credentials and the artifact was previously public
