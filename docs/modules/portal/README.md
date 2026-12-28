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
| `canocan` | `modules/portal/content/Canocan` | 苍穹罐方块、方块实体、容器物品与储液组件 |

## 苍穹罐

手持空罐、通用装液罐或试验物品 028，右键点击方块即可放置。
手持罐装的不稳定液体或热情暮光时，潜行右键放置，普通右键倾倒。
手持流体容器右键点击已放置的储液罐可以转移流体，潜行右键可在相邻位置放置另一罐。
空手即可挖下罐子，罐内物品或流体随之保留。

每罐独立容纳一种流体，容量为 1,000 mB。
方块的六个面均提供 NeoForge 的 `IFluidHandler`，容器物品提供 `IFluidHandlerItem`。
两种特殊流体装满后沿用原物品，其他流体和不足一罐的流体由 `canocan_filled` 保存。
流体的附加数据由 `canocan_fluid` 组件保存，附加数据不同的流体不能混合。
试验物品 028 仅供封存展示，不提供流体接口。

相邻罐体共用 47 种连接纹理，外框宽两像素，内框宽一像素，两框之间保留一像素的玻璃间隔。
满罐流体的各面距玻璃表面均为 1/64 像素，液面高度随储量变化，罐体的发光等级取自流体。
试验物品 028 的中心方块边长为五像素，在罐内悬浮旋转，发光等级为 5。

## 注册与入口

- `ModPortal` 注册方块、物品、方块实体、数据组件、流体类型与流体。
- `ModPortalPois` 注册兴趣点类型。
- `Canocan.registerCapabilities` 注册储液罐方块与物品的流体接口。

## 机制

| 子目录 | 职责 |
|---|---|
| `logic/` | 建门形状、状态机、传送执行、路线与出口判定、瀑布供给 |
| `block/` | 传送门、瀑布与苍穹罐方块及其方块实体 |
| `client/` | 流体扩展、雨滴与尘粒、瀑布网格、罐内流体与渲染器 |

## 详细说明

- [线路与实现入口](routes.md)：门方块、目的地与出口选择的职责划分。
- [传送门与流体](../../reference/portal.md)：建门、稳定效果、流体反应、容器与管理命令。
