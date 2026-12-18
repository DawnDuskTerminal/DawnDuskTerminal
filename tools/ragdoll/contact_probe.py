"""只向 live.py 新建的编译副本添加观测点。"""
from pathlib import Path


def instrument(root, run):
    src = root / 'src/main/java/com/dawnduskterminal/modules/creature'
    base = Path(__file__).resolve().parent
    (run / 'Live.java').write_text((base / 'ContactLive.java.inc').read_text())
    sources = []

    def probe(name, *changes):
        path = src / name
        target = run / path.name
        text = path.read_text()
        for marker, replacement in changes:
            if text.count(marker) != 1:
                raise ValueError(f'{path}: 找不到唯一观测点：{marker}')
            text = text.replace(marker, replacement)
        target.write_text(text)
        if target != path:
            sources.append(target)

    probe(run / 'Driver.java', (
        'long time = mc.level.getGameTime();', '''long time = mc.level.getGameTime();
        boolean go = !player.isSpectator() && Files.exists(Path.of("../server/go"));
        mc.options.keyUp.setDown(go);
        events.println("tick,"+time+","+go+","+Live.vec(player.position())+","+Live.vec(player.getDeltaMovement()));'''))
    probe('entity/RagdollPhysicsWorld.java', (
        'static boolean hasCorpses(Level level)', '''static Vec3 real(RagdollCorpseEntity entity) {
        var doll = findDoll(entity);
        return doll.rig.position(doll.skeleton.root());
    }
    static boolean hasCorpses(Level level)'''), (
        'PlannedMove existing = scene.planned.get(actor);', '''PlannedMove existing = scene.planned.get(actor);
        Live.print("plan",actor.getId(),movement,actor.position(),now,type);'''), (
        'addMove(actor, path.box, path.delta);', '''Live.print("merge",actor.getId(),path.delta,path.tick,path.playerPacket);
            addMove(actor, path.box, path.delta);'''), (
        'moves.add(new PlayerMove(actor.getId(), box, delta));', '''Live.print("motion",actor.getId(),delta);
                moves.add(new PlayerMove(actor.getId(), box, delta));'''), (
        'record Push(RagdollSolver.Contact contact, double speed)',
        'record Push(RagdollSolver.Contact contact, double speed, int actor)'), (
        '.add(new Push(contact, Math.min(speed, MAX_PUSH_SPEED)));', '''.add(new Push(contact, Math.min(speed, MAX_PUSH_SPEED),move.actorId));
                Live.print("hit",move.actorId,step,contact.part(),contact.point(),contact.velocity(),speed);'''), (
        'for (Push push : group) push.contact.rig().push(push.contact, push.speed, share);', '''for (Push push : group) {
                Live.actor=push.actor; Live.sub=step;
                Live.print("share",Live.actor,step,push.contact.part(),push.speed,share);
                push.contact.rig().push(push.contact, push.speed, share);
            }'''), (
        'contact.rig().load(contact, mass * 9.81);', '''Live.print("load",actor.getId(),contact.part(),contact.point(),mass);
                    contact.rig().load(contact, mass * 9.81);'''), (
        'mob.push(impulse);', '''var before=mob.getDeltaMovement(); mob.push(impulse);
            Live.print("reply",mob.getId(),before,impulse,mob.getDeltaMovement(),mob.hurtMarked);'''))
    probe('network/RagdollPushPayload.java', (
        'context.player().push(payload.x, 0, payload.z);', '''var a=context.player(); var before=a.getDeltaMovement();
        context.player().push(payload.x, 0, payload.z);
        System.out.println("ADD_RESPONSE "+a.level().getGameTime()+" "+before+" "+payload+" "+a.getDeltaMovement());'''))
    # 通过现有共享接口传递测量结果，保持 Jolt 类加载边界不变。
    probe('entity/RagdollSolver.java', (
        '    Rig create(', '''    static void applied(int part, Vec3 point, Vec3 impulse, Vec3 measured) {Live.applied(part,point,impulse,measured);}
    Rig create('''))
    probe('jolt/isolated/JoltRig.java', (
        'var point = world.localPosition(contact.point());', '''var before=JoltWorld.vector(body.getLinearVelocity());
        var point = world.localPosition(contact.point());'''), (
        'point.zz());', '''point.zz());
        RagdollSolver.applied(contact.part(),contact.point(),impulse,
            JoltWorld.vector(body.getLinearVelocity()).subtract(before).scale(partMass));'''))
    return sources
