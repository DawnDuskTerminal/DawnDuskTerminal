# 恶魂画

[返回模块入口](README.md)

## 变体、实体与资源

- `PaintingVariantRegistry.Kind` 将变体键与唯一对应的物品关联；实体和物品共用该映射。
- 变体定义位于 `data/dawnduskterminal/painting_variant/`，尺寸只在变体 JSON 中声明。
- 展示贴图位于 `assets/dawnduskterminal/textures/painting/`，物品图标另存于 `textures/item/`。

## 放置与原版兼容

`GhastPaintingItem` 仅接受水平朝向的墙面，并检查玩家使用权限和实体能否留在锚点。
通过判定后，服务端生成指定的 `GhastPaintingEntity`；每件物品只对应一幅画。
该实体继承原版画，但固定使用自身登记的变体，不接受外部更换。
恶魂画变体不加入 `#minecraft:painting_variant/placeable`，原版画物品不会选中它们。
`PaintingVariantGuardMixin` 还阻止原版画实体采用这些变体。

## 测试

`PaintingTests` 检查变体与贴图尺寸、实体与物品的配对，以及原版画不会采用模组专用变体。
