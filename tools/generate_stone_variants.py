#!/usr/bin/env python3
"""生成七种石材的台阶、楼梯与墙的资源

七种石材（苍穹石、赭石、绿片岩、切制绿片岩、暮光石、粉砂岩、紫苏岩）各补三件变体：
台阶 `_slab`、楼梯 `_stairs` 与墙 `_wall`，对应 `modules/terrain/content/TerrainStoneVariants`。
变体不新增贴图，三种模型一律指向本体的 `block/<本体 id>`，与原版 `stone` 系列一致。

脚本生成的都是「逐字照抄原版再换名字」的文件：

    assets/dawnduskterminal/blockstates/<变体 id>.json
    assets/dawnduskterminal/models/block/<变体 id>.json
    assets/dawnduskterminal/models/item/<变体 id>.json
    data/dawnduskterminal/loot_table/blocks/<变体 id>.json
    data/dawnduskterminal/recipe/<配方名>.json

语言条目与方块标签不在这里：标签要并进已有的两张表，语言条目要与本体的译名对齐，
两处都手工改。

楼梯方块状态的四十条旋转照原版 `minecraft:stone_stairs` 抄：本体朝东为 0°，
朝南 90°、朝西 180°、朝北 270°；下半砖的左半形状再转 270°，上半砖的右半形状再转 90°。

用法：

    python3 tools/generate_stone_variants.py
"""

import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "..", "src", "main", "resources")
ASSETS = os.path.join(SRC, "assets", "dawnduskterminal")
DATA = os.path.join(SRC, "data", "dawnduskterminal")
LOOT_DIR = os.path.join(DATA, "loot_table", "blocks")
RECIPE_DIR = os.path.join(DATA, "recipe")

NS = "dawnduskterminal"

# 七种石材的本体 id，顺序与 TerrainStones 一致
STONES = [
    "canopy_stone",
    "ochre_block",
    "greenschist",
    "cut_greenschist",
    "twilight_stone",
    "siltstone",
    "charnockite",
]

# 朝向到模型绕 Y 轴的角度，原版 stairs 的取值
FACING_Y = {"east": 0, "south": 90, "west": 180, "north": 270}

# 墙的四个方向，顺序与原版 multipart 一致（先北再顺时针）
WALL_DIRECTIONS = [("north", 0), ("east", 90), ("south", 180), ("west", 270)]


def write(path, payload):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(json.dumps(payload, indent=2, ensure_ascii=False))
        handle.write("\n")


def slab_blockstate(base):
    """双台阶那一条直接指向本体模型，与原版 stone_slab 一致"""
    return {
        "variants": {
            "type=bottom": {"model": NS + ":block/" + base + "_slab"},
            "type=double": {"model": NS + ":block/" + base},
            "type=top": {"model": NS + ":block/" + base + "_slab_top"},
        }
    }


def stairs_variant(base, facing, half, shape):
    turn = FACING_Y[facing]
    if shape.startswith("inner_"):
        model = base + "_stairs_inner"
    elif shape.startswith("outer_"):
        model = base + "_stairs_outer"
    else:
        model = base + "_stairs"
    if half == "bottom":
        # 下半砖的形状朝左，模型要逆时针再转 90°
        y = (turn + 270) % 360 if shape.endswith("left") else turn
    else:
        # 上半砖反过来：朝右的形状再转 90°
        y = (turn + 90) % 360 if shape.endswith("right") else turn
    variant = {"model": NS + ":block/" + model}
    # 上半砖的模型绕 X 轴翻半圈，UV 必须锁住；下半砖只有转过角度时才需要
    if half == "top":
        variant["uvlock"] = True
        variant["x"] = 180
    elif y != 0:
        variant["uvlock"] = True
    if y != 0:
        variant["y"] = y
    return variant


def stairs_blockstate(base):
    """四十条变体，键按状态名排序，与数据生成器的输出一致"""
    variants = {}
    for facing in ("east", "north", "south", "west"):
        for half in ("bottom", "top"):
            for shape in ("inner_left", "inner_right", "outer_left", "outer_right", "straight"):
                key = "facing={},half={},shape={}".format(facing, half, shape)
                variants[key] = stairs_variant(base, facing, half, shape)
    return {"variants": variants}


def wall_blockstate(base):
    """墙走 multipart：带 up 时加柱，四个方向分 low 与 tall 两档贴边"""
    parts = [
        {
            "apply": {"model": NS + ":block/" + base + "_wall_post"},
            "when": {"up": "true"},
        }
    ]
    for suffix, state in (("side", "low"), ("side_tall", "tall")):
        for direction, y in WALL_DIRECTIONS:
            apply = {"model": NS + ":block/" + base + "_wall_" + suffix, "uvlock": True}
            if y != 0:
                apply["y"] = y
            parts.append({"apply": apply, "when": {direction: state}})
    return {"multipart": parts}


