"""核对双端接触记录。保留各组失败，任一缺样或断言失败均以非零状态退出。"""
from collections import defaultdict
from math import dist, isfinite
from pathlib import Path
import re
import sys

run = Path(sys.argv[1])
failures = []


def require(ok, message):
    if not ok:
        failures.append(message)


def vector(field):
    values = tuple(map(float, field.split(',')))
    if len(values) != 3 or not all(map(isfinite, values)):
        raise ValueError(field)
    return values


def total(vectors):
    return tuple(map(sum, zip(*vectors)))


def frames(side):
    result = defaultdict(list)
    with (run / side / 'frames.tsv').open() as f:
        for line in f:
            source, tick, age, skeleton, wire, decoded = line.rstrip().split('\t')
            result[source].append((wire, decoded))
    return result


waves = defaultdict(lambda: defaultdict(list))
with (run / 'server/contact.tsv').open() as f:
    for line in f:
        wave, tick, event, *fields = line.rstrip().split('\t')
        waves[int(wave)][event].append((int(tick), *fields))

published = frames('server')
sources = {uid for row in waves.values() for _, _, uid, _ in row['spawn']}
require(len(sources) == 16 and sources == published.keys(), '服务端缺少投放或发布记录。')
replies = defaultdict(list)
knock = None
lanes = ['玩家', '半砖台阶', '窄坑', '水体']
for wave in range(4):
    row = waves[wave]
    players = {actor: int(i) + 1 for _, i, actor in row['player']}
    cows = {actor: int(lane) for _, lane, actor, no_ai in row['cow'] if no_ai == 'false'}
    require(len(players) == (1 if wave == 0 else 2) and len(cows) == 9, f'第 {wave} 轮参与者数量不符。')
    plans = defaultdict(list)
    for t, actor, move, pos, now, kind in row['plan']:
        if actor in players:
            plans[t, actor, now, kind].append(vector(move))
    merged = mixed = 0
    for t, actor, move, now, packet in row['merge']:
        if actor not in players:
            continue
        packets = plans[t, actor, now, 'PLAYER']
        trial = plans[t, actor, now, 'SELF']
        merged += len(packets) > 1
        mixed += bool(packets and trial)
        require(bool(packets) == (packet == 'true') and dist(total(packets or trial), vector(move)) < 1e-9,
                f'{wave}/{t}/{actor} 的合包位移不符。')
    print(f'第 {wave} 轮：同刻多位置包 {merged}，同时存在位置包及服务端试移 {mixed}。')
    if wave == 1:
        require(merged > 0, '双人未测得同刻多位置包合并。')
        require(mixed > 0, '双人未测得试移与位置包去重。')
    shares = defaultdict(list)
    for t, actor, step, part, speed, fraction in row['share']:
        if actor in players:
            shares[t, step, part].append((actor, float(speed), float(fraction)))
    for key, values in shares.items():
        speed = sum(s for _, s, _ in values)
        weighted = sum(s * f for _, s, f in values)
        require(abs(weighted - min(3.2, speed)) < 1e-8, f'{wave}/{key} 分段合速度上限不符。')
        if len(values) > 1:
            print(f'同段推压（刻、子步、段）{key}，实体、请求速度与份额 {values}。')
    impulses = defaultdict(list)
    simultaneous = defaultdict(set)
    errors = []
    for t, actor, step, part, point, requested, actual in row['impulse']:
        measured = vector(actual)
        errors.append(dist(vector(requested), measured))
        impulses[actor].append(measured)
        if actor in players and measured[0] > 0:
            simultaneous[t, step].add(actor)
    require(errors and max(errors) < 1e-5, f'第 {wave} 轮没有实测冲量或读回误差过大。')
    together = sum(len(actors) == 2 for actors in simultaneous.values())
    if wave == 1:
        require(together > 0, '未测得两名玩家在同一子步施加正向冲量。')
    print(f'双人同时施力 {together} 子步，冲量读回最大误差 {max(errors, default=None)} 牛秒。')
    knocked = {(t, actor): vector(v) for t, actor, v in row['knock']}
    responses = defaultdict(list)
    for t, actor, before, impulse, after, pending in row['reply']:
        delta = vector(impulse)
        require(delta[1] == 0 and 0 < dist(delta, (0, 0, 0)) <= 0.05000001
                and dist(total([vector(before), delta]), vector(after)) < 1e-9,
                f'{wave}/{t}/{actor} 的接触响应覆盖了已有速度或超过上限。')
        responses[actor].append(delta)
        if actor in players and pending == 'false':
            replies[players[actor]].append(delta)
        if (t, actor) in knocked:
            require(knocked[t, actor] == vector(before) and pending == 'true', '同刻击退在接触前丢失。')
            knock = vector(after)
            print('服务端击退、接触增量、合速度：', before, impulse, after)
    for _, lane, uid, vel in row['spawn']:
        lane = int(lane)
        actors = list(players) if not lane else [a for a in cows if cows[a] == lane]
        pose = {t: (vector(x), sleeping, float(depth), vector(frame), still)
                for t, source, x, sleeping, depth, frame, still, time in row['pose'] if source == uid}
        start = 101 if wave == 2 else 99
        if not all(t in pose for t in range(start, 371)):
            failures.append(f'{wave}/{uid} 的物理采样窗口不完整。')
            continue
        x0 = pose[start][0][0]
        last = pose[365]
        require(last[1] == last[4] == 'true' and dist(last[0], last[3]) < 1e-6 and last[2] < .02,
                f'{wave}/{uid} 撤离后第 200 刻的物理休眠、同步或穿透不符。')
        peak = max(p[2] for p in pose.values())
        require(peak < .04, f'{wave}/{lane} 地形穿透达到 {peak} 米。')
        dx = last[0][0] - x0
        effort = [round(sum(v[0] for v in impulses[a]), 5) for a in actors]
        back = [len(responses[a]) for a in actors]
        print(f'{lanes[lane]}：各实体 X 冲量 {effort} 牛秒，反向响应次数 {back}，'
              f'根段净位移 {dx:.5f} 米，地形峰值 {peak * 1000:.2f} 毫米。')
        if not lane and wave < 2:
            require(all(i > 0 for i in effort) and dx > 0, f'第 {wave} 轮玩家未实际推动尸体。')
        if lane:
            ai = [(a, vector(x), wet) for _, a, x, v, wet, done, speed in row['ai']
                  if a in actors and done == 'false' and float(speed) > 0]
            require(len({a for a, x, wet in ai}) >= 2, f'{wave}/{lane} 未测得群体自主导航。')
            if lane == 3:
                require(any(wet == 'true' for _, _, wet in ai), f'{wave} 缺少水中移动。')
            if wave == 3 and lane != 3:
                require(any(i > 0 for i in effort), f'{lane} 未测得小麦引诱下的推压。')
        if wave == 2:
            require(any(impulses[a] and responses[a] for a in actors), f'{lane} 未测得同一实体的双向施力。')

