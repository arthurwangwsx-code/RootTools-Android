## Why

安卓 RootTools 的主目录与历史工作目录、分支并存，GitHub 主线仍落后。用户要求审核现有代码、提交并整理本地，只保留 canonical checkout 和 master。

## What Changes

- 审核相对 origin/main 的 15 个现有提交及全部历史工作目录改动。
- 在清理前验证私有 Git bundle、逐文件归档和差异恢复材料。
- 保留已整合实现；退役被替代的旧副本与一次性跨项目救援试验。
- 验证现有源码，提交本次治理规则和证据；删除已合入的本地分支与历史 worktree。

## Capabilities

### New Capabilities
- `master-repository-governance`: 本项目单 checkout、单 master 分支及可恢复清理规范。

### Modified Capabilities
无产品行为需求变更。

## Impact

AGENTS.md、README、工程治理文档、Git 本地元数据。保持既有设备权限和产品安全边界；不发布安装包、不改变远端分支或仓库可见性。
