package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.goblinknight.GoblinKnightEntity;
import com.dawnduskterminal.modules.creature.goblinknight.GoblinKnightEntity.Appearance;
import com.dawnduskterminal.modules.creature.goblinknight.content.GoblinKnight;
import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFItems;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class GoblinKnightTests {
    private static final List<EquipmentSlot> SLOTS = List.of(
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND);

    private GoblinKnightTests() {}

    @GameTest(template = "ddt_empty")
    @SuppressWarnings("deprecation")
    public static void appearanceSelectsArmorAndSurvivesReload(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 2, 3));
        var difficulty = level.getCurrentDifficultyAt(pos);
        var seeds = RandomSource.create(593);
        Set<Appearance> shielded = EnumSet.noneOf(Appearance.class);
        Set<Appearance> unshielded = EnumSet.noneOf(Appearance.class);
        Set<Item> weapons = new HashSet<>();
        for (int i = 0; i < 64; i++) {
            GoblinKnightEntity goblin = GoblinKnight.ENTITY.get().create(level);
            goblin.moveTo(pos, 0, 0);
            goblin.getRandom().setSeed(seeds.nextLong());
            goblin.finalizeSpawn(level, difficulty, i % 2 == 0 ? MobSpawnType.SPAWN_EGG : MobSpawnType.COMMAND, null);
            helper.assertTrue(goblin.getMaxHealth() == 60 && goblin.getHealth() == 60, "初始生命值应为 60。");
            helper.assertTrue(goblin.getVoicePitch() == 1.0F, "语音应以原始音高播放。");
            var appearance = goblin.getAppearance();
            var model = switch (appearance) {
                case SILVER -> GoblinKnightYsm.MAIN;
                case SILVER_WOODSTOCK -> GoblinKnightYsm.SILVER_WOODSTOCK;
                case PHANTOM -> GoblinKnightYsm.PHANTOM;
                case OLIVE_THISTLE -> GoblinKnightYsm.OLIVE_THISTLE;
            };
            helper.assertTrue(goblin.defaultYsmModel() == model, "外观与模型绑定不符。");
            helper.assertTrue(
                    model.scale() == 0.7F
                            && Math.abs(goblin.getBbWidth() - 0.525F) < 0.001F
                            && Math.abs(goblin.getBbHeight() - 1.553125F) < 0.001F
                            && Math.abs(goblin.getEyeHeight() - 1.232875F) < 0.001F,
                    "四种外观的碰撞箱和视线高度应与缩放后的头盔和眼睛对齐。");
            helper.assertTrue(goblin.getAttributeBaseValue(Attributes.KNOCKBACK_RESISTANCE) == 0.75D, "基础击退抗性应为 0.75。");
            boolean phantom = appearance == Appearance.PHANTOM || appearance == Appearance.OLIVE_THISTLE;
            checkItem(
                    helper,
                    goblin,
                    EquipmentSlot.HEAD,
                    phantom ? TFItems.PHANTOM_HELMET.get() : TFItems.KNIGHTMETAL_HELMET.get());
            checkItem(
                    helper,
                    goblin,
                    EquipmentSlot.CHEST,
                    phantom ? TFItems.PHANTOM_CHESTPLATE.get() : TFItems.KNIGHTMETAL_CHESTPLATE.get());
            checkItem(helper, goblin, EquipmentSlot.LEGS, TFItems.KNIGHTMETAL_LEGGINGS.get());
            checkItem(helper, goblin, EquipmentSlot.FEET, TFItems.KNIGHTMETAL_BOOTS.get());
            weapons.add(goblin.getMainHandItem().getItem());
            var held = goblin.getOffhandItem();
            if (!held.isEmpty()) {
                checkItem(
                        helper,
                        goblin,
                        EquipmentSlot.OFFHAND,
                        phantom ? PhantomShield.ITEM.get() : TFItems.KNIGHTMETAL_SHIELD.get());
                helper.assertTrue(goblin.hasShield(), "战斗逻辑未识别副手盾牌。");
            }
            for (var slot : SLOTS) {
                if (slot == EquipmentSlot.OFFHAND && held.isEmpty()) continue;
                var stack = goblin.getItemBySlot(slot);
                helper.assertTrue(stack.isEnchanted(), "装备缺少随机附魔，物品为 " + stack);
            }
            if ((held.isEmpty() ? unshielded : shielded).add(appearance)) {
                CompoundTag saved = goblin.saveWithoutId(new CompoundTag());
                GoblinKnightEntity copy = GoblinKnight.ENTITY.get().create(level);
                copy.load(saved);
                helper.assertTrue(copy.getAppearance() == appearance, "重新加载后外观发生改变。");
                for (var slot : SLOTS) {
                    helper.assertTrue(
                            ItemStack.matches(copy.getItemBySlot(slot), goblin.getItemBySlot(slot)), "重新加载后装备或附魔发生改变。");
                }
            }
        }
        helper.assertTrue(shielded.size() == 4 && unshielded.size() == 4, "四种外观均应能生成持盾与未持盾的个体。");
        helper.assertTrue(
                weapons.equals(Set.of(
                        TFItems.KNIGHTMETAL_SWORD.get(),
                        TFItems.KNIGHTMETAL_AXE.get(),
                        TFItems.KNIGHTMETAL_PICKAXE.get(),
                        TFItems.BLOCK_AND_CHAIN.get())),
                "主手应能抽取骑士剑、斧、镐与链锤。");
        helper.succeed();
    }

    private static void checkItem(GameTestHelper helper, GoblinKnightEntity entity, EquipmentSlot slot, Item item) {
        helper.assertTrue(entity.getItemBySlot(slot).is(item), entity.getAppearance() + " 的装备槽位不符，槽位为 " + slot);
    }
}
