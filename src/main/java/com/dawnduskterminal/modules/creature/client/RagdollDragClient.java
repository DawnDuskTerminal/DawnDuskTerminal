package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.network.RagdollDragPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.lwjgl.glfw.GLFW;

/** 本地玩家的持续拖拽输入与选中分段高亮；不向其他玩家广播任何显示状态。 */
public final class RagdollDragClient {
    private static RagdollCorpseEntity target;
    private static int targetPart = -1;

    private RagdollDragClient() {}

    /** 按下右键时按当前准星选定段索引，整个拖拽期间固定不变。 */
    public static void begin(RagdollCorpseEntity entity) {
        Minecraft client = Minecraft.getInstance();
        if (entity == null || entity.isRemoved() || entity.level() != client.level) return;
        // 按住使用键时原版会重复交互，只有松手后才能重新选段。
        if (target != null) {
            if (target.level() == client.level && !target.isRemoved()) return;
            release(client);
        }
        LocalPlayer player = client.player;
        Frame pose = entity.currentPose();
        if (player == null || pose == null) return;
        int part = RagdollPhysicsWorld.selectSegment(
                player.getEyePosition(),
                player.getViewVector(1.0F),
                pose.parts().size(),
                index -> center(pose, index));
        if (part < 0) return;
        target = entity;
        targetPart = part;
    }

    public static void mouseButton(InputEvent.MouseButton.Post event) {
        if (target == null || event.getAction() != GLFW.GLFW_RELEASE) return;
        Minecraft client = Minecraft.getInstance();
        if (client.options.keyUse.matchesMouse(event.getButton())) release(client);
    }

    public static void key(InputEvent.Key event) {
        if (target == null || event.getAction() != GLFW.GLFW_RELEASE) return;
        Minecraft client = Minecraft.getInstance();
        if (client.options.keyUse.matches(event.getKey(), event.getScanCode())) release(client);
    }

    private static void release(Minecraft client) {
        var connection = client.getConnection();
        if (target.level() == client.level
                && connection != null
                && connection.getLevel() == client.level
                && connection.isAcceptingMessages()
                && connection.hasChannel(RagdollDragPayload.Release.TYPE)) {
            connection.send(new RagdollDragPayload.Release(target.getId(), targetPart));
        }
        clear();
    }

    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide() && target != null && target.level() == event.getLevel()) clear();
    }

    public static void clear() {
        target = null;
        targetPart = -1;
    }

    public static int draggedEntityId() {
        return target == null ? -1 : target.getId();
    }

    /** 当前拖拽目标为该遗体时返回固定段索引，否则返回 -1。 */
    public static int draggedPart(RagdollCorpseEntity corpse) {
        return corpse == target ? targetPart : -1;
    }

    public static void tick(ClientTickEvent.Post event) {
        if (target == null) return;
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        var connection = client.getConnection();
        if (player == null
                || target.level() != client.level
                || connection == null
                || connection.getLevel() != client.level
                || !connection.isAcceptingMessages()) {
            clear();
            return;
        }
        if (client.screen != null
                || client.getOverlay() != null
                || !client.options.keyUse.isDown()
                || !player.isAlive()
                || player.isSpectator()
                || !player.getMainHandItem().isEmpty()
                || target.isRemoved()
                || client.level.getEntity(target.getId()) != target
                || target.currentPose() == null) {
            release(client);
            return;
        }
        connection.send(new RagdollDragPayload(target.getId(), targetPart));
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || target == null) return;
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null
                || target.level() != client.level
                || target.isRemoved()
                || !client.options.keyUse.isDown()
                || player.isSpectator()
                || !player.getMainHandItem().isEmpty()) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Frame pose = target.interpolatedPose(partial);
        if (pose == null || targetPart >= pose.parts().size()) return;
        AABB box = RagdollCorpseEntity.partDisplayBound(pose, targetPart);
        Vec3 camera = event.getCamera().getPosition();
        PoseStack stack = event.getPoseStack();
        var buffers = client.renderBuffers().bufferSource();
        stack.pushPose();
        try {
            stack.translate(-camera.x, -camera.y, -camera.z);
            LevelRenderer.renderLineBox(stack, buffers.getBuffer(RenderType.lines()), box, 1.0F, 1.0F, 1.0F, 1.0F);
        } finally {
            stack.popPose();
        }
        buffers.endBatch(RenderType.lines());
    }

    private static Vec3 center(Frame pose, int index) {
        var part = pose.parts().get(index);
        return pose.root().add(part.x(), part.y(), part.z());
    }
}
