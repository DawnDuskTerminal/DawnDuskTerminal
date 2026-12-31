#!/usr/bin/env python3
"""检查世界生成里「有副本却指向原版」的特征引用

`configured_feature` 内部的引用不在移植脚本的改写范围内。漏改不会报错，只会静默：
模组副本把土换成了 `dawnduskterminal:rosy_dirt`，原版那份不会，于是同一片林子里
一半的树长在霞土上，另一半长在原版泥土上。

用法：

    uv run tools/check_worldgen_refs.py              # 若发现漏改，退出码为 1。
    uv run tools/check_worldgen_refs.py --list-dead  # 同时列出未发现数据引用的副本。

统计范围为本模组的配置特征、放置特征、群系与群系修改器，不含运行时代码引用。

一条引用指的是哪个注册表，取决于它长什么样：

| 形态 | 指向 |
|---|---|
| `{"feature": "X", "placement": [...]}` 里的 `X` | 配置特征 |
| `"default": "X"` 或不在内联对象里的 `"feature": "X"` | 放置特征 |

所以内联对象里的 `X` 要在 `configured_feature/` 里找同名副本，裸字符串要在
`placed_feature/` 里找同名副本。`minecraft:` 与 `dawnduskterminal:` 两个命名空间里
都有同一个名字时，用原版那个就是漏改。
"""

import json
import sys
from pathlib import Path

WORLDGEN = Path(__file__).resolve().parents[1] / "src/main/resources/data/dawnduskterminal/worldgen"


def load(path):
    with open(path, "rb") as handle:
        return json.loads(handle.read().decode("utf-8-sig"))


def names(directory):
    return {path.relative_to(directory).with_suffix("").as_posix() for path in directory.rglob("*.json")}


def collect(node, key, out_configured, out_placed):
    if isinstance(node, dict):
        is_placed = "feature" in node and "placement" in node and isinstance(node["feature"], str)
        for k, v in node.items():
            if k == "feature" and is_placed and isinstance(v, str):
                out_configured.append(v)
                continue
            collect(v, k, out_configured, out_placed)
    elif isinstance(node, list):
        for v in node:
            collect(v, key, out_configured, out_placed)
    elif isinstance(node, str) and key in (
        "default", "feature", "features", "feature_true", "feature_false", "vegetation_feature"
    ):
        out_placed.append(node)


def main(worldgen=WORLDGEN):
    cf_dir = worldgen / "configured_feature"
    pf_dir = worldgen / "placed_feature"
    configured = names(cf_dir)
    placed = names(pf_dir)
    missed = []
    referenced_configured = set()
    referenced_placed = set()

    for directory in (cf_dir, pf_dir, worldgen / "biome", worldgen.parent / "neoforge/biome_modifier"):
        for file in directory.rglob("*.json"):
            refs_configured, refs_placed = [], []
            collect(load(file), None, refs_configured, refs_placed)
            for registry, refs, copies, referenced in (
                ("configured_feature", refs_configured, configured, referenced_configured),
                ("placed_feature", refs_placed, placed, referenced_placed),
            ):
                for ref in refs:
                    namespace, _, path = ref.partition(":")
                    if namespace == "dawnduskterminal":
                        referenced.add(path)
                    elif namespace == "minecraft" and path in copies:
                        missed.append((file.relative_to(worldgen.parent).as_posix(), path, registry))

    status = 0
    if missed:
        status = 1
        print(f"有副本却指向原版：{len(missed)} 处")
        for rel, path, registry in sorted(missed):
            print(f"  {rel}: minecraft:{path} -> dawnduskterminal:{path}  ({registry})")
    else:
        print("特征引用检查通过")

    dead_configured = sorted(configured - referenced_configured)
    dead_placed = sorted(placed - referenced_placed)
    if "--list-dead" in sys.argv:
        print(f"\n未发现数据引用的配置特征副本：{len(dead_configured)}")
        for name in dead_configured:
            print("  " + name)
        print(f"\n未发现数据引用的放置特征副本：{len(dead_placed)}")
        for name in dead_placed:
            print("  " + name)
    else:
        print(f"未发现数据引用的副本：配置特征 {len(dead_configured)} 放置特征 {len(dead_placed)}"
              "（用 --list-dead 看名字）")

    return status


if __name__ == "__main__":
    sys.exit(main())
