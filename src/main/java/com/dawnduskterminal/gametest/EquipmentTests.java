package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.ScarletMolybdArmor;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.item.EnchantableWeaponItem;
import com.dawnduskterminal.modules.equipment.item.PrismStaffItem;
import com.dawnduskterminal.modules.equipment.item.ScarletMolybdArmorItem;
import com.dawnduskterminal.modules.equipment.network.PrismBeamPayload;
import com.dawnduskterminal.modules.equipment.registry.ArmorMaterialRegistry;
import com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry;
import com.dawnduskterminal.modules.equipment.registry.TierRegistry;
import com.dawnduskterminal.modules.experiment.content.Experiment046;
import com.dawnduskterminal.modules.experiment.e052.content.Experiment052;
import com.dawnduskterminal.modules.experiment.entity.CarminiteBallEntity;
import com.dawnduskterminal.modules.experiment.entity.CarminiteFieldEntity;
import com.dawnduskterminal.modules.experiment.item.CarminiteStaffItem;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.terrain.content.SkygatePine;
import com.dawnduskterminal.modules.trophy.content.Trophies;
import com.mojang.serialization.DynamicOps;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterial.Layer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import twilightforest.init.TFItems;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 迁移过来的装备只能在这里验证到「数值与注册」，发射 命中 掉血 靠实机，只有反应场的形状有断言
 *
 * <p>护甲等级是任务里写死的要求：T1 对标钻石，也就是四件合计 20 点护甲、2 点韧性。这个数写成断言，
 * 以后调数值时会立刻发现
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class EquipmentTests {
    /** 钻石护甲四件合计的护甲点数 */
    private static final int DIAMOND_DEFENSE = 20;
    /** 钻石护甲的韧性 */
    private static final float DIAMOND_TOUGHNESS = 2.0F;
    /** 钻石护甲的耐久倍率 */
    private static final int DIAMOND_DURABILITY_FACTOR = 33;
    /** T2 四件合计的护甲点数 */
    private static final int T2_DEFENSE = 25;
    /** T2 每件的韧性，四件合计 14 */
    private static final float T2_TOUGHNESS = 3.5F;
    /** T2 的耐久倍率 */
    private static final int T2_DURABILITY_FACTOR = 37;
    /** T3 四件合计的护甲点数 */
    private static final int T3_DEFENSE = 30;
    /** T3 每件的韧性，四件合计 20 */
    private static final float T3_TOUGHNESS = 5.0F;

    private static final ArmorItem.Type[] SLOTS = {
        ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS,
    };

    @GameTest(template = "ddt_empty")
    public static void rangedWeaponsRequireTheirCraftingLayouts(GameTestHelper helper) {
        checkWeaponRecipe(
                helper,
                Weapons.FIREWORK_MACHINEBOW.get(),
                SkygatePine.SKYGATE_PINE_LOG_ITEM.get(),
                Materials.OCHRE.get(),
                Materials.STRING.get(),
                TFItems.TRIPLE_BOW.get(),
                Items.AIR,
                TFItems.TANNED_LEATHER.get());
        checkWeaponRecipe(
                helper,
                Weapons.PRISM_STAFF.get(),
                Materials.SKY_SLICES.get(),
                Trophies.SNOW_QUEEN_TROPHY.get(),
                Items.AIR,
                TFItems.TWILIGHT_SCEPTER.get(),
                Items.AIR,
                Items.BLAZE_ROD);
        checkWeaponRecipe(
                helper,
                Weapons.TEARS_OF_BLOOD.get(),
                TFItems.FIERY_TEARS.get(),
                ExperimentRegistry.textured().get(72).get(),
                LeatherBlocks.CARMINITED_LEATHER_ITEM.get(),
                TFItems.LIFEDRAIN_SCEPTER.get(),
                Items.AIR,
                Materials.SCARLET_MOLYBDENUM_INGOT.get());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void mothFanAndHornRequireTheirCraftingLayouts(GameTestHelper helper) {
        checkWeaponRecipe(
                helper,
                Weapons.NIGHT_MOTH.get(),
                Materials.CARID.get(),
                Materials.ILLUSTRIOUS_POWDER.get(),
                TFItems.GELATINOUS_SLIME_DROP.get(),
                TFItems.MOONWORM_QUEEN.get(),
                TFItems.RAVEN_FEATHER.get(),
                TFItems.STINGBERRY.get());
        checkWeaponRecipe(
                helper,
                Weapons.DEAD_MANS_FEATHER_FAN.get(),
                TFItems.MAGIC_MAP_FOCUS.get(),
                TFItems.MAGIC_MAP_FOCUS.get(),
                Materials.CARID.get(),
                TFItems.PEACOCK_FEATHER_FAN.get(),
                Materials.TRANSFORE.get(),
                TFItems.EXANIMATE_ESSENCE.get());
        checkWeaponRecipe(
                helper,
                Weapons.GREAT_HORN.get(),
                Materials.OCHRE.get(),
                Items.HOPPER,
                TFItems.KNIGHTMETAL_INGOT.get(),
                TFItems.CRUMBLE_HORN.get(),
                Items.AIR,
                TFItems.LIVEROOT.get());
        helper.succeed();
    }

    private static void checkWeaponRecipe(
            GameTestHelper helper,
            Item weapon,
            Item topCorner,
            Item top,
            Item side,
            Item center,
            Item bottomCorner,
            Item bottom) {
        var level = helper.getLevel();
        var grid = List.of(topCorner, top, topCorner, side, center, side, bottomCorner, bottom, bottomCorner);
        var stacks = grid.stream().map(Item::getDefaultInstance).collect(Collectors.toList());
        var input = CraftingInput.of(3, 3, stacks);
        var recipes = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipes.size() == 1, weapon + " 的材料布局应当仅匹配一条配方。");
        var recipe = recipes.getFirst().value();
        var result = recipe.assemble(input, level.registryAccess());
        helper.assertTrue(ItemStack.matches(result, new ItemStack(weapon)), "配方应当产出一件 " + weapon + "。");

        Collections.swap(stacks, 4, 7);
        helper.assertFalse(recipe.matches(CraftingInput.of(3, 3, stacks), level), weapon + " 的中央与下方材料不可互换。");
    }

    @GameTest(template = "ddt_empty")
    public static void activeLeatherArmorTotalsAndRepair(GameTestHelper helper) {
        int defense = 0;
        float toughness = 0;
        ItemStack skin = new ItemStack(LeatherBlocks.CARMINITED_LEATHER_ITEM.get());
        var level = helper.getLevel();
        for (int i = 0; i < SLOTS.length; i++) {
            ArmorItem item = EquipmentRegistry.CARMINITED_LEATHER_ARMOR.get(i).get();
            helper.assertTrue(item.getType() == SLOTS[i], "leather armor slot " + i);
            String pattern = switch (item.getType()) {
                case HELMET -> "###" + "# #";
                case CHESTPLATE -> "# #" + "###" + "###";
                case LEGGINGS -> "###" + "# #" + "# #";
                case BOOTS -> "# #" + "# #";
                default -> throw new AssertionError(item.getType());
            };
            var cells = pattern.chars()
                    .mapToObj(c -> c == '#' ? skin.copy() : ItemStack.EMPTY)
                    .toList();
            var input = CraftingInput.of(3, cells.size() / 3, cells);
            var recipes = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(
                    recipes.size() == 1
                            && recipes.getFirst()
                                    .value()
                                    .assemble(input, level.registryAccess())
                                    .is(item),
                    "expected a unique leather armor recipe for " + SLOTS[i]);
            helper.assertTrue(
                    item.isValidRepairItem(new ItemStack(item), skin), "active leather must repair its armor");
            defense += item.getDefense();
            toughness += item.getToughness();
        }
        helper.assertTrue(defense == 7 && toughness == 12, "expected 7 armor and 12 toughness");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void prismBeamPayloadPrecision(GameTestHelper helper) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            for (double x : new double[] {20_000_000.0, -20_000_000.0}) {
                Vec3 origin = new Vec3(x, 64.25, -x);
                var main = new PrismBeamPayload.Ray(origin.add(0.5, 0, 0), 300);
                var split = new PrismBeamPayload.Ray(main.end().add(0, 0, -0.5), 42);
                var beam = new PrismBeamPayload(origin, main, Collections.nCopies(PrismStaffItem.MAX_SUB_RAYS, split));
                var codec = PrismBeamPayload.Precise.STREAM_CODEC;
                buf.clear();
                codec.encode(buf, new PrismBeamPayload.Precise(beam));
                helper.assertTrue(codec.decode(buf).beam().equals(beam) && !buf.isReadable(), "Beam precision lost");
            }

            var legacy = new PrismBeamPayload(
                    new Vec3(1, 2, 3),
                    new PrismBeamPayload.Ray(new Vec3(4, 5, 6), 300),
                    List.of(new PrismBeamPayload.Ray(new Vec3(7, 8, 9), 42)));
            buf.clear();
            PrismBeamPayload.STREAM_CODEC.encode(buf, legacy);
            String legacyBytes = "3f80000040000000404000004080000040a0000040c00000ac020140e0000041000000411000002a";
            helper.assertTrue(ByteBufUtil.hexDump(buf).equals(legacyBytes), "Legacy beam layout changed");
            helper.assertTrue(PrismBeamPayload.STREAM_CODEC.decode(buf).equals(legacy), "Legacy beam unreadable");

            buf.clear();
            buf.writeVec3(Vec3.ZERO);
            buf.writeVec3(new Vec3(64, 0, 0));
            buf.writeVarInt(0);
            int countIndex = buf.writerIndex();
            buf.writeByte(0);
            var decoded = PrismBeamPayload.Precise.STREAM_CODEC.decode(buf).beam();
            helper.assertTrue(decoded.splits().isEmpty(), "Unexpected splits");
            buf.setByte(countIndex, PrismStaffItem.MAX_SUB_RAYS + 1);
            assertInvalidBeam(helper, buf);
            buf.setByte(countIndex, 0);
            buf.setDouble(0, Double.NaN);
            assertInvalidBeam(helper, buf);
            buf.setDouble(0, Double.POSITIVE_INFINITY);
            assertInvalidBeam(helper, buf);
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    private static void assertInvalidBeam(GameTestHelper helper, RegistryFriendlyByteBuf buf) {
        buf.readerIndex(0);
        try {
            PrismBeamPayload.Precise.STREAM_CODEC.decode(buf);
            helper.fail("Invalid prism beam accepted");
        } catch (DecoderException expected) {
            // 非法消息必须在生成粒子前被拒绝。
        }
    }

    @GameTest(template = "ddt_empty")
    public static void armorHasSlotAndDurabilityEnchantments(GameTestHelper helper) {
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof ArmorItem armor) || armor.getType() == ArmorItem.Type.BODY) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!DawnDuskTerminal.MOD_ID.equals(id.getNamespace())) {
                continue;
            }
            var slot = switch (armor.getType()) {
                case HELMET -> ItemTags.HEAD_ARMOR_ENCHANTABLE;
                case CHESTPLATE -> ItemTags.CHEST_ARMOR_ENCHANTABLE;
                case LEGGINGS -> ItemTags.LEG_ARMOR_ENCHANTABLE;
                case BOOTS -> ItemTags.FOOT_ARMOR_ENCHANTABLE;
                case BODY -> throw new AssertionError(id);
            };
            ItemStack stack = new ItemStack(armor);
            helper.assertTrue(stack.is(slot), id + " must accept slot enchantments");
            helper.assertTrue(stack.is(ItemTags.ARMOR_ENCHANTABLE), id + " must accept armor enchantments");
            helper.assertTrue(stack.is(ItemTags.EQUIPPABLE_ENCHANTABLE), id + " must accept equippable enchantments");
            helper.assertTrue(stack.is(ItemTags.DURABILITY_ENCHANTABLE), id + " must accept durability enchantments");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void scarletMolybdArmorMatchesT2(GameTestHelper helper) {
        ArmorMaterial material = ArmorMaterialRegistry.SCARLET_MOLYBDENUM.value();
        int defense = 0;
        for (ArmorItem.Type type : SLOTS) {
            defense += material.getDefense(type);
        }
        helper.assertTrue(defense == T2_DEFENSE, "T2 armor must total " + T2_DEFENSE + " defense, got " + defense);
        helper.assertTrue(
                material.toughness() == T2_TOUGHNESS,
                "T2 armor toughness must be " + T2_TOUGHNESS + ", got " + material.toughness());
        helper.assertTrue(
                material.enchantmentValue() == 15,
                "T2 armor enchantment value must be 15, got " + material.enchantmentValue());

        ArmorItem helmet = ScarletMolybdArmor.SCARLET_MOLYBD_HELMET.get();
        int expected = ArmorItem.Type.HELMET.getDurability(T2_DURABILITY_FACTOR);
        int actual = new ItemStack(helmet).getMaxDamage();
        helper.assertTrue(actual == expected, "helmet durability must be " + expected + ", got " + actual);

        // 四个部件必须是同一个材质，否则穿齐时属性会缺一块
        helper.assertTrue(
                ScarletMolybdArmor.SCARLET_MOLYBD_CHESTPLATE.get().getMaterial().value() == material,
                "chestplate must use the scarlet molybdenum material");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void carminiteMeleePoison(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (var entry : EquipmentRegistry.sets().get("carminite").items()) {
            if (entry.get() instanceof ArmorItem armor)
                player.setItemSlot(armor.getEquipmentSlot(), new ItemStack(armor));
        }
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, 4, 2, 4);
        cow.hurt(player.damageSources().playerAttack(player), 2);
        helper.assertTrue(cow.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "穿戴全套砷铅铁盔甲时近战应当使目标中毒。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void carminiteEquipmentIsRegistered(GameTestHelper helper) {
        helper.assertTrue(
                Experiment052.CARMINITE_BALL.get().getCategory() == MobCategory.MISC,
                "the carminite ball must be a MISC entity");
        helper.assertTrue(
                edible(Materials.COOKED_CARMIN_GHAST_MEAT.get()), "cooked carminite ghast meat must be edible");
        helper.assertTrue(edible(Materials.CARMINITE_GHAST_MEAT.get()), "raw carminite ghast meat must be edible");
        helper.assertTrue(
                Experiment046.ITEM.get() instanceof CarminiteStaffItem,
                "the reactor staff must be registered as a staff");

        ItemStack staff = new ItemStack(Experiment046.ITEM.get());
        helper.assertTrue(staff.getMaxDamage() == 128, "staff durability must be 128, got " + staff.getMaxDamage());
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, staff);
        helper.assertTrue(staff.use(helper.getLevel(), player, hand).getResult().consumesAction(), "背包没有弹药时仍应能发射砷铅铁球。");
        helper.assertTrue(!staff.hasFoil(), "未附魔的权杖不应显示附魔光效。");
        helper.assertTrue(
                CarminiteStaffItem.createAttributes().modifiers().stream()
                        .anyMatch(entry -> entry.attribute().value() == Attributes.ATTACK_SPEED.value()
                                && Math.abs(entry.modifier().amount() + 3.5D) < 1.0E-6D),
                "staff attack speed must be -3.5");
        helper.succeed();
    }

    /**
     * 反应场是圆柱不是长方体：水平 3,3 格落在旧的长方体里、在新圆柱外，不该吃伤害
     *
     * <p>反应场一下 8 点，羊只有 8 血，所以命中的那只直接死，断言只判「掉过血」，不判剩多少
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 20)
    public static void carminiteFieldIsCylindrical(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(2, 1, 2));

        Sheep inside = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(4, 1, 2));
        inside.setNoGravity(true);
        Sheep corner = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(5, 1, 5));
        corner.setNoGravity(true);
        float before = inside.getHealth();

        CarminiteFieldEntity.spawn(level, center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D, null, 0, 0, 0);

        helper.succeedWhen(() -> {
            helper.assertTrue(inside.getHealth() < before, "a sheep 2 blocks away must take field damage");
            helper.assertTrue(
                    corner.getHealth() == corner.getMaxHealth(),
                    "a sheep in the corner of the old 4x4 box must stay outside the cylinder");
        });
    }

    /**
     * 反应场的落地频率由对方的受伤无敌时间决定，不是自己定间隔
     *
     * <p>原版 {@code LivingEntity.hurt} 命中后把 {@code invulnerableTime} 置 20，只有它衰减到 10 以下
     * 才吃得下下一次等量伤害，所以每 tick 都结算的反应场实际是每 10 tick 掉一次血：
     * 5 tick 时 1 次、15 tick 时 2 次、25 tick 时 3 次
     *
     * <p>下面这条同时钉住三种错法：改成每 20 tick 结算（15 tick 时只有 1 次）、
     * 伤害类型被塞进 {@code bypasses_cooldown}（25 tick 时会掉满 20 多次血）、以及第 3 次还没到就收场
     *
     * <p>羊默认 8 血撑不住第二下，所以先把血量顶到 200，让每次掉血都能读成 8 点的整数
     *
     * <p>羊故意站在离柱心一格的位置：这个伤害类型在 {@code #minecraft:no_knockback} 里，
     * 受击既不该给水平推挤也不该给向上的弹跳，所以每次掉血后 {@code getDeltaMovement()} 必须还是零。
     * 把这行标签删掉，这条断言立刻翻车（原版 hurt 会塞 0.4 的速度）
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 60)
    public static void carminiteFieldDamageFollowsInvulnerability(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(2, 1, 2));

        Sheep sheep = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(3, 1, 2));
        sheep.setNoGravity(true);
        sheep.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0D);
        sheep.setHealth(200.0F);

        CarminiteFieldEntity.spawn(level, center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D, null, 0, 0, 0);

        helper.runAfterDelay(5, () -> {
            helper.assertTrue(sheep.getHealth() == 192.0F, "one hit within 5 ticks, got health " + sheep.getHealth());
            helper.assertTrue(
                    sheep.getDeltaMovement().lengthSqr() < 1.0E-6,
                    "the field must not knock the sheep back, got " + sheep.getDeltaMovement());
        });
        helper.runAfterDelay(
                15,
                () -> helper.assertTrue(
                        sheep.getHealth() == 184.0F, "two hits within 15 ticks, got health " + sheep.getHealth()));
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(
                    sheep.getHealth() == 176.0F, "three hits within 25 ticks, got health " + sheep.getHealth());
            helper.succeed();
        });
    }

    /**
     * 弹体必须能写进 NBT：父类用 ItemStack.CODEC 写「拾取物」栈，传空栈会在存档时抛
     * Cannot encode empty ItemStack，症状是整个区块关服存档报错
     */
    @GameTest(template = "ddt_empty")
    public static void ballSurvivesSaveToNbt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Sheep shooter = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(1, 1, 1));
        ItemStack staff = new ItemStack(Experiment046.ITEM.get());
        CarminiteBallEntity ball = new CarminiteBallEntity(level, shooter, staff);

        CompoundTag tag = new CompoundTag();
        ball.saveWithoutId(tag);
        helper.assertTrue(tag.get("item") != null, "the arrow must write its pickup stack to NBT");
        helper.succeed();
    }

    /**
     * 带附魔的弹必须能走完：多重射击分裂、穿透连续命中、连续生成反应场都不能卡住服务端刻
     *
     * <p>这条测试跑完就说明没有死循环，失败形式是超时而不是断言
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 100)
    public static void enchantedBallDoesNotLockUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var enchantments = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ItemStack staff = new ItemStack(Experiment046.ITEM.get());
        // 255 级是命令能给的上限，正好拿来验证等级截断
        staff.enchant(enchantments.getHolderOrThrow(Enchantments.PIERCING), 255);
        staff.enchant(enchantments.getHolderOrThrow(Enchantments.MULTISHOT), 255);
        staff.enchant(enchantments.getHolderOrThrow(Enchantments.FLAME), 255);
        staff.enchant(enchantments.getHolderOrThrow(Enchantments.POWER), 255);

        Sheep shooter = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(1, 1, 1));
        shooter.setNoGravity(true);
        for (int x = 3; x <= 6; x++) {
            Sheep target = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(x, 1, 1));
            target.setNoGravity(true);
        }

        CarminiteBallEntity ball = new CarminiteBallEntity(level, shooter, staff);
        ball.setPos(1.5D, 1.5D, 1.5D);
        ball.shoot(1.0D, 0.0D, 0.0D, 1.0F, 0.0F);
        level.addFreshEntity(ball);

        helper.runAfterDelay(80, () -> {
            int alive = level.getEntitiesOfClass(
                            CarminiteBallEntity.class,
                            new AABB(helper.absolutePos(new BlockPos(0, 0, 0))).inflate(32.0D))
                    .size();
            helper.assertTrue(alive <= 40, "enchantment levels must be clamped, " + alive + " balls alive");
            helper.succeed();
        });
    }

    /** 权杖的附魔加成靠两个原版标签才能附上，等级读取走武器栈 */
    @GameTest(template = "ddt_empty")
    public static void staffAcceptsProjectileEnchantments(GameTestHelper helper) {
        ItemStack staff = new ItemStack(Experiment046.ITEM.get());
        helper.assertTrue(staff.is(ItemTags.BOW_ENCHANTABLE), "staff must accept bow enchantments");
        helper.assertTrue(staff.is(ItemTags.CROSSBOW_ENCHANTABLE), "staff must accept crossbow enchantments");
        helper.assertTrue(staff.getEnchantmentValue() > 0, "staff must be enchantable");

        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        helper.assertTrue(
                staff.supportsEnchantment(enchantments.getHolderOrThrow(Enchantments.POWER)),
                "staff must accept power");
        helper.assertFalse(
                staff.supportsEnchantment(enchantments.getHolderOrThrow(Enchantments.INFINITY)),
                "staff must refuse infinity");
        helper.assertFalse(
                EnchantmentHelper.getAvailableEnchantmentResults(
                                30, staff, enchantments.holders().map(holder -> holder))
                        .stream()
                        .anyMatch(instance -> instance.enchantment.is(Enchantments.INFINITY)),
                "the enchanting table must not offer infinity for the staff");

        helper.assertTrue(
                EnchantableWeaponItem.enchantmentLevel(null, Enchantments.POWER) == 0,
                "a missing weapon must have no enchantments");
        helper.assertTrue(
                EnchantableWeaponItem.enchantmentLevel(ItemStack.EMPTY, Enchantments.POWER) == 0,
                "an empty stack must have no enchantments");
        staff.enchant(enchantments.getHolderOrThrow(Enchantments.POWER), 3);
        helper.assertTrue(
                EnchantableWeaponItem.enchantmentLevel(staff, Enchantments.POWER) == 3,
                "power level must be readable from the weapon stack");
        helper.succeed();
    }

    /**
     * 铁砧在创造模式下会跳过 supportsEnchantment，无限还是能合上去；
     * 事件在结果算出来之前拦，创造模式也一样拦得住
     *
     * <p>先用力量书确认这条流程本身是通的，否则「无限被拒」可能只是根本没配上
     */
    @GameTest(template = "ddt_empty")
    public static void creativeAnvilRefusesInfinityOnStaff(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().instabuild = true;

        AnvilMenu allowed = anvilWith(helper, player, 0, Enchantments.POWER);
        allowed.createResult();
        helper.assertFalse(
                allowed.getSlot(2).getItem().isEmpty(), "a power book must still be applicable to the staff");

        AnvilMenu refused = anvilWith(helper, player, 1, Enchantments.INFINITY);
        refused.createResult();
        helper.assertTrue(refused.getSlot(2).getItem().isEmpty(), "a creative anvil must refuse infinity on the staff");

        refused.setItem(0, 0, new ItemStack(Items.BOW));
        refused.createResult();
        helper.assertFalse(refused.getSlot(2).getItem().isEmpty(), "a bow must still accept the infinity book");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void bloodTearsCanCombinePiercingAndMultishot(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var piercing = enchantments.getHolderOrThrow(Enchantments.PIERCING);
        var multishot = enchantments.getHolderOrThrow(Enchantments.MULTISHOT);
        for (Item item : List.of(Weapons.TEARS_OF_BLOOD.get(), Items.CROSSBOW)) {
            AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
            ItemStack weapon = new ItemStack(item);
            weapon.enchant(piercing, 4);
            ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
            book.enchant(multishot, 1);
            menu.setItem(0, 0, weapon);
            menu.setItem(1, 0, book);
            ItemStack result = menu.getSlot(2).getItem();
            if (item == Weapons.TEARS_OF_BLOOD.get()) {
                helper.assertTrue(
                        result.getEnchantments().getLevel(piercing) == 4
                                && result.getEnchantments().getLevel(multishot) == 1,
                        "blood tears should preserve both enchantments");
            } else {
                helper.assertTrue(result.isEmpty(), "vanilla crossbows must retain their incompatibility");
            }
        }
        helper.succeed();
    }

    private static AnvilMenu anvilWith(
            GameTestHelper helper, Player player, int containerId, ResourceKey<Enchantment> enchantment) {
        AnvilMenu menu = new AnvilMenu(containerId, player.getInventory(), ContainerLevelAccess.NULL);
        menu.setItem(0, 0, new ItemStack(Experiment046.ITEM.get()));
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(enchantment),
                1);
        menu.setItem(1, 0, book);
        return menu;
    }

    private static boolean edible(Item item) {
        return new ItemStack(item).get(DataComponents.FOOD) != null;
    }

    /** 六套材料对标设定：天门松是铁，苍穹与砷铅铁是钻石，绯色钼与狄拉克是 T2，䤧是 T3 */
    @GameTest(template = "ddt_empty")
    public static void equipmentSetsMatchTheirVanillaTier(GameTestHelper helper) {
        assertArmor(helper, ArmorMaterialRegistry.SKYGATE_PINE.value(), 15, 0.0F, 9, "skygate_pine");
        assertArmor(helper, ArmorMaterialRegistry.CANOPY.value(), DIAMOND_DEFENSE, DIAMOND_TOUGHNESS, 10, "canopy");
        assertArmor(
                helper, ArmorMaterialRegistry.CARMINITE.value(), DIAMOND_DEFENSE, DIAMOND_TOUGHNESS, 10, "carminite");
        assertArmor(
                helper,
                ArmorMaterialRegistry.SCARLET_MOLYBDENUM.value(),
                T2_DEFENSE,
                T2_TOUGHNESS,
                15,
                "scarlet molybdenum");
        assertArmor(helper, ArmorMaterialRegistry.DIRAC.value(), T2_DEFENSE, T2_TOUGHNESS, 15, "dirac");
        assertArmor(helper, ArmorMaterialRegistry.HUI.value(), T3_DEFENSE, T3_TOUGHNESS, 18, "hui");

        helper.assertTrue(
                TierRegistry.SKYGATE_PINE.getUses() == 250 && TierRegistry.SKYGATE_PINE.getSpeed() == 6.0F,
                "skygate pine tools must be iron tier");
        helper.assertTrue(
                TierRegistry.CANOPY.getUses() == 1561 && TierRegistry.CANOPY.getSpeed() == 8.0F,
                "canopy tools must be diamond tier");
        helper.assertTrue(
                TierRegistry.CARMINITE.getUses() == 1561 && TierRegistry.CARMINITE.getSpeed() == 8.0F,
                "carminite tools must be diamond tier");
        helper.assertTrue(
                TierRegistry.SCARLET_MOLYBDENUM.getUses() == 2031
                        && TierRegistry.SCARLET_MOLYBDENUM.getSpeed() == 9.0F
                        && TierRegistry.DIRAC.getUses() == 2031,
                "T2 tools must beat diamond in both durability and speed");
        helper.assertTrue(
                TierRegistry.HUI.getUses() == 2600 && TierRegistry.HUI.getSpeed() == 10.0F, "T3 tools must beat T2");

        // 六套各五件工具加四件护甲
        int registered = EquipmentRegistry.sets().values().stream()
                .mapToInt(set -> set.items().size())
                .sum();
        helper.assertTrue(registered == 54, "expected 54 equipment items, got " + registered);
        helper.succeed();
    }

    /**
     * 绯色钼护甲用源文件那张穿戴贴图，四个槽位、内外两层都是它
     *
     * <p>原版 {@code ArmorItem#getArmorTexture} 是按材质名拼路径去找
     * {@code textures/models/armor/<材质>_layer_1.png} 的，本套没有那两个文件，所以覆盖成固定路径；
     * 顺带确认那张图真的在资源里
     */
    @GameTest(template = "ddt_empty")
    public static void scarletMolybdArmorUsesTheDedicatedTexture(GameTestHelper helper) {
        ResourceLocation expected = DawnDuskTerminal.id("textures/entities/carmarmort1.png");
        for (ScarletMolybdArmorItem armor : List.of(
                ScarletMolybdArmor.SCARLET_MOLYBD_HELMET.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_CHESTPLATE.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_LEGGINGS.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_BOOTS.get())) {
            Layer layer = armor.getMaterial().value().layers().get(0);
            for (boolean innerModel : new boolean[] {false, true}) {
                ResourceLocation texture =
                        armor.getArmorTexture(new ItemStack(armor), null, armor.getEquipmentSlot(), layer, innerModel);
                helper.assertTrue(
                        expected.equals(texture),
                        armor.getDescriptionId() + " must use the dedicated armor texture " + expected + ", got "
                                + texture);
            }
        }
        try (InputStream stream = EquipmentTests.class.getResourceAsStream(
                "/assets/dawnduskterminal/textures/entities/carmarmort1.png")) {
            helper.assertTrue(stream != null, "textures/entities/carmarmort1.png must ship inside the mod resources");
        } catch (IOException e) {
            helper.assertTrue(false, "failed to read textures/entities/carmarmort1.png: " + e);
        }
        helper.succeed();
    }

    /**
     * 绯色钼护甲拒绝纹饰：不在 {@code #minecraft:trimmable_armor} 里、配不出纹饰配方、
     * 存档里带进来的 {@code TRIM} 组件在读档与 {@code verifyComponentsAfterLoad} 两处都会掉
     *
     * <p>这套的穿戴贴图是一整张自绘的，叠上任意一条纹饰都会露馅，所以三个口子一起堵
     */
    @GameTest(template = "ddt_empty")
    public static void scarletMolybdArmorRejectsArmorTrims(GameTestHelper helper) {
        ItemStack template = new ItemStack(Items.RIB_ARMOR_TRIM_SMITHING_TEMPLATE);
        ItemStack addition = new ItemStack(Items.REDSTONE);
        Holder<TrimMaterial> material = helper.getLevel()
                .registryAccess()
                .lookupOrThrow(Registries.TRIM_MATERIAL)
                .getOrThrow(TrimMaterials.REDSTONE);
        Holder<TrimPattern> pattern = helper.getLevel()
                .registryAccess()
                .lookupOrThrow(Registries.TRIM_PATTERN)
                .getOrThrow(TrimPatterns.RIB);
        DynamicOps<Tag> ops =
                RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());

        for (ScarletMolybdArmorItem armor : List.of(
                ScarletMolybdArmor.SCARLET_MOLYBD_HELMET.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_CHESTPLATE.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_LEGGINGS.get(),
                ScarletMolybdArmor.SCARLET_MOLYBD_BOOTS.get())) {
            helper.assertFalse(
                    new ItemStack(armor).is(ItemTags.TRIMMABLE_ARMOR),
                    armor.getDescriptionId() + " must stay out of #minecraft:trimmable_armor");
            Optional<RecipeHolder<SmithingRecipe>> recipe = helper.getLevel()
                    .getRecipeManager()
                    .getRecipeFor(
                            RecipeType.SMITHING,
                            new SmithingRecipeInput(template, new ItemStack(armor), addition),
                            helper.getLevel());
            helper.assertFalse(recipe.isPresent(), armor.getDescriptionId() + " must not match a smithing trim recipe");

            ItemStack trimmed = new ItemStack(armor);
            trimmed.set(DataComponents.TRIM, new ArmorTrim(material, pattern));
            helper.assertTrue(
                    trimmed.get(DataComponents.TRIM) != null,
                    "sanity: the trim component must be set on " + armor.getDescriptionId());
            Tag encoded = ItemStack.CODEC.encodeStart(ops, trimmed).getOrThrow();
            ItemStack loaded = ItemStack.CODEC.parse(ops, encoded).getOrThrow();
            helper.assertTrue(
                    loaded.get(DataComponents.TRIM) == null,
                    armor.getDescriptionId() + " must drop the TRIM component when loaded from data");
            trimmed.getItem().verifyComponentsAfterLoad(trimmed);
            helper.assertTrue(
                    trimmed.get(DataComponents.TRIM) == null,
                    armor.getDescriptionId() + " must drop the TRIM component on verifyComponentsAfterLoad");
        }
        helper.succeed();
    }

    private static void assertArmor(
            GameTestHelper helper,
            ArmorMaterial material,
            int defense,
            float toughness,
            int enchantmentValue,
            String materialName) {
        int total = 0;
        for (ArmorItem.Type type : SLOTS) {
            total += material.getDefense(type);
        }
        helper.assertTrue(total == defense, materialName + " armor must total " + defense + " defense, got " + total);
        helper.assertTrue(
                material.toughness() == toughness,
                materialName + " armor toughness must be " + toughness + ", got " + material.toughness());
        helper.assertTrue(
                material.enchantmentValue() == enchantmentValue,
                materialName + " armor enchantment value must be " + enchantmentValue);
    }
}
