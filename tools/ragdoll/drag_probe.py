"""为独立副本记录拖动冲量、客户端指令和实际模型提交。"""
from pathlib import Path


def instrument(root, run):
    base = root / 'src/main/java/com/dawnduskterminal/modules/creature'
    (run / 'Live.java').write_text(Path(__file__).with_name('DragLive.java.inc').read_text())
    sources = []

    def probe(name, *changes):
        path = base / name
        target = run / path.name
        text = path.read_text()
        for marker, replacement in changes:
            if text.count(marker) != 1:
                raise ValueError(f'{path}: 找不到唯一观测点：{marker}')
            text = text.replace(marker, replacement)
        target.write_text(text)
        if target != path:
            sources.append(target)

    probe(run / 'Driver.java', ('static boolean ready;', 'static boolean ready, sent;'),
          ('long time = mc.level.getGameTime();', '''long time = mc.level.getGameTime();
        mc.options.hideGui = true;
        if (!sent && Files.exists(Path.of("../server/start"))) {
            try {
                var id = Files.readString(Path.of("../server/start"));
                if (id.length() != 36) return;
                RagdollCorpseEntity hit = null;
                for (var entity : mc.level.entitiesForRendering()) {
                    if (entity instanceof RagdollCorpseEntity corpse && corpse.getUUID().toString().equals(id)) {
                        hit = corpse;
                        break;
                    }
                }
                if (hit == null) return;
                mc.gameMode.interact(player, hit, net.minecraft.world.InteractionHand.MAIN_HAND);
                Live.trace.println(time+"\\tsent\\t"+id);
                sent = true;
            } catch (Exception error) { throw new RuntimeException(error); }
        }'''), ('if (remaining > 0) {', 'if (remaining > 0 || frame % 10 == 0) {'))
    probe('entity/RagdollPhysicsWorld.java', ('static boolean hasCorpses(Level level)', '''static int gripCount(Level level) {
        return WORLDS.containsKey(level) ? WORLDS.get(level).grips.size() : 0;
    }
    static boolean hasCorpses(Level level)'''),
          ('            rig.addVelocity(grip.part, delta, Vec3.ZERO);', '''            Live.trace.println(Live.age+"\\trequest\\t"+grip.doll.sourceId+"\\t"+grip.part+"\\t"+points.size()+"\\t"+center+"\\t"+delta);
            rig.addVelocity(grip.part, delta, Vec3.ZERO);'''))
    probe('entity/RagdollSolver.java', ('    Rig create(', '''    static void measured(int index, double impulse, double speed, double error) {
        Live.trace.println(Live.age+"\\timpulse\\t"+index+"\\t"+impulse+"\\t"+speed+"\\t"+error);
    }
    Rig create('''))
    probe('entity/FrostfleeeSolver.java',
          ('            addVelocity(index, delta, Vec3.ZERO);', '''var prior = new Vec3(b.vx, b.vy, b.vz);
            addVelocity(index, delta, Vec3.ZERO);
            var measured = new Vec3(b.vx, b.vy, b.vz).subtract(prior);
            RagdollSolver.measured(index, delta.length() * b.mass, measured.length(),
                    measured.scale(b.mass).distanceTo(delta.scale(b.mass)));'''))
    probe('client/HumanoidLimbVertices.java', ('            parent.addVertex(', '''            if (!position.isFinite() || !normal.isFinite() || !Float.isFinite(s) || !Float.isFinite(t)) throw new AssertionError("nonfinite limb");
            com.dawnduskterminal.modules.creature.entity.Live.vertices++;
            parent.addVertex('''))
    probe('client/LivingArmorCorpseRenderer.java',
          ('var appearance = HumanoidAppearance.decode(pose.appearance());', '''Live.vertices = 0;
        var appearance = HumanoidAppearance.decode(pose.appearance());'''),
          ('package com.dawnduskterminal.modules.creature.client;', '''package com.dawnduskterminal.modules.creature.client;
import com.dawnduskterminal.modules.creature.entity.Live;'''),
          ('DeathRagdoll.hasServerCorpse(mob)) {\n            event.setCanceled(true);', '''DeathRagdoll.hasServerCorpse(mob)) {
            event.setCanceled(true);
            Live.trace.println(mob.level().getGameTime()+"\\tcancel\\t"+mob.getUUID());'''),
          ('renderHeldItem(entity, pose, stack, buffers, light, entity.offhandItem(), main.getOpposite());', '''renderHeldItem(entity, pose, stack, buffers, light, entity.offhandItem(), main.getOpposite());
        Live.trace.println(entity.level().getGameTime()+"\\tdraw\\t"+pose.source()+"\\t"+appearance+"\\t"+main.name()+"\\t"+entity.mainHandItem()+"\\t"+entity.armor(EquipmentSlot.HEAD)+"\\t"+pose.root()+"\\t"+pose.still()+"\\t"+Live.vertices+"\\t"+Live.encode(pose));'''))
    return sources
