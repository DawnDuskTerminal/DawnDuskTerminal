import sys, csv, collections, os
from pathlib import Path

root = Path(__file__).resolve().parents[2]
out_root = Path(os.environ.get('RAGDOLL_OUT') or root / 'tmp/ragdoll')
run = Path(sys.argv[1]) if len(sys.argv) > 1 else max(out_root.glob('live-*'), key=lambda p: p.stat().st_mtime)
server = collections.defaultdict(dict)          # source -> tick -> hash
server_scene = {}
for row in csv.reader((run / 'server' / 'server.csv').open()):
    if len(row) < 10:
        continue
    tick, scene, src, skel = int(row[0]), int(row[1]), row[2], row[3]
    server[src][tick] = int(row[9])
    server_scene[src] = skel

clients = {}
for name in ('client1', 'client2'):
    per = collections.defaultdict(dict)
    interp = collections.defaultdict(dict)
    for row in csv.reader((run / name / f'samples-{name[-1]}.csv').open()):
        if len(row) < 5:
            continue
        tick, src = int(row[0]), row[1]
        per[src][tick] = int(row[3])
        interp[src][tick] = int(row[4])
    clients[name] = (per, interp)

print(f'{"来源":38} {"体型":13} {"客户端":8} {"公共采样":>8} {"一致":>6} {"一致率":>7}  最后公共刻')
for src, ticks in sorted(server.items(), key=lambda kv: server_scene[kv[0]]):
    for name, (per, interp) in clients.items():
        mine = per.get(src, {})
        common = sorted(set(ticks) & set(mine))
        same = sum(1 for t in common if ticks[t] == mine[t])
        rate = same / len(common) if common else 0.0
        last_tick = common[-1] if common else None
        last_ok = last_tick is not None and mine[last_tick] == ticks[last_tick]
        print(f'{src:38} {server_scene[src]:13} {name:8} {len(common):8d} {same:6d} {rate:7.3f}  '
              f'{"一致" if last_ok else "不一致"}')

print()
print('双端逐刻一致率（同刻实际收到的姿态哈希）：')
for src in server:
    a, _ = clients['client1']
    b, _ = clients['client2']
    ta, tb = a.get(src, {}), b.get(src, {})
    common = sorted(set(ta) & set(tb))
    same = sum(1 for t in common if ta[t] == tb[t])
    print(f'  {src} 公共采样 {len(common)}，一致 {same}，一致率 {same/len(common):.3f}' if common else f'  {src} 无公共采样')

print()
print('末帧插值：')
for src in server:
    _, ia = clients['client1']
    _, ib = clients['client2']
    va = ia.get(src, {}).get(max(ia.get(src, {}) or [0]))
    vb = ib.get(src, {}).get(max(ib.get(src, {}) or [0]))
    print(f'  {src} client1={va} client2={vb} {"一致" if va is not None and va == vb else "不一致"}')

# 同一游戏刻内可以多次收包。保留原始顺序，以发布内容而非客户端时钟判断末包。
def frames(name):
    result = collections.defaultdict(list)
    with (run / name / 'frames.tsv').open() as f:
        for line in f:
            src, tick, age, skeleton, wire, decoded = line.rstrip().split('\t')
            result[src].append((wire, decoded))
    return result

if (run / 'server' / 'frames.tsv').exists():
    published = frames('server')
    print('\n按实际发布内容核对末包和渲染时插值：')
    for name in clients:
        received = frames(name)
        rendered = {}
        with (run / name / 'draws.tsv').open() as f:
            for line in f:
                frame, tick, age, partial, src, pose = line.rstrip().split('\t')
                rendered[src] = pose
        for src in sorted(server.keys() | published.keys() | received.keys()):
            sent = published[src]
            seen = received[src]
            if not sent or not seen:
                print(f'  {src} {name} 缺少发布或接收记录：{len(sent)}/{len(seen)}')
                continue
            known = set(sent)
            unexpected = sum(pose not in known for pose in seen)
            print(f'  {src} {name} 发布/接收 {len(sent)}/{len(seen)}，未知帧 {unexpected}，'
                  f'末包一致={sent[-1] == seen[-1]}，休眠={"still:1b" in sent[-1][0]}，'
                  f'插值收敛={rendered.get(src) == sent[-1][1]}')