def slab_loot(identifier, base):
    """照原版 minecraft:blocks/stone_slab：双台阶掉两个，再多一层爆炸衰减"""
    return {
        "type": "minecraft:block",
        "pools": [
            {
                "bonus_rolls": 0.0,
                "entries": [
                    {
                        "type": "minecraft:item",
                        "functions": [
                            {
                                "add": False,
                                "conditions": [
                                    {
                                        "block": NS + ":" + identifier,
                                        "condition": "minecraft:block_state_property",
                                        "properties": {"type": "double"},
                                    }
                                ],
                                "count": 2.0,
                                "function": "minecraft:set_count",
                            },
                            {"function": "minecraft:explosion_decay"},
                        ],
                        "name": NS + ":" + identifier,
                    }
                ],
                "rolls": 1.0,
            }
        ],
        "random_sequence": NS + ":blocks/" + identifier,
    }


def block_loot(identifier):
    """楼梯与墙一块掉一块，照模组其余整块石材的写法"""
    return {
        "type": "minecraft:block",
        "pools": [
            {
                "rolls": 1.0,
                "bonus_rolls": 0.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": NS + ":" + identifier}],
            }
        ],
        "random_sequence": NS + ":blocks/" + identifier,
    }


def shaped_recipe(base, identifier, pattern, count, category):
    return {
        "type": "minecraft:crafting_shaped",
        "category": category,
        "pattern": pattern,
        "key": {"#": {"item": NS + ":" + base}},
        "result": {"id": NS + ":" + identifier, "count": count},
    }


def stonecutting_recipe(base, identifier, count):
    return {
        "type": "minecraft:stonecutting",
        "ingredient": {"item": NS + ":" + base},
        "result": {"id": NS + ":" + identifier, "count": count},
    }


def main():
    written = 0
    for base in STONES:
        slab = base + "_slab"
        stairs = base + "_stairs"
        wall = base + "_wall"
        texture = NS + ":block/" + base

        # 方块状态
        write(os.path.join(ASSETS, "blockstates", slab + ".json"), slab_blockstate(base))
        write(os.path.join(ASSETS, "blockstates", stairs + ".json"), stairs_blockstate(base))
        write(os.path.join(ASSETS, "blockstates", wall + ".json"), wall_blockstate(base))

        # 方块模型：台阶两块、楼梯三块、墙四块
        for name, parent in (
            (slab, "minecraft:block/slab"),
            (slab + "_top", "minecraft:block/slab_top"),
            (stairs, "minecraft:block/stairs"),
            (stairs + "_inner", "minecraft:block/inner_stairs"),
            (stairs + "_outer", "minecraft:block/outer_stairs"),
        ):
            write(
                os.path.join(ASSETS, "models", "block", name + ".json"),
                {
                    "parent": parent,
                    "textures": {"bottom": texture, "side": texture, "top": texture},
                },
            )
        for name, parent in (
            (wall + "_post", "minecraft:block/template_wall_post"),
            (wall + "_side", "minecraft:block/template_wall_side"),
            (wall + "_side_tall", "minecraft:block/template_wall_side_tall"),
            (wall + "_inventory", "minecraft:block/wall_inventory"),
        ):
            write(
                os.path.join(ASSETS, "models", "block", name + ".json"),
                {"parent": parent, "textures": {"wall": texture}},
            )

        # 物品模型：墙用背包模型，台阶与楼梯用各自的方块模型
        write(
            os.path.join(ASSETS, "models", "item", slab + ".json"),
            {"parent": NS + ":block/" + slab},
        )
        write(
            os.path.join(ASSETS, "models", "item", stairs + ".json"),
            {"parent": NS + ":block/" + stairs},
        )
        write(
            os.path.join(ASSETS, "models", "item", wall + ".json"),
            {"parent": NS + ":block/" + wall + "_inventory"},
        )

        # 战利品表
        write(os.path.join(LOOT_DIR, slab + ".json"), slab_loot(slab, base))
        write(os.path.join(LOOT_DIR, stairs + ".json"), block_loot(stairs))
        write(os.path.join(LOOT_DIR, wall + ".json"), block_loot(wall))

        # 配方：合成（原版 stone_slab、stone_stairs 与 cobblestone_wall 的摆法）与石切机
        write(
            os.path.join(RECIPE_DIR, slab + ".json"),
            shaped_recipe(base, slab, ["###"], 6, "building"),
        )
        write(
            os.path.join(RECIPE_DIR, stairs + ".json"),
            shaped_recipe(base, stairs, ["#  ", "## ", "###"], 4, "building"),
        )
        write(
            os.path.join(RECIPE_DIR, wall + ".json"),
            shaped_recipe(base, wall, ["###", "###"], 6, "misc"),
        )
        write(
            os.path.join(RECIPE_DIR, slab + "_from_" + base + "_stonecutting.json"),
            stonecutting_recipe(base, slab, 2),
        )
        write(
            os.path.join(RECIPE_DIR, stairs + "_from_" + base + "_stonecutting.json"),
            stonecutting_recipe(base, stairs, 1),
        )
        write(
            os.path.join(RECIPE_DIR, wall + "_from_" + base + "_stonecutting.json"),
            stonecutting_recipe(base, wall, 1),
        )
        written += 1

    print("wrote {} stone variant sets".format(written))


if __name__ == "__main__":
    main()
