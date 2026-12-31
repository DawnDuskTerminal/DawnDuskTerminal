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
    // 标签索引仅对构建它的动画文件实例有效，同名资源重新加载后也须重建。
    private AnimationFile indexedFile;
    private final SwingState swingState = new SwingState();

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
            return play(event, null);
        }
        ItemStack stack = entity.getItemInHand(hand);
        String prefix = hand == InteractionHand.MAIN_HAND ? "hold_mainhand" : "hold_offhand";
        String kind = CrossbowItem.isCharged(stack) && stack.getItem() instanceof CrossbowItem
                ? "charged_crossbow"
                : itemKind(stack);
        return play(event, specific(prefix, stack, kind));
    }

    private PlayState swing(AnimationEvent<?> event) {
        String clip = null;
        if (entity.swinging && !entity.isSleeping()) {
            InteractionHand hand = entity.swingingArm;
            ItemStack stack = entity.getItemInHand(hand);
            boolean main = hand == InteractionHand.MAIN_HAND;
            clip = specific(main ? "swing" : "swing_offhand", stack, itemKind(stack));
            if (clip == null) {
                String fallback = main ? "swing_hand" : "swing_offhand";
                if (animatable.hasClip(fallback)) clip = fallback;
            }
        }
        return swingState.play(
                event.getController(), animatable.swingSequence(), entity.swinging, entity.isSleeping(), clip);
    }

    static final class SwingState {
        // 动画实例可能在挥击开始后才创建，此时首次观察到的序号为零。
        private long seen = -1;
        private boolean interrupted;

        PlayState play(
                AnimationController<?> controller,
                long sequence,
                boolean swinging,
                boolean sleeping,
                @Nullable String clip) {
            if (sleeping || (swinging && clip == null)) {
                seen = sequence;
                interrupted = true;
                return PlayState.STOP;
            }
            if (!swinging) {
                // 原版挥击结束后仅保留单次动作的尾段，循环与保持动作须立即释放。
                var current = controller.getCurrentAnimation();
                return !interrupted && current != null && current.loop == EDefaultLoopTypes.PLAY_ONCE
                        ? PlayState.CONTINUE
                        : PlayState.STOP;
            }
            if (seen != sequence) {
                seen = sequence;
                interrupted = false;
                controller.markNeedsReload();
            }
            if (interrupted) return PlayState.STOP;
            controller.setAnimation(new AnimationBuilder().addAnimation(clip));
            return PlayState.CONTINUE;
        }
    }

    private PlayState use(AnimationEvent<?> event) {
        if (!entity.isUsingItem() || entity.isSleeping()) {
            return play(event, null);
        }
        ItemStack stack = entity.getUseItem();
        String prefix = entity.getUsedItemHand() == InteractionHand.MAIN_HAND ? "use_mainhand" : "use_offhand";
        String kind = stack.getUseAnimation().name().toLowerCase(Locale.ROOT);
        String clip = specific(prefix, stack, itemKind(stack));
        return play(event, clip != null ? clip : animatable.hasClip(prefix) ? prefix : null);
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
        String category = categoryClip(file, prefix, kind);
        if (category != null) {
            return category;
        }
        UseAnim use = stack.getUseAnimation();
        String useClip = prefix + ":" + use.name().toLowerCase(Locale.ROOT);
        return use != UseAnim.NONE && file.getAnimation(useClip) != null ? useClip : null;
    }

    @Nullable
    static String categoryClip(AnimationFile file, String prefix, String kind) {
        String category = prefix + ":" + kind;
        if (file.getAnimation(category) != null) return category;
        if (kind.equals("fishing_rod") && (prefix.equals("hold_mainhand") || prefix.equals("hold_offhand"))) {
            String alias = prefix + ":fishing";
            if (file.getAnimation(alias) != null) return alias;
        }
        return null;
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

    static PlayState play(AnimationEvent<?> event, @Nullable String clip) {
        if (clip == null) {
            event.getController().markNeedsReload();
            return PlayState.STOP;
        }
        event.getController().setAnimation(new AnimationBuilder().addAnimation(clip));
        return PlayState.CONTINUE;
    }
}
