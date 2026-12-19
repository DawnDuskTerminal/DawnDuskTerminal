package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;

@EventBusSubscriber(modid = "dawnduskterminal")
public class Live {
    static PrintWriter log(String file) {
        try {
            return new PrintWriter(Files.newBufferedWriter(Path.of(file)), true);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static final PrintWriter poses = log("poses.csv"), frames = log("frames.tsv");
    static final PrintWriter trace = log("placement.tsv");
    static int frame, captureUntil, warm, age;
    static Mob ranger;
    static final int Y = 100;

    public static void record(Mob mob, String event, String detail) {
        if (!(mob instanceof ForestRangerEntity)) return;
        trace.println(frame + "\t" + mob.level().getGameTime() + "\t" + mob.getUUID() + "\t" + event + "\t" + detail);
        if (event.equals("poof")) captureUntil = frame + 12;
        if (event.equals("original") || event.equals("accepted")) captureUntil = Math.max(captureUntil, frame + 2);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post e) throws Exception {
        if (!(e.getLevel() instanceof ServerLevel level) || level != level.getServer().overworld() || age > 115) return;
        var players = level.players().stream().filter(p -> p.getScoreboardName().matches("RagdollTester[12]")).toList();
        if (players.size() != 2) return;
        if (++warm == 1) {
            for (int x = -8; x <= 8; x++)
                for (int z = -6; z <= 8; z++)
                    level.setBlockAndUpdate(new BlockPos(x, Y - 1, z), Blocks.STONE.defaultBlockState());
            // 屏障具有完整碰撞体，但不遮挡死亡模型和白烟。
            for (int x = 1; x <= 3; x++)
                for (int y = Y; y <= Y + 2; y++)
                    for (int z = -1; z <= 1; z++)
                        level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.BARRIER.defaultBlockState());
            for (var player : players) {
                player.setGameMode(GameType.SPECTATOR);
                player.connection.teleport(.5, Y + 1, 5.5, 180, 18);
            }
        }
        if (warm < 80 || !Files.exists(Path.of("../client1/ready")) || !Files.exists(Path.of("../client2/ready"))) return;
        var server = level.getServer();
        if (age == 0) {
            String command = "ddt ragdoll switch ENGINE_ID SIDE_ID";
            if (server.getCommands().getDispatcher().execute(command, server.createCommandSourceStack()) != 1)
                throw new IllegalStateException(command);
            Files.writeString(Path.of("status.txt"), RagdollSettings.get(server).status(server));
        }
        if (age == 0 || age == 17 || age == 60) {
            ranger = ForestRanger.FOREST_RANGER.get().create(level);
            ((ForestRangerEntity) ranger).setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER);
            ranger.setNoAi(true);
            ranger.setNoGravity(true);
            ranger.setInvulnerable(true);
            ranger.moveTo(age == 60 ? 2.5 : -1.5, Y + .05, .5, 0, 0);
            if (!level.addFreshEntity(ranger)) throw new IllegalStateException("森林游侠未生成。");
        }
        if (age == 15 || age == 20 || age == 75) {
            ranger.setInvulnerable(false);
            record(ranger, age == 15 ? "control" : age == 20 ? "repeat" : "closed", ranger.position().toString());
            if (!ranger.hurt(level.damageSources().genericKill(), 1000) || !ranger.isDeadOrDying())
                throw new IllegalStateException("森林游侠未死亡。");
        }
        if (age++ == 115) Files.writeString(Path.of("done"), "ok");
    }
}
