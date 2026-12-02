#!/usr/bin/env python3
"""从 `tools/templates/` 的昼夜模板生成极带占位群系。
同步地表标记、群系标签及语言文件。

用法：python tools/generate_polar_biomes.py [--check] [--remove]
"""

import argparse
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATA = ROOT / "src" / "main" / "resources" / "data" / "dawnduskterminal"
BIOME_DIR = DATA / "worldgen" / "biome"
NOISE = DATA / "worldgen" / "noise_settings" / "chrono.json"
PALETTE_TAG = DATA / "tags" / "worldgen" / "biome" / "palette_biomes.json"
NO_FROST_TAG = DATA / "tags" / "worldgen" / "biome" / "no_surface_frost.json"
OVERWORLD_TAG = ROOT / "src" / "main" / "resources" / "data" / "minecraft" / "tags" / "worldgen" / "biome" / "is_overworld.json"
LANG_DIR = ROOT / "src" / "main" / "resources" / "assets" / "dawnduskterminal" / "lang"
NIGHT_TEMPLATE = ROOT / "tools" / "templates" / "polar_night_biome.json"
DAY_TEMPLATE = ROOT / "tools" / "templates" / "polar_day_biome.json"

MOD = "dawnduskterminal"

# 侧 -> (内容模板, 温度值)
SIDES = {
    "dawn": (DAY_TEMPLATE, 2.0),
    "dusk": (NIGHT_TEMPLATE, -1.2),
}

