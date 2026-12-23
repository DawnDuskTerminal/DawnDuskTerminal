package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 客户端采样：只读取同步到的姿态，不做独立模拟。
 *
 * <p>每 5 刻对每具尸体记一次「本刻实际收到的整份姿态」哈希与「最近一次插值」哈希，
 * 时间戳取客户端的世界时间，与服务端逐刻记录按同一时钟对齐。
 */
@EventBusSubscriber(modid = "dawnduskterminal", value = Dist.CLIENT)
public class Driver {
    static final java.io.PrintWriter samples =
            Live.log("samples-" + Integer.getInteger("tester", 0) + ".csv");
    static final java.io.PrintWriter events =
            Live.log("client-events-" + Integer.getInteger("tester", 0) + ".csv");
    static final java.io.PrintWriter draws = Live.log("draws.tsv");
    static final java.util.Set<Integer> seen = new java.util.HashSet<>();
    static int remaining, frame;
    static double cameraY = Double.NaN;

    @SubscribeEvent
    public static void render(RenderFrameEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (!ready || mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        frame++;
        double y = mc.gameRenderer.getMainCamera().getPosition().y;
        if (Math.abs(y - cameraY) > 1) remaining = 15;
        cameraY = y;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof RagdollCorpseEntity corpse) || corpse.currentPose() == null) continue;
            if (seen.add(entity.getId())) remaining = 15;
            var pose = corpse.interpolatedPose(partial);
            draws.println(frame + "\t" + mc.level.getGameTime() + "\t" + entity.tickCount + "\t" + partial + "\t"
                    + pose.source() + "\t" + pose.encode());
        }
        if (remaining > 0) {
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(Path.of("frame-" + frame + ".png"));
            }
            remaining--;
        }
    }

    static boolean ready;
    static int logged;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Pre e) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || player.tickCount < 30) return;
        if (!ready) {
            try {
                Files.writeString(Path.of("ready"), player.getScoreboardName());
                events.println("ready," + player.getScoreboardName() + "," + player.tickCount);
            } catch (Exception ignored) {
            }
            ready = true;
        }
        long time = mc.level.getGameTime();
        if (time % 5 != 0) return;
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof RagdollCorpseEntity corpse && corpse.currentPose() != null) {
                samples.println(time + "," + corpse.currentPose().source() + "," + corpse.skeleton().id() + ","
                        + corpse.currentPose().encode().hashCode() + ","
                        + corpse.interpolatedPose(0).encode().hashCode());
            }
        }
        if (++logged % 40 == 0) {
            events.println("alive," + time + "," + player.isAlive() + "," + player.getHealth() + ","
                    + (player.isSpectator() ? "spectator" : player.isCreative() ? "creative" : "other") + "," + player.getX() + "," + player.getY() + "," + player.getZ());
        }
    }
}
