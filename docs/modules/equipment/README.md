# 装备模块 `equipment/`

[返回模块文档](../README.md)

本模块提供六套材料装备、活性恶魂皮护甲、独立武器及其他手持物品。

## 内容

| 注册名 | 类 | 说明 |
|---|---|---|
| 六套材料装备 | `modules/equipment/registry/ModEquipment` | 每套含五件工具与四件护甲 |
| `carminited_leather_*` 护甲 | `modules/equipment/registry/ModEquipment` | 全套提供 7 点护甲和 12 点韧性 |
| `scarlet_molybd_*` 护甲 | `modules/equipment/content/ScarletMolybdArmor` | 属于 T2，穿齐四件时刷新生命恢复 I |
| `prism_staff`、`firework_machinebow` | `modules/equipment/content/Weapons` | 棱镜权杖与火箭机弩 |
| `melongun`、`pumpkingun` | `modules/equipment/content/Weapons` | 西瓜炮与南瓜炮，投射物实体也在这里注册 |
| `tears_of_blood` | `modules/equipment/content/Weapons` | 血泪，持续施放泪雨 |
| `night_moth` | `modules/equipment/content/Weapons` | 夜蛾，蓄力后释放追击敌人的小飞蛾 |
| `dead_mans_feather_fan` | `modules/equipment/content/Weapons` | 死人羽扇，扇风时发射一批无形射弹 |
| `great_horn` | `modules/equipment/content/Weapons` | 大号角，在粉碎方块的范围内造成伤害 |
| `phantom_shield` | `modules/equipment/content/PhantomShield` | 幻影盾，手持时减伤 10% |
| `string_fishing_rod` | `modules/equipment/content/StringFishingRod` | 弦制钓鱼竿可在水和不稳定液体中使用。 |

[夜蛾、死人羽扇与大号角](../../reference/crafting/recipes.md#夜蛾死人羽扇与大号角)以暮色森林的物品为原型。
三者依次列于创造模式主栏目的血泪之后，使用 16×16 像素的贴图。
夜蛾从开始蓄力到满蓄分三段显示，腹部逐渐膨大，双翼逐渐向头部收拢。

## 注册与入口

- 注册表：`modules/equipment/registry/ModEquipment` 持 `ITEMS` 与 `ENTITIES`；
  另有 `ModArmorMaterials`（护甲材料）与 `ModTiers`（工具层级）两张跨物品表。
- `ScarletMolybdArmor` 声明了护甲的 `ID`。
- `Weapons` 集中注册多种独立物品，没有统一的 `ID`。

## 机制

[弦制钓鱼竿](../../reference/crafting/recipes.md#弦制钓鱼竿)由原版钓鱼竿升级而成。
抛竿时，`StringFishingRodItem` 在鱼钩上记录玩家使用的是主手还是副手。
`FishingHookMixin` 只为这种鱼钩扩展浮力、咬钩和开阔区域判定。
在不稳定液体中垂钓时，玩家须用弦制钓鱼竿收竿才能取得[专属渔获](../material/README.md#不稳定液体的渔获)。
普通水域沿用原有的钓鱼战利品表。
`FishingHookRendererMixin` 根据鱼钩同步的持竿信息确定紫色钓线的起点。

幻影盾沿用原版盾牌的耐久、格挡、修理和破盾冷却规则。
普通姿态及格挡姿态均使用暮色森林的骑士盾牌模型，贴图沿用原件的 64×32 分辨率和 UV 布局。
幻影盾的盾面以双角盔和剑为纹样。
盾面与附魔层均使用盾牌图集中的精灵坐标，附魔光纹的比例与骑士盾牌一致。
主手或副手持有幻影盾时，格挡和护甲结算后的伤害降低 10%。
双手各持一面时只生效一次，盾牌放在物品栏内时不生效。

| 子目录 | 职责 |
|---|---|
| `item/` | 各件武器与护甲的物品类，另含 032/033 长矛与砷铅铁钼反应权杖 |
| `entity/` | 果实投射物、果实种类表、小夜蛾与羽扇射弹 |
| `network/` | 棱镜权杖的贯穿光束与大号角的命中位置同步 |
| `client/` | 护甲模型、果实投射物、小夜蛾、羽扇粒子、机弩抖动与棱镜粒子 |

## 详细说明

- [材料套装与独立武器](loadout.md)：材料分级、绯色钼套装效果及独立武器的实现。
- [编号装备](../experiment/equipment.md)：试验物品长矛、盾、护甲及其他武器。

配方见 [合成与标签](../../reference/crafting/README.md)。
设计依据见 [世界观与内容设定](../../设定/README.md)。