# (侧, 群系 id, 原版气候原型（仅留档）, 中文工作名, 英文工作名, 地表方块)
# 内陆 16 格的 id 直接写出二分情况：近海/内陆、干燥/湿润、低侵蚀/高侵蚀、谷地/山脊。
# 顺序无意义，格子与 id 的对应写在 PolarBandLayout 的 DAWN_BIOMES / DUSK_BIOMES 里。
# 海岸带的格子不进二分，id 用 coast 标识。
BIOMES = [
    ("dawn", "polar_dawn_coast_shore", "stony_shore", "极昼海岸石岸", "Polar Day Coast Shore", "gray_concrete_powder"),
    ("dusk", "polar_dusk_coast_beach", "snowy_beach", "极夜海岸雪滩", "Polar Night Coast Beach", "lime_concrete_powder"),
    ("dusk", "polar_dusk_coast_shore", "stony_shore", "极夜海岸石岸", "Polar Night Coast Shore", "gray_concrete_powder"),
    ("dawn", "polar_dawn_near_dry_low_valley", "badlands", "极昼 近海·干燥·低侵蚀·谷地", "Polar Day Near Dry Low Valley", "red_concrete_powder"),
    ("dawn", "polar_dawn_near_dry_low_ridge", "eroded_badlands", "极昼 近海·干燥·低侵蚀·山脊", "Polar Day Near Dry Low Ridge", "orange_concrete_powder"),
    ("dawn", "polar_dawn_near_dry_high_valley", "mangrove_swamp", "极昼 近海·干燥·高侵蚀·谷地", "Polar Day Near Dry High Valley", "green_concrete_powder"),
    ("dawn", "polar_dawn_near_dry_high_ridge", "windswept_savanna", "极昼 近海·干燥·高侵蚀·山脊", "Polar Day Near Dry High Ridge", "yellow_concrete_powder"),
    ("dawn", "polar_dawn_near_wet_low_valley", "wooded_badlands", "极昼 近海·湿润·低侵蚀·谷地", "Polar Day Near Wet Low Valley", "brown_concrete_powder"),
    ("dawn", "polar_dawn_near_wet_low_ridge", "desert", "极昼 近海·湿润·低侵蚀·山脊", "Polar Day Near Wet Low Ridge", "white_concrete_powder"),
    ("dawn", "polar_dawn_near_wet_high_valley", "desert", "极昼 近海·湿润·高侵蚀·谷地", "Polar Day Near Wet High Valley", "magenta_concrete_powder"),
    ("dawn", "polar_dawn_near_wet_high_ridge", "desert", "极昼 近海·湿润·高侵蚀·山脊", "Polar Day Near Wet High Ridge", "light_blue_concrete_powder"),
    ("dawn", "polar_dawn_far_dry_low_valley", "desert", "极昼 内陆·干燥·低侵蚀·谷地", "Polar Day Far Dry Low Valley", "lime_concrete_powder"),
    ("dawn", "polar_dawn_far_dry_low_ridge", "desert", "极昼 内陆·干燥·低侵蚀·山脊", "Polar Day Far Dry Low Ridge", "pink_concrete_powder"),
    ("dawn", "polar_dawn_far_dry_high_ridge", "desert", "极昼 内陆·干燥·高侵蚀·山脊", "Polar Day Far Dry High Ridge", "light_gray_concrete_powder"),
    ("dawn", "polar_dawn_far_wet_low_valley", "desert", "极昼 内陆·湿润·低侵蚀·谷地", "Polar Day Far Wet Low Valley", "cyan_concrete_powder"),
    ("dawn", "polar_dawn_far_wet_low_ridge", "desert", "极昼 内陆·湿润·低侵蚀·山脊", "Polar Day Far Wet Low Ridge", "purple_concrete_powder"),
    ("dawn", "polar_dawn_far_wet_high_valley", "desert", "极昼 内陆·湿润·高侵蚀·谷地", "Polar Day Far Wet High Valley", "blue_concrete_powder"),
    ("dawn", "polar_dawn_far_wet_high_ridge", "desert", "极昼 内陆·湿润·高侵蚀·山脊", "Polar Day Far Wet High Ridge", "black_concrete_powder"),
    ("dusk", "polar_dusk_near_dry_low_valley", "frozen_peaks", "极夜 近海·干燥·低侵蚀·谷地", "Polar Night Near Dry Low Valley", "white_concrete_powder"),
    ("dusk", "polar_dusk_near_dry_low_ridge", "grove", "极夜 近海·干燥·低侵蚀·山脊", "Polar Night Near Dry Low Ridge", "light_gray_concrete_powder"),
    ("dusk", "polar_dusk_near_dry_high_valley", "ice_spikes", "极夜 近海·干燥·高侵蚀·谷地", "Polar Night Near Dry High Valley", "light_blue_concrete_powder"),
    ("dusk", "polar_dusk_near_dry_high_ridge", "jagged_peaks", "极夜 近海·干燥·高侵蚀·山脊", "Polar Night Near Dry High Ridge", "cyan_concrete_powder"),
    ("dusk", "polar_dusk_near_wet_low_valley", "snowy_slopes", "极夜 近海·湿润·低侵蚀·谷地", "Polar Night Near Wet Low Valley", "blue_concrete_powder"),
    ("dusk", "polar_dusk_near_wet_low_ridge", "snowy_taiga", "极夜 近海·湿润·低侵蚀·山脊", "Polar Night Near Wet Low Ridge", "purple_concrete_powder"),
    ("dusk", "polar_dusk_near_wet_high_valley", "taiga", "极夜 近海·湿润·高侵蚀·谷地", "Polar Night Near Wet High Valley", "magenta_concrete_powder"),
    ("dusk", "polar_dusk_near_wet_high_ridge", "windswept_forest", "极夜 近海·湿润·高侵蚀·山脊", "Polar Night Near Wet High Ridge", "pink_concrete_powder"),
    ("dusk", "polar_dusk_far_dry_low_ridge", "windswept_gravelly_hills", "极夜 内陆·干燥·低侵蚀·山脊", "Polar Night Far Dry Low Ridge", "black_concrete_powder"),
    ("dusk", "polar_dusk_far_dry_high_valley", "windswept_hills", "极夜 内陆·干燥·高侵蚀·谷地", "Polar Night Far Dry High Valley", "green_concrete_powder"),
    ("dusk", "polar_dusk_far_dry_high_ridge", "snowy_plains", "极夜 内陆·干燥·高侵蚀·山脊", "Polar Night Far Dry High Ridge", "orange_concrete_powder"),
    ("dusk", "polar_dusk_far_wet_low_valley", "snowy_plains", "极夜 内陆·湿润·低侵蚀·谷地", "Polar Night Far Wet Low Valley", "yellow_concrete_powder"),
    ("dusk", "polar_dusk_far_wet_low_ridge", "snowy_plains", "极夜 内陆·湿润·低侵蚀·山脊", "Polar Night Far Wet Low Ridge", "red_concrete_powder"),
    ("dusk", "polar_dusk_far_wet_high_valley", "snowy_plains", "极夜 内陆·湿润·高侵蚀·谷地", "Polar Night Far Wet High Valley", "brown_concrete_powder"),
    ("dusk", "polar_dusk_far_wet_high_ridge", "snowy_plains", "极夜 内陆·湿润·高侵蚀·山脊", "Polar Night Far Wet High Ridge", "gray_concrete_powder"),
]

ANCHOR_BIOME = "white_land"

# 不铺生成期霜片的群系标签；蓝色沙漠本来就在里面，占位群系由本脚本加进去
NO_FROST = f"{MOD}:no_surface_frost"
NO_FROST_ANCHORS = [f"{MOD}:blue_desert"]


