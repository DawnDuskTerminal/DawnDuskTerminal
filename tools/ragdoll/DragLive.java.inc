package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import twilightforest.init.TFEntities;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** 仅在独立双端验收目录中编译。两名玩家通过真实客户端连接提交拖动指令。 */
@EventBusSubscriber(modid = "dawnduskterminal")
public class Live {
    public static PrintWriter log(String name) {
        try { return new PrintWriter(new java.io.FileOutputStream(name, true), true); }
        catch (Exception e) { throw new RuntimeException(e); }
    }
    static final PrintWriter poses = log("poses.csv"), frames = log("frames.tsv");
    public static final PrintWriter trace = log("drag.tsv");
    public static int age = -80, vertices;
    public static String encode(RagdollCorpseEntity.Frame frame) { return frame.encode().toString(); }
    static ServerLevel level;
    static ServerPlayer a, b;
    static Mob vanilla, loyal, baby;
    static RagdollCorpseEntity target, second;
    static Vec3 before;
    static final AABB AREA = new AABB(-12, 96, -12, 12, 110, 12);

    static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError("drag " + age + ": " + msg);
        trace.println(age + "\tPASS\t" + msg);
    }
    static int command(ServerPlayer player, String cmd) throws Exception {
        var server = level.getServer();
        int result = server.getCommands().getDispatcher().execute("ddt " + cmd,
                player == null ? server.createCommandSourceStack() : player.createCommandSourceStack());
        trace.println(age + "\tcommand\t" + cmd + "\t" + result);
        return result;
    }
    static void spawn(Mob mob, double x) {
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        mob.moveTo(x, 100.3, 0, 0, 0);
        check(level.addFreshEntity(mob), "spawn " + mob.getType() + " " + mob.getUUID());
    }
    static RagdollCorpseEntity corpse(Mob mob) {
        var matches = level.getEntitiesOfClass(RagdollCorpseEntity.class, AREA,
                c -> c.currentPose().source().equals(mob.getUUID()));
        check(matches.size() == 1, "unique " + mob.getUUID());
        return matches.getFirst();
    }
    static void park(ServerPlayer player, double offset, double z) {
        Vec3 root = target.position();
        player.connection.teleport(root.x + offset, 100, root.z + z, 180, 18);
    }
    static String drag(String part) { return "corpse drag " + target.getUUID() + " " + part; }
    static void grips(int count) {
        int actual = RagdollPhysicsWorld.gripCount(level);
        check(actual == count, "grips=" + count + " actual=" + actual);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(LevelTickEvent.Post event) throws Exception {
        if (!(event.getLevel() instanceof ServerLevel l) || l != l.getServer().overworld() || age > 470) return;
        var players = l.getServer().getPlayerList();
        if (level == null) {
            level = l;
            check(command(null, "ragdoll engine jolt") == 1, "Jolt");
            check(command(null, "corpse lifetime -1") == 1, "session lifetime");
            for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++)
                l.setBlockAndUpdate(new BlockPos(x, 99, z), Blocks.STONE.defaultBlockState());
        }
        if (a == null) {
            if (l.players().size() != 2 || !Files.exists(Path.of("../client1/ready"))
                    || !Files.exists(Path.of("../client2/ready"))) return;
            var sorted = l.players().stream().sorted(Comparator.comparing(ServerPlayer::getScoreboardName)).toList();
            a = sorted.getFirst(); b = sorted.getLast();
            for (var p : sorted) {
                p.setGameMode(GameType.CREATIVE);
                p.connection.teleport(p == a ? -0.7 : 0.7, 100, 3.8, 180, 17);
            }
        }
        age++;
        switch (age) {
            case -45 -> {
                vanilla = EntityType.ZOMBIE.create(l);
                loyal = TFEntities.LOYAL_ZOMBIE.get().create(l);
                baby = EntityType.ZOMBIE.create(l);
                ((Zombie) baby).setBaby(true);
                vanilla.setItemSlot(EquipmentSlot.HEAD, Items.IRON_HELMET.getDefaultInstance());
                vanilla.setItemSlot(EquipmentSlot.MAINHAND, Items.APPLE.getDefaultInstance());
                vanilla.setLeftHanded(true);
                spawn(vanilla, -1); spawn(loyal, 1); spawn(baby, 3);
                check(RagdollBackend.Kind.of(baby) == null, "baby keeps original");
            }
            case 0 -> {
                for (var mob : List.of(vanilla, loyal, baby)) {
                    mob.hurt(l.damageSources().genericKill(), 1000);
                    check(mob.isDeadOrDying(), "death " + mob.getUUID());
                }
            }
            case 5 -> {
                target = corpse(vanilla); second = corpse(loyal);
                check(RagdollPhysicsWorld.countAll() == 2, "no extra body");
                check(HumanoidAppearance.decode(target.currentPose().appearance()) == HumanoidAppearance.ZOMBIE_LEFT,
                        "left-handed zombie");
                check(HumanoidAppearance.decode(second.currentPose().appearance()).kind == RagdollBackend.Kind.LOYAL_ZOMBIE,
                        "loyal zombie");
                check(target.mainHandItem().is(Items.APPLE) && target.armor(EquipmentSlot.HEAD).is(Items.IRON_HELMET),
                        "equipment");
                check(!RagdollPhysicsWorld.drag(a, target, "head"), "non-operator denied");
                check(command(null, drag("head")) == 0, "console cannot impersonate player");
                players.op(a.getGameProfile()); players.op(b.getGameProfile());
                check(command(a, drag("NaN")) == 0, "non-segment input");
                var eye = a.getEyePosition();
                var look = a.getLookAngle();
                check(RagdollPhysicsWorld.dragPoint(eye, look, target.position()) != null, "finite view");
                for (double value : new double[]{Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
                    Vec3 invalid = new Vec3(0, value, 0);
                    check(RagdollPhysicsWorld.dragPoint(invalid, look, target.position()) == null
                            && RagdollPhysicsWorld.dragPoint(eye, invalid, target.position()) == null
                            && RagdollPhysicsWorld.dragPoint(eye, look, invalid) == null, "reject " + value);
                }
            }
            case 55 -> {
                park(b, 0.55, 3.1);
                check(command(b, drag("head")) == 1, "before dimension transfer");
                grips(1);
                var nether = l.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
                b.teleportTo(nether, 0.5, 80, 0.5, 180, 0);
                check(b.level() == nether, "changed dimension");
                grips(0);
                check(!RagdollPhysicsWorld.drag(b, target, "head"), "foreign world");
            }
            case 85 -> {
                b.teleportTo(l, 0.7, 100, 3.8, 180, 17);
                check(b.level() == l, "returned");
                grips(0);
            }
            case 110 -> {
                park(b, 0.55, 3.1);
                check(command(b, drag("head")) == 1, "before spectator");
                b.setGameMode(GameType.SPECTATOR);
            }
            case 115 -> {
                grips(0);
                check(command(b, drag("head")) == 0, "spectator rejected");
                b.setGameMode(GameType.CREATIVE);
            }
            case 145 -> {
                check(RagdollPhysicsWorld.isSleeping(target), "resting before drag");
                before = target.position();
                park(a, -0.55, 3.1); park(b, 0.55, 3.1);
                check(command(a, drag("missing")) == 0, "unknown segment");
                check(command(a, "corpse drag @s head") == 0, "not a corpse");
                check(command(a, "corpse release") == 0, "no grip");
                check(l.getServer().getCommands().getDispatcher().execute(
                        "execute as " + b.getScoreboardName() + " run ddt " + drag("head"),
                        a.createCommandSourceStack()) == 0, "operator cannot drag for another player");
                grips(0);
            }
            case 160 -> Files.writeString(Path.of("start"), target.getUUID().toString());
            case 180 -> {
                grips(2);
                check(!RagdollPhysicsWorld.isSleeping(target), "awake");
                double moved = target.position().distanceTo(before);
                check(moved > 0.1, "dual drag displacement=" + moved);
                check(command(a, drag("invalid")) == 0, "rejection preserves current grip");
                grips(2);
                a.connection.teleport(a.getX(),100,a.getZ(),195,-8);
                b.connection.teleport(b.getX(),100,b.getZ(),195,-8);
            }
            case 200 -> {
                check(command(a, drag("torso")) == 1 && command(b, drag("torso")) == 1, "shared segment");
                grips(2);
            }
            case 210 -> {
                check(l.getServer().getCommands().getDispatcher().execute(
                        "execute as " + a.getScoreboardName() + " run ddt corpse release",
                        b.createCommandSourceStack()) == 0, "operator cannot release another player");
                grips(2);
                check(command(b, "corpse release") == 1 && command(b, "corpse release") == 0, "release only own grip");
                grips(1);
                players.deop(a.getGameProfile());
            }
            case 212 -> {
                grips(0);
                check(!RagdollPhysicsWorld.drag(a, target, "head"), "revoked");
                players.op(a.getGameProfile());
                check(command(a, drag("head")) == 1, "reacquire");
                park(a, 0, 9);
            }
            case 215 -> {
                grips(0);
                check(command(a, drag("head")) == 0, "out of reach");
                park(a, -0.55, 3.2); park(b, 0.55, 3.2);
            }
            case 410 -> {
                for (var entity : List.of(target, second)) {
                    check(entity.currentPose().still(), "published still " + entity.getUUID());
                    trace.println(age + "\tterminal\t" + entity.currentPose().source() + "\t" + encode(entity.currentPose()));
                }
            }
            case 415 -> {
                check(RagdollPhysicsWorld.isSleeping(target), "physical sleep after release");
                check(command(b, drag("right_shin")) == 1, "before disconnect");
            }
            case 420 -> {
                grips(1);
                b.connection.disconnect(Component.literal("drag disconnect check"));
            }
            case 430 -> {
                check(players.getPlayer(b.getUUID()) == null, "disconnected");
                grips(0);
                check(!RagdollPhysicsWorld.drag(b, target, "head"), "stale player rejected");
                check(command(a, drag("head")) == 1, "before expiry");
                check(command(null, "corpse lifetime 1") == 1, "expire");
            }
            case 435 -> {
                check(target.isRemoved() && second.isRemoved() && !RagdollPhysicsWorld.hasWorld(l), "expired and closed");
                check(!RagdollPhysicsWorld.drag(a, target, "head"), "discarded target rejected");
                grips(0);
                check(command(null, "corpse lifetime -1") == 1, "new session bodies");
                vanilla = EntityType.ZOMBIE.create(l);
                spawn(vanilla, a.getX());
                vanilla.hurt(l.damageSources().genericKill(), 1000);
            }
            case 440 -> {
                target = corpse(vanilla);
                park(a, 0, 3.2);
                check(command(a, drag("torso")) == 1, "before clear");
            }
            case 445 -> {
                grips(1);
                command(null, "corpse clear");
                check(!RagdollPhysicsWorld.hasWorld(l) && target.isRemoved(), "clear");
                grips(0);
            }
            case 460 -> {
                trace.println("DRAG_LIVE PASS");
                Files.writeString(Path.of("done"), "drag");
            }
        }
    }
}
