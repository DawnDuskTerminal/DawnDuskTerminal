"""使用本次 check.sh 产物，在独立回环专服上复测指定引擎。"""
import argparse
import csv
from pathlib import Path
import os
import shutil
import subprocess
import sys

BASE = Path(__file__).resolve().parent
ROOT = BASE.parents[1]
SRC = ROOT / 'src/main/java/com/dawnduskterminal/modules/creature'


def arguments(argv=None):
    parser = argparse.ArgumentParser(allow_abbrev=False)
    parser.add_argument('--engine', choices=('jolt', 'rapier', 'frostfleee'), default='jolt')
    parser.add_argument('--side', choices=('server',), default='server')
    return parser.parse_args(argv)


def validate(run, options, scenes):
    server = run / 'server'
    if (server / 'done').read_text().strip() != 'ok':
        raise ValueError(f'专服未完成采样：{server}')
    with (server / 'ticks.csv').open() as stream:
        rows = csv.DictReader(stream)
        for scene, players in scenes:
            steps = frames = 0
            for age in range(-80, 140):
                row = next(rows, None)
                if not row or (row['scene'], row['age'], row['players'], row['seen'], row['engine'], row['side']) != (
                        scene, str(age), str(players), scene[-1], options.engine, options.side):
                    raise ValueError(f'场景、人数、后端或计算端不符：{scene} {age}')
                n, ns = int(row['solverSteps']), int(row['solverNs'])
                if int(row['tickNs']) <= 0 or n < 0 or ns < 0 or bool(n) != bool(ns):
                    raise ValueError(f'计时无效：{scene} {age}')
                if 0 <= age < 80:
                    steps += n
                    frames += int(row['frames'])
            if scene.startswith(('active', 'dense')) and (steps <= 0 or frames <= 0):
                raise ValueError(f'活动窗口缺少求解或发布记录：{scene}')
        if rows.line_num == 0 or next(rows, None) is not None:
            raise ValueError('采样记录为空或超出预定场景。')


