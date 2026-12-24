# 传送门模块 `portal/`

[返回模块文档](../README.md)

本模块实现三条传送线路、传送门流体与装饰瀑布，并提供苍穹罐及罐装的不稳定液体。

## 内容

| 注册名 | 类 | 说明 |
|---|---|---|
| `portal_fluid` | `modules/portal/content/PortalFluid`、`modules/portal/content/PortalFluidBlock` | 流体本体与方块形态，注册名相同 |
| `nether_gate` | `modules/portal/content/NetherGate` | 通往下界的黑曜石门 |
| `twilight_portal` | `modules/portal/content/TwilightPoolPortal` | 灌在池面上的暮色森林门 |
| `portal_waterfall` | `modules/portal/content/PortalWaterfall` | 从池面往下拉的装饰瀑布，含流体种类与锚点 |
| 容器物品 | `modules/portal/content/Canocan` | 苍穹罐与罐装的不稳定液体 |

## 注册与入口

- 注册表：`modules/portal/registry/PortalRegistry` 持 `BLOCKS`、`ITEMS`、`BLOCK_ENTITIES`、`FLUID_TYPES` 与 `FLUIDS`；
  `PortalPoiRegistry` 持兴趣点类型。
- 内容类：除容器外每件各自声明 `ID`；`modules/portal/content/Canocan` 是集合类，没有统一的 `ID`。

## 机制

| 子目录 | 职责 |
|---|---|
| `logic/` | 建门形状、状态机、传送执行、路线与出口判定、瀑布供给 |
| `block/` | 传送门与瀑布方块，`block/entity/` 放置瀑布的方块实体 |
| `client/` | 流体扩展、雨滴与尘粒、瀑布网格与渲染器 |

## 详细说明

- [线路与实现入口](routes.md)：门方块、目的地与出口选择的职责划分。
- [传送门与流体](../../reference/portal.md)：建门、稳定效果、流体反应、容器与管理命令。
