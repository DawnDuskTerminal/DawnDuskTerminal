"""将加载短片编码为 GhastFilmFrames 可随机读取的分块 JPEG 序列。

用法：python tools/encode_loading_film.py 原片.mkv ghast.gfl
编码需要 FFmpeg、NumPy 和 Pillow。输入应为已剪辑完成、恒定帧率的成片。
"""

import argparse
from dataclasses import dataclass
import io
from pathlib import Path
import struct
import subprocess

import numpy as np
from PIL import Image


TILE = 32
ATLAS_COLUMNS = 16
MAX_CHAIN = 12
NO_TILES = np.empty(0, dtype=">u2")


def jpeg(pixels, quality):
    stream = io.BytesIO()
    Image.fromarray(pixels).save(stream, "JPEG", quality=quality, optimize=True, subsampling=2)
    return stream.getvalue()


def decode_jpeg(data):
    with Image.open(io.BytesIO(data)) as image:
        return np.asarray(image.convert("RGB"))


def video_frames(args, last_only=False):
    filters = [f"scale={args.width}:{args.height}:flags=lanczos"]
    if last_only:
        filters.insert(0, f"select=not(n-{args.frames - 1})")
    command = [
        args.ffmpeg, "-nostdin", "-v", "error", "-threads", "2", "-i", str(args.source),
        "-an", "-filter_threads", "2", "-vf", ",".join(filters), "-fps_mode", "passthrough",
        "-pix_fmt", "rgb24", "-threads", "1", "-f", "rawvideo", "-",
    ]
    with subprocess.Popen(command, stdout=subprocess.PIPE) as process:
        size = args.width * args.height * 3
        while data := process.stdout.read(size):
            if len(data) != size:
                raise ValueError("Incomplete RGB frame")
            yield np.frombuffer(data, np.uint8).reshape(args.height, args.width, 3)
        if process.wait():
            raise RuntimeError("FFmpeg could not decode the source")


def poster_shift(image, poster):
    """由成片的纵向采样线估算门板位移，碰撞回弹同样参与匹配。"""
    current = image[:, 12::38, 0].astype(np.int16)
    reference = poster[:, 12::38, 0].astype(np.int16)
    height = len(current)
    black_error = np.r_[np.cumsum(current.sum(axis=1)[::-1])[::-1], 0]

    def cost(rows):
        if rows == 0:
            return black_error[0]
        return np.abs(current[:rows] - reference[height - rows:]).sum() + black_error[rows]

    return min(range(height + 1), key=cost) - height


def shifted(image, offset):
    result = np.zeros_like(image)
    if offset > -len(image):
        result[:len(image) + offset] = image[-offset:]
    return result


