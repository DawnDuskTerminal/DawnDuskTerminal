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
    /** 基础外观：几何、贴图与主动画 */
    private static final ResourceLocation MODEL = DawnDuskTerminal.id("geo/forest_ranger.geo.json");

    private static final ResourceLocation TEXTURE = DawnDuskTerminal.id("textures/entity/forest_ranger.png");
    private static final ResourceLocation ANIMATIONS = DawnDuskTerminal.id("animations/forest_ranger.animation.json");
    /** 手部动作那一层，与主动画合并成一个文件后交给手部控制器查找片段 */
    private static final ResourceLocation ARM = DawnDuskTerminal.id("animations/forest_ranger_arm.animation.json");

    private static final ResourceLocation COMBINED = DawnDuskTerminal.id("animations/forest_ranger.combined");

    /**
     * 第二种外观：多一条尾巴，因此几何与贴图各成一套
     *
     * <p>它的动画文件只有作者改动过的那几段：手部动作、攀爬静止与并行层 {@code parallel0}。
     * 合并时排在基础外观之前，同名片段由它覆盖，未被它包含的片段回落到 {@code forest_ranger}。
     */
    private static final ResourceLocation MODEL_2 = DawnDuskTerminal.id("geo/forest_ranger2.geo.json");

    private static final ResourceLocation TEXTURE_2 = DawnDuskTerminal.id("textures/entity/forest_ranger2.png");
    private static final ResourceLocation ANIMATIONS_2 =
            DawnDuskTerminal.id("animations/forest_ranger2.animation.json");
    private static final ResourceLocation COMBINED_2 = DawnDuskTerminal.id("animations/forest_ranger2.combined");

    private ForestRangerRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ForestRanger.FOREST_RANGER.get(), Renderer::new);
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
        protected float scaleOf(ForestRangerEntity entity) {
            return 0.7F;
        }
    }

    private static final class Animatable extends YsmAnimatable<ForestRangerEntity> {
        private final ForestRangerEntity.Appearance appearance;

        private Animatable(ForestRangerEntity entity) {
            this(entity, entity.getAppearance());
        }

        @Override
        public boolean setCustomAnimations(AnimationContext<?> context, AnimationEvent<?> event) {
            boolean updated = super.setCustomAnimations(context, event);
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
            super(
                    entity,
                    appearance == ForestRangerEntity.Appearance.FOREST_RANGER_2 ? MODEL_2 : MODEL,
                    animationsFor(appearance),
                    appearance == ForestRangerEntity.Appearance.FOREST_RANGER_2 ? TEXTURE_2 : TEXTURE);
            this.appearance = appearance;
        }

        /**
         * 变体只补足它自己的片段，未被变体包含的片段默认读取基础外观
         *
         * <p>{@code YsmPacks.mergeAnimationFiles} 先出现者优先，因此变体文件排在基础外观之前：
         * 同名片段取变体的那一份，变体没有的片段（行走、跳跃、受击、死亡等）由基础外观补齐，
         * 手部动作最后合并，只补两者都没有的片段名。
         */
        private static ResourceLocation animationsFor(ForestRangerEntity.Appearance appearance) {
            if (appearance == ForestRangerEntity.Appearance.FOREST_RANGER_2) {
                YsmPacks.mergeAnimationFiles(COMBINED_2, ANIMATIONS_2, ANIMATIONS, ARM);
                return COMBINED_2;
            }
            YsmPacks.mergeAnimationFiles(COMBINED, ANIMATIONS, ARM);
            return COMBINED;
        }

        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<ForestRangerEntity>> event) {
            boolean moving = event.getLimbSwingAmount() > 0.05F;
            if (this.entity.isDeadOrDying() && hasClip("death")) {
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
