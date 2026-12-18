"""仅在双客户端副本中观测安全试放、模型绘制与原版白烟。"""
from pathlib import Path


SCENES = {
    'jolt': 'com.dawnduskterminal.modules.creature.client.JoltLocalScene',
    'rapier': 'com.dawnduskterminal.modules.creature.client.RapierScene',
    'frostfleee': 'com.dawnduskterminal.modules.creature.client.FrostfleeeScene',
}


def resolve_side(engine, side=None):
    if engine not in SCENES:
        raise ValueError(f'未知求解器：{engine}')
    if side is None:
        return 'server' if engine == 'jolt' else 'client'
    if side not in ('server', 'client'):
        raise ValueError(f'未知求解端：{side}')
    return side


def local_scene(engine, side):
    if resolve_side(engine, side) != 'client':
        raise ValueError('试放和速度观测要求客户端求解。')
    return SCENES[engine]


def check_route(run, engine, side):
    if (run / 'route.txt').read_text() != f'{engine} {side}':
        raise ValueError(f'{run} 的预定求解器或求解端不符。')
    server = run / 'server'
    if (server / 'done').read_text() != 'ok':
        raise ValueError('服务端场景未完成。')
    status = (server / 'status.txt').read_text().splitlines()
    if status[:3] != [f'Ragdoll mode: {side}', f'Selected engine: {engine} (available)',
                     f'Solver for new deaths: {engine}']:
        raise ValueError(status)
    for index in (1, 2):
        client = run / f'client{index}'
        if (client / 'ready').read_text() != f'RagdollTester{index}':
            raise ValueError(f'{client} 观察者身份错误。')
    if side == 'client':
        for folder in (server, run / 'client1', run / 'client2'):
            if (folder / 'frames.tsv').read_bytes():
                raise ValueError(f'{folder} 出现服务端姿态。')


def instrument(root, run, engine, side=None):
    local_scene(engine, side)
    base = root / 'src/main/java/com/dawnduskterminal'
    live = Path(__file__).with_name('PlacementLive.java.inc').read_text()
    (run / 'Live.java').write_text(live.replace('ENGINE_ID', engine).replace('SIDE_ID', resolve_side(engine, side)))
    sources = []

    def probe(path, *changes):
        source = base / path
        target = run / source.name
        text = source.read_text()
        for marker, replacement in changes:
            if text.count(marker) != 1:
                raise ValueError(f'{path}: 找不到唯一观测点：{marker}')
            text = text.replace(marker, replacement)
        target.write_text(text.replace('Live.record(', 'com.dawnduskterminal.modules.creature.entity.Live.record('))
        if source != target:
            sources.append(target)

    probe(run / 'Driver.java',
          ('frame++;', 'frame = Live.frame++;'),
          ('if (remaining > 0) {', 'if (frame <= Live.captureUntil) {'),
          ('ready = true;', 'mc.options.hideGui = true; ready = true;'))
    probe('modules/creature/client/LocalPlacement.java',
          ('static final class Occupied extends RuntimeException {}', '''private String obstruction = "self";
    static final class Occupied extends RuntimeException {
        Occupied(String reason) { super(reason); }
    }'''),
          ('throw new Occupied();', 'throw new Occupied(obstruction);'),
          ('test.setB(other);', 'obstruction = "body"; test.setB(other);'),
          ('test.setB(block.minX,', 'obstruction = "terrain"; test.setB(block.minX,'),
          ('test.setB(parts[i]);', 'obstruction = "self"; test.setB(parts[i]);'))
    probe('modules/creature/client/DeathRagdoll.java',
          ('bodies.put(mob, body);', '''bodies.put(mob, body);
                Live.record(mob, "accepted", backend.id()+"\\t"+world.getClass().getName()+"\\t"+origin);'''),
          ('catch (LocalPlacement.Occupied rejected) {', '''catch (LocalPlacement.Occupied rejected) {
                Live.record(mob, rejected.getMessage(), backend.id()+"\\t"+world.getClass().getName()+"\\t"+origin);'''))
    probe('client/animation/YsmEntityRenderer.java',
          ('// 模型渲染已施加缩放', '''if (entity.deathTime > 0 || entity.isRemoved())
                Live.record(entity, DeathRagdoll.active(entity) ? "local" : "original", Integer.toString(entity.deathTime));
            // 模型渲染已施加缩放'''))
    probe('mixin/RagdollPoofMixin.java',
          ('    @Inject(method = "makePoofParticles",', '''    @Inject(method = "makePoofParticles", at = @At("TAIL"))
    private void ddt$observeVanillaPoof(CallbackInfo ci) {
        if ((Object) this instanceof Mob mob) Live.record(mob, "poof", Integer.toString(mob.deathTime));
    }

    @Inject(method = "makePoofParticles",'''))
    return sources


def check(run, engine, side=None):
    def require(ok, message):
        if not ok:
            raise ValueError(message)

    def rows(side):
        return [line.split('\t') for line in (side / 'placement.tsv').read_text().splitlines()]

    scene = local_scene(engine, side)
    check_route(run, engine, 'client')
    server = run / 'server'
    deaths = rows(server)
    require([r[3] for r in deaths] == ['control', 'repeat', 'closed'] and
            len({r[2] for r in deaths}) == 3 and deaths[0][4] == deaths[1][4] != deaths[2][4], str(deaths))
    for index in (1, 2):
        side = run / f'client{index}'
        events = rows(side)
        attempts = [r for r in events if r[3] not in ('local', 'original', 'poof')]
        expected = [[d[2], result, engine, scene, d[4]] for d, result in zip(deaths, ('accepted', 'body', 'terrain'))]
        require([r[2:] for r in attempts] == expected, f'{side} 试放结果不符：{attempts}')

        def frames(source, kind):
            return [int(r[0]) for r in events if r[2] == source and r[3] == kind]

        def screenshot(frame):
            path = side / f'frame-{frame}.png'
            require(path.stat().st_size > 0, str(path))
            return path.name

        control = deaths[0][2]
        local = frames(control, 'local')
        # 生命值同步可能早于死亡通知，故从成功试放的帧开始检查。
        accepted = int(attempts[0][0])
        require(local and accepted <= local[0] < int(attempts[1][0]) and not frames(control, 'poof')
                and not any(f >= accepted for f in frames(control, 'original')), f'{side} 正对照未接管原死亡表现。')
        print(side.name, engine, 'control', control, screenshot(local[0]))
        for attempt in attempts[1:]:
            source, cause = attempt[2:4]
            poof = frames(source, 'poof')
            require(len(poof) == 1 and not frames(source, 'local'), f'{side} {source} 原死亡表现或白烟异常。')
            original = [f for f in frames(source, 'original') if int(attempt[0]) <= f < poof[0] and f in local]
            after = [f for f in local if poof[0] + 2 <= f <= poof[0] + 12]
            require(original and after, f'{side} {source} 缺少死亡模型或既有遗体。')
            print(side.name, engine, cause, source, screenshot(original[len(original) // 2]), screenshot(after[0]))


if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser()
    parser.add_argument('run', type=Path)
    parser.add_argument('engine', choices=SCENES)
    parser.add_argument('--side', choices=('server', 'client'))
    check(**vars(parser.parse_args()))
