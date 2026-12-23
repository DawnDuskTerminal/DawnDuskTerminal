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
    private static final Drag DRAG = new Drag();
    private static RagdollCorpseEntity target;

    static final class Drag {
        private int part = -1;
        private boolean waitingForRelease;

        boolean begin(Frame pose, Vec3 eye, Vec3 look) {
            // 按住使用键时原版会重复交互，只有松手后才能重新选段。
            if (part >= 0) return false;
            part = RagdollPhysicsWorld.selectSegment(eye, look, pose.parts().size(), index -> center(pose, index));
            return part >= 0;
        }

        boolean heartbeat(Frame pose, Vec3 eye) {
            // 超距后即使目标已经清空，也要保留本次按键选中的段，直至松手。
            if (!inRange(pose, eye)) waitingForRelease = true;
            return !waitingForRelease;
        }

        boolean inRange(Frame pose, Vec3 eye) {
            return !waitingForRelease
                    && pose != null
                    && part >= 0
                    && part < pose.parts().size()
                    && RagdollPhysicsWorld.inDragRange(eye, center(pose, part));
        }

        void release() {
            part = -1;
            waitingForRelease = false;
        }
    }

    private RagdollDragClient() {}

    /** 按下右键时按当前准星选定段索引，整个拖拽期间固定不变。 */
    public static void begin(RagdollCorpseEntity entity) {
        Minecraft client = Minecraft.getInstance();
        if (entity == null || entity.isRemoved() || entity.level() != client.level) return;
        LocalPlayer player = client.player;
        Frame pose = entity.currentPose();
        if (player == null || pose == null) return;
        if (DRAG.begin(pose, player.getEyePosition(), player.getViewVector(1.0F))) target = entity;
    }

    public static void mouseButton(InputEvent.MouseButton.Post event) {
        if (DRAG.part < 0 || event.getAction() != GLFW.GLFW_RELEASE) return;
        Minecraft client = Minecraft.getInstance();
        if (client.options.keyUse.matchesMouse(event.getButton())) release(client);
    }

    public static void key(InputEvent.Key event) {
        if (DRAG.part < 0 || event.getAction() != GLFW.GLFW_RELEASE) return;
        Minecraft client = Minecraft.getInstance();
        if (client.options.keyUse.matches(event.getKey(), event.getScanCode())) release(client);
    }

    private static void release(Minecraft client) {
        if (target != null) stopDragging(client);
        DRAG.release();
    }

    private static void stopDragging(Minecraft client) {
        var connection = client.getConnection();
        if (target.level() == client.level
                && connection != null
                && connection.getLevel() == client.level
                && connection.isAcceptingMessages()
                && connection.hasChannel(RagdollDragPayload.Release.TYPE)) {
            connection.send(new RagdollDragPayload.Release(target.getId(), DRAG.part));
        }
        target = null;
    }

    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide() && (target == null || target.level() == event.getLevel())) clear();
    }

    public static void clear() {
        target = null;
        DRAG.release();
    }

    public static int draggedEntityId() {
        return target == null ? -1 : target.getId();
    }

    /** 当前拖拽目标为该遗体时返回固定段索引，否则返回 -1。 */
    public static int draggedPart(RagdollCorpseEntity corpse) {
        return target != null && corpse == target ? DRAG.part : -1;
    }

    public static void tick(ClientTickEvent.Post event) {
        if (target == null) {
            if (DRAG.waitingForRelease
                    && !Minecraft.getInstance().options.keyUse.isDown()) DRAG.release();
            return;
        }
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
                || !player.getMainHandItem().isEmpty()) {
            release(client);
            return;
        }
        // 远离时可能先丢失实体跟踪。心跳依据最新同步帧判定距离，不等待渲染插值。
        boolean tracked = !target.isRemoved() && client.level.getEntity(target.getId()) == target;
        if (!DRAG.heartbeat(tracked ? target.currentPose() : null, player.getEyePosition())) {
            stopDragging(client);
            return;
        }
        connection.send(new RagdollDragPayload(target.getId(), DRAG.part));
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
                || !player.getMainHandItem().isEmpty()
                || !DRAG.inRange(target.currentPose(), player.getEyePosition())) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Frame pose = target.interpolatedPose(partial);
        if (!DRAG.inRange(pose, player.getEyePosition(partial))) return;
        AABB box = RagdollCorpseEntity.partDisplayBound(pose, DRAG.part);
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
