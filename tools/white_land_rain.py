"""以原版雨图的分辨率，在明显的雨丝中心逐一放置原尺寸恶魂之泪。"""

import io
from pathlib import Path
from zipfile import ZipFile

from PIL import Image

from recolor_rain import ENVIRONMENT_DIR, PARTICLE_DIR, find_source_jar


def texture(jar, name):
    path = f"assets/minecraft/textures/{name}.png"
    return Image.open(io.BytesIO(jar.read(path))).convert("RGBA")


def centers(rain, height):
    alpha = rain.getchannel("A")
    for x in range(rain.width):
        for y in range(rain.height):
            if not alpha.getpixel((x, y)) or alpha.getpixel((x, (y-1) % rain.height)):
                continue
            length = 1
            while alpha.getpixel((x, (y+length) % rain.height)):
                length += 1
            # 雨丝至少与泪滴等高，且最明显处的不透明度须达到一半。
            if length < height:
                continue
            peak = max(alpha.getpixel((x, (y+i) % rain.height)) for i in range(length))
            if peak >= 128:
                yield x, (y + length//2) % rain.height


def main():
    with ZipFile(find_source_jar()) as jar:
        rain = texture(jar, "environment/rain")
        tear = texture(jar, "item/ghast_tear")
    tear = tear.crop(tear.getbbox())
    result = Image.new("RGBA", rain.size)
    points = list(centers(rain, tear.height))
    # 按原图行序交替保留落点，奇数时保留中间一枚。
    points = sorted(points, key=lambda p: (p[1], p[0]))[::2]
    for x, y in points:
        left, top = x-tear.width//2, y-tear.height//2
        assert 0 <= left <= result.width-tear.width and 0 <= top <= result.height-tear.height
        assert not result.crop((left, top, left+tear.width, top+tear.height)).getbbox()
        result.alpha_composite(tear, (left, top))
    result.save(Path(ENVIRONMENT_DIR) / "white_land_rain.png")
    for i in range(4):
        source = Image.open(Path(PARTICLE_DIR) / f"chrono_splash_{i}.png").convert("RGBA")
        splash = Image.new("RGBA", source.size, (255, 255, 255, 0))
        splash.putalpha(source.getchannel("A"))
        splash.save(Path(PARTICLE_DIR) / f"white_land_splash_{i}.png")
    print(f"已在 {len(points)} 处雨丝中心放置恶魂之泪。")


if __name__ == "__main__":
    main()
