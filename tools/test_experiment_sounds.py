"""使用最小客户端替身验证 055、095 与飞轮的声音生命周期，无须启动游戏。"""

from pathlib import Path
import subprocess
import tempfile


EXPERIMENT = Path(__file__).resolve().parents[1] / 'src/main/java/com/dawnduskterminal/modules/experiment'
STUBS = {
    'com.dawnduskterminal.DawnDuskTerminal': 'class DawnDuskTerminal { public static final String MOD_ID="test"; }',
    'com.dawnduskterminal.modules.experiment.e055.network.Experiment055SoundPayload': '''class Experiment055SoundPayload {
        public static final int MODE_CHARGE=0, MODE_FULL=1, MODE_GEIGER=2;
    }''',
    'com.dawnduskterminal.registry.SoundRegistry': '''enum SoundRegistry {
        EXPERIMENT_055_CHARGE, EXPERIMENT_055_GEIGER, EXPERIMENT_055_FULL, EXPOWHEEL_RING, EXPOWHEEL_AMBIENT;
        final SoundEvent event = new SoundEvent();
        public SoundEvent get() { return event; }
        public static SoundEvent requiemTrack(int track) { return new SoundEvent(); }
    }''',
    'net.minecraft.sounds.SoundEvent': 'class SoundEvent {}',
    'net.minecraft.sounds.SoundSource': 'enum SoundSource { PLAYERS, RECORDS }',
    'net.minecraft.world.entity.Entity': '''class Entity {
        public net.minecraft.client.multiplayer.ClientLevel level() { return null; }
        public double getY(double offset) { return offset; }
        public boolean removed;
        public int distance;
        public boolean isRemoved() { return removed; }
        public int getId() { return 7; }
        public double distanceToSqr(Entity other) { return other.distance * other.distance; }
        public int getX(){ return 0; } public int getY(){ return 0; } public int getZ(){ return 0; }
    }''',
    'net.minecraft.client.multiplayer.ClientLevel': '''class ClientLevel {
        public boolean isClientSide = true;
        public boolean isClientSide() { return isClientSide; }
        public Entity caster = new Entity();
        public Entity getEntity(int id) { return caster; }
    }''',
    'net.minecraft.world.entity.player.Player': '''class Player extends Entity {
        public double distanceToSqr(double x, double y, double z) { return 0; }
    }''',
    'net.minecraft.util.Mth': 'class Mth { public static double clamp(double x, double a, double b) { return x; } }',
    'net.minecraft.client.resources.sounds.SoundInstance': '''interface SoundInstance {
        enum Attenuation { NONE }
        static int createUnseededRandom(){return 0;}
    }''',
    'net.minecraft.client.resources.sounds.SimpleSoundInstance': 'class SimpleSoundInstance { public SimpleSoundInstance(Object... args) {} }',
    'net.minecraft.client.resources.sounds.EntityBoundSoundInstance': '''class EntityBoundSoundInstance {
        protected boolean looping;
        protected double x, y, z;
        protected SoundInstance.Attenuation attenuation;
        public boolean canPlaySound() { return true; }
        public float getVolume() { return 1; }
        private boolean stopped;
        private final Entity caster;
        public EntityBoundSoundInstance(SoundEvent e, SoundSource s, float v, float p, Entity caster, int id) { this.caster=caster; }
        public void tick() { if (caster.isRemoved()) stop(); }
        protected void stop() { stopped=true; }
        public boolean isStopped() { return stopped; }
    }''',
    'net.minecraft.client.Minecraft': '''class Minecraft {
        static final Minecraft INSTANCE = new Minecraft();
        public static Minecraft getInstance() { return INSTANCE; }
        public net.minecraft.world.entity.player.Player player = new net.minecraft.world.entity.player.Player();
        public net.minecraft.client.multiplayer.ClientLevel level = new net.minecraft.client.multiplayer.ClientLevel();
        public Minecraft getSoundManager() { return this; }
        public boolean paused;
        public boolean isPaused() { return paused; }
        public final java.util.Set<EntityBoundSoundInstance> channels = new java.util.HashSet<>();
        public boolean isActive(EntityBoundSoundInstance sound) { return channels.contains(sound); }
        public final java.util.List<EntityBoundSoundInstance> queue = new java.util.ArrayList<>();
        public void queueTickingSound(EntityBoundSoundInstance sound) { queue.add(sound); }
        public void play(SimpleSoundInstance sound) {}
        // 静音时引擎拒绝播放，实例不会收到 tick。
        public final java.util.List<EntityBoundSoundInstance> attempted = new java.util.ArrayList<>();
        public void play(EntityBoundSoundInstance sound) { attempted.add(sound); }
        public final java.util.List<EntityBoundSoundInstance> stopped = new java.util.ArrayList<>();
        public void stop(EntityBoundSoundInstance sound) { stopped.add(sound); }
    }''',
    'com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity': '''class ExpowheelEntity extends Entity {
        private final net.minecraft.client.multiplayer.ClientLevel level;
        public static final int LIFETIME_TICKS = 200;
        public ExpowheelEntity(net.minecraft.client.multiplayer.ClientLevel level) { this.level = level; }
        public net.minecraft.client.multiplayer.ClientLevel level() { return level; }
    }''',
    'com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity': '''class ExpowheelRingEntity extends Entity {
        public boolean ready, started, continuous = true;
        public boolean beginSound() { if (!ready || started) return false; return started = true; }
        public boolean continuous() { return continuous; }
        public Entity getOwner() { return net.minecraft.client.Minecraft.getInstance().player; }
        public net.minecraft.client.multiplayer.ClientLevel level() { return net.minecraft.client.Minecraft.getInstance().level; }
    }''',
    'net.neoforged.neoforge.event.tick.EntityTickEvent': '''class EntityTickEvent {
        public record Post(Entity getEntity) {}
    }''',
    'net.neoforged.neoforge.event.entity.EntityJoinLevelEvent': '''record EntityJoinLevelEvent(
        Entity getEntity, net.minecraft.client.multiplayer.ClientLevel getLevel) {}''',
    'net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent': '''record EntityLeaveLevelEvent(
        Entity getEntity, net.minecraft.client.multiplayer.ClientLevel getLevel) {}''',
    'net.neoforged.neoforge.event.level.LevelEvent': '''class LevelEvent {
        public record Unload(net.minecraft.client.multiplayer.ClientLevel getLevel) {}
    }''',
    'org.jetbrains.annotations.Nullable': '@interface Nullable {}',
    'net.neoforged.api.distmarker.Dist': 'enum Dist { CLIENT }',
    'net.neoforged.bus.api.SubscribeEvent': '@interface SubscribeEvent {}',
    'net.neoforged.fml.common.EventBusSubscriber': '@interface EventBusSubscriber { String modid(); net.neoforged.api.distmarker.Dist value(); }',
    'net.neoforged.neoforge.client.event.ClientTickEvent': 'class ClientTickEvent { public static class Post {} }',
}