def biome_template(path: pathlib.Path, temperature: float) -> str:
    """照抄内容模板，只换温度行

    特征表整份照抄，包括 `dawnduskterminal:freeze_top_layer`：那不铺霜片的群系由
    `#dawnduskterminal:no_surface_frost` 标签决定，与蓝色沙漠同一条路，不在这里摘特征。
    """
    text = path.read_text(encoding="utf-8")
    pattern = re.compile(r'"temperature": -?[0-9.]+')
    replaced, count = pattern.subn(f'"temperature": {temperature}', text)
    if count != 1:
        sys.exit(f"error: {path.name} 里的 temperature 行不是正好一处（{count}）")
    return replaced


def lang_entries() -> dict:
    zh = {}
    en = {}
    for _side, biome_id, _proto, name_zh, name_en, _block in BIOMES:
        zh[f"biome.{MOD}.{biome_id}"] = name_zh
        en[f"biome.{MOD}.{biome_id}"] = name_en
    return {"zh_cn": zh, "en_us": en}


def anchor_pattern() -> re.Pattern:
    """既有极温地表规则的条件块；末尾逗号单独捕获，用来区分是否序列末元素"""
    return re.compile(
        r"(?P<indent>[ ]*)\{\n"
        r"[ ]*\"type\": \"minecraft:condition\",\n"
        r"[ ]*\"if_true\": \{\n"
        r"[ ]*\"type\": \"minecraft:biome\",\n"
        r"[ ]*\"biome_is\": \[\n"
        rf"[ ]*\"{MOD}:{ANCHOR_BIOME}\"\n"
        r"[ ]*\],?\n"
        r"[ ]*\},\n"
        r"[ ]*\"then_run\": \{\n"
        r"[ ]*\"type\": \"minecraft:block\",\n"
        r"[ ]*\"result_state\": \{\n"
        r"[ ]*\"Name\": \"dawnduskterminal:siltstone\"\n"
        r"[ ]*\}\n"
        r"[ ]*\}\n"
        r"[ ]*\}(?P<comma>,?)"
    )


def block_node(indent: str, biome_id: str, block: str) -> str:
    return (
        f"{indent}{{\n"
        f'{indent}  "type": "minecraft:condition",\n'
        f'{indent}  "if_true": {{\n'
        f'{indent}    "type": "minecraft:biome",\n'
        f'{indent}    "biome_is": [\n'
        f'{indent}      "{MOD}:{biome_id}"\n'
        f'{indent}    ]\n'
        f'{indent}  }},\n'
        f'{indent}  "then_run": {{\n'
        f'{indent}    "type": "minecraft:block",\n'
        f'{indent}    "result_state": {{\n'
        f'{indent}      "Name": "minecraft:{block}"\n'
        f'{indent}    }}\n'
        f'{indent}  }}\n'
        f"{indent}}}"
    )


def strip_generated(text: str, only: str | None = None) -> str:
    ids = [biome_id for _s, biome_id, _p, _z, _e, _b in BIOMES if only is None or biome_id == only]
    for biome_id in ids:
        stale = re.compile(
            r"[ ]*\{\n[ ]*\"type\": \"minecraft:condition\",\n[ ]*\"if_true\": \{\n"
            rf"[ ]*\"type\": \"minecraft:biome\",\n[ ]*\"biome_is\": \[\n[ ]*\"{MOD}:{re.escape(biome_id)}\"\n"
            r"[ ]*\],?\n[ ]*\},\n[ ]*\"then_run\": \{\n[ ]*\"type\": \"minecraft:block\",\n"
            r"[ ]*\"result_state\": \{\n[ ]*\"Name\": \"minecraft:[a-z_]+concrete_powder\"\n"
            r"[ ]*\}\n[ ]*\}\n[ ]*\},?\n[ ]*"
        )
        text = stale.sub("", text)
    # 删掉末元素之后会留下 `,\n]` 或 `,\n}`，这里统一清掉尾逗号
    text = re.sub(r",(\s*[\]\}])", r"\1", text)
    return text


