# 试验物品模块 `experiment/`

[返回模块文档](../README.md)

编号 001 至 115 的试验物品，以及它们的方块、方块实体、界面与音效协议。

## 组织方式

Java 路径均相对于 `src/main/java/com/dawnduskterminal/`。

| 子目录 | 职责 |
|---|---|
| `content/` | 每号一个内容类 `Experiment0NN`，声明 `ID` 并注册全部形式 |
| `registry/` | `ModExperiments` 持五张注册表与编号索引；另含 `ModDataComponents`、`ModJukeboxSongs` |
| `block/`、`block/entity/` | 有方块形态的那几号与它们的方块实体；`InstrumentTier` 是乐器档位 |
| `item/` | 有行为的物品类与几段持续过程 |
| `upgrade/` | 高塔装备的多功能槽位、符文效果与装卸规则 |
| `entity/` | 砷铅铁弹、场、碎片、盘子与飞刃等射弹 |
| `inventory/` | 004 与 051 的菜单 |
| `network/` | 055、056 与镇魂曲的音效与射线同步负载 |
| `particle/` | 喷火器的粒子类型与选项 |
| `world/` | 005 与 069 的场、076 的反应表；`world/music/` 是 056 的曲式与乐句生成 |
| `client/` | 界面、渲染器、音效实例与粒子 |

## 注册与资源约定

`ModExperiments.register(bus)` 按编号升序调用各内容类的 `touch()`。
`./gradlew contentIdCheck` 检查各内容类是否声明 `public static final String ID`。
`behaviorItems()` 收录有独立行为的物品。
`simpleItems()` 合并 32 项有独立图标的 `textured()` 条目和 38 项使用 `experiment_temp.png` 的 `placeholders()` 条目。
`ExperimentItemTests#placeholderTableMatchesTheIcons` 核对编号物品的模型和图标表。

`ModCreativeTabs` 按 `numberedItems()` 的顺序显示 001 至 114，115 直接引用暮色森林的 `TFItems.EXPERIMENT_115`。
`withTabsBefore(dawnduskterminal:main)` 确保试验物品栏位于主栏目之后。
未声明相对位置的栏目由 NeoForge 按注册名字母序排列，注册顺序不能保证栏目相邻。
博览之环、博览轮舞、可疑蛋糕与 115 再生机没有独立试验序号，位于主栏目。
试验物品栏中每个编号仅占一格，042 与 079 均只显示可供抄写和合成的原本。
制作方法见[书籍与符文配方](../../reference/crafting/recipes.md#书籍与符文)。
104 的半块不进入创造栏。

001、051、069 的悬浮提示读取方块名称键末尾附加 `.desc` 后得到的解释文键。
042、079 的各类书籍共用各自编号的解释文，空白原本仅以 `.blank` 区分名称。
上述五条解释文均保留作者原文，英文语言文件暂时沿用原文。

| 内容 | 目录 |
|---|---|
| 方块状态 | `assets/dawnduskterminal/blockstates/` |
| 方块模型 | `assets/dawnduskterminal/models/block/` |
| 物品模型 | `assets/dawnduskterminal/models/item/` |
| 方块战利品表 | `data/dawnduskterminal/loot_table/blocks/` |

测试类位于 `gametest/`，隔离要求见 [游戏内测试](../../development/testing.md#游戏内测试)。
模型原件及动画约束见 [Bedrock / YSM 动画运行时](../../development/ysm/runtime.md)。

## 详细说明

| 专题 | 内容 |
|---|---|
| [基础物品与食物](items.md) | 铁笼、盘子、杯子、植物、可食用方块与 076 反应方块 |
| [拆解与食物加工](processing.md) | 051 拆解台与 004 食物加速熔炉的容器、配方与界面 |
| [武器与手持工具](equipment.md) | 长矛、盾、护甲、飞刃、博览轮舞及其他手持工具 |
| [高塔装备的多功能槽位](upgrades.md) | 036 至 041 中的五件装备与 047 至 050 的符文适配和效果 |
| [持续施放与演奏](audio.md) | 055、095 与 056 的施放、网络音效与乐句 |
| [方雷与立方压制场](fields.md) | 052 方雷、砷铅铁火焰及 065、069 压制场 |

107 的整块红丝绒蛋糕见 [可疑蛋糕](../food/cakes.md#试验物品-107)。
与 115 配套的设备见 [115 再生机](../machine/regenerator.md)。
配方见 [合成与标签](../../reference/crafting/README.md)。
设计依据见 [世界观与内容设定](../../设定/README.md)。
