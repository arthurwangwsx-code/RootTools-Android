# Linux Host 集成参考

核对日期：2026-12-09。本页提供跨工程职责与导航；RootTools 的唯一架构入口仍为 [01-architecture.md](01-architecture.md)，Host 产品设计和验收由相邻 linux-host 工程维护。

RootTools 拥有 Android 硬件、系统与特权语义的 typed Controller / Action 真值源；Linux Host 管理同一节点内的 Linux 环境、现有容器 adapter、服务与持久任务。Host 的发现不等于生命周期接管，普通 Linux UID 的 AI 任务不自动获得 Android root 权限。

需要温控、性能、ADB、网络或硬件语义时，后续集成复用 RootTools 的 typed 边界、实际 capability readiness 与授权，不在 Host 复制系统策略。Device MCP 拥有对外共享 Provider / capability 合同；实现身份、版本和授权校验后才能声明远程可调用。现有 Capability Center、Termux Bridge、Root Tailscale 和后台运行模块继续以各自文档及验收为准。

Host 本阶段计划先复用 DroidSpaces、hostctl 和用户现有 CLI，完成普通 UID 任务提交、查询、取消、持久结果与断线重连。ns4 强隔离、手机不开 VPN 的云中转和全局集群分别演进；本页不新增 RootTools IPC、权限、系统策略或运行时实现。

| 相邻工程文档 | 作用 |
| --- | --- |
| [完整架构](../../linux-host/docs/95-edge-node-architecture.md) | 边界与路线 |
| [交付与恢复](../../linux-host/docs/96-edge-node-delivery.md) | 源码、安装、业务验收分别记录 |
| [使用入口](../../linux-host/docs/97-edge-node-cli-guide.md) | 真实 CLI 和兼容模式 |

共享评审：[Notion Linux Host 本阶段规划](https://app.notion.com/p/4300089fe3d38183b816c3b3dd92fcbe)。本页没有改变现有实现或替代其真机验收。
