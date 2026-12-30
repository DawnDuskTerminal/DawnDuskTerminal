package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.modules.equipment.content.WhiteLandHolySword;
import com.dawnduskterminal.modules.equipment.item.WhiteLandHolySwordItem;
import com.dawnduskterminal.modules.equipment.network.WhiteLandHolySwordPayload;
import com.mojang.math.Transformation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.NamedRenderTypeManager;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** 处理白地圣剑的插地姿态与世界中的飞刺。 */
public final class WhiteLandHolySwordPose {
    private WhiteLandHolySwordPose() {}

    /** 每次资源重载时，仅在插地状态上将物品面片绕中心转为剑尖朝下。 */
    public static void applyPlantedPose(ModelEvent.ModifyBakingResult event) {
        var state = WhiteLandHolySword.BLOCK.get().defaultBlockState();
        event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (key, model) -> {
            var transform = QuadTransformers.applying(new Transformation(new Matrix4f()
                    .translation(0.5F, 6.6F / 16F, 0.5F)
                    .rotateZ(-135F * Mth.DEG_TO_RAD)
                    .scale(0.8F)
                    .translate(-0.5F, -0.5F, -0.5F)));
            var planted = new SimpleBakedModel.Builder(false, true, false, model.getTransforms(), model.getOverrides())
                    .particle(model.getParticleIcon(ModelData.EMPTY));
            // 原版手持模型的所有面片都参与渲染，包括透明像素边缘生成的侧面。
            for (var quad : model.getQuads(state, null, RandomSource.create(0), ModelData.EMPTY, null)) {
                var copy = transform.process(quad);
                planted.addUnculledFace(new BakedQuad(
                        copy.getVertices(),
                        copy.getTintIndex(),
                        FaceBakery.calculateFacing(copy.getVertices()),
                        copy.getSprite(),
                        copy.isShade(),
                        copy.hasAmbientOcclusion()));
            }
            return planted.build(NamedRenderTypeManager.get(ResourceLocation.withDefaultNamespace("cutout")));
        });
    }

    /** 飞刺使用世界坐标，开始使用后隐藏原版单手持剑，松手即恢复持物。 */
    public static void hideUsingHand(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player != null
                && player.isUsingItem()
                && player.getUsedItemHand() == event.getHand()
                && player.getUseItem().is(WhiteLandHolySword.ITEM.get())) event.setCanceled(true);
    }

    private record Blade(
            WhiteLandHolySwordPayload path,
            double launch,
            Quaternionf rotation,
            ItemStack stack,
            WhiteLandHolySwordEffects effects) {
        double progress(double now) {
            if (now < launch) return -1;
            double duration = WhiteLandHolySwordItem.BLADE_LIFETIME
                    * (path.impact() == null ? 1 : path.impact().fraction());
            return duration > 0 ? Math.min((now - launch) / duration, 1) : 1;
        }
    }

    private static final List<Blade> blades = new ArrayList<>();

    public static void spawn(WhiteLandHolySwordPayload path) {
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        double tick = client.level.getGameTime();
        double now = tick + client.getTimer().getGameTimeDeltaPartialTick(false);
        advanceEffects(client.level, now);

        // 连续到达的封包仍须间隔 1.25 刻出剑，以免同一帧收到多条轨迹时同时发出。
        double launch = Math.max(now, tick + ((path.number() - 1) % 4) * 0.25);
        for (int i = blades.size() - 1; i >= 0; i--) {
            var last = blades.get(i);
            if (last.path().entityId() != path.entityId()) continue;
            if (last.path().number() + 1 == path.number()) {
                launch = Math.max(last.launch() + WhiteLandHolySwordItem.TICKS_PER_BLADE, now);
            }
            break;
        }

        Vec3 direction = path.end().subtract(path.start());
        float yaw = (float) Math.atan2(direction.x, direction.z);
        float pitch = (float) Math.atan2(direction.y, direction.horizontalDistance());
        // 先将贴图的斜刃转向局部正 Z，再沿实际飞行方向定向。每把剑的刃面绕飞行轴转动。
        var rotation = new Quaternionf()
                .rotationY(yaw)
                .rotateX(-pitch)
                .rotateZ((float) WhiteLandHolySwordItem.thrustAngle(path.number() - 1) + Mth.HALF_PI)
                .rotateX(Mth.HALF_PI)
                .rotateZ(Mth.PI / 4);
        var stack = WhiteLandHolySword.ITEM.toStack();
        if (path.foil()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        blades.add(new Blade(path, launch, rotation, stack, new WhiteLandHolySwordEffects(path, stack)));
    }

    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null) advanceEffects(level, level.getGameTime());
    }

    private static void advanceEffects(ClientLevel level, double now) {
        blades.removeIf(blade -> {
            blade.effects().advance(level, blade.path(), blade.progress(now));
            return now >= blade.launch() + WhiteLandHolySwordItem.BLADE_LIFETIME;
        });
    }

    public static void renderBlades(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || blades.isEmpty()) return;
        var client = Minecraft.getInstance();
        var level = client.level;
        if (level == null) return;
        double now = level.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false);
        advanceEffects(level, now);
        Vec3 camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = client.renderBuffers().bufferSource();
        for (var blade : blades) {
            double progress = blade.progress(now);
            // 非零飞程的剑尖触墙后停在命中面，直至本把剑的寿命耗尽。
            if (progress < 0
                    || (blade.path().impact() != null && blade.path().impact().fraction() == 0)) continue;
            var path = blade.path();
            Vec3 tip = path.start().lerp(path.end(), progress);
            Vec3 offset = tip.subtract(camera);
            pose.pushPose();
            pose.translate(offset.x, offset.y, offset.z);
            pose.mulPose(blade.rotation());
            pose.scale(1.05F, 1.05F, 1.05F);
            // 模型以中心为原点。将剑尖固定在服务端线段的插值位置。
            pose.translate(-0.4375, -0.4375, 0);
            client.getItemRenderer()
                    .renderStatic(
                            blade.stack(),
                            ItemDisplayContext.NONE,
                            LevelRenderer.getLightColor(level, BlockPos.containing(tip)),
                            OverlayTexture.NO_OVERLAY,
                            pose,
                            buffers,
                            level,
                            path.number());
            pose.popPose();
        }
    }

    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) blades.clear();
    }
}
