# 地形方块与矿石

[返回模块入口](README.md)

## 地表与群系

- 群系源先按气候选格，再将结果映射到模组群系；地表方块由地表规则另行决定。
- 群系特征表决定植被及其他装饰，引用需要调色板的特征时使用本模组的移植版本。
- 石材的随机朝向、镜像模型与音效不由群系决定。
  详见 [随机纹理与音效](../../reference/worldgen/terrain.md#地形方块的随机纹理与音效)。

## 地形方块对照

地形生成时直接选用目标方块，不在区块生成后统一替换。
下表列出移植调色板的对应关系，不代表所有群系和结构都使用同一套方块。
原版注册名省略 `minecraft:`，模组注册名省略 `dawnduskterminal:`。

| 原版方块 | 模组方块 | 名称 |
|---|---|---|
| `grass_block` | `rosy_grass` | 霞草方块 |
| `dirt` | `rosy_dirt` | 霞土 |
| `stone` | `canopy_stone` | 苍穹石 |
| `granite` | `ochre_block` | 赭石 |
| `diorite` | `greenschist` | 绿片岩 |
| `andesite` | `eclogite` | 榴辉岩 |
| `deepslate` | `charnockite` | 紫苏岩 |
| `tuff` | `twilight_stone` | 暮光石 |
| `sculk_vein` | `lichen_sheet` | 地衣片 |
| `sand` | `road_sand` | 路之沙 |
| `red_sand` | `unconscious_sand` | 不醒沙 |
| `sandstone`、`red_sandstone` | `siltstone` | 粉砂岩 |
| `water` | `unstable_liquid` | 不稳定液体 |
| `lava` | `passionate_twilight` | 热情的暮光 |
| `ice`、`packed_ice` | `frozen_canopy` | 凝固的苍穹 |
| `snow` | `canopy_frost` | 苍穹霜（保留层数） |
| `snow_block` | `canopy_frost_block` | 苍穹霜块 |

默认岩体、流体与海平面见[地形设置](../../reference/worldgen/terrain.md#地形设置)。
砂砾、方解石与基岩等方块仍可按原版注册名生成。
地表出现异常时，先核对群系与地表规则。
仅树下或矿点异常时，检查[特征引用](../../reference/worldgen/implementation.md#引用指向哪个注册表)。

## 矿石与伪装

- 主世界矿石副本与自有矿石分别登记；数据包特征决定常规矿点分布。
- 蛇形大矿脉替换宿主岩与矿石，保留原版频率和高度范围。
- 模仿者使用附着面或宿主岩选择矿石贴图，但不发光，也不掉落矿石。

群系映射见 [群系占位对照](../../reference/worldgen/biomes.md#群系占位对照)。
分布、补丁与生成约束见 [世界生成与群系](../../reference/worldgen/README.md)。