def tiles(image):
    height, width, _ = image.shape
    padded = np.pad(image, ((0, -height % TILE), (0, -width % TILE), (0, 0)), mode="edge")
    grid = padded.reshape(padded.shape[0] // TILE, TILE, padded.shape[1] // TILE, TILE, 3)
    return grid.transpose(0, 2, 1, 3, 4).reshape(-1, TILE, TILE, 3)


def atlas(blocks):
    columns = min(ATLAS_COLUMNS, len(blocks))
    rows = (len(blocks) + columns - 1) // columns
    packed = np.zeros((rows * columns, TILE, TILE, 3), np.uint8)
    packed[:len(blocks)] = blocks
    grid = packed.reshape(rows, columns, TILE, TILE, 3).transpose(0, 2, 1, 3, 4)
    return grid.reshape(rows * TILE, columns * TILE, 3)


@dataclass
class Packet:
    reference: int
    offset: int
    indices: np.ndarray
    jpeg_data: bytes
    residual: bool = False

    def __len__(self):
        return 10 + self.indices.nbytes + len(self.jpeg_data)

    def write(self, stream):
        flags = len(self.indices) | (0x8000 if self.residual else 0)
        stream.write(struct.pack(">hhHI", self.reference, self.offset, flags, len(self.jpeg_data)))
        stream.write(self.indices.tobytes())
        stream.write(self.jpeg_data)


def changes(image_tiles, source, decoded, reference, offset=0):
    difference = np.abs(image_tiles.astype(np.int16) - tiles(source))
    # 块均值用于保留烛光渐变，局部峰值用于保留细小的发梢和瞬时高光。
    dirty = np.flatnonzero(
        (difference.mean(axis=(1, 2, 3)) > 2.15)
        | ((difference.max(axis=3) > 11).mean(axis=(1, 2)) > 0.018)
    ).astype(">u2")
    if not dirty.size:
        return Packet(reference, offset, dirty, b"")
    target = image_tiles[dirty]
    delta = target.astype(np.int16) - tiles(decoded)[dirty]
    residual = np.clip(128 + (delta + 1) // 2, 0, 255).astype(np.uint8)
    relative = jpeg(atlas(residual), 69)
    absolute = jpeg(atlas(target), 78)
    if len(relative) < len(absolute):
        return Packet(reference, offset, dirty, relative, True)
    return Packet(reference, offset, dirty, absolute)


def reconstruct(packet, image, source, decoded):
    # 保留各块最后一次写入时的原始像素，并单独重建有损解码结果。
    # 下一帧依前者判断是否更新，依后者计算残差，避免连续量化造成色漂。
    if packet.reference < 0:
        return image, decode_jpeg(packet.jpeg_data)
    if not len(packet.indices):
        return source, decoded
    source, decoded = source.copy(), decoded.copy()
    updates = tiles(decode_jpeg(packet.jpeg_data))
    across = (image.shape[1] + TILE - 1) // TILE
    for block, pixels in zip(packet.indices, updates):
        y, x = divmod(int(block), across)
        area = np.s_[y * TILE:(y + 1) * TILE, x * TILE:(x + 1) * TILE]
        source[area] = image[area]
        dst = decoded[area]
        pixels = pixels[:dst.shape[0], :dst.shape[1]]
        if packet.residual:
            dst[:] = np.clip(dst.astype(np.int16) + 2 * (pixels.astype(np.int16) - 128), 0, 255)
        else:
            dst[:] = pixels
    return source, decoded


def encode(args):
    [poster] = list(video_frames(args, last_only=True))
    poster_packet = Packet(-1, 0, NO_TILES, jpeg(poster, 93))
    decoded_poster = decode_jpeg(poster_packet.jpeg_data)
    last = args.frames - 1
    packets = []
    previous, decoded, prev_index, chain = None, None, -1, 0
    for frame, image in enumerate(video_frames(args)):
        if frame == last:
            packets.append(poster_packet)
            continue
        if frame >= args.shutter_frame - 1 and np.array_equal(image, poster):
            packets.append(Packet(last, 0, NO_TILES, b""))
            previous, decoded, prev_index, chain = poster, decoded_poster, last, 0
            continue
        frame_tiles = tiles(image)
        key = Packet(-1, 0, NO_TILES, jpeg(image, 83))
        candidates = [(key, image, None, 0)]
        if previous is not None and chain < MAX_CHAIN:
            patch = changes(frame_tiles, previous, decoded, prev_index)
            candidates.append((patch, previous, decoded, chain + 1))
        if frame >= args.shutter_frame - 1:
            offset = poster_shift(image, poster)
            source = shifted(poster, offset)
            base = shifted(decoded_poster, offset)
            patch = changes(frame_tiles, source, base, last, offset)
            candidates.append((patch, source, base, 1))
        selected, source, base, depth = min(candidates, key=lambda candidate: len(candidate[0]))
        previous, decoded = reconstruct(selected, image, source, base)
        if selected.reference >= 0 and selected.offset == 0 and not len(selected.indices):
            prev_index, chain = selected.reference, depth - 1
        else:
            prev_index, chain = frame, depth
        packets.append(selected)
    if len(packets) != args.frames:
        raise ValueError(f"Expected {args.frames} frames, decoded {len(packets)}")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    temp = args.output.with_suffix(".part")
    with temp.open("wb") as stream:
        stream.write(struct.pack(">4sHHHHH", b"GFL1", args.width, args.height, args.fps,
                                 args.frames, args.shutter_frame - 1))
        for packet in packets:
            packet.write(stream)
    temp.replace(args.output)
    key_count = sum(packet.reference < 0 for packet in packets)
    print(f"{len(packets)} frames, {key_count} keyframes, {args.output.stat().st_size:,} bytes")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--ffmpeg", default="ffmpeg")
    parser.add_argument("--width", type=int, default=1280)
    parser.add_argument("--height", type=int, default=720)
    parser.add_argument("--frames", type=int, default=189)
    parser.add_argument("--fps", type=int, default=24)
    parser.add_argument("--shutter-frame", type=int, default=158)
    encode(parser.parse_args())
