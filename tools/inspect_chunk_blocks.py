#!/usr/bin/env python3
"""读取存档区块，打印群系与方块列，用于核对世界生成结果

只支持 1.16 之后的区块格式（压缩方式 1/2/3，无名根复合标签）。
用途：核对地表标记方块铺到了哪些深度、洞穴里是否也铺了，以及初始霜片是否存在。

用法：

    python tools/inspect_chunk_blocks.py <region 目录> --biome dawnduskterminal:polar_dusk_near_wet_low_ridge
                                                        [--chunks 6] [--columns 4] [--depth 40]
"""

import argparse
import gzip
import pathlib
import struct
import zlib

TAG_END = 0
TAG_BYTE = 1
TAG_SHORT = 2
TAG_INT = 3
TAG_LONG = 4
TAG_FLOAT = 5
TAG_DOUBLE = 6
TAG_BYTE_ARRAY = 7
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10
TAG_INT_ARRAY = 11
TAG_LONG_ARRAY = 12


class Reader:
    def __init__(self, data):
        self.data = data
        self.pos = 0

    def u1(self):
        value = self.data[self.pos]
        self.pos += 1
        return value

    def take(self, count):
        value = self.data[self.pos : self.pos + count]
        self.pos += count
        return value

    def string(self):
        length = struct.unpack_from(">H", self.data, self.pos)[0]
        self.pos += 2
        return self.take(length).decode("utf-8", "replace")

    def payload(self, tag):
        if tag == TAG_BYTE:
            value = struct.unpack_from(">b", self.data, self.pos)[0]
            self.pos += 1
            return value
        if tag == TAG_SHORT:
            value = struct.unpack_from(">h", self.data, self.pos)[0]
            self.pos += 2
            return value
        if tag == TAG_INT:
            value = struct.unpack_from(">i", self.data, self.pos)[0]
            self.pos += 4
            return value
        if tag == TAG_LONG:
            value = struct.unpack_from(">q", self.data, self.pos)[0]
            self.pos += 8
            return value
        if tag == TAG_FLOAT:
            value = struct.unpack_from(">f", self.data, self.pos)[0]
            self.pos += 4
            return value
        if tag == TAG_DOUBLE:
            value = struct.unpack_from(">d", self.data, self.pos)[0]
            self.pos += 8
            return value
        if tag == TAG_BYTE_ARRAY:
            length = struct.unpack_from(">i", self.data, self.pos)[0]
            self.pos += 4
            return self.take(length)
        if tag == TAG_STRING:
            return self.string()
        if tag == TAG_LIST:
            element = self.u1()
            length = struct.unpack_from(">i", self.data, self.pos)[0]
            self.pos += 4
            return [self.payload(element) for _ in range(length)]
        if tag == TAG_COMPOUND:
            out = {}
            while True:
                item = self.u1()
                if item == TAG_END:
                    return out
                name = self.string()
                out[name] = self.payload(item)
        if tag == TAG_INT_ARRAY:
            length = struct.unpack_from(">i", self.data, self.pos)[0]
            self.pos += 4
            value = list(struct.unpack_from(">%di" % length, self.data, self.pos))
            self.pos += 4 * length
            return value
        if tag == TAG_LONG_ARRAY:
            length = struct.unpack_from(">i", self.data, self.pos)[0]
            self.pos += 4
            value = list(struct.unpack_from(">%dq" % length, self.data, self.pos))
            self.pos += 8 * length
            return value
        raise ValueError("unknown tag %d" % tag)

    def root(self):
        tag = self.u1()
        if tag != TAG_COMPOUND:
            raise ValueError("root is not a compound")
        self.string()
        return self.payload(TAG_COMPOUND)


def read_chunk(path, cx, cz):
    data = path.read_bytes()
    if len(data) < 8192:
        return None
    index = (cx % 32) + (cz % 32) * 32
    entry = struct.unpack_from(">I", data, index * 4)[0]
    if entry == 0:
        return None
    offset = (entry >> 8) * 4096
    length, compression = struct.unpack_from(">IB", data, offset)
    payload = data[offset + 5 : offset + 4 + length]
    if compression == 1:
        payload = gzip.decompress(payload)
    elif compression == 2:
        payload = zlib.decompress(payload)
    elif compression == 3:
        pass
    else:
        raise ValueError("compression %d" % compression)
    return Reader(payload).root()


def unpack(longs, bits, count):
    per_long = 64 // bits
    mask = (1 << bits) - 1
    out = []
    for value in longs:
        for slot in range(per_long):
            if len(out) >= count:
                return out
            out.append((value >> (slot * bits)) & mask)
    return out


def short_name(name):
    return name.replace("minecraft:", "").replace("dawnduskterminal:", "ddt:")


class ChunkBlocks:
    def __init__(self, chunk):
        self.sections = {}
        self.biome_ids = set()
        for section in chunk.get("sections", []):
            y = section.get("Y", 0)
            states = section.get("block_states", {})
            palette = states.get("palette", [])
            names = [short_name(entry.get("Name", "?")) for entry in palette]
            self.biome_ids |= set(section.get("biomes", {}).get("palette", []))
            if len(palette) == 1:
                self.sections[y] = ([0] * 4096, names)
            else:
                bits = max(4, (len(palette) - 1).bit_length())
                self.sections[y] = (unpack(states.get("data", []), bits, 4096), names)

    def block(self, x, y, z):
        section = self.sections.get(y >> 4)
        if section is None:
            return "?"
        values, names = section
        index = ((y & 15) * 16 + z) * 16 + x
        return names[values[index]]


def dump_column(blocks, x, z, depth):
    top = None
    for y in range(319, -65, -1):
        if blocks.block(x, y, z) != "air":
            top = y
            break
    if top is None:
        print(f"  column {x},{z}: all air")
        return
    print(f"  column {x},{z}: top {top}")
    runs = []
    for y in range(top, max(-65, top - depth), -1):
        name = blocks.block(x, y, z)
        if runs and runs[-1][0] == name:
            runs[-1][1] += 1
            runs[-1][3] = y
        else:
            runs.append([name, 1, y, y])
    for name, count, start, end in runs:
        print(f"    y={start:4d}..{end:4d} ({count:3d}) {name}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("region_dir")
    parser.add_argument("--biome", default="dawnduskterminal:polar_dusk_near_wet_low_ridge")
    parser.add_argument("--chunks", type=int, default=4)
    parser.add_argument("--columns", type=int, default=3)
    parser.add_argument("--depth", type=int, default=48)
    args = parser.parse_args()

    region_dir = pathlib.Path(args.region_dir)
    hits = 0
    for path in sorted(region_dir.glob("r.*.*.mca")):
        if path.stat().st_size < 8192:
            continue
        parts = path.stem.split(".")
        rx, rz = int(parts[1]), int(parts[2])
        for ix in range(32):
            for iz in range(32):
                cx, cz = rx * 32 + ix, rz * 32 + iz
                chunk = read_chunk(path, cx, cz)
                if chunk is None or chunk.get("Status") != "minecraft:full":
                    continue
                blocks = ChunkBlocks(chunk)
                matched = sorted(b for b in blocks.biome_ids if b.startswith(args.biome))
                if not matched:
                    continue
                hits += 1
                print(f"chunk {cx},{cz} biome={matched}")
                for step in range(args.columns):
                    dump_column(blocks, step * 5, step * 5, args.depth)
                if hits >= args.chunks:
                    return 0
    print("no chunk matched", args.biome)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
