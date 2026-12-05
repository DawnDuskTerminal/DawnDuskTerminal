# 七种可疑蛋糕与 107

[返回模块入口](README.md)

## 口味与注册

`modules/food/content/SusCakes` 按 `FLAVORS` 注册七种 `SusCakeBlock` 与 `SusCakeItem`。
注册名为 `sus_<口味>_cake`。
口味键为 `bloodorange`、`cheese`、`cherrycheese`、`lamington`、`pavlova`、`pineapple` 与 `redvelvet`。

## 放置、食用与补片

单件物品代表一片，放置时 `omnomnom=7`，完整方块为 8 片。
持同种物品对未满蛋糕使用可补一片；对完整蛋糕使用则返回 `FAIL`。
潜行可取回一片，取回最后一片时移除方块并返还物品。
空手食用经 `useWithoutItem` 处理。
比较器输出为 `8 - omnomnom`，没有独立红石信号，也没有 `regenerate` 状态。
随机刻选中未满方块时补一片，不作第二次概率判定。
默认 `randomTickSpeed=3` 时平均约 68 秒补一片。

## 营养、模型与配方

`modules/food/content/SusCakes#SERVINGS` 定义每片营养：默认饥饿值 6、饱和度 4，系数为 1/3。
血橙与红丝绒为 8 与 8，系数为 0.5。
方块沿用 115 的切口与碰撞形状，以及 `noLootTable`、`DESTROY`、羊毛音效和 0.5 硬度。
每种口味有八个片数模型；四张表面贴图使用本模组资源，`top_2` 仍引用暮色森林的 `blank`。
红丝绒贴图仍为占位资源，正式美术资源可在原路径替换。
六条无序配方不包含红丝绒，原料表见 `data/dawnduskterminal/recipe/sus_*_cake.json`。

## 试验物品 107

`modules/experiment/item/Experiment107Item` 是整块红丝绒蛋糕的物品，方块仍为 `sus_redvelvet_cake`。
它放置完整 8 片，没有食物组件，进入试验物品栏的 107 号。
描述 ID 使用自身物品键，模型以 `block/sus_redvelvet_cake_8_8` 为父。
`registerBlocks` 必须为空，避免覆盖 `Item.BY_BLOCK` 中单片物品的映射，影响补片、取片与 `asItem()`。
其余交互与单片红丝绒共用。
测试入口为 `gametest/SusCakeTests`。
