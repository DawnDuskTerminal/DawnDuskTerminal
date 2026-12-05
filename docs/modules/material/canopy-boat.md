# 苍穹船

[返回模块入口](README.md)

## 放置与外观

- `CanopyBoatItem` 对方块和液体执行视线检测，并检查实体阻挡及船体碰撞。
- 服务端成功生成船时才消耗物品。船体破坏后掉落 `canopy_boat`，而非原版竹筏。
- `CanopyBoatEntity` 以 `Boat.Type.BAMBOO` 为变体，沿用原版漂浮、划行与乘坐逻辑。
- `CanopyBoatRenderer` 使用竹筏模型与 `textures/entity/boat/canopy_boat.png`。

## 液体承载

`CanopyBoatEntity#canBoatInFluid` 委托 `BoatFloatingFluid` 判定承载条件。
水、岩浆与传送门流体可承载苍穹船；热情的暮光不在承载名单内。
传送门流体的源方块与流动态均可承载。

船体实体类型免疫火焰，乘员在船正常漂浮于岩浆时位于液面以上。
`PortalBlock` 对苍穹船乘员跳过该方块的接触作用。
测试入口为 `CanopyBoatTests`，覆盖三种流体的承载、船体免火与乘员保护。

制作材料见 [苍穹船配方](../../reference/crafting/recipes.md#苍穹船)。
