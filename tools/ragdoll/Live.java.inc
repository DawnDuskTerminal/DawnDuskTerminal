package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 服务端场景：大恶魂尸体（22 段）与叠在其触手上的人形尸体，撤离后 200 刻检查休眠。
 *
 * <p>两名观察者一律设为旁观：旁观者在 {@code collectMoves} 与 {@code resist} 两条路径上都被排除，
 * 既不推动尸体也不会摔死，只负责让区块与实体保持跟踪。撤离指把观察者抬到坑外 10 格，
 * 仍在实体跟踪范围内，因此撤离之后两端仍在接收姿态。
 *
 * <p>场景 A 只投一具大恶魂，场景 B 在大恶魂落地后把一具森林游侠尸体投到其触手上。
 * 场景中心相距 40 格，整具尸体连同触手约 23 格宽，因此两场景不会互相接触。
 */
@EventBusSubscriber(modid = "dawnduskterminal")
public class Live {
    static PrintWriter log(String file) {
        try {
            return new PrintWriter(new FileOutputStream(file, true), true);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static final PrintWriter poses = log("poses.csv");
    static final PrintWriter frames = log("frames.tsv");
    static final PrintWriter server = log("server.csv");
    static final PrintWriter events = log("events.csv");
    static final int Y = 100;
    static final int OBSERVE = 120;
    static final int AFTER = 200;

    static int step = 0;
    static int age = 0;
    static int warm = 0;
    static boolean built = false;
    static LivingEntity[] sources = new LivingEntity[2];
    static List<ServerPlayer> players = List.of();

    static void park(int scene) {
        double x = scene == 0 ? -10.0 : 30.0;
        for (int i = 0; i < players.size(); i++) {
            players.get(i).connection.teleport(x, Y + 1, 4.5 + i * 2, 180, 20);
        }
    }

    static void retreat(int scene) {
        double x = scene == 0 ? -10.0 : 30.0;
        for (int i = 0; i < players.size(); i++) {
            players.get(i).connection.teleport(x, Y + 11, 4.5 + i * 2, 180, 30);
        }
    }

    static void guard() {
        for (ServerPlayer p : players) {
            if (p.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) p.setGameMode(GameType.SPECTATOR);
        }
    }

    static AABB area(int scene) {
        double cx = scene == 0 ? -10 : 30;
        return new AABB(cx - 14, Y - 8, -14, cx + 14, Y + 12, 14);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(LevelTickEvent.Post e) throws Exception {
        if (!(e.getLevel() instanceof ServerLevel l) || l != l.getServer().overworld() || step >= 8) return;
        if (!built) {
            var server = l.getServer();
            if (server.getCommands().getDispatcher().execute("ddt ragdoll mode server", server.createCommandSourceStack()) != 1)
                throw new IllegalStateException("双端场景无法选择服务端模式。");
            for (int x = -30; x <= 50; x++)
                for (int z = -10; z <= 10; z++) l.setBlockAndUpdate(new BlockPos(x, Y - 1, z), Blocks.STONE.defaultBlockState());

            built = !l.getBlockState(new BlockPos(0, Y - 1, 0)).isAir();
            events.println("built," + built);
        }
        players = l.players().stream()
                .filter(p -> p.getScoreboardName().matches("RagdollTester[12]"))
                .sorted(java.util.Comparator.comparing(ServerPlayer::getScoreboardName))
                .toList();
        if (players.size() != 2) return;
        guard();
        if (++warm == 1) {
            park(0);
            events.println("parked," + l.getGameTime());
        }
        if (warm < 60 || !Files.exists(Path.of("../client1/ready")) || !Files.exists(Path.of("../client2/ready"))) return;
        if (step == 0) {
            spawnScene(l, 0);
            step = 1;
            age = 0;
        } else if (step == 1) {
            age++;
            record(l, 0);
            if (age == OBSERVE) {
                retreat(0);
                baseline(l, 0, "baseline");
                step = 2;
                age = 0;
            }
        } else if (step == 2) {
            age++;
            record(l, 0);
            if (age == AFTER) {
                finish(l, 0, "after200");
                step = 3;
                age = 0;
                park(1);
            }
        } else if (step == 3) {
            if (++age == 40) {
                spawnScene(l, 1);
                step = 4;
                age = 0;
            }
        } else if (step == 4) {
            age++;
            record(l, 1);
            if (age == OBSERVE) {
                retreat(1);
                baseline(l, 1, "baseline");
                step = 5;
                age = 0;
            }
        } else if (step == 5) {
            age++;
            record(l, 1);
            if (age == AFTER) {
                finish(l, 1, "after200");
                step = 6;
                age = 0;
            }
        } else if (step == 6) {
            try {
                Files.writeString(Path.of("done"), "ok");
            } catch (Exception ignored) {
            }
            step = 7;
        }
    }

    static void spawnScene(ServerLevel l, int scene) {
        double cx = scene == 0 ? -10.5 : 30.5;
        // 五条腿悬在脚底下方约 9 格，投放高度取脚底 Y+10。
        var ghast = GhastElite.GHAST_ELITE.get().create(l);
        ghast.moveTo(cx, Y + 18, 0.5, 0, 0);
        ghast.setYBodyRot(0);
        l.addFreshEntity(ghast);
        ghast.hurt(l.damageSources().genericKill(), 1000);
        sources[0] = ghast;
        events.println("spawn," + scene + "," + l.getGameTime() + "," + ghast.getUUID());
        if (scene == 1) {
            // 场景 B：人形尸体自上落到触手一端。
            var ranger = ForestRanger.FOREST_RANGER.get().create(l);
            ranger.moveTo(cx + 8, Y + 16, 0.5, 0, 0);
            ((ForestRangerEntity) ranger).setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER);
            ranger.setYBodyRot(180);
            l.addFreshEntity(ranger);
            ranger.hurt(l.damageSources().genericKill(), 1000);
            sources[1] = ranger;
            events.println("spawnRanger," + scene + "," + l.getGameTime() + "," + ranger.getUUID());
        }
    }

    static void record(ServerLevel l, int scene) {
        for (RagdollCorpseEntity c : l.getEntitiesOfClass(RagdollCorpseEntity.class, area(scene))) {
            if (RagdollPhysicsWorld.boundEngine(c) != RagdollBackend.FROSTFLEEE)
                throw new IllegalStateException("同步场景未使用 Frostfleee 刚体。");
            server.println(l.getGameTime() + "," + scene + "," + c.currentPose().source() + "," + c.skeleton().id() + ","
                    + c.currentPose().root().x + "," + c.currentPose().root().y + "," + c.currentPose().root().z + ","
                    + RagdollPhysicsWorld.isSleeping(c) + "," + c.hadCorpseContact() + ","
                    + c.currentPose().encode().hashCode());
        }
    }

    static void baseline(ServerLevel l, int scene, String tag) {
        for (RagdollCorpseEntity c : l.getEntitiesOfClass(RagdollCorpseEntity.class, area(scene))) {
            events.println(tag + "," + scene + "," + l.getGameTime() + "," + c.getUUID() + "," + c.currentPose().root().y
                    + "," + RagdollPhysicsWorld.isSleeping(c) + "," + c.hadCorpseContact());
        }
        events.println(tag + "," + scene + "," + l.getGameTime() + ",players," + players.size() + ","
                + players.get(0).isAlive() + "," + players.get(1).isAlive() + "," + players.get(0).getHealth() + ","
                + players.get(1).getHealth());
    }

    static void finish(ServerLevel l, int scene, String tag) {
        List<RagdollCorpseEntity> corpses = l.getEntitiesOfClass(RagdollCorpseEntity.class, area(scene));
        for (RagdollCorpseEntity c : corpses) {
            events.println(tag + "," + scene + "," + l.getGameTime() + "," + c.getUUID() + ","
                    + c.currentPose().root().y + "," + RagdollPhysicsWorld.isSleeping(c) + ","
                    + c.hadCorpseContact() + "," + RagdollPhysicsWorld.maxOverlap(c, false) + ","
                    + RagdollPhysicsWorld.maxOverlap(c, true) + "," + c.currentPose().still());
        }
        if (corpses.size() == 2) {
            double dy = Math.abs(corpses.get(0).currentPose().root().y() - corpses.get(1).currentPose().root().y());
            double distance = corpses.get(0).currentPose().root().distanceTo(corpses.get(1).currentPose().root());
            events.println(tag + "," + scene + ",classify," + (dy >= 0.3 ? "stacked" : "separated") + "," + dy + ","
                    + distance);
        } else {
            events.println(tag + "," + scene + ",classify,count=" + corpses.size());
        }
    }
}
