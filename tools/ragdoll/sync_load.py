"""复用专服场景和独立 Xvfb，依次测量一名与两名真实旁观者。"""
import csv
import os
from pathlib import Path
import socket
import subprocess
import sys

sys.dont_write_bytecode = True
from server_load import BASE, SRC, arguments, prepare, validate


def change(source, target, edits):
    text = source.read_text()
    for marker, replacement in edits:
        if text.count(marker) != 1:
            raise ValueError(f'{source} 的观测点不唯一：{marker}')
        text = text.replace(marker, replacement)
    target.write_text(text)
    return target


def scenes():
    for n in (1, 2):
        yield f'warm_p{n}_8', n
        for r in (1, 2, 3):
            for scene in ('empty0', 'still8', 'active8', 'dense8'):
                yield f'{scene[:-1]}_p{n}r{r}_{scene[-1]}', n


def validate_sync(run):
    for client in (1, 2):
        prefix = run / 'server' / f'RagdollTester{client}'
        with Path(f'{prefix}-wire.csv').open() as stream:
            rows = csv.DictReader(stream)
            active = {}
            for scene, players in scenes():
                if players < client:
                    continue
                frames = 0
                for age in range(-80, 140):
                    row = next(rows, None)
                    if (not row or row['scene'] != scene or int(row['age']) != age or int(row['failed'])
                            or int(row['pending']) or int(row['writes']) != int(row['ok'])):
                        raise ValueError(f'连接记录不完整：{client} {scene} {age}')
                    if scene.startswith(('active', 'dense')) and 0 <= age < 80 and int(row['frames']) > 0:
                        if int(row['poseBytes']) <= 0 or int(row['bytes']) <= 0:
                            raise ValueError(f'同步载荷为空：{client} {scene} {age}')
                        active[row['window']] = scene
                        frames += int(row['frames'])
                if scene.startswith(('active', 'dense')) and not frames:
                    raise ValueError(f'未发送活动姿态：{client} {scene}')
            if next(rows, None) is not None:
                raise ValueError(f'存在额外连接记录：{client}')
        with Path(f'{prefix}-poses.csv').open() as stream:
            sent = {(r['id'], r['source'], r['hash']): active[r['window']]
                    for r in csv.DictReader(stream) if r['window'] in active}
        with (run / f'client{client}/received.csv').open() as stream:
            decoded = {sent.get((r['id'], r['source'], r['hash'])) for r in csv.DictReader(stream)}
            if not active or not set(active.values()) <= decoded:
                raise ValueError(f'客户端缺少活动场景的解码记录：{client}')


