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
| `white_land_holy_sword` | `modules/equipment/content/WhiteLandHolySword` | 埋藏于两种白地地下的短剑 |
| `phantom_shield` | `modules/equipment/content/PhantomShield` | 幻影盾，手持时减伤 10% |
| `ghast_spyglass` | `modules/equipment/content/GhastSpyglass` | 恶魂望远镜，镜内带有十字分划 |
| `string_fishing_rod` | `modules/equipment/content/StringFishingRod` | 弦制钓鱼竿可在水和不稳定液体中使用。 |

[夜蛾、死人羽扇与大号角](../../reference/crafting/recipes.md#夜蛾死人羽扇与大号角)以暮色森林的物品为原型。
三者依次列于创造模式主栏目的血泪之后，使用 16×16 像素的贴图。
夜蛾从开始蓄力到满蓄分三段显示，腹部逐渐膨大，双翼逐渐向头部收拢。

## 注册与入口

- `modules/equipment/registry/ModEquipment` 管理本模块的方块、物品与实体注册表。
- 多种装备共用 `ModArmorMaterials` 定义的护甲材料与 `ModTiers` 定义的工具层级。
- `ScarletMolybdArmor` 声明了护甲的 `ID`。
- `Weapons` 集中注册多种独立物品，没有统一的 `ID`。

## 机制

白地和白地树林的每个区块有 1/24 的概率尝试在地下洞底生成一把白地圣剑。
可在这两个群系新生成的区块内寻找，生成位置不高于 Y=56，且至少低于地表 8 格。
剑尖朝下插入地面，挖掘后获得一把无法重新放置的短剑。
插地与手持状态共用同一个物品模型和同一张 16×16 像素贴图。
按住使用键时，每秒有 16 把短剑从玩家身边的不同位置向前刺出，附近玩家也能看见。
连续刺击时，玩家仍可按正常速度行走和疾跑。
每把剑持续 1/8 秒，前进距离略短于持剑者的近战触及距离。
每两把剑中，第二把沿自身的出剑轨迹判定命中，每秒至多结算八次，每次基础伤害为 7 点。
飞刺沿途留下白地圣剑的物品粒子，能够贯穿同一条刺击轨迹上的多个实体。
剑尖碰到方块时停在接触面，并在该处产生对应方块的碎屑和敲击声。
松开使用键后停止出剑，再次按住时重新计时。
白地圣剑接受通用近战附魔。

[恶魂望远镜](../../reference/crafting/recipes.md#恶魂望远镜)沿用原版望远镜的倍率、动作和音效。
物品图标和手持模型各使用一张 16×16 像素的贴图。
手持贴图的左半部用于镜筒、镜片和金属箍，右半部用于两段镜筒外侧的恶魂皮。
上段皮面呈乳白色，下段皮面呈暗金棕色，两段的血色垂条之间均可见内层纹样。
镜内贴图为 256×256 像素，采用素色直角镜框。
镜框内除十字分划和右下角的人物像素画外完全透明。
人物贴图为 64×64 像素，指尖等纤细部位带有细描边。
人物图的左上角与镜心在横向、纵向各相隔镜面边长的 2%。
`GhastSpyglassScope` 仅在第一人称使用恶魂望远镜时隐藏原版准星，避免准星与分划重叠。

[弦制钓鱼竿](../../reference/crafting/recipes.md#弦制钓鱼竿)由原版钓鱼竿升级而成。
抛竿时，`StringFishingRodItem` 在鱼钩上记录玩家使用的是主手还是副手。
`FishingHookMixin` 只为这种鱼钩扩展浮力、咬钩和开阔区域判定。
在不稳定液体中垂钓时，玩家须用弦制钓鱼竿收竿才能取得[专属渔获](../material/README.md#不稳定液体的渔获)。
普通水域沿用原有的钓鱼战利品表和垂钓粒子。
`FishingHookRendererMixin` 根据同步的持竿信息绘制弦制钓鱼竿专用的 8×8 像素鱼钩和紫色钓线。
在不稳定液体中，垂钓水花复用晨昏线的雨点粒子，鱼迹使用同一组贴图并向两侧散开。
气泡沿用原版的 8×8 像素轮廓，仅将色相调整为不稳定液体的色相。
在不稳定液体中咬钩时播放末影人的传送音效，普通水域仍播放原版的水花声。

幻影盾沿用原版盾牌的耐久、格挡、修理和破盾冷却规则。
普通姿态及格挡姿态均使用暮色森林的骑士盾牌模型，贴图沿用原件的 64×32 分辨率和 UV 布局。
幻影盾的盾面以双角盔和剑为纹样。
盾面与附魔层均使用盾牌图集中的精灵坐标，附魔光纹的比例与骑士盾牌一致。
主手或副手持有幻影盾时，格挡和护甲结算后的伤害降低 10%。
双手各持一面时只生效一次，盾牌放在物品栏内时不生效。

| 子目录 | 职责 |
|---|---|
| `block/` | 白地圣剑的插地形态 |
| `item/` | 各件武器与护甲的物品类，另含 032/033 长矛与砷铅铁钼反应权杖 |
| `entity/` | 果实投射物、果实种类表、小夜蛾与羽扇射弹 |
| `network/` | 同步棱镜权杖的光束、大号角的命中位置和白地圣剑每一刺的轨迹 |
| `client/` | 护甲模型、果实投射物、小夜蛾、羽扇粒子、机弩抖动与棱镜粒子 |

## 详细说明

- [材料套装与独立武器](loadout.md)：材料分级、绯色钼套装效果及独立武器的实现。
- [编号装备](../experiment/equipment.md)：试验物品长矛、盾、护甲及其他武器。

配方见 [合成与标签](../../reference/crafting/README.md)。
设计依据见 [世界观与内容设定](../../设定/README.md)。
