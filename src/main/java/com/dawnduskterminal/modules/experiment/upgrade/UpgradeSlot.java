package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.content.Experiment050;
import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.item.TowerRuneItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.GrindstoneEvent;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFSounds;

import java.util.List;

/** 高塔装备的单个多功能槽位。物品栏、战斗和渲染共用同一份适配规则。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class UpgradeSlot {
    public static final String PREFIX = "tooltip.dawnduskterminal.tower_upgrade.";

    private UpgradeSlot() {}

    public static boolean isTool(ItemStack gear) {
        return gear.is(Experiment037.ITEM.get())
                || gear.is(Experiment038.ITEM.get())
                || gear.is(Experiment040.ITEM.get())
                || gear.is(Experiment041.ITEM.get());
    }

    static boolean isHandGear(ItemStack gear) {
        return gear.is(Experiment036.ITEM) || isTool(gear);
    }

    public static boolean hasSlot(ItemStack gear) {
        return gear.getItem() instanceof ExperimentArmorItem || isHandGear(gear);
    }

    public static boolean accepts(ItemStack gear, TowerRune rune) {
        if (gear.getItem() instanceof ExperimentArmorItem) {
            return switch (rune) {
                case REAPPEARING_BLOCK,
                        TOWERDEV_BUILDER_TYPE2,
                        ANTIBUILDER,
                        ANTIBUILDER_TYPE2,
                        E_115_REGENERATOR,
                        EXPERIMENT_065,
                        EXPERIMENT_052 -> true;
                case CARMINITE_BUILDER -> gear.is(Experiment050.ITEM.get());
                default -> false;
            };
        }
        boolean sword = gear.is(Experiment036.ITEM.get());
        if (!sword && !isTool(gear)) return false;
        return switch (rune) {
            case GHAST_TRAP,
                    REAPPEARING_BLOCK,
                    ENCASED_FIRE_JET,
                    ENCASED_SMOKER,
                    CARMINITE_BUILDER,
                    ANTIBUILDER,
                    EXPERIMENT_052 -> true;
            case EXPERIMENT_065 -> sword;
            case EXPERIMENT_069 -> !sword;
            default -> false;
        };
    }

    public static ItemStack ingredient(ItemStack gear) {
        var contents = gear.get(DataComponentRegistry.UPGRADE);
        return contents == null ? ItemStack.EMPTY : contents.copyOne();
    }

    public static TowerRune get(ItemStack gear) {
        var contents = gear.get(DataComponentRegistry.UPGRADE);
        if (contents != null && contents.getSlots() == 1) {
            for (var stack : contents.nonEmptyItems()) {
                if (stack.getItem() instanceof TowerRuneItem item && accepts(gear, item.rune())) return item.rune();
            }
        }
        return TowerRune.NONE;
    }

    public static boolean install(ItemStack gear, ItemStack ingredient) {
        return install(gear, ingredient, null);
    }

    private static boolean install(ItemStack gear, ItemStack ingredient, @Nullable ItemStackedOnOtherEvent click) {
        if (gear.getCount() != 1
                || !(ingredient.getItem() instanceof TowerRuneItem item)
                || !accepts(gear, item.rune())) {
            return false;
        }
        if (gear.has(DataComponentRegistry.UPGRADE)) {
            if (click == null || get(gear) == TowerRune.NONE) return false;
            var previous = ingredient(gear);
            if (ItemStack.isSameItemSameComponents(previous, ingredient)) return false;
            // 先返还原符文，确认有位置接收后再扣除一枚新符文并改写槽位。
            if (ingredient.getCount() == 1) {
                if (!click.getCarriedSlotAccess().set(previous)) return false;
            } else {
                var inventory = click.getPlayer().getInventory();
                int slot = inventory.getSlotWithRemainingSpace(previous);
                if (slot < 0) slot = inventory.getFreeSlot();
                // 创造模式下，直接向已满的背包插入会销毁剩余物品。
                if (slot < 0 || !inventory.add(slot, previous)) return false;
            }
        }
        gear.set(DataComponentRegistry.UPGRADE, ItemContainerContents.fromItems(List.of(ingredient.split(1))));
        return true;
    }

    public static ItemStack remove(ItemStack gear) {
        var contents = gear.remove(DataComponentRegistry.UPGRADE);
        return contents == null ? ItemStack.EMPTY : contents.copyOne();
    }

    @SubscribeEvent
    public static void click(ItemStackedOnOtherEvent event) {
        var player = event.getPlayer();
        var slot = event.getSlot();
        if (event.getClickAction() != ClickAction.SECONDARY
                || player.isSpectator()
                || slot.container != player.getInventory()
                || !slot.allowModification(player)) return;
        var gear = event.getStackedOnItem();
        var carried = event.getCarriedItem();
        if (!hasSlot(gear)) return;
        boolean installing = !carried.isEmpty();
        if (installing) {
            if (!(carried.getItem() instanceof TowerRuneItem)) return;
            // 不兼容或无法返还原符文时，也应阻止原版交换装备和鼠标上的物品。
            event.setCanceled(true);
            if (!install(gear, carried, event)) return;
        } else {
            if (get(gear) == TowerRune.NONE || !event.getCarriedSlotAccess().set(ingredient(gear))) return;
            remove(gear);
            event.setCanceled(true);
        }
        slot.setChanged();
        play(player, installing);
    }

    // 铁砧与砂轮只保留第一件物品的组件，第二件上的符文必须先取下。
    @SubscribeEvent
    public static void anvil(AnvilUpdateEvent event) {
        if (event.getRight().has(DataComponentRegistry.UPGRADE)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void grindstone(GrindstoneEvent.OnPlaceItem event) {
        if (!event.getTopItem().isEmpty() && event.getBottomItem().has(DataComponentRegistry.UPGRADE))
            event.setCanceled(true);
    }

    public static void play(Player player, boolean installing) {
        // 两端均处理物品栏点击。服务端仅向旁人发送，操作者由客户端同步播放。
        player.level()
                .playSound(
                        player,
                        player.blockPosition(),
                        SoundEvents.ARMOR_EQUIP_IRON.value(),
                        SoundSource.PLAYERS,
                        0.7F,
                        installing ? 1.0F : 0.9F);
        sound(player, player, !installing);
    }

    public static void reappear(Player player, boolean opening) {
        sound(player, null, opening);
    }

    /** 音量和音高取自暮色森林 VanishingBlock.tick 的消失与重现分支。 */
    private static void sound(Player player, @Nullable Player excluded, boolean opening) {
        player.level()
                .playSound(
                        excluded,
                        player.blockPosition(),
                        opening ? TFSounds.REAPPEAR_POOF.get() : TFSounds.REAPPEAR_BLOCK.get(),
                        SoundSource.BLOCKS,
                        0.3F,
                        opening ? 0.5F : 0.3F);
    }

    public static Component title(ItemStack gear) {
        if (get(gear) == TowerRune.NONE) {
            return Component.translatable(PREFIX + "empty").withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable(PREFIX + "installed", ingredient(gear).getHoverName())
                .withStyle(ChatFormatting.AQUA);
    }

    public static void describe(ItemStack gear, List<Component> tooltip) {
        TowerRune rune = get(gear);
        tooltip.add(title(gear));
        if (rune == TowerRune.NONE) return;
        String group = gear.getItem() instanceof ExperimentArmorItem
                ? "armor."
                : isTool(gear) && (rune == TowerRune.GHAST_TRAP || rune == TowerRune.REAPPEARING_BLOCK)
                        ? "tool."
                        : "hand.";
        tooltip.add(Component.translatable(PREFIX + group + rune.getSerializedName())
                .withStyle(ChatFormatting.GRAY));
    }
}