for i in (1, 2):
    side = f'client{i}'
    seen = frames(side)
    draws = {}
    with (run / side / 'draws.tsv').open() as f:
        for line in f:
            frame, tick, age, partial, uid, pose = line.rstrip().split('\t')
            draws[uid] = pose
    for uid in sources:
        require(published[uid] and seen[uid] and published[uid][-1] == seen[uid][-1]
                and draws.get(uid) == published[uid][-1][1], f'{side}/{uid} 末包或插值未收敛。')
    log = (run / side / 'console.log').read_text()
    received = re.findall(r'ADD_RESPONSE (\d+) \(([^)]+)\) RagdollPushPayload\[x=([^,]+), z=([^\]]+)\] \(([^)]+)\)', log)
    require(len(received) == len(replies[i]) > 0, f'{side} 接触增量收发数量不符。')
    for expected, (time, before, x, z, after) in zip(replies[i], received):
        delta = (float(x), 0, float(z))
        require(dist(delta, expected) < 1e-7 and dist(total([vector(before), delta]), vector(after)) < 1e-7,
                f'{side}/{time} 接触增量内容或速度叠加错误。')
    print(f'{side} 增量收发 {len(replies[i])}/{len(received)}，末包来源数 {len(seen)}。')
    if i == 1:
        ticks = (run / side / 'client-events-1.csv').read_text().splitlines()
        samples = [vector(','.join(line.split(',')[-3:])) for line in ticks if line.startswith('tick,')]
        if knock:
            print('下笔增量前已读到击退合速度：', any(dist(knock, vector(r[1])) < 3 ** .5 / 8000 for r in received))
        require(knock and any(dist(knock, v) < 3 ** .5 / 8000 for v in samples), '客户端刻首未读到量化后的击退合速度。')

for reason in failures:
    print('失败：', reason)
sys.exit(bool(failures))
