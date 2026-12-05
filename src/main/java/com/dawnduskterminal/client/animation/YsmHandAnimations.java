package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.PlayState;
import com.dawnduskterminal.geckolib3.core.builder.AnimationBuilder;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import com.dawnduskterminal.geckolib3.core.controller.AnimationController;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.UseAnim;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class YsmHandAnimations {
    private final YsmAnimatable<?> animatable;
    private final LivingEntity entity;
    private final Map<String, List<TagClip>> tags = new HashMap<>();
    private AnimationFile indexedFile;

    private record TagClip(TagKey<Item> tag, String clip) {}

    YsmHandAnimations(YsmAnimatable<?> animatable, LivingEntity entity) {
        this.animatable = animatable;
        this.entity = entity;
    }

    void register() {
        animatable.addAnimationController(new AnimationController<>(
                animatable, "hold_offhand", 0, event -> hold(event, InteractionHand.OFF_HAND)));
        animatable.addAnimationController(new AnimationController<>(
                animatable, "hold_mainhand", 0, event -> hold(event, InteractionHand.MAIN_HAND)));
        animatable.addAnimationController(new AnimationController<>(animatable, "swing", 2, this::swing));
        animatable.addAnimationController(new AnimationController<>(animatable, "use", 2, this::use));
    }

    private PlayState hold(AnimationEvent<?> event, InteractionHand hand) {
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

    private PlayState swing(AnimationEvent<?> event) {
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
        return play(event, clip != null ? clip : main ? "swing_hand" : "swing_offhand", EDefaultLoopTypes.PLAY_ONCE);
    }

    private PlayState use(AnimationEvent<?> event) {
        if (!entity.isUsingItem() || entity.isSleeping()) {
            return play(event, null, null);
        }
        ItemStack stack = entity.getUseItem();
        String prefix = entity.getUsedItemHand() == InteractionHand.MAIN_HAND ? "use_mainhand" : "use_offhand";
        String kind = stack.getUseAnimation().name().toLowerCase(Locale.ROOT);
        String clip = specific(prefix, stack, itemKind(stack));
        // 弓片段由作者指定在末帧保持，直至实体放箭或取消使用。
        return play(event, clip != null ? clip : prefix, kind.equals("bow") ? null : EDefaultLoopTypes.LOOP);
    }

    @Nullable
    private String specific(String prefix, ItemStack stack, String kind) {
        if (stack.isEmpty()) {
            return animatable.hasClip(prefix + ":empty") ? prefix + ":empty" : null;
        }
        String exact = prefix + "$" + BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (animatable.hasClip(exact)) {
            return exact;
        }
        var location = animatable.getAnimationFileLocation();
        if (location == null) {
            return null;
        }
        var file = YsmPacks.animations(location);
        if (file != indexedFile) {
            indexTagClips(file);
        }
        for (TagClip choice : tags.getOrDefault(prefix, List.of())) {
            if (stack.is(choice.tag())) {
                return choice.clip();
            }
        }
        String category = prefix + ":" + kind;
        if (file.getAnimation(category) != null) {
            return category;
        }
        UseAnim use = stack.getUseAnimation();
        String useClip = prefix + ":" + use.name().toLowerCase(Locale.ROOT);
        return use != UseAnim.NONE && file.getAnimation(useClip) != null ? useClip : null;
    }

    private void indexTagClips(AnimationFile file) {
        tags.clear();
        for (String clip : file.animations().keySet()) {
            int separator = clip.indexOf('#');
            if (separator <= 0) {
                continue;
            }
            var id = ResourceLocation.tryParse(clip.substring(separator + 1));
            if (id != null) {
                tags.computeIfAbsent(clip.substring(0, separator), key -> new ArrayList<>())
                        .add(new TagClip(TagKey.create(Registries.ITEM, id), clip));
            }
        }
        indexedFile = file;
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
            case BowItem ignored -> "bow";
            default -> "";
        };
    }

    private PlayState play(AnimationEvent<?> event, @Nullable String clip, @Nullable EDefaultLoopTypes loop) {
        if (clip == null || !animatable.hasClip(clip)) {
            event.getController().markNeedsReload();
            return PlayState.STOP;
        }
        event.getController().setAnimation(new AnimationBuilder().addAnimation(clip, loop));
        return PlayState.CONTINUE;
    }
}
