# 装备模块 `equipment/`

[返回模块文档](../README.md)

本模块提供三个等级的六套材料装备，以及棱镜权杖、火箭机弩、西瓜炮、南瓜炮与血泪。

## 内容

| 注册名 | 类 | 说明 |
|---|---|---|
| 六套材料装备 | `modules/equipment/registry/EquipmentRegistry` | 每套含五件工具与四件护甲 |
| `scarlet_molybd_*` 护甲 | `modules/equipment/content/ScarletMolybdArmor` | 属于 T2，穿齐四件时刷新生命恢复 I |
| `prism_staff`、`firework_machinebow` | `modules/equipment/content/Weapons` | 棱镜权杖与火箭机弩 |
| `melongun`、`pumpkingun` | `modules/equipment/content/Weapons` | 西瓜炮与南瓜炮，投射物实体也在这里注册 |
| `tears_of_blood` | `modules/equipment/content/Weapons` | 血泪，持续施放泪雨 |

## 注册与入口

- 注册表：`modules/equipment/registry/EquipmentRegistry` 持 `ITEMS` 与 `ENTITIES`；
  另有 `ArmorMaterialRegistry`（护甲材料）与 `TierRegistry`（工具层级）两张跨物品表。
- 内容类：`modules/equipment/content/ScarletMolybdArmor` 声明 `ID`；`modules/equipment/content/Weapons` 是集合类，没有统一的 `ID`。

## 机制

| 子目录 | 职责 |
|---|---|
| `item/` | 各件武器与护甲的物品类，另含 032/033 长矛与砷铅铁钼反应权杖 |
| `entity/` | 果实投射物实体与果实种类表 |
| `network/` | 棱镜权杖的贯穿光束同步 |
| `client/` | 护甲模型替换、果实投射物渲染、机弩抖动与棱镜粒子 |

## 详细说明

- [材料套装与独立武器](loadout.md)：材料分级、绯色钼套装效果及独立武器的实现。
- [编号装备](../experiment/equipment.md)：试验物品长矛、盾、护甲及其他武器。

配方见 [合成与标签](../../reference/crafting/README.md)。
设计依据见 [世界观与内容设定](../../设定/README.md)。
