# Bedrock / YSM 动画运行时

[返回开发与构建](../README.md)

本模组在运行时解析 Yes Steve Model（YSM）的 Bedrock 模型与动画，不进行离线转换。
十二个宿主共用 `/ddt ysm` 命令，换包、动作、停止、外观与重置示例见[模型包切换](model-packs.md#模型包切换)。

| 专题 | 内容 |
|---|---|
| [接入新的 YSM 模型](model-integration.md) | 替换资源、新增实体、绑定渲染器与验收 |
| [模型包与校验](model-packs.md) | 现有宿主换包、变体合并、离线校验与排错 |
| [动画功能与表现](features.md) | 次级运动、手动动作、外观、贴图与手持物品 |
| [运行时实现](runtime.md) | 上游来源、资源布局、时钟、控制器、视听事件与许可 |

如需死亡物理，先阅读[布娃娃的当前实现](../../modules/ragdoll/README.md#当前实现)。
双端骨架与遗体接入步骤见[扩展生物与引擎](../../modules/ragdoll/README.md#扩展生物与引擎)。
