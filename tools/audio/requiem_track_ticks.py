"""量出 095 那组循环曲各自的时长，换算成 tick。

Ogg 的最后一个页带着整条流的总采样数（granule position），开头的识别头带着采样率，
两者一除就是秒数。游戏里要「每循环两次换一支」，所以循环边界必须落在 tick 上，
即 ceil(采样数 * 20 / 采样率)。

只读文件，不写任何东西；结果打印出来，供 SoundRegistry.REQUIEM_TRACK_TICKS 抄写。
"""

import glob
import os
import struct
import sys


def vorbis_sample_rate(data: bytes) -> int:
    marker = data.index(b"\x01vorbis")
    return struct.unpack_from("<I", data, marker + 12)[0]


def last_granule(data: bytes):
    """最后一个 Ogg 页的 granule position；没有页就返回 None。"""
    offset = 0
    last = None
    while True:
        index = data.find(b"OggS", offset)
        if index < 0:
            return last
        if index + 27 > len(data):
            return last
        granule = struct.unpack_from("<q", data, index + 6)[0]
        segments = data[index + 26]
        body = index + 27 + segments
        if body > len(data):
            return last
        size = 0
        for i in range(segments):
            size += data[index + 27 + i]
        if granule >= 0:
            last = granule
        offset = body + size


def main(directory: str) -> int:
    files = sorted(glob.glob(os.path.join(directory, "*.ogg")))
    if not files:
        print("no ogg under " + directory)
        return 1
    for path in files:
        with open(path, "rb") as handle:
            data = handle.read()
        rate = vorbis_sample_rate(data)
        granule = last_granule(data)
        if not rate or granule is None:
            print("%-12s unreadable" % os.path.basename(path))
            continue
        seconds = granule / float(rate)
        ticks = int(seconds * 20 + 0.999999)
        print("%-12s %8d samples  %6d Hz  %8.3f s  %5d ticks"
              % (os.path.splitext(os.path.basename(path))[0], granule, rate, seconds, ticks))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "."))
