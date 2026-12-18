"""在试放副本中记录死亡前后的速度、实际载荷与每段初速度。"""
from pathlib import Path
from uuid import UUID

import placement


def instrument(root, run, engine, side=None):
    sources = placement.instrument(root, run, engine, side)
    live = 'com.dawnduskterminal.modules.creature.entity.Live'

    def change(name, marker, replacement):
        dest = run / Path(name).name
        src = dest
        if not dest.exists():
            src = root / 'src/main/java/com/dawnduskterminal/modules/creature' / name
            sources.append(dest)
        text = src.read_text()
        if text.count(marker) != 1:
            raise ValueError(f'{name} 缺少唯一观测点：{marker}')
        dest.write_text(text.replace(marker, replacement.replace('Live.', live + '.')))

    change('Live.java', '    static Mob ranger;', '''    static Mob ranger;
    static final PrintWriter motion = log("motion.tsv");
    public static java.util.UUID source;
    public static void speed(java.util.UUID uuid, String stage, Object value) {
        motion.println(uuid+"\\t"+stage+"\\t"+value);
    }''')
    change('Live.java', 'age == 0 || age == 17 || age == 60', 'age == 0 || age == 60')
    change('Live.java', 'age == 15 || age == 20 || age == 75', 'age == 15 || age == 75')
    change('Live.java', 'age == 15 ? "control" : age == 20 ? "repeat" : "closed"',
           'age == 15 ? "push" : "knockback"')
    change('Live.java', 'age == 60 ? 2.5 : -1.5, Y + .05', '-1.5, age == 60 ? Y + 5.0 : Y + .05')
    change('Live.java', 'ranger.setInvulnerable(false);', '''ranger.setInvulnerable(false);
            if (age == 15) ranger.push(.25, 0, 0);
            else ranger.setNoAi(false);''')
    failed = 'throw new IllegalStateException("森林游侠未死亡。");'
    change('Live.java', failed, failed + '''
            Live.speed(ranger.getUUID(), "hurt", ranger.getDeltaMovement());
            if (age == 75) ranger.knockback(.25, -1, 0);
            Live.speed(ranger.getUUID(), age == 15 ? "push" : "knockback", ranger.getDeltaMovement());''')
    change('network/RagdollClients.java',
           'PacketDistributor.sendToPlayer(player, DeathMotionPayload.from(source, decision, session.id, ticket));',
           '''var observed = DeathMotionPayload.from(source, decision, session.id, ticket);
            PacketDistributor.sendToPlayer(player, observed);
            Live.speed(observed.uuid(), player.getScoreboardName(), observed.velocity());''')
    change('network/DeathMotionPayload.java', 'DeathRagdoll.start(mob, p);',
           '''Live.speed(p.uuid(), "received", p.velocity());
            DeathRagdoll.start(mob, p);''')
    create = 'DeathRagdoll body = create(world, mob, origin, velocity);'
    change('DeathRagdoll.java', create, 'Live.source = mob.getUUID();\n                ' + create)
    spin = 'b.spin.set(away.z * spin, 0, -away.x * spin);'
    change('client/RagdollRig.java', spin, '''Live.speed(Live.source, "part:"+b.index,
                    new Vec3(b.velocity.x, b.velocity.y, b.velocity.z));
            ''' + spin)
    return sources


def check(run, engine, side=None):
    scene = placement.local_scene(engine, side)
    placement.check_route(run, engine, 'client')

    def rows(side, name='motion'):
        return [line.split('\t') for line in (side / (name + '.tsv')).read_text().splitlines()]

    server = run / 'server'
    deaths = rows(server, 'placement')
    ids = [str(UUID(d[2])) for d in deaths]
    if [d[3] for d in deaths] != ['push', 'knockback'] or len(set(ids)) != 2:
        raise ValueError(f'死亡记录不符：{deaths}')
    zero, raw = '(0.0, 0.0, 0.0)', '(0.25, 0.0, 0.0)'
    cases = [(zero, zero), (raw, '(5.0, 0.0, 0.0)')]
    expected = []
    for source, kind, hurt, (sent, _) in zip(ids, ['push', 'knockback'], [raw, zero], cases):
        expected.extend([[source, 'hurt', hurt], [source, kind, raw]])
        expected.extend([source, f'RagdollTester{i}', sent] for i in (1, 2))
    if sorted(rows(server)) != sorted(expected):
        raise ValueError(f'{server} 的受伤、击退或发送记录不符。')
    clients = {}
    for index in (1, 2):
        side = run / f'client{index}'
        attempts = [r[2:] for r in rows(side, 'placement') if r[3] not in ('local', 'original', 'poof')]
        if attempts != [[source, 'accepted', engine, scene, d[4]] for source, d in zip(ids, deaths)]:
            raise ValueError(f'{side} 场景不符：{attempts}')
        log = rows(side)
        if len(log) != 22:
            raise ValueError(f'{side} 速度记录数不符。')
        clients[side] = log
    for source, death, (sent, initial) in zip(ids, deaths, cases):
        for side, log in clients.items():
            values = [r[1:] for r in log if r[0] == source]
            parts = [[f'part:{i}', initial] for i in range(10)]
            if values[:1] != [['received', sent]] or sorted(values[1:]) != parts:
                raise ValueError(f'{side} {source} 接收值或分段不符：{values}')
            print(engine, side.name, source, death[3], 'raw', raw, 'sent/received', sent, 'parts', 10, initial)
