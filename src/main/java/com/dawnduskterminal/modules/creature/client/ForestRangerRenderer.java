package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import twilightforest.init.TFItems;

public final class ForestRangerRenderer {
    private static final AppearanceAssets BASE = new AppearanceAssets("forest_ranger");
    private static final AppearanceAssets VARIANT_2 = new AppearanceAssets("forest_ranger2");
    private static final AppearanceAssets VARIANT_3 = new AppearanceAssets("forest_ranger3");
    private static final ResourceLocation ARM = DawnDuskTerminal.id("animations/forest_ranger_arm.animation.json");

    private ForestRangerRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ForestRanger.FOREST_RANGER.get(), Renderer::new);
    }

    private record AppearanceAssets(
            ResourceLocation model, ResourceLocation texture, ResourceLocation animations, ResourceLocation combined) {
        private AppearanceAssets(String name) {
            this(
                    DawnDuskTerminal.id("geo/" + name + ".geo.json"),
                    DawnDuskTerminal.id("textures/entity/" + name + ".png"),
                    DawnDuskTerminal.id("animations/" + name + ".animation.json"),
                    DawnDuskTerminal.id("animations/" + name + ".combined"));
        }

        /** 同名片段按变体、基础动画、手部动画的顺序取用。 */
        private ResourceLocation mergeAnimations() {
            if (this == BASE) {
                YsmPacks.mergeAnimationFiles(this.combined, this.animations, ARM);
            } else {
                YsmPacks.mergeAnimationFiles(this.combined, this.animations, BASE.animations, ARM);
            }
            return this.combined;
        }
    }

    private static final class Renderer extends YsmEntityRenderer<ForestRangerEntity, Animatable> {
        private Renderer(EntityRendererProvider.Context context) {
            super(context, Animatable::new);
        }

        @Override
        protected boolean isCurrent(Animatable animatable, ForestRangerEntity entity) {
            return animatable.appearance == entity.getAppearance();
        }

        @Override
        protected void setupRotations(
                ForestRangerEntity entity, PoseStack stack, float age, float yaw, float partialTick, float scale) {
            if (currentAnimatable instanceof Animatable animation) {
                animation.waiting = animation.sampled
                        && entity.isDeadOrDying()
                        && animation.getEntity() == entity
                        && DeathRagdoll.serverRoute(entity)
                        && RangerDeathPose.hold(entity, animation.getCurrentModel(), partialTick, stack);
                if (animation.waiting) return;
            }
            super.setupRotations(entity, stack, age, yaw, partialTick, scale);
        }

        @Override
        protected float scaleOf(ForestRangerEntity entity) {
            return 0.7F;
        }
    }

    static final class Animatable extends YsmAnimatable<ForestRangerEntity> {
        private final ForestRangerEntity.Appearance appearance;
        // 仅在本实例当前骨骼已成功采样且此后未再次求值时，才能直接复用模型。
        boolean sampled;
        private boolean waiting;

        private Animatable(ForestRangerEntity entity) {
            this(entity, entity.getAppearance());
        }

        @Override
        protected boolean animate(AnimationContext<?> context, AnimationEvent<?> event) {
            // 同一帧只在 setupRotations 判定一次，避免等待期限恰在头部或弓姿态求值前届满。
            if (waiting) {
                waiting = false;
                return false;
            }
            sampled = false;
            boolean updated = super.animate(context, event);
            if (updated
                    && this.entity.isUsingItem()
                    && !this.entity.isSleeping()
                    && this.entity.getUsedItemHand() == InteractionHand.MAIN_HAND
                    && this.entity.getUseItem().is(TFItems.SEEKER_BOW.get())) {
                var model = this.getCurrentModel();
                PoseStack bowPose = new PoseStack();
                if (model != null && YsmEntityRenderer.prepareHeldItemPose(bowPose, model.rightHandBones())) {
                    ItemDisplayContext display = ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                    var bow = Minecraft.getInstance()
                            .getItemRenderer()
                            .getModel(
                                    this.entity.getUseItem(),
                                    this.entity.level(),
                                    this.entity,
                                    this.entity.getId() + display.ordinal());
                    ClientHooks.handleCameraTransforms(bowPose, bow, display, false);
                    bowPose.translate(-0.5F, -0.5F, -0.5F);
                    ForestRangerBowPose.align(model, bowPose.last().pose(), this.entity.getTicksUsingItem());
                }
            }
            return updated;
        }

        private Animatable(ForestRangerEntity entity, ForestRangerEntity.Appearance appearance) {
            this(
                    entity,
                    appearance,
                    switch (appearance) {
                        case FOREST_RANGER -> BASE;
                        case FOREST_RANGER_2 -> VARIANT_2;
                        case FOREST_RANGER_3 -> VARIANT_3;
                    });
        }

        private Animatable(
                ForestRangerEntity entity, ForestRangerEntity.Appearance appearance, AppearanceAssets assets) {
            super(entity, assets.model(), assets.mergeAnimations(), assets.texture());
            this.appearance = appearance;
        }

        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<ForestRangerEntity>> event) {
            boolean moving = event.getLimbSwingAmount() > 0.05F;
            if (this.entity.isDeadOrDying() && !DeathRagdoll.active(this.entity) && hasClip("death")) {
                return "death";
            }
            if (this.entity.isAutoSpinAttack() && hasClip("riptide")) {
                return "riptide";
            }
            if (this.entity.isSleeping() && hasClip("sleep")) {
                return "sleep";
            }
            if (this.entity.isSwimming()) {
                return "swim";
            }
            if (this.entity.getPose() == Pose.SWIMMING) {
                return moving ? "climb" : "climbing";
            }
            if (this.entity.onClimbable()) {
                double dy = this.entity.getY() - this.entity.yOld;
                if (dy == 0.0) {
                    return "ladder_stillness";
                }
                return dy > 0 ? "ladder_up" : "ladder_down";
            }
            if (this.entity.isPassenger()) {
                return this.entity.getVehicle() instanceof Boat ? "boat" : "ride";
            }
            if (this.entity.isFallFlying() && hasClip("elytra_fly")) {
                return "elytra_fly";
            }
            if (this.entity.isInWater() && !this.entity.onGround()) {
                return "swim_stand";
            }
            if (this.entity.hurtTime > 0) {
                return "attacked";
            }
            if (!this.entity.onGround() && !this.entity.isInWater()) {
                return "jump";
            }
            if (this.entity.isCrouching()) {
                return moving ? "sneak" : "sneaking";
            }
            if (this.entity.isSprinting()) {
                return "run";
            }
            return moving ? "walk" : "idle";
        }

        @Override
        protected EDefaultLoopTypes mainLoop(String clip) {
            return switch (clip) {
                case "attacked", "death" -> EDefaultLoopTypes.PLAY_ONCE;
                default -> EDefaultLoopTypes.LOOP;
            };
        }
    }
}
