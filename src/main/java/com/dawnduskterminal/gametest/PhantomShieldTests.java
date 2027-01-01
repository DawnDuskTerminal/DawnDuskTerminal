package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class PhantomShieldTests {
    private PhantomShieldTests() {}

    @GameTest(template = "ddt_empty")
    public static void phantomShieldMatchesVanilla(GameTestHelper helper) {
        ItemStack stack = PhantomShield.ITEM.toStack();
        ItemStack vanilla = new ItemStack(Items.SHIELD);
        helper.assertTrue(stack.getMaxDamage() == vanilla.getMaxDamage(), "shield durability");
        helper.assertTrue(stack.getMaxStackSize() == 1, "shield stack size");
        helper.assertTrue(stack.is(Tags.Items.TOOLS_SHIELD), "shield tag");
        helper.assertTrue(stack.canPerformAction(ItemAbilities.SHIELD_BLOCK), "shield ability");
        helper.assertTrue(
                stack.getItem()
                        .isValidRepairItem(stack, new ItemStack(twilightforest.init.TFItems.KNIGHTMETAL_INGOT.get())),
                "knightmetal repair");
        helper.assertFalse(
                stack.getItem().isValidRepairItem(stack, new ItemStack(Items.OAK_PLANKS)), "no plank repair");
        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        helper.assertTrue(
                stack.supportsEnchantment(enchantments.getHolderOrThrow(Enchantments.UNBREAKING)), "unbreaking");
        helper.assertTrue(stack.supportsEnchantment(enchantments.getHolderOrThrow(Enchantments.MENDING)), "mending");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void phantomShieldReducesDamageOnceWhileHeld(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(9, PhantomShield.ITEM.toStack());
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        checkDamage(helper, player, 10);
        player.setItemInHand(InteractionHand.MAIN_HAND, PhantomShield.ITEM.toStack());
        checkDamage(helper, player, 9);
        player.setItemInHand(InteractionHand.OFF_HAND, PhantomShield.ITEM.toStack());
        checkDamage(helper, player, 9);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        checkDamage(helper, player, 9);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        checkDamage(helper, player, 10);

        Zombie mob = new Zombie(helper.getLevel());
        mob.setItemInHand(InteractionHand.OFF_HAND, PhantomShield.ITEM.toStack());
        checkDamage(helper, mob, 9);
        helper.succeed();
    }

    private static void checkDamage(GameTestHelper helper, LivingEntity entity, float expected) {
        entity.setHealth(entity.getMaxHealth());
        entity.invulnerableTime = 0;
        entity.hurt(entity.damageSources().generic(), 10);
        float actual = entity.getMaxHealth() - entity.getHealth();
        helper.assertTrue(Math.abs(actual - expected) < 0.001F, "expected damage " + expected + ", got " + actual);
    }

    @GameTest(template = "ddt_empty")
    public static void phantomShieldBlocksAndTakesAxeCooldown(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new BlockPos(3, 4, 3)).getCenter());
        ItemStack shield = PhantomShield.ITEM.toStack();
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        shield.use(helper.getLevel(), player, InteractionHand.OFF_HAND);
        for (int i = 0; i < ShieldItem.EFFECTIVE_BLOCK_DELAY; i++) {
            helper.assertFalse(player.isBlocking(), "the vanilla raising delay must apply");
            player.tick();
        }
        helper.assertTrue(player.isBlocking(), "raised shield must block");
        player.setYHeadRot(0);
        Player attacker = helper.makeMockPlayer(GameType.SURVIVAL);
        attacker.setPos(player.position().add(0, 0, 2));
        attacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        float before = player.getHealth();
        player.hurt(player.damageSources().playerAttack(attacker), 6);
        helper.assertTrue(player.getHealth() == before, "a frontal hit must be fully blocked");
        helper.assertTrue(shield.getDamageValue() == 7, "passive reduction must not reduce shield wear");
        helper.assertTrue(player.getCooldowns().isOnCooldown(shield.getItem()), "axe must disable the held shield");
        checkDamage(helper, player, 9);
        helper.succeed();
    }
}
