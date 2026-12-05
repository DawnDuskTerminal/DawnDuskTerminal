package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.core.PlayState;
import com.dawnduskterminal.geckolib3.core.builder.AnimationBuilder;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import com.dawnduskterminal.geckolib3.core.controller.AnimationController;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFItems;

import java.util.Locale;

public final class ForestRangerRenderer {
    private static final ResourceLocation MAIN = DawnDuskTerminal.id("animations/forest_ranger.animation.json");
    private static final ResourceLocation ARM = DawnDuskTerminal.id("animations/forest_ranger_arm.animation.json");
    private static final ResourceLocation LOOK = DawnDuskTerminal.id("animations/forest_ranger_look.animation.json");
    private static final ResourceLocation COMBINED = DawnDuskTerminal.id("animations/forest_ranger.combined");

    private ForestRangerRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ForestRanger.FOREST_RANGER.get(), Renderer::new);
    }

    private static final class Renderer extends YsmEntityRenderer<ForestRangerEntity, Animatable> {
        private Renderer(EntityRendererProvider.Context context) {
            super(context, Animatable::new);
        }

        @Override
        protected float scaleOf(ForestRangerEntity entity) {
            return 0.7F;
        }
    }

    private static final class Animatable extends YsmAnimatable<ForestRangerEntity> {
        private Animatable(ForestRangerEntity entity) {
            super(
                    entity,
                    DawnDuskTerminal.id("geo/forest_ranger.geo.json"),
                    COMBINED,
                    DawnDuskTerminal.id("textures/entity/forest_ranger.png"));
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

        @Override
        public ResourceLocation getAnimationFileLocation() {
            YsmPacks.mergeAnimationFiles(COMBINED, MAIN, ARM, LOOK);
            return COMBINED;
        }

        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<ForestRangerEntity>> event) {
            float speed = this.entity.walkAnimation.speed(event.getPartialTick());
            if (this.entity.hurtTime > 0) {
                return "attacked";
            }
            if (this.entity.isPassenger()) {
                return this.entity.getVehicle() instanceof Boat ? "boat" : "ride";
            }
            if (this.entity.onClimbable()) {
                double dy = this.entity.getY() - this.entity.yOld;
                if (Math.abs(dy) < 0.001) {
                    return "ladder_stillness";
                }
                return dy > 0 ? "ladder_up" : "ladder_down";
            }
            if (this.entity.isInWater()) {
                return speed > 0.05F ? "swim" : "swim_stand";
            }
            if (!this.entity.onGround()) {
                return "jump";
            }
            if (this.entity.isCrouching()) {
                return speed > 0.05F ? "sneak" : "sneaking";
            }
            if (speed <= 0.05F) {
                return "idle";
            }
            return speed >= 0.72F ? "run" : "walk";
        }

        @Override
        protected EDefaultLoopTypes mainLoop(String clip) {
            return switch (clip) {
                case "jump" -> EDefaultLoopTypes.HOLD_ON_LAST_FRAME;
                case "attacked" -> EDefaultLoopTypes.PLAY_ONCE;
                default -> EDefaultLoopTypes.LOOP;
            };
        }

        @Override
        protected void registerHandControllers() {
            this.addAnimationController(
                    new AnimationController<>(this, "hold_offhand", 0, event -> hold(event, InteractionHand.OFF_HAND)));
            this.addAnimationController(new AnimationController<>(
                    this, "hold_mainhand", 0, event -> hold(event, InteractionHand.MAIN_HAND)));
            this.addAnimationController(new AnimationController<>(this, "swing", 2, this::swing));
            this.addAnimationController(new AnimationController<>(this, "use", 2, this::use));
        }

        private PlayState hold(
                AnimationEvent<? extends YsmAnimatable<ForestRangerEntity>> event, InteractionHand hand) {
            if ((entity.swinging && entity.swingingArm == hand)
                    || (entity.isUsingItem() && entity.getUsedItemHand() == hand)) {
                return play(event, null, null);
            }
            ItemStack stack = entity.getItemInHand(hand);
            String prefix = hand == InteractionHand.MAIN_HAND ? "hold_mainhand" : "hold_offhand";
            String kind = CrossbowItem.isCharged(stack) && stack.getItem() instanceof CrossbowItem
                    ? "charged_crossbow"
                    : itemKind(stack);
            return play(event, specific(prefix, stack, kind), EDefaultLoopTypes.LOOP);
        }

        private PlayState swing(AnimationEvent<YsmAnimatable<ForestRangerEntity>> event) {
            if (!entity.swinging || entity.isSleeping()) {
                return PlayState.CONTINUE;
            }
            InteractionHand hand = entity.swingingArm;
            ItemStack stack = entity.getItemInHand(hand);
            boolean main = hand == InteractionHand.MAIN_HAND;
            String clip = specific(main ? "swing" : "swing_offhand", stack, itemKind(stack));
            if (entity.swingTime == 0) {
                event.getController().markNeedsReload();
            }
            return play(
                    event, clip != null ? clip : main ? "swing_hand" : "swing_offhand", EDefaultLoopTypes.PLAY_ONCE);
        }

        private PlayState use(AnimationEvent<YsmAnimatable<ForestRangerEntity>> event) {
            if (!entity.isUsingItem() || entity.isSleeping()) {
                return play(event, null, null);
            }
            ItemStack stack = entity.getUseItem();
            String prefix = entity.getUsedItemHand() == InteractionHand.MAIN_HAND ? "use_mainhand" : "use_offhand";
            String kind = stack.getUseAnimation().name().toLowerCase(Locale.ROOT);
            String clip = specific(prefix, stack, kind.equals("block") ? "shield" : kind);
            // 弓片段由作者指定在末帧保持，直至实体放箭或取消使用。
            return play(event, clip != null ? clip : prefix, kind.equals("bow") ? null : EDefaultLoopTypes.LOOP);
        }

        @Nullable
        private String specific(String prefix, ItemStack stack, String kind) {
            String exact = prefix + "$" + BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (hasClip(exact)) {
                return exact;
            }
            String category = prefix + ":" + kind;
            return hasClip(category) ? category : null;
        }

        private static String itemKind(ItemStack stack) {
            if (stack.isEmpty()) {
                return "empty";
            }
            return switch (stack.getItem()) {
                case SwordItem ignored -> "sword";
                case AxeItem ignored -> "axe";
                case PickaxeItem ignored -> "pickaxe";
                case ShovelItem ignored -> "shovel";
                case HoeItem ignored -> "hoe";
                case FishingRodItem ignored -> "fishing_rod";
                case ThrowablePotionItem ignored -> "throwable_potion";
                case TridentItem ignored -> "spear";
                case ShieldItem ignored -> "shield";
                case CrossbowItem ignored -> "crossbow";
                default -> "";
            };
        }

        private PlayState play(
                AnimationEvent<? extends YsmAnimatable<ForestRangerEntity>> event,
                @Nullable String clip,
                @Nullable EDefaultLoopTypes loop) {
            if (clip == null) {
                event.getController().markNeedsReload();
                return PlayState.STOP;
            }
            event.getController().setAnimation(new AnimationBuilder().addAnimation(clip, loop));
            return PlayState.CONTINUE;
        }
    }
}
