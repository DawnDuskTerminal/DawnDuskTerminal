package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.content.Experiment047;
import com.dawnduskterminal.modules.experiment.content.Experiment048;
import com.dawnduskterminal.modules.experiment.content.Experiment049;
import com.dawnduskterminal.modules.experiment.content.Experiment050;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.TranslucentBuiltBlock;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFSounds;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UpgradeSlotTests {
    private UpgradeSlotTests() {}

    private static ItemStack rune(TowerRune rune) {
        return new ItemStack(TowerRunes.block(rune));
    }

    @GameTest(template = "ddt_empty")
    public static void towerInventoryRightClickRoundTrips(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var menu = player.inventoryMenu;
        int index = InventoryMenu.INV_SLOT_START;
        var sword = Experiment036.ITEM.toStack();
        sword.setDamageValue(79);
        menu.getSlot(index).set(sword);
        var trap = rune(TowerRune.GHAST_TRAP);
        trap.set(DataComponents.CUSTOM_NAME, Component.literal("北塔"));
        menu.setCarried(trap.copyWithCount(3));
        menu.clicked(index, 1, ClickType.PICKUP, player);
        helper.assertTrue(
                menu.getCarried().getCount() == 2 && UpgradeSlot.get(sword) == TowerRune.GHAST_TRAP, "一次右键应当仅安装一枚符文。");
        menu.clicked(index, 1, ClickType.PICKUP, player);
        helper.assertTrue(
                menu.getCarried().getCount() == 2 && menu.getSlot(index).getItem() == sword, "重复安装完全相同的符文不应消耗物品。");
        var registry = helper.getLevel().registryAccess();
        var loaded = ItemStack.parse(registry, sword.save(registry)).orElseThrow();
        menu.getSlot(index).set(loaded);
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(index, 1, ClickType.PICKUP, player);
        helper.assertTrue(
                ItemStack.matches(menu.getCarried(), trap)
                        && loaded.getDamageValue() == 79
                        && UpgradeSlot.get(loaded) == TowerRune.NONE,
                "存档重载后应完整返还原符文并保留装备耐久。");
        menu.setCarried(rune(TowerRune.EXPERIMENT_069));
        menu.clicked(index, 1, ClickType.PICKUP, player);
        helper.assertTrue(
                menu.getSlot(index).getItem() == loaded
                        && menu.getCarried().getCount() == 1
                        && UpgradeSlot.get(loaded) == TowerRune.NONE,
                "不兼容的符文不得装入高塔剑。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerInventoryExchangesEquippedRunes(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var menu = player.inventoryMenu;
        int index = InventoryMenu.ARMOR_SLOT_END - 1;
        var boots = Experiment050.ITEM.toStack();
        boots.setDamageValue(13);
        menu.getSlot(index).set(boots);
        var first = rune(TowerRune.CARMINITE_BUILDER);
        first.set(DataComponents.CUSTOM_NAME, Component.literal("北塔"));
        var second = rune(TowerRune.REAPPEARING_BLOCK);
        second.set(DataComponents.CUSTOM_NAME, Component.literal("南塔"));
        UpgradeSlot.install(boots, first.copy());
        menu.setCarried(second.copy());
        menu.clicked(index, 1, ClickType.PICKUP, player);
        helper.assertTrue(
                menu.getSlot(index).getItem() == boots
                        && boots.getDamageValue() == 13
                        && ItemStack.matches(menu.getCarried(), first)
                        && ItemStack.matches(UpgradeSlot.ingredient(boots), second),
                "右键替换穿戴中的符文应将原符文交还鼠标，并保留装备和两枚符文的数据。");
        menu.clicked(index, 1, ClickType.PICKUP, player);
        helper.assertTrue(
                ItemStack.matches(menu.getCarried(), second) && ItemStack.matches(UpgradeSlot.ingredient(boots), first),
                "再次右键应能换回原符文。");
        menu.setCarried(rune(TowerRune.CARMINITE_BUILDER));
        menu.clicked(index, 1, ClickType.PICKUP, player);
        helper.assertTrue(
                ItemStack.matches(menu.getCarried(), first)
                        && ItemStack.matches(UpgradeSlot.ingredient(boots), rune(TowerRune.CARMINITE_BUILDER)),
                "同类但名称不同的两枚符文也应能交换。");
        menu.setCarried(rune(TowerRune.GHAST_TRAP));
        menu.clicked(index, 1, ClickType.PICKUP, player);
        helper.assertTrue(
                ItemStack.matches(menu.getCarried(), rune(TowerRune.GHAST_TRAP))
                        && ItemStack.matches(UpgradeSlot.ingredient(boots), rune(TowerRune.CARMINITE_BUILDER)),
                "不兼容的符文不得替换已安装的符文。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerInventoryExchangesStackedRunesWithoutLoss(GameTestHelper helper) {
        for (var mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            var player = helper.makeMockPlayer(mode);
            player.getAbilities().instabuild = mode.isCreative();
            var inventory = player.getInventory();
            for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) inventory.setItem(i, new ItemStack(Items.STONE, 64));
            var menu = player.inventoryMenu;
            int index = InventoryMenu.INV_SLOT_START;
            var pick = Experiment037.ITEM.toStack();
            menu.getSlot(index).set(pick);
            var oldRune = rune(TowerRune.GHAST_TRAP);
            oldRune.set(DataComponents.CUSTOM_NAME, Component.literal("北塔"));
            var newRune = rune(TowerRune.EXPERIMENT_069);
            UpgradeSlot.install(pick, oldRune.copy());
            menu.setCarried(newRune.copyWithCount(3));
            menu.clicked(index, 1, ClickType.PICKUP, player);
            helper.assertTrue(
                    ItemStack.matches(menu.getCarried(), newRune.copyWithCount(3))
                            && ItemStack.matches(UpgradeSlot.ingredient(pick), oldRune),
                    "背包没有位置接收原符文时，应保留鼠标上的整叠符文和装备中的符文。");
            inventory.setItem(0, oldRune.copyWithCount(63));
            menu.clicked(index, 1, ClickType.PICKUP, player);
            helper.assertTrue(
                    ItemStack.matches(inventory.getItem(0), oldRune.copyWithCount(64))
                            && ItemStack.matches(menu.getCarried(), newRune.copyWithCount(2))
                            && ItemStack.matches(UpgradeSlot.ingredient(pick), newRune),
                    "手持多枚符文替换时，应仅安装一枚并将原符文并入背包中的同类物品栈。");
            menu.setCarried(oldRune.copy());
            menu.clicked(index, 1, ClickType.PICKUP, player);
            helper.assertTrue(
                    ItemStack.matches(menu.getCarried(), newRune)
                            && ItemStack.matches(UpgradeSlot.ingredient(pick), oldRune),
                    "背包已满时，鼠标上的单枚符文仍应能与槽内符文直接交换。");
            inventory.setItem(1, ItemStack.EMPTY);
            menu.setCarried(newRune.copyWithCount(2));
            menu.clicked(index, 1, ClickType.PICKUP, player);
            helper.assertTrue(
                    ItemStack.matches(inventory.getItem(1), oldRune)
                            && ItemStack.matches(menu.getCarried(), newRune)
                            && ItemStack.matches(UpgradeSlot.ingredient(pick), newRune),
                    "原符文无法合并时，应完整放入背包空格。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerInventorySoundsFollowSuccessfulClicks(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var menu = player.inventoryMenu;
        int index = InventoryMenu.INV_SLOT_START;
        menu.getSlot(index).set(Experiment036.ITEM.toStack());
        menu.setCarried(rune(TowerRune.GHAST_TRAP).copyWithCount(2));
        var played = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = played::add;
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            menu.clicked(index, 1, ClickType.PICKUP, player);
            menu.clicked(index, 1, ClickType.PICKUP, player);
            menu.setCarried(rune(TowerRune.REAPPEARING_BLOCK));
            menu.clicked(index, 1, ClickType.PICKUP, player);
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(index, 1, ClickType.PICKUP, player);
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.assertTrue(played.size() == 6, "安装、替换与卸下时应各播放两种声音，重复安装不应发声。");
        for (int i : new int[] {0, 2, 4}) {
            boolean installing = i != 4;
            var equip = played.get(i);
            var change = played.get(i + 1);
            helper.assertTrue(
                    equip.getSound() != null
                            && equip.getSound().value() == SoundEvents.ARMOR_EQUIP_IRON.value()
                            && equip.getSource() == SoundSource.PLAYERS
                            && equip.getNewVolume() == 0.7F
                            && equip.getNewPitch() == (installing ? 1.0F : 0.9F),
                    "装卸时应播放盔甲音效。");
            helper.assertTrue(
                    change.getSound() != null
                            && change.getSound().value()
                                    == (installing ? TFSounds.REAPPEAR_BLOCK.get() : TFSounds.REAPPEAR_POOF.get())
                            && change.getSource() == SoundSource.BLOCKS
                            && change.getNewVolume() == 0.3F
                            && change.getNewPitch() == (installing ? 0.3F : 0.5F),
                    "装卸时应同时播放对应的重现方块音效。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerUpgradeCompatibilityAndTooltips(GameTestHelper helper) {
        var items = List.of(
                Experiment036.ITEM,
                Experiment037.ITEM,
                Experiment038.ITEM,
                Experiment040.ITEM,
                Experiment041.ITEM,
                Experiment047.ITEM,
                Experiment048.ITEM,
                Experiment049.ITEM,
                Experiment050.ITEM);
        for (var item : items) {
            var stack = item.toStack();
            var lines = new ArrayList<Component>();
            stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
            helper.assertTrue(
                    UpgradeSlot.hasSlot(stack)
                            && lines.getLast().equals(UpgradeSlot.title(stack))
                            && lines.getLast().getContents() instanceof TranslatableContents key
                            && key.getKey().equals(UpgradeSlot.PREFIX + "empty"),
                    "空槽必须显示未安装强化槽的提示。");
            int accepted = 0;
            for (var rune : TowerRune.VALUES) {
                var input = rune(rune);
                if (!UpgradeSlot.install(stack, input)) {
                    helper.assertTrue(input.getCount() == 1, "拒绝安装不得损失符文。");
                    continue;
                }
                accepted++;
                lines.clear();
                stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
                helper.assertTrue(
                        input.isEmpty()
                                && UpgradeSlot.get(stack) == rune
                                && lines.get(lines.size() - 2).equals(UpgradeSlot.title(stack))
                                && lines.getLast().getContents() instanceof TranslatableContents key
                                && key.getKey().endsWith("." + rune.getSerializedName()),
                        "强化说明必须对应槽内的符文。");
                helper.assertTrue(ItemStack.matches(UpgradeSlot.remove(stack), rune(rune)), "卸下的符文类型或数量不正确。");
            }
            boolean eight = stack.is(Experiment036.ITEM) || UpgradeSlot.isTool(stack) || stack.is(Experiment050.ITEM);
            helper.assertTrue(accepted == (eight ? 8 : 7), "每件装备可用的符文数量不正确。");
            helper.assertTrue(UpgradeSlot.accepts(stack, TowerRune.EXPERIMENT_052), "九件高塔装备均应接受 052 符文。");
        }
        helper.assertFalse(
                UpgradeSlot.install(new ItemStack(Items.DIAMOND_SWORD), rune(TowerRune.GHAST_TRAP)), "普通装备不得安装高塔符文。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerRepairNeverDiscardsRunes(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var first = Experiment036.ITEM.toStack();
        first.setDamageValue(1200);
        var second = first.copy();
        UpgradeSlot.install(second, rune(TowerRune.GHAST_TRAP));
        var recipe = new RepairItemRecipe(CraftingBookCategory.MISC);
        var input = CraftingInput.of(2, 1, List.of(first, second));
        var repaired = recipe.assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(
                UpgradeSlot.get(repaired) == TowerRune.GHAST_TRAP && repaired.getDamageValue() < 1200,
                "工作台修理必须保留唯一的符文。");
        UpgradeSlot.install(first, rune(TowerRune.REAPPEARING_BLOCK));
        helper.assertFalse(recipe.matches(input, helper.getLevel()), "工作台不应吞掉多余的符文。");
        var anvil = new AnvilMenu(1, player.getInventory());
        var grindstone = new GrindstoneMenu(2, player.getInventory());
        for (var menu : List.of(anvil, grindstone)) {
            menu.getSlot(0).set(first.copy());
            menu.getSlot(1).set(second.copy());
            helper.assertTrue(menu.getSlot(2).getItem().isEmpty(), "修理时不应损失第二件装备上的符文。");
            var material = second.copy();
            UpgradeSlot.remove(material);
            menu.getSlot(1).set(material);
            helper.assertTrue(
                    UpgradeSlot.get(menu.getSlot(2).getItem()) == TowerRune.REAPPEARING_BLOCK, "修理后应保留首件装备的原有符文。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerGuardOnlyReducesDamageWhileHeld(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(4.5, 1, 6.5)), 0, 0);
        var axe = Experiment041.ITEM.toStack();
        UpgradeSlot.install(axe, rune(TowerRune.ANTIBUILDER));
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        var monster = helper.spawn(EntityType.ZOMBIE, 4, 1, 4);
        CommonHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.isUsingItem() && axe.getUseAnimation() == UseAnim.BLOCK, "反建符文应启用持械格挡。");
        player.hurt(player.damageSources().mobAttack(monster), 6);
        helper.assertTrue(player.getHealth() == 16.5F, "格挡应立即生效，来自背后的 6 点伤害应降至 3.5 点。");
        player.hurt(player.damageSources().mobAttack(monster), 10);
        helper.assertTrue(player.getHealth() == 14, "受击冷却期间只应对 4 点差额应用格挡，实际承受 2.5 点伤害。");
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().anvil(monster), 5);
        helper.assertTrue(player.getHealth() == 11 && axe.getDamageValue() == 0, "旧式格挡应降低绕过盾牌的铁砧伤害，且不消耗工具耐久。");
        player.releaseUsingItem();
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().mobAttack(monster), 6);
        helper.assertTrue(player.getHealth() == 5, "停止格挡后不应继续减伤。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerSwordGuardPrecedesArmor(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(4.5, 1, 2.5)), 0, 0);
        player.setNoGravity(true);
        var sword = Experiment036.ITEM.toStack();
        UpgradeSlot.install(sword, rune(TowerRune.ANTIBUILDER));
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.getAttribute(Attributes.ARMOR).setBaseValue(10);
        CommonHooks.onItemRightClick(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getUseItemRemainingTicks() == 72000, "高塔剑应沿用旧式格挡的持续时间。");
        for (int i = 0; i < 6; i++) player.tick();
        var attacker = helper.spawn(EntityType.ZOMBIE, 4, 1, 4);
        player.setYHeadRot(0);
        player.hurt(player.damageSources().mobAttack(attacker), 9);
        helper.assertTrue(
                player.getHealth() == 16.5F && sword.getDamageValue() == 0,
                "正面攻击应先由格挡将 9 点伤害降至 5 点，再由 10 点护甲降至 3.5 点。");
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().fall(), 4);
        helper.assertTrue(player.getHealth() == 12.5F, "绕过护甲的摔落伤害不应被格挡。");
        player.releaseUsingItem();
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerBuilderSpendsDurabilityAndExpires(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var tool = Experiment037.ITEM.toStack();
        UpgradeSlot.install(tool, rune(TowerRune.CARMINITE_BUILDER));
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(6, 2, 6));
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos.above()), Direction.UP, pos, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        tool.useOn(context);
        helper.assertTrue(
                level.getBlockState(pos.above()).is(TFBlocks.BUILT_BLOCK.get()) && tool.getDamageValue() == 1,
                "建造应放置临时方块并消耗一点耐久。");
        tool.useOn(context);
        helper.assertTrue(tool.getDamageValue() == 1, "重复放置失败不得消耗耐久。");
        helper.runAfterDelay(
                62,
                () -> helper.assertFalse(
                        level.getBlockState(pos.above()).getValue(TranslucentBuiltBlock.ACTIVE), "构建方块应先保持未激活状态。"));
        helper.runAfterDelay(
                66,
                () -> helper.assertTrue(
                        level.getBlockState(pos.above()).getValue(TranslucentBuiltBlock.ACTIVE),
                        "停工六十刻加四刻后，构建方块应进入回收阶段。"));
        helper.runAfterDelay(76, () -> {
            helper.assertTrue(level.isEmptyBlock(pos.above()), "建造方块到期后应自行消失。");
            helper.succeed();
        });
    }
}
