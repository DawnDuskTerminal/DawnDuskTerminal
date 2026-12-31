# 石材标签与原版配方覆盖

[返回合成与标签](README.md)

苍穹石与紫苏岩均可在部分原版配方中替代石头或圆石。

## 一 只加标签不会生效

1.21.1 的物品标签中**没有** `minecraft:stone` 与 `minecraft:cobblestone`。

原版配方把「石头」与「圆石」当作物品写死在 `key` 与 `ingredient` 之中，例如：

```json
"key": { "#": { "item": "minecraft:stone" } }
```

在整份原版数据中，只有两条石头材料是通过标签指定的：

- `minecraft:stone_crafting_materials`，用于熔炉与酿造台；
- `minecraft:stone_tool_materials`，用于石制工具五件。

因此，即便向自建的 `minecraft:stone` 标签中加入一个方块，也不会有任何配方识别它。

## 二 本模组的做法

本模组在 `data/minecraft/tags/item/` 下提供四条标签。

| 标签 | 内容 | 谁在用 |
|---|---|---|
| `minecraft:stone` | 原版石头、苍穹石、紫苏岩 | `data/minecraft/recipe/` 下改写过的原版配方 |
| `minecraft:cobblestone` | 原版圆石、苍穹石、紫苏岩 | 同上 |
| `minecraft:stone_crafting_materials` | 追加苍穹石与紫苏岩 | 原版熔炉与酿造台配方 |
| `minecraft:stone_tool_materials` | 追加苍穹石与紫苏岩 | 原版石制工具配方 |

`data/minecraft/recipe/` 下的 16 个文件是原版配方的副本，其中只把 `{"item": …}` 替换为 `{"tag": …}`。
由于同名路径会覆盖原版数据包，因此游戏中生效的是改写后的版本。

- 工作台：石砖、石按钮、石压力板、红石中继器与红石比较器。
- 切石机：石头系的七个 `from_stone` 配方，以及圆石系的三个 `from_cobblestone` 配方。
- 熔炉：圆石、苍穹石或紫苏岩均烧制成石头。

在工作台上用苍穹石或紫苏岩制作台阶、楼梯或墙时，只能得到对应材质的模组建材。
如需用这两种石材制作原版建材，请在切石机中选择相应产物。
如需平滑石头，须先将这两种石材中的任一种烧制成石头，再按原版配方烧制一次。
原版石头与圆石的合成和烧制结果不变。

## 三 NeoForge 的数据包优先级高于模组数据包

NeoForge 自带 191 个原版配方覆盖，其中 13 条与本模组需要修改的配方重合：
`andesite`、`diorite`、`dispenser`、`dropper`、`lever`、`observer`、`piston`、
`mossy_cobblestone_from_vine`、`mossy_cobblestone_from_moss_block`、
`coast_/sentry_/vex_armor_trim_smithing_template` 与 `stonecutter`。

在这 13 条配方中，NeoForge 已经把圆石替换为通用标签 `c:cobblestones/normal`。
但它的数据包优先级高于模组数据包，因此即便写出同名文件也不会生效。

于是改为从标签侧入手，在 `data/c/tags/item/` 下补充两条标签：

- 在 `c:cobblestones/normal` 中追加苍穹石与紫苏岩。
- 在 `c:stones` 中追加苍穹石与紫苏岩。

至于 `stonecutter.json` 那一条，NeoForge 仍然写死 `minecraft:stone`，通过标签无法补救。
本模组通过 `canopy_stone_stonecutter.json` 提供兼容配方，其三个石材位均可使用苍穹石或紫苏岩。

需要记录以下结论：再次实现「某方块顶替原版材料」时，应先查明 NeoForge 覆盖了哪些原版配方，
对应其数据包中的 `data/minecraft/recipe/`；
若无法覆盖，则改为修改标签，或补充自己的配方。

## 四 测试

石材相关的游戏测试共六条，通过 `./gradlew runGameTestServer` 运行：

1. 六条标签均含两种模组石材。
2. 改写的石头系配方均接受两种模组石材。
3. 保留替代材料的圆石系配方、熔炉、酿造台与石制工具均接受两种模组石材。
4. 两种模组石材均可用于合成切石机。
5. 工作台上的台阶、楼梯与墙配方各自唯一匹配，产物及数量符合对应材质的配方。
6. 两种模组石材与圆石均只能烧制成石头，石头只能烧制成平滑石头。

断言取得的是**最终生效**的那一版配方，而不检查本模组写了哪些文件。
因此，若 NeoForge 以后增加或删除覆盖，或者本模组遗漏某一个改写文件，这些测试都会失败。