def instrument(run, engine='jolt'):
    files = []

    def copy(name, edits):
        source = SRC / name
        text = source.read_text()
        for marker, new in edits:
            if text.count(marker) != 1:
                raise ValueError(f'{source}: 找不到唯一观测点：{marker}')
            text = text.replace(marker, new)
        dest = run / source.name
        dest.write_text(text)
        files.append(dest)

    # 两个类加载器只通过现有共享接口传递计时与接触事件。
    copy('entity/RagdollSolver.java', [('    Rig create(', '''    final class Meter {
        public static int enter(int kind) { return ServerLoad.enter(kind); }
        public static void hit(Rig a, Rig b) { ServerLoad.hit(a, b); }
        public static void applied(Rig rig) { ServerLoad.applied(rig); }
        public static void update(int n) { ServerLoad.steps++; ServerLoad.collisions += n; }
    }
    Rig create(''')])
    copy('jolt/isolated/JoltRig.java', [('point.zz());', 'point.zz()); RagdollSolver.Meter.applied(this);')])
    copy('jolt/isolated/JoltWorld.java', [
        ('    JoltWorld(Runnable release)', '''    private final Map<Long, Rig> observed = new HashMap<>();
    private final class Contacts extends com.github.stephengold.joltjni.CustomContactListener {
        @Override public void onContactAdded(long a, long b, long manifold, long settings) {
            int prev = Meter.enter(5);
            Meter.hit(observed.get(a), observed.get(b));
            Meter.enter(prev);
        }
        @Override public void onContactPersisted(long a, long b, long manifold, long settings) {
            onContactAdded(a, b, manifold, settings);
        }
    }
    private void flushTerrain() {
        int prev = Meter.enter(1);
        blocks.flush();
        Meter.enter(prev);
    }
    JoltWorld(Runnable release)'''),
        ('system = own(new PhysicsSystem());', 'var listener = own(new Contacts()); system = own(new PhysicsSystem());'),
        ('system.setGravity(', 'system.setContactListener(listener); system.setGravity('),
        ('if (part != null) parts.put(id, part);', 'if (part != null) { parts.put(id, part); observed.put(body.va(),part.rig()); }'),
        ('parts.remove(id);', 'observed.remove(body.va()); parts.remove(id);'),
        ('blocks.flush();\n        // Jolt', 'flushTerrain();\n        // Jolt'),
        ('blocks.flush();\n        hits.reset();', 'flushTerrain();\n        hits.reset();'),
        ('int error = system.update(', 'Meter.update(collisionSteps); int previous = Meter.enter(3); int error = system.update('),
        ('collisionSteps, allocator, jobs);', 'collisionSteps, allocator, jobs); Meter.enter(previous);'),
    ])
    copy('entity/RagdollPhysicsWorld.java', [
        ('    private void tick() {', '''    static void snapshot(ServerLevel level) {
        var scene = WORLDS.get(level);
        if (scene == null) return;
        for (var doll : scene.corpses) {
            if (doll.skeleton != RagdollSkeleton.FOREST_RANGER || doll.rig == null || scene.backend != ServerLoad.requested)
                throw new IllegalStateException("骨架或后端不符。");
            ServerLoad.sample(doll.sourceId, doll.rig, doll.position(doll.skeleton.root()), doll.isSleeping());
        }
    }
    private void tick() {'''),
        ('        updateTerrain();', '        ServerLoad.enter(1); updateTerrain(); ServerLoad.enter(0);'),
        ('        collectLoads();', '        ServerLoad.enter(2); collectLoads();'),
        ('        collectMoves();', '        collectMoves(); ServerLoad.moves=moves.size(); ServerLoad.enter(0);'),
        ('if (contact.rig() == doll.rig) pushMob(mob, contact.normal(), contact.velocity());',
         'if (contact.rig() == doll.rig) { ServerLoad.target=ServerLoad.slots.get(doll.rig); pushMob(mob, contact.normal(), contact.velocity()); }'),
        ('mobPushes.put(mob, normal.scale(response));',
         '{ ServerLoad.strongest.put(mob.getId(),ServerLoad.target); mobPushes.put(mob, normal.scale(response)); }'),
        ('            mob.push(impulse);',
         '            mob.push(impulse); ServerLoad.replies.add(((long)mob.getId()<<3) | ServerLoad.strongest.get(mob.getId()));'),
        ('int steps = grips.isEmpty()', 'ServerLoad.enter(2); int steps = grips.isEmpty()'),
        ('? 0 : SUBSTEPS;', '? 0 : SUBSTEPS; ServerLoad.enter(0);'),
        ('            corpses.add(doll);\n            DeathMotionPayload', '''            corpses.add(doll);
            ServerLoad.register(doll.sourceId, doll.rig, solver, backend);
            DeathMotionPayload'''),
        ('            if (!moves.isEmpty()) pushContacts(i, false);', '''            int previous = ServerLoad.enter(2);
            try {
                if (!moves.isEmpty()) pushContacts(i, false);'''),
        ('contact.rig().load(contact, mass * 9.81);', 'ServerLoad.actor = actor.getId(); contact.rig().load(contact, mass * 9.81); ServerLoad.load(contact.rig());'),
        ('for (Doll doll : corpses) if (!doll.isSleeping()) doll.sleepPosePublished = false;',
         'ServerLoad.enter(previous); for (Doll doll : corpses) if (!doll.isSleeping()) doll.sleepPosePublished = false;'),
        # solverNs 包含完整步进；接触计时仅覆盖步进前的施力与步进后的回写。
        ('            solver.step();', '''                long solverStart = System.nanoTime();
                solver.step();
                ServerLoad.solverNs += System.nanoTime() - solverStart;
                ServerLoad.solverSteps++;
                ServerLoad.enter(2);'''),
        ('        }\n        if (steps > 0) pushMobs();', '''            } finally {
                ServerLoad.enter(previous);
            }
        }
        if (steps > 0) { ServerLoad.enter(2); pushMobs(); ServerLoad.enter(0); }'''),
        ('record Push(RagdollSolver.Contact contact, double speed)', 'record Push(RagdollSolver.Contact contact, double speed, int actor)'),
        ('for (var contact : solver.contacts(swept)) {', 'for (var contact : solver.contacts(swept)) { ServerLoad.candidates++;'),
        ('new Push(contact, Math.min(speed, MAX_PUSH_SPEED))', 'new Push(contact, Math.min(speed, MAX_PUSH_SPEED), move.actorId)'),
        ('for (Push push : group) push.contact.rig().push(push.contact, push.speed, share);',
         'for (Push push : group) { ServerLoad.actor=push.actor; push.contact.rig().push(push.contact, push.speed, share); }'),
        ('        void publish() {', '''        void publish() {
            int prev = ServerLoad.enter(4);
            try { measuredPublish(); } finally { ServerLoad.enter(prev); }
        }
        void measuredPublish() {'''),
        ('            entity.publish(frame);', '            entity.publish(frame); ServerLoad.frames++;'),
    ])
    dest = run / 'ServerLoad.java'
    template = (BASE / 'ServerLoad.java.inc').read_text()
    marker = 'RagdollBackend.valueOf("JOLT")'
    if template.count(marker) != 1:
        raise ValueError('未找到唯一的后端选择点。')
    dest.write_text(template.replace(marker, f'RagdollBackend.valueOf("{engine.upper()}")'))
    return files + [dest]