CHECK = '''
import com.dawnduskterminal.modules.experiment.client.ExpowheelSounds;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import com.dawnduskterminal.modules.experiment.e055.client.*;
import com.dawnduskterminal.modules.experiment.e095.client.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import java.util.Map;

class Check {
    public static void main(String[] args) throws Exception {
        var mc = Minecraft.getInstance();
        var caster = mc.level.caster;
        Experiment055Sounds.handle(7, 0);
        for (int i=0; i<98; i++) mc.queue.getFirst().tick();
        assert mc.queue.getFirst().isStopped();
        caster.distance = 64;
        Experiment055Sounds.onTick(null);
        Experiment055Sounds.handle(7, 0);
        assert mc.queue.size() == 1 : "same charge replayed";
        caster.distance = 65;
        Experiment055Sounds.onTick(null);
        caster.distance = 0;
        Experiment055Sounds.handle(7, 0);
        assert mc.queue.size() == 2 : "next charge suppressed after missed stop";
        mc.level.caster = new Entity();
        Experiment055Sounds.handle(7, 0);
        assert mc.queue.size() == 3 && mc.queue.get(1).isStopped() : "entity ID reused";
        Experiment055Sounds.handle(7, 2);
        var geiger = mc.queue.getLast();
        for (int i=0; i<281; i++) geiger.tick();
        assert mc.queue.size() == 5 && !geiger.isStopped() : "geiger overlap";
        Experiment055Sounds.clear();
        assert geiger.isStopped() && mc.queue.getLast().isStopped();

        mc.queue.clear();
        Experiment055Sounds.handle(7, 0);
        Experiment055Sounds.onTick(null);
        Experiment055Sounds.onTick(null);
        Experiment055Sounds.handle(7, 0);
        assert mc.queue.size() == 1 : "lost charge replayed";
        Experiment055Sounds.handle(7, 2);
        RequiemSounds.start(7, 0);
        mc.paused = true;
        for (int i=0; i<3; i++) {
            Experiment055Sounds.onTick(null);
            RequiemSounds.onTick(null);
        }
        mc.paused = false;
        Experiment055Sounds.onTick(null);
        RequiemSounds.onTick(null);
        Experiment055Sounds.handle(7, 2);
        RequiemSounds.start(7, 0);
        assert mc.queue.size() == 3 : "pending sound replayed";
        mc.channels.addAll(mc.queue);
        Experiment055Sounds.onTick(null);
        RequiemSounds.onTick(null);
        Experiment055Sounds.handle(7, 2);
        RequiemSounds.start(7, 0);
        assert mc.queue.size() == 3 : "active sound replayed";
        mc.channels.clear();
        Experiment055Sounds.onTick(null);
        RequiemSounds.onTick(null);
        assert mc.queue.get(1).isStopped() && mc.queue.get(2).isStopped() : "lost channels retained";
        Experiment055Sounds.handle(7, 2);
        RequiemSounds.start(7, 0);
        assert mc.queue.size() == 5 : "loops not restored after reload";
        Experiment055Sounds.handle(7, 3);
        RequiemSounds.stop(7);
        assert mc.queue.get(3).isStopped() && mc.queue.get(4).isStopped() : "restored loops not stopped";

        var field = RequiemSounds.class.getDeclaredField("ACTIVE");
        field.setAccessible(true);
        var active = (Map<?, ?>)field.get(null);
        RequiemSounds.start(7, 0);
        var old = mc.queue.getLast();
        mc.level.caster.distance = 65;
        old.tick();
        assert old.isStopped() && active.isEmpty() : "out-of-range reference retained";
        mc.level.caster.distance = 0;
        RequiemSounds.start(7, 0);
        old.tick();
        assert active.get(7) == mc.queue.getLast() : "stale stop removed replacement";
        mc.level.caster.removed = true;
        mc.queue.getLast().tick();
        assert active.isEmpty() : "removed caster retained";

        // 静音或重载后，客户端仍在运行，但声音引擎不再更新实例。
        mc.level.caster = new Entity();
        RequiemSounds.start(7, 0);
        var silent = mc.queue.getLast();
        mc.queue.clear();
        mc.level.caster.distance = 64;
        RequiemSounds.onTick(null);
        RequiemSounds.start(7, 0);
        assert active.get(7) == silent && mc.queue.isEmpty() : "duplicate at cutoff";
        mc.level.caster.distance = 65;
        RequiemSounds.onTick(null);
        assert silent.isStopped() && active.isEmpty() : "silent caster retained beyond cutoff";
        mc.level.caster.distance = 0;
        RequiemSounds.start(7, 0);
        mc.level.caster.removed = true;
        RequiemSounds.onTick(null);
        assert mc.queue.getLast().isStopped() && active.isEmpty() : "silent removed caster retained";
        mc.level.caster = new Entity();
        RequiemSounds.start(7, 0);
        mc.level.caster = new Entity();
        RequiemSounds.onTick(null);
        assert mc.queue.getLast().isStopped() && active.isEmpty() : "silent replaced caster retained";
        RequiemSounds.start(7, 0);
        var previous = mc.queue.getLast();
        mc.level.caster = new Entity();
        RequiemSounds.start(7, 0);
        assert previous.isStopped() && active.get(7) == mc.queue.getLast() && previous != mc.queue.getLast()
                : "replacement suppressed before client tick";

        var other = new net.minecraft.client.multiplayer.ClientLevel();
        var first = new ExpowheelEntity(mc.level);
        var second = new ExpowheelEntity(other);
        mc.attempted.clear();
        ExpowheelSounds.onEntityJoin(new EntityJoinLevelEvent(first, mc.level));
        ExpowheelSounds.onEntityJoin(new EntityJoinLevelEvent(first, mc.level));
        assert mc.attempted.size() == 1 : "duplicate wheel sound";
        ExpowheelSounds.onEntityJoin(new EntityJoinLevelEvent(second, other));
        ExpowheelSounds.onEntityLeave(new EntityLeaveLevelEvent(first, mc.level));
        assert mc.stopped.size() == 1 : "silent wheel retained after removal";
        ExpowheelSounds.onUnload(new LevelEvent.Unload(mc.level));
        assert mc.stopped.size() == 1 : "another world's wheel stopped";
        ExpowheelSounds.onUnload(new LevelEvent.Unload(other));
        assert mc.stopped.size() == 2 : "silent wheel retained after unload";
        ExpowheelSounds.clear();
        assert mc.stopped.size() == 2 : "removed wheels still registered";

        mc.queue.clear();
        mc.attempted.clear();
        var ring = new ExpowheelRingEntity();
        var tick = new EntityTickEvent.Post(ring);
        ExpowheelSounds.onEntityJoin(new EntityJoinLevelEvent(ring, mc.level));
        ExpowheelSounds.onRingTick(tick);
        assert mc.attempted.isEmpty() : "undecided ring played";
        ring.ready = true;
        ExpowheelSounds.onRingTick(tick);
        ExpowheelSounds.onRingTick(tick);
        assert mc.attempted.size() == 1 : "ring did not start exactly once";
        var initial = mc.attempted.get(0);
        for (int i = 0; i < 179; i++) initial.tick();
        assert mc.queue.isEmpty() : "early overlap";
        initial.tick();
        assert mc.queue.size() == 1 && !initial.isStopped() : "missing overlap";
        ExpowheelSounds.onEntityLeave(new EntityLeaveLevelEvent(ring, mc.level));
        assert initial.isStopped() && !mc.queue.get(0).canPlaySound() : "overlap survived removal";
        var single = new ExpowheelRingEntity();
        single.ready = true;
        single.continuous = false;
        ExpowheelSounds.onRingTick(new EntityTickEvent.Post(single));
        single.removed = true;
        ExpowheelSounds.onEntityLeave(new EntityLeaveLevelEvent(single, mc.level));
        var tail = mc.attempted.get(1);
        tail.tick();
        assert !tail.isStopped() : "single ring fade cut short";
        for (int i = 1; i < 40; i++) tail.tick();
        assert tail.isStopped() && mc.queue.size() == 1 : "single ring repeated";
    }
}
'''


def main():
    with tempfile.TemporaryDirectory() as directory:
        root = Path(directory)
        imports = 'import net.minecraft.sounds.*; import net.minecraft.world.entity.*; import net.minecraft.client.resources.sounds.*;'
        for name, body in STUBS.items():
            package, _, simple = name.rpartition('.')
            (root / f'{simple}.java').write_text(f'package {package}; {imports} public {body}', encoding='utf-8')
        (root / 'Check.java').write_text(CHECK, encoding='utf-8')
        sources = [EXPERIMENT / path for path in (
            'client/ExpowheelSounds.java', 'client/ExpowheelSoundInstance.java',
            'e055/client/Experiment055Sounds.java', 'e055/client/Experiment055SoundInstance.java',
            'e095/client/RequiemSounds.java', 'e095/client/RequiemSoundInstance.java')]
        subprocess.run(['javac', '-d', root, *root.glob('*.java'), *sources], check=True)
        subprocess.run(['java', '-ea', '-cp', root, 'Check'], check=True)


if __name__ == '__main__':
    main()
