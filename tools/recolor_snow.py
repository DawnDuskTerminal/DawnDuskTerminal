#!/usr/bin/env python3
"""把原版雪片贴图复制一份，按目标色乘色，生成晨昏线维度的雪片

原版 `textures/environment/snow.png` 是 64×256，可见像素全部为纯白 (255,255,255)，彩度恒为 0。
纯白在原版里是雨丝的冷蓝、也是雪的灰白，颜色只可能来自贴图本身。雪片不是灰色而是白色，
所以这里不能像 `recolor_rain.py` 那样转色相（灰的色相是噪声），只能乘色：

    rgb := round(src_rgb × target_rgb / 255)
    alpha 原样

苍穹霜那一张的色值从 `textures/block/canopy_frost.png` 的可见像素均色现算，不写死；
其余四张按气体在极低温冷凝沉降后的可见色取淡蓝、淡橙、淡青绿、淡紫。

生成的贴图进仓库（`assets/dawnduskterminal/textures/environment/`），原版贴图不进。

用法：

    python tools/recolor_snow.py [client-extra.jar]
"""

import colorsys
import glob
import io
import os
import sys
import zipfile

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "dawnduskterminal")
ENVIRONMENT_DIR = os.path.join(ASSETS, "textures", "environment")
FROST_TEXTURE = os.path.join(ASSETS, "textures", "block", "canopy_frost.png")

SOURCE = "assets/minecraft/textures/environment/snow.png"

# 文件名 -> 目标色；主色那一项在运行时从苍穹霜贴图算
VARIANTS = {
    "chrono_snow.png": None,
    "chrono_snow_oxygen.png": (0xBF, 0xD8, 0xEA),
    "chrono_snow_nitrogen.png": (0xE8, 0xC9, 0xA8),
    "chrono_snow_methane.png": (0xC9, 0xE8, 0xD6),
    "chrono_snow_hydrogen.png": (0xD8, 0xCC, 0xE8),
}

# 苍穹霜贴图的均色允许的偏差：8 位通道取整与贴图本身的渐变
FROST_TOLERANCE = 12


def find_source_jar():
    if len(sys.argv) > 1:
        return sys.argv[1]
    pattern = os.path.join(ROOT, "build", "moddev", "artifacts", "*client-extra*.jar")
    matches = glob.glob(pattern)
    if not matches:
        raise SystemExit(
            "找不到 client-extra 资源 jar：先跑一次 ./gradlew createMinecraftArtifacts，"
            "或把 jar 路径作为第一个参数传进来"
        )
    return matches[0]


def frost_colour():
    image = Image.open(FROST_TEXTURE).convert("RGBA")
    visible = [p for p in image.getdata() if p[3] > 0]
    if not visible:
        raise SystemExit("canopy_frost.png 没有可见像素")
    count = len(visible)
    return tuple(round(sum(p[index] for p in visible) / count) for index in range(3))


def multiply(image, target):
    source = image.convert("RGBA")
    result = Image.new("RGBA", source.size)
    source_pixels = source.load()
    result_pixels = result.load()
    width, height = source.size
    for x in range(width):
        for y in range(height):
            r, g, b, a = source_pixels[x, y]
            result_pixels[x, y] = (
                round(r * target[0] / 255),
                round(g * target[1] / 255),
                round(b * target[2] / 255),
                a,
            )
    return result


def verify(source, generated, target):
    """逐像素核对：alpha 与源一致，可见像素的 RGB 等于目标乘色"""
    src = source.load()
    gen = generated.load()
    width, height = source.size
    visible = 0
    for x in range(width):
        for y in range(height):
            sr, sg, sb, sa = src[x, y]
            gr, gg, gb, ga = gen[x, y]
            if sa != ga:
                raise SystemExit(f"alpha 不一致：({x},{y}) 源 {sa} 生成 {ga}")
            if sa == 0:
                continue
            visible += 1
            want = (round(sr * target[0] / 255), round(sg * target[1] / 255), round(sb * target[2] / 255))
            if (gr, gg, gb) != want:
                raise SystemExit(f"乘色不一致：({x},{y}) 期望 {want} 实际 {(gr, gg, gb)}")
    if visible == 0:
        raise SystemExit("生成结果没有可见像素")
    return visible


def main():
    jar = find_source_jar()
    with zipfile.ZipFile(jar) as archive:
        source = Image.open(io.BytesIO(archive.read(SOURCE))).convert("RGBA")

    primary = frost_colour()
    source_chroma = max(
        colorsys.rgb_to_hsv(*[channel / 255.0 for channel in (r, g, b)])[1]
        for r, g, b, a in source.getdata()
        if a > 0
    )
    if source_chroma > 0.02:
        raise SystemExit(f"原版雪片不再是无彩度贴图（最大彩度 {source_chroma:.3f}），乘色这条路要重看")

    os.makedirs(ENVIRONMENT_DIR, exist_ok=True)
    for name, target in VARIANTS.items():
        colour = primary if target is None else target
        generated = multiply(source, colour)
        visible = verify(source, generated, colour)
        generated.save(os.path.join(ENVIRONMENT_DIR, name))
        print(f"{name}: rgb #{colour[0]:02X}{colour[1]:02X}{colour[2]:02X}, 可见像素 {visible}")


if __name__ == "__main__":
    main()
