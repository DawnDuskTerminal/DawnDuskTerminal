"""核对真实双端拖动输入、Frostfleee 速度变化及两种人形尸体在松开后的实际绘制结果。"""
import csv
import math
from pathlib import Path
import sys

run = Path(sys.argv[1])


def rows(side, name='drag.tsv'):
    with (run / side / name).open() as stream:
        return list(csv.reader(stream, delimiter='\t'))


server = rows('server')
assert server[-1] == ['DRAG_LIVE PASS'], '服务端验收未完成。'
terminal = {row[2]: row[3] for row in server[:-1] if row[1] == 'terminal'}
assert len(terminal) == 2
sources = [row[2].split()[-1] for row in server[:-1] if row[1] == 'PASS' and row[2].startswith('death ')]
zombie, loyal, baby = sources
assert set(terminal) == {zombie, loyal}
wire = rows('server', 'frames.tsv')
replacement, = [row[2].split()[-1] for row in server[:-1] if row[0] == '435' and row[2].startswith('spawn entity.minecraft.zombie ')]
assert {row[0] for row in wire} == {zombie, loyal, replacement}
published = {(s[0], s[4], s[5]) for s in wire}
assert not any(row[0] == baby for row in wire)
assert all(row[3] == 'living_armor' for row in wire)

requests = {(part, count): 0 for part, count in [('3', '1'), ('5', '1'), ('0', '2')]}
applied = {'3': [], '5': []}
max_error = max_speed = 0
for row in server[:-1]:
    age = int(row[0])
    if row[1] == 'request':
        assert 160 <= age < 212 or 415 <= age < 430 or 440 <= age < 445, row
        if 160 <= age < 210:
            assert row[2] == zombie, row
            requests[row[3], row[4]] += 1
    if row[1] != 'impulse':
        continue
    impulse, speed, error = map(float, row[3:])
    assert math.isfinite(impulse) and impulse > 0 and 0 < speed <= 5.00001 and 0 <= error < 0.00001, row
    max_error = max(max_error, error)
    max_speed = max(max_speed, speed)
    if 160 <= age < 200:
        applied[row[2]].append((age, impulse))
assert all(requests.values()), requests
both = {age for age, _ in applied['3']} & {age for age, _ in applied['5']}
assert both
print(f'双前臂均受力 {len(both)} 刻，共同拖动躯干 {requests["0", "2"]} 子步。')
print(f'单步增速峰值 {max_speed:.8f} 米/秒，质量乘速度增量与冲量的最大差值 {max_error:.8f} 牛秒。')
for side in ('client1', 'client2'):
    log = rows(side)
    commands = [row[2] for row in log if row[1] == 'sent']
    limb = 'left_forearm' if side == 'client1' else 'right_forearm'
    assert len(commands) == 1 and commands[0].endswith(' ' + limb)
    # 第 435 刻清除用的第三具成年僵尸仅在仍在线的第一端出现。
    expected = {zombie, loyal, replacement} if side == 'client1' else {zombie, loyal}
    assert {row[2] for row in log if row[1] == 'cancel'} == expected
    received = rows(side, 'frames.tsv')
    assert {row[0] for row in received} == expected
    assert all((r[0], r[4], r[5]) in published for r in received)
    for src, appearance in [(zombie, 'ZOMBIE_LEFT'), (loyal, 'LOYAL_ZOMBIE')]:
        drawn = [row for row in log if row[1] == 'draw' and row[2] == src]
        assert drawn and all(row[3] == appearance and int(row[9]) >= 160 for row in drawn)
        if src == zombie:
            assert any(row[4:7] == ['LEFT', '1 minecraft:apple', '1 minecraft:iron_helmet'] for row in drawn)
        # 第 410 刻记录的是松手并休眠后的发布终态。第 415 刻重新拖动以检查断线，随后寿命到期。
        assert 'still:1b' in terminal[src]
        assert any(r[0] == src and r[5] == terminal[src] for r in received)
        assert any(r[10] == terminal[src] for r in drawn)
        print(f'{side} {appearance}：实际提交 {len(drawn)} 帧，收到并绘制了服务端休眠终态。')
