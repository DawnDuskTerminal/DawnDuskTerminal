"""汇总 DDTPERF 采样：按场上尸体构成分组，给出每刻尸体系统耗时与每帧同步载荷。"""
import re
import statistics
import sys
from collections import defaultdict

path = sys.argv[1]
groups = defaultdict(list)
frame = {}
for line in open(path, encoding="utf-8", errors="ignore"):
    if "DDTPERF" in line:
        m = re.search(r"DDTPERF (\d+),(\d+),(.*)$", line)
        if not m:
            continue
        tick, nanos, kinds = int(m.group(1)), int(m.group(2)), m.group(3).strip()
        groups[kinds].append(nanos / 1e6)
    elif "DDTSYNC" in line:
        m = re.search(r"DDTSYNC ([a-z_]+),(\d+)", line)
        if m:
            frame[m.group(1)] = int(m.group(2))

if not any(len(samples) >= 20 for samples in groups.values()):
    raise SystemExit('没有达到 20 刻的 DDTPERF 采样组。')
if not frame or any(size <= 0 for size in frame.values()):
    raise SystemExit('缺少有效的 DDTSYNC 载荷。')

def pct(values, q):
    values = sorted(values)
    if not values:
        return 0.0
    k = min(len(values) - 1, int(round((len(values) - 1) * q)))
    return values[k]

print(f'{"场上构成":52} {"刻数":>6} {"活动刻":>6} {"活动P50":>8} {"活动P95":>8} {"全刻P95":>8}')
for kinds, samples in sorted(groups.items(), key=lambda kv: -len(kv[1])):
    if len(samples) < 20:
        continue
    active = [v for v in samples if v > 0.2]
    print(f'{kinds:52} {len(samples):6d} {len(active):6d} {statistics.median(active) if active else 0:8.3f} '
          f'{pct(active, 0.95):8.3f} {pct(samples, 0.95):8.3f}')

print()
print(f'{"体型":14} {"每帧字节":>8} {"10 Hz 每具每秒 KB":>18}')
for name, size in sorted(frame.items()):
    print(f'{name:14} {size:8d} {size * 10 / 1024:18.1f}')