def patch_surface_rule(text: str) -> str:
    """把每张新群系的地表方块条件插到既有极温地表分支之后

    该分支在文件里只出现两处：水面以上的地表顶层，以及水面以下与次表层。
    更深处没有兜底规则——地表方块只铺顶层与次表层（stone_depth 定住了深度），
    洞壁与洞口的石块保持原样，不得再出现一条不限深度的兜底。
    """
    text = strip_generated(text)
    anchors = list(anchor_pattern().finditer(text))
    if len(anchors) != 2:
        sys.exit(f"error: 既有的极温地表条件应有 2 处，实际 {len(anchors)} 处，规则形状变了")

    inserted = 0
    for match in sorted(anchors, key=lambda m: m.start(), reverse=True):
        indent = match.group("indent")
        nodes = ",\n".join(block_node(indent, biome_id, block) for _s, biome_id, _p, _z, _e, block in BIOMES)
        if match.group("comma"):
            # 锚点后面还有元素：锚点保留逗号，新节点插在它后面，最后一个节点带走逗号
            text = text[: match.end()] + "\n" + nodes + "," + text[match.end():]
        else:
            # 锚点是序列末元素：给它补上逗号，新节点串不带尾逗号
            text = text[: match.end()] + ",\n" + nodes + text[match.end():]
        inserted += len(BIOMES)
    if inserted != len(BIOMES) * 2:
        sys.exit(f"error: 地表条件应插入 {len(BIOMES) * 2} 处，实际 {inserted} 处")
    json.loads(text)
    return text


def no_frost_values(remove: bool) -> list:
    values = set(NO_FROST_ANCHORS)
    if not remove:
        values |= {f"{MOD}:{biome_id}" for _s, biome_id, _p, _z, _e, _b in BIOMES}
    return sorted(values)


def write_no_frost_tag(remove: bool) -> None:
    payload = {"replace": False, "values": no_frost_values(remove)}
    NO_FROST_TAG.parent.mkdir(parents=True, exist_ok=True)
    NO_FROST_TAG.write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def check_no_frost_tag() -> None:
    payload = json.loads(NO_FROST_TAG.read_text(encoding="utf-8"))
    if payload.get("values") != no_frost_values(remove=False):
        sys.exit(f"error: {NO_FROST_TAG.name} 与极带占位群系名单不一致，重跑本脚本即可")


def patch_tag(path: pathlib.Path) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))
    values = data.setdefault("values", [])
    for _side, biome_id, _proto, _zh, _en, _block in BIOMES:
        entry = f"{MOD}:{biome_id}"
        if entry not in values:
            values.append(entry)
    values.sort()
    data["values"] = values
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def patch_lang(locale: str, entries: dict) -> None:
    path = LANG_DIR / f"{locale}.json"
    data = json.loads(path.read_text(encoding="utf-8"))
    for key, value in entries.items():
        data[key] = value
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="只校验，不写盘")
    parser.add_argument("--remove", action="store_true", help="撤回已生成的内容")
    args = parser.parse_args()

    if args.remove:
        for _side, biome_id, _proto, _zh, _en, _block in BIOMES:
            target = BIOME_DIR / f"{biome_id}.json"
            if target.exists():
                target.unlink()
        noise_text = NOISE.read_text(encoding="utf-8")
        NOISE.write_text(strip_generated(noise_text), encoding="utf-8")
        for path in (PALETTE_TAG, OVERWORLD_TAG):
            data = json.loads(path.read_text(encoding="utf-8"))
            data["values"] = [
                value for value in data.get("values", [])
                if not any(value == f"{MOD}:{biome_id}" for _s, biome_id, _p, _z, _e, _b in BIOMES)
            ]
            path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        for locale, entries in lang_entries().items():
            path = LANG_DIR / f"{locale}.json"
            data = json.loads(path.read_text(encoding="utf-8"))
            for key in entries:
                data.pop(key, None)
            path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        write_no_frost_tag(remove=True)
        print("removed", len(BIOMES), "polar series biomes and their references")
        return 0

    for side, biome_id, _proto, _zh, _en, _block in BIOMES:
        template, temperature = SIDES[side]
        text = biome_template(template, temperature)
        json.loads(text)
        if not args.check:
            (BIOME_DIR / f"{biome_id}.json").write_text(text, encoding="utf-8")

    noise_text = NOISE.read_text(encoding="utf-8")
    patched_noise = patch_surface_rule(noise_text)
    if not args.check and patched_noise != noise_text:
        NOISE.write_text(patched_noise, encoding="utf-8")

    if args.check:
        check_no_frost_tag()
    else:
        patch_tag(PALETTE_TAG)
        patch_tag(OVERWORLD_TAG)
        for locale, entries in lang_entries().items():
            patch_lang(locale, entries)
        write_no_frost_tag(remove=False)

    print(
        f"polar series: {len(BIOMES)} "
        f"(dawn {sum(1 for b in BIOMES if b[0] == 'dawn')}, dusk {sum(1 for b in BIOMES if b[0] == 'dusk')})"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