def instrument(run):
    labels = [f'"{name}"' for name, _ in scenes()]
    load = run / 'ServerLoad.java'
    old = next(line for line in load.read_text().splitlines() if 'String[] scenes =' in line)
    change(load, load, [
        (old, '    static final String[] scenes = {' + ', '.join(labels) + '};'),
        ('if (age == -SETTLE-60) setup(l);', '''if (ticks == null) setup(l);
        if (!SyncMeter.started && !SyncMeter.ready(l)) return;'''),
        ('if (age < -SETTLE) { age++; return; }', 'if (age < -SETTLE) { if (SyncMeter.started) age++; return; }'),
        ('        ticks.println(name+', '        SyncMeter.mark(s.overworld(),tick);\n        ticks.println(name+'),
        ('ticks.close(); bodies.close();', 'ticks.close(); bodies.close(); SyncMeter.finish();'),
        ('            age = -SETTLE;', '''            age = -SETTLE;
            if (scene == scenes.length/2) {
                SyncMeter.started = false; SyncMeter.expected = 2; SyncMeter.warm = 0;
                age -= 60;
                Files.writeString(Path.of("second"),"ok");
            }'''),
    ])
    physics = run / 'RagdollPhysicsWorld.java'
    change(physics, physics, [('            ServerLoad.sample(', '''            SyncMeter.watch(level,doll.entity,doll.sourceId);
            ServerLoad.sample(''')])
    corpse = SRC / 'entity/RagdollCorpseEntity.java'
    change(corpse, run / corpse.name, [
        ('private static final EntityDataAccessor<CompoundTag> POSE', 'static final EntityDataAccessor<CompoundTag> POSE'),
        ('entityData.set(POSE, frame.encode());', '''SyncMeter.ids.put(getId(),frame.source());
        entityData.set(POSE, frame.encode());'''),
        ('current = frame;', '''current = frame;
                if (level().isClientSide()) SyncMeter.decoded(getId(),level().getGameTime(),entityData.get(POSE));'''),
    ])
    (run / 'SyncMeter.java').write_bytes((BASE / 'SyncMeter.java.inc').read_bytes())
    driver = (BASE / 'Driver.java.inc').read_text()
    # 客户端只需就绪信号和解码记录，不截图或操控角色。
    (run / 'Driver.java').write_text(driver[:driver.index('/**')] + driver[driver.index('@EventBusSubscriber'):driver.index('    static final java.io.PrintWriter')] + '''
    static boolean ready;
    @SubscribeEvent
    public static void tick(ClientTickEvent.Pre event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready && mc.player != null && mc.level != null && mc.player.tickCount >= 30) {
            Files.writeString(Path.of("ready"),mc.player.getScoreboardName());
            ready = true;
        }
    }
}
''')
    classes = run / 'load-classes'
    cp = (run / 'client1/legacy.txt').read_text().splitlines()
    files = [run / (name + '.java') for name in ['ServerLoad', 'RagdollPhysicsWorld', 'RagdollCorpseEntity', 'SyncMeter', 'Driver']]
    cmd = ['javac', '-J-XX:-UsePerfData', f'-J-Djava.io.tmpdir={run}', '-proc:none', '-cp', ':'.join([str(classes), *cp]), '-d', classes, *files]
    with (run / 'sync-compile.log').open('w') as log:
        result = subprocess.run(cmd, stdout=log, stderr=subprocess.STDOUT)
    (run / 'sync-compile.exit').write_text(f'{result.returncode}\n')
    result.check_returncode()


def launch(run, restricted=False):
    (run / 'hosts').write_text('127.0.0.1 localhost\n')
    for side in ('server', 'client1', 'client2'):
        args = run / side / 'launch.args'
        text = args.read_text()
        if side.startswith('client') and '--gameDir\n.\n' not in text:
            raise ValueError('客户端目录不是独立工作目录。')
        proxy = '' if restricted else ('-Dhttp.proxyHost=127.0.0.1\n-Dhttp.proxyPort=0\n'
                                       '-Dhttps.proxyHost=127.0.0.1\n-Dhttps.proxyPort=0\n')
        args.write_text(f'-Djdk.net.hosts.file={run}/hosts\n' + proxy + text)
    source = BASE / 'launch.sh'
    script = run / 'sync-launch.sh'
    tail = source.read_text().split('start client1 1;', 1)[1]
    change(source, script, [
        ('for p in "${pids[@]}"; do kill "$p" 2>/dev/null || :; done;', '''for p in "${pids[@]}"; do kill "$p" 2>/dev/null || :; done;
 for i in "${!pids[@]}"; do
   rc=0; wait "${pids[$i]}" || rc=$?; echo "$i ${pids[$i]} $rc" >> exits;
 done;'''),
        ('kill "$pid" 2>/dev/null || :; wait || :;', 'kill "$pid" 2>/dev/null || :; rc=0; wait "$pid" || rc=$?; echo "Xvfb $pid $rc" >> exits;'),
        ('start client1 1;' + tail, '''start client1 1
for i in {1..880}; do
 if [[ -f server/done ]]; then
   rc=0; wait "${pids[0]}" || rc=$?; echo "0 ${pids[0]} $rc" >> exits; unset 'pids[0]'; exit "$rc"
 fi
 for p in "${pids[@]}"; do kill -0 "$p" || exit 1; done
 if [[ -f server/second && ${#pids[@]} == 2 ]]; then start client2 2; fi
 sleep 1
done
exit 1
'''),
    ])
    with socket.socket() as probe:
        probe.bind(('127.0.0.1', 25586))
    result = subprocess.run(['bash', script, run])
    (run / 'sync-launch.exit').write_text(f'{result.returncode}\n')
    result.check_returncode()
    if not (run / 'server/done').exists():
        raise RuntimeError(f'专服未完成采样：{run}')


if __name__ == '__main__':
    options = arguments()
    run = prepare(options.engine)
    instrument(run)
    launch(run)
    validate(run, options, scenes())
    validate_sync(run)