def prepare(engine='jolt', restricted=False):
    build = Path(os.environ['CHECK_OUT']).resolve() / 'build'
    command = [sys.executable, '-B', BASE / 'live.py', 'prepare']
    if restricted:
        command.append('--restricted')
    run = Path(subprocess.check_output(command, text=True).strip())
    print(run, flush=True)
    # 仅复用启动参数和资源。另复制未经双客户端探针改写的类，排除逐帧编码和截图开销。
    classes = shutil.copytree(build / 'classes/java/main', run / 'load-classes')
    for side in ('server', 'client1', 'client2'):
        args = run / side / 'launch.args'
        content = args.read_text().replace(str(run / 'classes'), str(classes))
        local = '-Dminecraft.api.session.host=http://127.0.0.1:0\n-Dminecraft.api.services.host=http://127.0.0.1:0\n'
        args.write_text(content if restricted else local + content)
    server = run / 'server'
    with (server / 'server.properties').open('a') as f:
        f.write('level-seed=471203\n')
        f.write('generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},'
                '{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}\n')
    api, = (build / 'resources/main/META-INF/dawnduskterminal/jolt').glob('jolt-jni-Linux64-*[0-9].jar')
    cp = (server / 'legacy.txt').read_text().splitlines() + [str(classes), str(api)]
    cmd = ['javac', '-J-XX:-UsePerfData', f'-J-Djava.io.tmpdir={run}', '-proc:none', '-cp', ':'.join(cp),
           '-d', classes, *instrument(run, engine)]
    with (run / 'load-compile.log').open('w') as log:
        result = subprocess.run(cmd, stdout=log, stderr=subprocess.STDOUT)
    (run / 'load-compile.exit').write_text(f'{result.returncode}\n')
    result.check_returncode()
    return run


def launch(run):
    d = run / 'server'
    with (d / 'console.log').open('w') as log:
        result = subprocess.run(['java', '-XX:ActiveProcessorCount=6', '-Dtester=0', f'-Duser.home={d}', '@launch.args'],
                                env=dict(os.environ, TMPDIR=str(d)), cwd=d, stdout=log, stderr=subprocess.STDOUT,
                                timeout=360)
    (run / 'server.exit').write_text(f'{result.returncode}\n')
    result.check_returncode()
    if not (d / 'done').is_file():
        raise RuntimeError(f'专服未完成采样：{d}')


def scenes():
    for name in ('warm8', 'empty0', 'still8', 'active8', 'dense8', 'still4', 'active4', 'dense4', 'still1', 'active1', 'dense1'):
        yield name, 0


if __name__ == '__main__':
    options = arguments()
    run = prepare(options.engine)
    launch(run)
    validate(run, options, scenes())
