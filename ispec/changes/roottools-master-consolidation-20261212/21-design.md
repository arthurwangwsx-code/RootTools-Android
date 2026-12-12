## Context

起点 master=6d8fab62a748a42eb9e12295333c34931248b2ee。三个额外本地分支均为 master 祖先；三个历史工作目录位于 DevSpace 状态目录，两个存在未提交改动。

## Goals / Non-Goals

目标：审核并提交本次治理，单 canonical checkout、单本地 master，恢复材料可核验。既有产品任务和设备验收缺口不因整理被标记为完成。

## Decisions

1. 按本次用户明确决定，本工程在 master 串行开发和提交；不创建新分支或 worktree。
2. Git bundle 保留原 refs；三个历史目录完整打包并逐文件 SHA-256 回读，原补丁单独保留，恢复材料仅在本机私有目录。
3. 已进入 master 的旧代码不重复合并；与最新实现不同的历史副本逐项审阅。固定版本 Device MCP 救援代码不自动引入 RootTools 产品。
4. 清理前后重新检查活动进程、打开文件、文件摘要、HEAD 和状态；普通 git worktree remove，不使用 force/reset/clean/stash。
5. 本次授权覆盖本地审核、提交和历史 worktree/分支清理；不据此向公共仓库自动发布。

## Risks / Trade-offs

GitHub 当前 main 仍落后，远端 master/default-branch 协调单列。私有归档保证本机恢复，不宣称云端备份。原有真机、重启和长时任务继续保留原状态。

## Migration Plan

冻结原始身份 → 私有归档回读 → 差异审查 → 门禁验证 → 本次提交 → 已合入分支/历史目录退役 → 最终现场复核。

## Publication acceptance correction
Local ref/worktree retirement, product functional evidence and semantic privacy acceptance are independent gates. Historical screenshots require pixel review; secret scanning cannot clear visible network/device/host metadata. Publication remains on hold for the identified historical artifacts. Preserve originals and history; never automatically rewrite refs or change repository visibility.

## Current-tree privacy curation
Preserve original byte-bound evidence privately and locally; untrack raw screenshots/receipts and ignore exact paths. Published prose uses synthetic identifiers. Production bytes stay unchanged; script device selection becomes explicit. Historical Git refs and publication remain HOLD pending a concrete separately authorized history plan.
