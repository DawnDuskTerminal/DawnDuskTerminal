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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** 本地玩家的持续拖拽输入与选中分段高亮；不向其他玩家广播任何显示状态。 */
public final class RagdollDragClient {
    private static int targetId = -1;
    private static int targetPart = -1;

    private RagdollDragClient() {}

    /** 按下右键时按当前准星选定段索引，整个拖拽期间固定不变。 */
    public static void begin(RagdollCorpseEntity entity) {
        if (entity == null || entity.isRemoved()) return;
        if (targetId == entity.getId() && targetPart >= 0) return;
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        Frame pose = entity.currentPose();
        if (player == null || pose == null) return;
        int part = RagdollPhysicsWorld.selectSegment(
                player.getEyePosition(),
                player.getViewVector(1.0F),
                pose.parts().size(),
                index -> center(pose, index));
        if (part < 0) return;
        targetId = entity.getId();
        targetPart = part;
    }

    public static void clear() {
        targetId = -1;
        targetPart = -1;
    }

    public static int draggedEntityId() {
        return targetId;
    }

    /** 当前拖拽目标为该遗体时返回固定段索引，否则返回 -1。 */
    public static int draggedPart(RagdollCorpseEntity corpse) {
        return corpse != null && corpse.getId() == targetId ? targetPart : -1;
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (targetId < 0 || targetPart < 0) return;
        if (player == null
                || client.level == null
                || client.screen != null
                || client.getOverlay() != null
                || client.getConnection() == null
                || !client.options.keyUse.isDown()
                || player.isSpectator()
                || !player.getMainHandItem().isEmpty()) {
            clear();
            return;
        }
        Entity entity = client.level.getEntity(targetId);
        if (!(entity instanceof RagdollCorpseEntity corpse) || corpse.isRemoved() || corpse.currentPose() == null) {
            clear();
            return;
        }
        PacketDistributor.sendToServer(new RagdollDragPayload(targetId, targetPart));
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || targetId < 0 || targetPart < 0) return;
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null
                || client.level == null
                || !client.options.keyUse.isDown()
                || player.isSpectator()
                || !player.getMainHandItem().isEmpty()) {
            return;
        }
        Entity entity = client.level.getEntity(targetId);
        if (!(entity instanceof RagdollCorpseEntity corpse) || corpse.isRemoved()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Frame pose = corpse.interpolatedPose(partial);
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
