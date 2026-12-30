# 生物模块 `creature/`

[返回模块文档](../README.md)

本模块包含生物、液面异常，以及相关的射弹、目标与刷怪规则。

## 内容

| 注册名 | 类 | 说明 |
|---|---|---|
| `tower_ghast` | `modules/creature/content/TowerGhast` | 高塔恶魂，默认包声明手动动作与外观开关 |
| `test_ghast_592` | `modules/creature/content/TestGhast592` | 测试恶魂592，复用漂浮、移动、眨眼和视线 |
| `forest_ranger` | `modules/creature/content/ForestRanger` | 森林游侠，默认绑定包含三种外观与手部动画 |
| `ghasbigail` | `modules/creature/content/Ghasbigail` | 无人机，复用恶果的动画 |
| `ghayelliupiter` | `modules/creature/content/Ghayelliupiter` | 母体，使用独立的触须动作 |
| `string` | `modules/creature/content/Strings` | 弦，水面与雨天的飞行型生物，含只能放在传送门流体边的刷怪蛋 |
| `ghastfruity` | `modules/creature/content/GhastFruity` | 恶果，可被火球击退并接住反弹 |
| `ghast_elite`、`ghast_elite_tear`、`ghast_elite_fireball` | `modules/creature/content/GhastElite` | 大恶魂与其泪、火球 |
| `living_armor` | `modules/creature/content/LivingArmor` | 活盔甲，本体不可见，可继承盔甲雕像的装备 |
| `goblin_knight` | `modules/creature/content/GoblinKnight` | 测试哥布林593，四种配色与两种护甲组合 |
| `sandman` | `modules/creature/content/Sandman` | 沙人，蓝色沙漠的地面近战生物 |
| `mosquito` | `modules/creature/content/Mosquito` | 蚊子，在两种沼泽低空飞行，叮咬可造成饥饿效果 |
| `virtual_image` | `modules/creature/content/VirtualImage` | 虚像，河海类群系的地面近战生物，可录制与重放玩家动作 |
| `surface_anomaly` | `modules/creature/content/SurfaceAnomaly` | 液面异常，贴在液面裂缝上的不可见标记实体 |
| `anomaly_surface` | `modules/creature/content/AnomalySurface` | 液面异常排开表层液体用的临时方块 |

## 注册与入口

- 注册表：`modules/creature/registry/ModCreatures`，持 `ENTITIES`、`BLOCKS` 与 `ITEMS` 三张表；
  实体类型统一走 `entity(name, builder)`，刷怪蛋走 `spawnEgg(...)`。
- 内容类：每个生物各自声明 `ID`，实体类型、刷怪蛋、属性与刷怪位置都在自己的内容类里。

## 机制

| 子目录 | 职责 |
|---|---|
| `entity/` | 实体本体、目标与射弹、刷怪口径、液面异常的刷怪器 |
| `client/` | 各生物的渲染器、受击与泪雨的粒子 |
| `item/` | 弦的刷怪蛋物品类（多一条流体边限制） |
| `network/` | 大恶魂泪雨的同步负载 |

九种生物的 YSM 绑定集中在 `modules/ysm/`，渲染器仍位于本模块的 `client/`。
宿主列表与统一命令见[模型包切换](../../development/ysm/model-packs.md#模型包切换)。

## 详细说明

- [测试恶魂592的动画与飘带](test-ghast-592.md)
- [生物行为与刷怪](behavior.md)：体态、特殊攻击、动作重放与名额判定。
- [Bedrock / YSM 动画运行时](../../development/ysm/README.md)：模型原件、渲染接入与动画校验。
- [世界观与内容设定](../../设定/README.md)：生物背景与设计依据。
