package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.entity.CylinderTargetGoal;
import com.dawnduskterminal.modules.creature.ranger.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.ranger.RangerInventoryMenu;
import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import com.dawnduskterminal.modules.trophy.content.RangerFigurine;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.entity.projectile.SeekerArrow;
import twilightforest.init.TFDataComponents;
import twilightforest.init.TFEntities;
import twilightforest.init.TFItems;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ForestRangerTests {
    /** 梯子所在的列 */
    private static final int LADDER_X = 7;
    /** 梯子背后的墙 */
    private static final int WALL_X = 8;

    private static final int LANE_Z = 5;
    /** 游侠的落脚格，脚下垫着石板 */
    private static final BlockPos LADDER_FOOT = new BlockPos(6, 1, LANE_Z);
    /** 梯顶上方那一格：寻路的目标 */
    private static final BlockPos LADDER_TOP = new BlockPos(LADDER_X, 8, LANE_Z);
    /** 墙顶上方那一格：没有梯子时不该到得了 */
    private static final BlockPos TOP_OF_WALL = new BlockPos(WALL_X, 9, LANE_Z);

    private static final int APPEARANCE_SAMPLES = 96;

    private ForestRangerTests() {}

    private static int value(MerchantOffer offer) {
        return offer.getCostA().is(TFItems.STEELEAF_INGOT.get())
                ? offer.getCostA().getCount()
                : offer.getResult().getCount();
    }

    private static int highestPrice(ForestRangerEntity ranger) {
        return ranger.getOffers().stream()
                .filter(o -> o.getCostA().is(TFItems.STEELEAF_INGOT.get())
                        && !o.getResult().is(RangerFigurine.ITEM.get()))
                .mapToInt(ForestRangerTests::value)
                .max()
                .orElseThrow();
    }

    private static MerchantOffer service(ForestRangerEntity ranger) {
        return ranger.getOffers().stream()
                .filter(o -> o.getResult().is(RangerFigurine.ITEM.get()))
                .findFirst()
                .orElseThrow();
    }

    private static boolean earned(ServerPlayer player, String path) {
        var advancement = player.server.getAdvancements().get(DawnDuskTerminal.id(path));
        return advancement != null
                && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    @GameTest(template = "ddt_empty", batch = "ranger_trade")
    public static void rangerTradesOnlyWhileNeutral(GameTestHelper helper) {
        var ranger = spawnRanger(helper);
        var level = helper.getLevel();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "ranger-trader");
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player, cookie) {
            @Override
            public void send(Packet<?> packet) {}
        };
        player.setPos(ranger.position().add(1, 0, 0));
        level.addNewPlayer(player);
        try {
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(TFItems.STEELEAF_AXE.get()));
            ranger.getOffers()
                    .set(
                            0,
                            new MerchantOffer(
                                    new ItemCost(TFItems.STEELEAF_INGOT.get()),
                                    new ItemStack(TFItems.BERRY_MEDLEY.get()),
                                    16,
                                    0,
                                    0));
            for (var appearance : ForestRangerEntity.Appearance.values()) {
                ranger.setAppearance(appearance);
                ranger.interact(player, InteractionHand.MAIN_HAND);
                boolean trading = ranger.getTradingPlayer() == player && player.containerMenu instanceof MerchantMenu;
                helper.assertTrue(
                        trading == (appearance != ForestRangerEntity.Appearance.FOREST_RANGER_3), "游侠的交易资格与外观不符。");
                if (trading) {
                    var offer = ranger.getOffers().stream()
                            .filter(o -> o.getResult().is(TFItems.BERRY_MEDLEY.get()))
                            .findFirst()
                            .orElseThrow();
                    var menu = (MerchantMenu) player.containerMenu;
                    menu.setSelectionHint(ranger.getOffers().indexOf(offer));
                    menu.getSlot(0).set(offer.getCostA().copy());
                    menu.slotsChanged(player.getInventory());
                    helper.assertTrue(
                            ItemStack.matches(menu.getSlot(2).getItem(), offer.getResult()),
                            "交付钢叶后应显示对应商品。预期为" + offer.getResult() + "，实际为"
                                    + menu.getSlot(2).getItem() + "，输入为"
                                    + menu.getSlot(0).getItem() + "，交易外观为" + appearance);
                    int used = offer.getUses();
                    int previous = player.getInventory().countItem(TFItems.BERRY_MEDLEY.get());
                    menu.quickMoveStack(player, 2);
                    helper.assertTrue(earned(player, "trade") && !earned(player, "hire"), "购买商品应完成交易进度。");
                    helper.assertTrue(
                            player.getInventory().countItem(TFItems.BERRY_MEDLEY.get()) == previous + 4,
                            "每次成交应交付四份不可堆叠的浆果拼盘。");
                    helper.assertTrue(
                            offer.getUses() == used + 1
                                    && menu.getSlot(0).getItem().isEmpty(),
                            "成交应扣除钢叶和一次库存。");
                    player.closeContainer();
                }
            }
            ranger.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER);
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            ranger.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(ranger.getTradingPlayer() == null, "未装备钢叶物品的玩家不应开启交易。");
            player.setGameMode(GameType.CREATIVE);
            ranger.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(ranger.getTradingPlayer() == player, "创造模式应允许空手交易。");
            player.closeContainer();
            player.setGameMode(GameType.SURVIVAL);
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(TFItems.STEELEAF_AXE.get()));
            var neighbor = spawnRangerAt(helper, new BlockPos(6, 4, 4));
            neighbor.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER_2);
            int basePrice = highestPrice(ranger);
            int nearbyPrice = highestPrice(neighbor);
            ranger.interact(player, InteractionHand.MAIN_HAND);
            var menu = (MerchantMenu) player.containerMenu;
            int[] prices = {32, 8, 8, 6, 6, 4, 2, 1};
            int[] health = {30, 30, 32, 34, 36, 40, 45, 50};
            for (int i = 0; i < 8; i++) {
                if (i == 3) {
                    player.closeContainer();
                    ranger.setHealth(20);
                    var tag = ranger.saveWithoutId(new CompoundTag());
                    helper.assertTrue(
                            tag.getCompound("RangerContract").getLong("Expires") == level.getGameTime() + 3 * 24000L,
                            "前三次雇佣应累加三天。");
                    tag.getCompound("RangerContract").putLong("Expires", level.getGameTime());
                    ranger.load(tag);
                    helper.assertTrue(ranger.getMaxHealth() == 30 && ranger.getHealth() == 20, "加载过期契约时应恢复野生上限且不得治疗。");
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(TFItems.STEELEAF_AXE.get()));
                    ranger.interact(player, InteractionHand.MAIN_HAND);
                    menu = (MerchantMenu) player.containerMenu;
                }
                var sorted = ranger.getOffers();
                for (int k = 1; k < sorted.size(); k++)
                    helper.assertTrue(value(sorted.get(k - 1)) <= value(sorted.get(k)), "雇佣应参与全表排序。");
                var offer = service(ranger);
                helper.assertTrue(offer.getCostA().getCount() == prices[i], "雇佣价格应按次数递减。");
                menu.setSelectionHint(ranger.getOffers().indexOf(service(ranger)));
                int previousSteel = player.getInventory().countItem(TFItems.STEELEAF_INGOT.get());
                menu.getSlot(0).set(offer.getCostA().copyWithCount(64));
                menu.slotsChanged(player.getInventory());
                helper.assertTrue(menu.getSlot(2).getItem().is(RangerFigurine.ITEM.get()), "雇佣应显示雕像预览。");
                menu.clicked(2, 0, i % 2 == 0 ? ClickType.PICKUP : ClickType.QUICK_MOVE, player);
                helper.assertTrue(earned(player, "hire") && !earned(player, "ally"), "购买临时契约应完成雇佣进度。");
                helper.assertTrue(
                        menu.getSlot(2).getItem().isEmpty()
                                && player.getInventory().countItem(TFItems.STEELEAF_INGOT.get())
                                        == previousSteel + 64 - prices[i],
                        "雇佣条目重新排序时应退回余款。");
                helper.assertTrue(
                        menu.getSlot(0).getItem().isEmpty()
                                && player.getInventory().countItem(RangerFigurine.ITEM.get()) == 1,
                        "重复雇佣不得重复发放雕像。");
                helper.assertTrue(
                        ranger.getMaxHealth() == health[i] && !ranger.canPickUpLoot(), "临时雇佣应按次数提升生命上限且不能拾取物品。");
                player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                helper.assertTrue(menu.stillValid(player) && !ranger.canAttack(player), "雇主无需钢叶装备。");
            }
            helper.assertTrue(service(ranger).getCostA().is(Items.CAKE), "第九次应接受蛋糕。");
            helper.assertTrue(highestPrice(ranger) == basePrice - basePrice * 40 / 100, "八次雇佣应享有四成优惠。");
            neighbor.setTradingPlayer(player);
            helper.assertTrue(
                    highestPrice(neighbor) == nearbyPrice - nearbyPrice * 16 / 100
                            && service(neighbor).getCostA().getCount() == 32,
                    "附近游侠只应提供普通商品优惠。");
            neighbor.setTradingPlayer(null);
            var beforeCake = ranger.saveWithoutId(new CompoundTag());
            helper.assertTrue(
                    beforeCake.getCompound("RangerContract").getLong("Expires") == level.getGameTime() + 5 * 24000L,
                    "期满后再次雇佣应从当前时刻起每次累加一天。");
            menu.setSelectionHint(ranger.getOffers().indexOf(service(ranger)));
            var specialCake = new ItemStack(TFItems.EXPERIMENT_115.get());
            var twoCosts = new MerchantOffer(
                    new ItemCost(Items.CAKE),
                    Optional.of(new ItemCost(Items.EMERALD)),
                    service(ranger).getResult().copy(),
                    1,
                    0,
                    0);
            helper.assertFalse(twoCosts.satisfiedBy(specialCake, ItemStack.EMPTY), "特殊蛋糕不得免除第二项付款。");
            menu.getSlot(0).set(specialCake);
            menu.slotsChanged(player.getInventory());
            menu.clicked(2, 0, ClickType.PICKUP, player);
            var contract = ranger.saveWithoutId(new CompoundTag()).getCompound("RangerContract");
            helper.assertTrue(earned(player, "ally"), "缔结永久契约应完成结盟进度。");
            helper.assertTrue(
                    contract.getBoolean("Permanent")
                            && contract.getBoolean("Mischievous")
                            && ranger.getOffers().isEmpty()
                            && player.containerMenu == player.inventoryMenu
                            && player.getInventory().countItem(RangerFigurine.ITEM.get()) == 1,
                    "试验物品115应解锁永久阵营与偷袭特性。");
            var wolf = helper.spawn(EntityType.WOLF, new BlockPos(4, 4, 5));
            wolf.tame(player);
            wolf.setTarget(ranger);
            helper.assertTrue(
                    wolf.getTarget() == null
                            && !ranger.canAttack(wolf)
                            && !ranger.hurt(level.damageSources().mobAttack(wolf), 2),
                    "同主驯服狼与游侠不得互相攻击。");
            wolf.setOwnerUUID(UUID.randomUUID());
            wolf.setTarget(ranger);
            helper.assertTrue(wolf.getTarget() == ranger, "不得替其他玩家的宠物取消目标。");
            wolf.discard();
            if (net.neoforged.fml.ModList.get().isLoaded("touhou_little_maid")) {
                var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(
                        net.minecraft.resources.ResourceLocation.parse("touhou_little_maid:maid"));
                var maid = (net.minecraft.world.entity.TamableAnimal) type.create(level);
                maid.tame(player);
                var tag = maid.saveWithoutId(new CompoundTag());
                tag.putString("MaidTask", "touhou_little_maid:attack");
                maid.load(tag);
                helper.assertTrue(
                        "touhou_little_maid:attack"
                                .equals(maid.saveWithoutId(new CompoundTag()).getString("MaidTask")),
                        "应在女仆的攻击任务下检查目标。");
                player.setLastHurtByMob(ranger);
                helper.assertTrue(!maid.canAttack(ranger) && maid.canAttack(neighbor), "女仆应排除同主游侠，并保留对野生游侠的原有判断。");
                player.setLastHurtByMob(null);
            }
            ranger.interact(player, InteractionHand.MAIN_HAND);
            var pack = player.containerMenu;
            helper.assertTrue(
                    pack instanceof RangerInventoryMenu && pack.slots.size() == 77 && ranger.canPickUpLoot(),
                    "永久结盟后普通右键应直接打开物品栏。");
            helper.assertTrue(!pack.getSlot(0).mayPlace(new ItemStack(Items.DIRT)), "头盔栏不能放入泥土。");
            pack.getSlot(0).set(new ItemStack(Items.DIAMOND_HELMET));
            pack.getSlot(4).set(new ItemStack(Items.SHIELD));
            pack.getSlot(40).set(new ItemStack(Items.APPLE, 7));
            helper.assertTrue(
                    ranger.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET)
                            && ranger.getOffhandItem().is(Items.SHIELD),
                    "装备栏必须直接更新游侠装备。");
            player.closeContainer();
            var restored = ForestRanger.FOREST_RANGER.get().create(level);
            restored.load(ranger.saveWithoutId(new CompoundTag()));
            helper.assertTrue(
                    !restored.canAttack(player)
                            && restored.requiresCustomPersistence()
                            && restored.getOffers().isEmpty(),
                    "永久阵营应随实体保存。");
            helper.assertTrue(
                    restored.getMaxHealth() == 50
                            && restored.getOffhandItem().is(Items.SHIELD)
                            && restored.saveWithoutId(new CompoundTag())
                                            .getCompound("RangerPack")
                                            .getList("Items", 10)
                                            .getCompound(0)
                                            .getByte("Slot")
                                    == 34,
                    "背包位置与装备必须随实体保存。");
            var dropped =
                    new ItemEntity(level, ranger.getX(), ranger.getY(), ranger.getZ(), new ItemStack(Items.APPLE, 3));
            dropped.setNoPickUpDelay();
            level.addFreshEntity(dropped);
            ranger.aiStep();
            helper.assertTrue(dropped.isRemoved() && pack.getSlot(40).getItem().getCount() == 10, "游侠应拾取物品并合并到原有堆叠。");
            ranger.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(
                    player.containerMenu instanceof RangerInventoryMenu
                            && player.containerMenu.getSlot(40).getItem().getCount() == 10,
                    "重新打开物品栏后应保留拾取的物品。");
            player.containerMenu.quickMoveStack(player, 40);
            helper.assertTrue(
                    player.getInventory().countItem(Items.APPLE) == 10
                            && player.containerMenu.getSlot(40).getItem().isEmpty(),
                    "快捷取出不得丢失或复制物品。");
            player.closeContainer();
            restored.load(beforeCake);
            restored.setTradingPlayer(player);
            helper.assertTrue(service(restored).getCostA().is(Items.CAKE), "读档后应保留结盟进度。");
            restored.setTradingPlayer(null);
            restored.setHealth(restored.getMaxHealth());
            for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                restored.setItemSlot(slot, ItemStack.EMPTY);
            }
            restored.hurt(level.damageSources().playerAttack(player), 10);
            helper.assertTrue(restored.getTarget() == player && !restored.requiresCustomPersistence(), "高额误伤应立即解除雇佣。");
            helper.assertTrue(restored.getMaxHealth() == 30 && restored.getHealth() == 30, "解约时应将生命值限制在野生上限内。");
            restored.load(restored.saveWithoutId(new CompoundTag()));
            helper.assertTrue(restored.getMaxHealth() == 30, "解约后读档应保留野生上限。");
        } finally {
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void missingRangerHistoryDefaultsToFirstHire(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var ranger = ForestRanger.FOREST_RANGER.get().create(level);
        var tag = ranger.saveWithoutId(new CompoundTag());
        var contract = new CompoundTag();
        contract.putUUID("Owner", player.getUUID());
        contract.putLong("Expires", level.getGameTime() + 24000L);
        tag.put("RangerContract", contract);
        ranger.load(tag);
        helper.assertTrue(ranger.requiresCustomPersistence() && ranger.getMaxHealth() == 30, "缺少历史时应按首次雇佣恢复契约。");

        var attack = level.damageSources().playerAttack(player);
        helper.assertTrue(ranger.hurt(attack, 2) && ranger.requiresCustomPersistence(), "首次轻微误伤不应解除雇佣。");
        ranger.invulnerableTime = 0;
        helper.assertTrue(ranger.hurt(attack, 2) && !ranger.requiresCustomPersistence(), "第二次轻微误伤应解除雇佣。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void rangerHealthDropsOnExpiry(GameTestHelper helper) {
        var level = helper.getLevel();
        var ranger = ForestRanger.FOREST_RANGER.get().create(level);
        var tag = ranger.saveWithoutId(new CompoundTag());
        var contract = permanentContract(UUID.randomUUID());
        contract.putBoolean("Permanent", false);
        contract.putLong("Expires", level.getGameTime() + 1);
        tag.put("RangerContract", contract);
        ranger.load(tag);
        helper.assertTrue(ranger.getMaxHealth() == 50, "第八次雇佣应将生命上限提高至 50。");
        ranger.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 100));
        ranger.setHealth(50);
        helper.runAfterDelay(2, () -> {
            ranger.tick();
            helper.assertTrue(ranger.getMaxHealth() == 34 && ranger.getHealth() == 34, "期满时应保留生命提升效果并按实际上限限制生命值。");
            helper.succeed();
        });
    }

    private static CompoundTag permanentContract(UUID owner) {
        var contract = new CompoundTag();
        contract.putUUID("Owner", owner);
        contract.putBoolean("Permanent", true);
        var history = new ListTag();
        var entry = new CompoundTag();
        entry.putUUID("Player", owner);
        entry.putInt("Hires", 8);
        history.add(entry);
        contract.put("History", history);
        return contract;
    }

    @GameTest(template = "ddt_empty")
    public static void onlyPermanentRangerSurvivesPeacefulAfterReload(GameTestHelper helper) {
        var level = helper.getLevel();
        var type = ForestRanger.FOREST_RANGER.get();
        var wild = type.create(level);
        var hired = type.create(level);
        var tag = hired.saveWithoutId(new CompoundTag());
        var contract = new CompoundTag();
        contract.putUUID("Owner", UUID.randomUUID());
        contract.putLong("Expires", level.getGameTime() + 24000L);
        tag.put("RangerContract", contract);
        hired.load(tag);
        helper.assertTrue(hired.requiresCustomPersistence(), "临时雇佣应在读档后生效。");

        tag.put("RangerContract", permanentContract(contract.getUUID("Owner")));
        var pack = NonNullList.withSize(35, ItemStack.EMPTY);
        pack.set(34, new ItemStack(Items.APPLE, 7));
        tag.put("RangerPack", ContainerHelper.saveAllItems(new CompoundTag(), pack, level.registryAccess()));
        var ally = type.create(level);
        ally.load(tag);
        ally.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        var restored = type.create(level);
        restored.load(ally.saveWithoutId(new CompoundTag()));

        var worldData = level.getServer().getWorldData();
        var difficulty = worldData.getDifficulty();
        try {
            worldData.setDifficulty(Difficulty.PEACEFUL);
            wild.checkDespawn();
            hired.checkDespawn();
            restored.checkDespawn();
        } finally {
            worldData.setDifficulty(difficulty);
        }
        helper.assertTrue(wild.isRemoved(), "和平难度下应清除野生游侠。");
        helper.assertTrue(hired.isRemoved(), "和平难度下应清除临时受雇的游侠。");
        helper.assertFalse(restored.isRemoved(), "和平难度下不得清除读档后永久结盟的游侠。");
        pack.clear();
        ContainerHelper.loadAllItems(
                restored.saveWithoutId(new CompoundTag()).getCompound("RangerPack"), pack, level.registryAccess());
        helper.assertTrue(
                restored.getOffhandItem().is(Items.SHIELD)
                        && pack.get(34).is(Items.APPLE)
                        && pack.get(34).getCount() == 7,
                "永久结盟的游侠应保留副手盾牌与背包中的七个苹果。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void rangerRecoversOutsideCombat(GameTestHelper helper) {
        var ranger = spawnRanger(helper);
        ranger.setHealth(20);
        ranger.tickCount = 20;
        ranger.aiStep();
        helper.assertTrue(ranger.getHealth() == 20, "未受雇的游侠不应自行恢复生命值。");
        var tag = ranger.saveWithoutId(new CompoundTag());
        var contract = new CompoundTag();
        contract.putUUID("Owner", UUID.randomUUID());
        contract.putLong("Expires", helper.getLevel().getGameTime() + 24000L);
        tag.put("RangerContract", contract);
        ranger.load(tag);
        ranger.onEnterCombat();
        ranger.aiStep();
        helper.assertTrue(ranger.getHealth() == 20, "战斗期间不应自行恢复生命值。");
        ranger.onLeaveCombat();
        ranger.tickCount = 40;
        ranger.aiStep();
        helper.assertTrue(ranger.getHealth() == 21, "脱战后应恢复生命值。");
        contract.putLong("Expires", helper.getLevel().getGameTime());
        ranger.load(tag);
        ranger.tickCount = 60;
        ranger.aiStep();
        helper.assertTrue(ranger.getHealth() == 20, "雇佣期满后不应自行恢复生命值。");
        contract.putBoolean("Permanent", true);
        ranger.load(tag);
        ranger.tickCount = 80;
        ranger.aiStep();
        helper.assertTrue(ranger.getHealth() == 21, "永久驯服的游侠应自行恢复生命值。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void rangerStockSurvivesReloadAndRestocks(GameTestHelper helper) {
        boolean flaskFound = false;
        for (int seed = 0; seed < 48; seed++) {
            var ranger = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
            ranger.getRandom().setSeed(seed);
            var offers = ranger.getOffers();
            helper.assertTrue(offers.size() == 10 && !ranger.showProgressBar(), "游侠应直接提供十条交易。");
            for (int i = 0; i < offers.size(); i++) {
                var offer = offers.get(i);
                var result = offer.getResult();
                helper.assertTrue(
                        offer.getCostA().is(TFItems.STEELEAF_INGOT.get()) || result.is(TFItems.STEELEAF_INGOT.get()),
                        "交易必须使用钢叶。");
                if (i > 0) helper.assertTrue(value(offers.get(i - 1)) <= value(offer), "出售与收购应统一按价值升序排列。");
                var flask = result.get(TFDataComponents.POTION_FLASK_CONTENTS);
                if (flask != null) {
                    flaskFound = true;
                    helper.assertTrue(
                            flask.doses() == 3 && flask.potion().potion().isPresent(), "药水瓶应装满三剂药水。");
                }
            }
            helper.assertTrue(
                    offers.stream().filter(o -> o.getResult().isEnchanted()).count() == 2, "应出售两件附魔装备。");
            var gear = offers.stream()
                    .filter(o -> o.getResult().isEnchanted())
                    .findFirst()
                    .orElseThrow();
            int gearIndex = offers.indexOf(gear);
            for (int i = 0; i < 3; i++) {
                ranger.notifyTrade(gear);
            }
            var saved = ranger.saveWithoutId(new CompoundTag());
            var loaded = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
            saved.putLong("LastRestock", helper.getLevel().getGameTime() - 11999);
            loaded.load(saved);
            helper.assertTrue(loaded.getOffers().get(gearIndex).isOutOfStock(), "半天内不应提前补货。");
            saved.putLong("LastRestock", helper.getLevel().getGameTime() - 12000);
            loaded.load(saved);
            var refreshed = loaded.getOffers().get(gearIndex);
            helper.assertTrue(
                    refreshed.getUses() == 0
                            && ItemStack.matches(gear.getResult(), refreshed.getResult())
                            && ItemStack.matches(gear.getCostA(), refreshed.getCostA()),
                    "补货应保留附魔和价格。");
        }
        helper.assertTrue(flaskFound, "抽样应覆盖暮色森林药水瓶。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 140, batch = "ranger_door")
    public static void rangerOpensAndClosesDoor(GameTestHelper helper) {
        var door = new BlockPos(7, 1, 5);
        for (int x = 2; x <= 12; x++) {
            helper.setBlock(x, 0, 5, Blocks.STONE);
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(x, y, 4, Blocks.STONE);
                helper.setBlock(x, y, 6, Blocks.STONE);
            }
        }
        var state = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        helper.setBlock(door, state);
        helper.setBlock(door.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        var ranger = spawnRangerAt(helper, new BlockPos(3, 1, 5));
        Vec3 end = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(11, 1, 5)));
        helper.succeedWhen(() -> {
            ranger.getNavigation().moveTo(end.x, end.y, end.z, 1.0);
            helper.assertTrue(
                    ranger.position().distanceTo(end) < 1.5
                            && !helper.getBlockState(door).getValue(DoorBlock.OPEN),
                    "游侠应穿过木门并关门。");
        });
    }

    @GameTest(template = "ddt_empty")
    public static void forestRangerSpawnsWithAnEnchantedSeekerBow(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        helper.assertTrue(ranger.getMaxHealth() == 30.0F && ranger.getHealth() == 30.0F, "Expected 30 health");
        helper.assertTrue(
                ranger.getAttributeValue(Attributes.FOLLOW_RANGE) == 100.0, "Expected 100-block follow range");
        var bow = ranger.getMainHandItem();
        helper.assertTrue(bow.is(TFItems.SEEKER_BOW.get()) && bow.isEnchanted(), "Expected an enchanted Seeker Bow");

        ForestRangerEntity loaded = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
        loaded.load(ranger.saveWithoutId(new CompoundTag()));
        helper.assertTrue(
                ItemStack.matches(loaded.getMainHandItem(), bow), "Expected the same enchanted bow after loading");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void forestRangerIsImmuneToFallDamage(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        var damage = helper.getLevel().damageSources();
        for (var appearance : ForestRangerEntity.Appearance.values()) {
            ranger.setAppearance(appearance);
            helper.assertFalse(ranger.causeFallDamage(18.0F, 1.0F, damage.fall()), "Landing must cause no fall damage");
            helper.assertFalse(ranger.hurt(damage.fall(), 12.0F), "Direct fall damage must be ignored");
            helper.assertTrue(ranger.getHealth() == ranger.getMaxHealth(), "Falls must not reduce ranger health");
        }
        helper.assertTrue(ranger.hurt(damage.generic(), 4.0F), "Ordinary damage must still hurt the ranger");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 80)
    public static void forestRangerSpawnsWithVariantEquipment(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos spawn = helper.absolutePos(new BlockPos(4, 1, 4));
        var difficulty = level.getCurrentDifficultyAt(spawn);
        var seeds = RandomSource.create(38251L);
        var pieces = Map.of(
                EquipmentSlot.HEAD, TFItems.STEELEAF_HELMET.get(),
                EquipmentSlot.CHEST, TFItems.STEELEAF_CHESTPLATE.get(),
                EquipmentSlot.LEGS, TFItems.STEELEAF_LEGGINGS.get(),
                EquipmentSlot.FEET, TFItems.STEELEAF_BOOTS.get());
        Set<ForestRangerEntity.Appearance> seen = EnumSet.noneOf(ForestRangerEntity.Appearance.class);
        Set<Integer> secondVariantCounts = new HashSet<>();
        for (int index = 0; index < APPEARANCE_SAMPLES; index++) {
            ForestRangerEntity ranger = ForestRanger.FOREST_RANGER.get().create(level);
            ranger.setPos(Vec3.atBottomCenterOf(spawn));
            ranger.getRandom().setSeed(seeds.nextLong());
            ranger.finalizeSpawn(level, difficulty, MobSpawnType.COMMAND, null);

            int armorCount = 0;
            for (var piece : pieces.entrySet()) {
                ItemStack stack = ranger.getItemBySlot(piece.getKey());
                if (!stack.isEmpty()) {
                    helper.assertTrue(
                            stack.is(piece.getValue()) && stack.isEnchanted(),
                            "Expected enchanted Steeleaf armor in " + piece.getKey());
                    armorCount++;
                }
            }
            var appearance = ranger.getAppearance();
            seen.add(appearance);
            helper.assertTrue(
                    appearance == ForestRangerEntity.Appearance.FOREST_RANGER_3
                            ? ranger.hasRestriction()
                                    && ranger.getRestrictCenter().equals(spawn)
                            : !ranger.hasRestriction(),
                    "Only the third variant must patrol around its spawn");
            switch (appearance) {
                case FOREST_RANGER -> helper.assertTrue(armorCount == 0, "The base ranger must have no armor");
                case FOREST_RANGER_2 -> secondVariantCounts.add(armorCount);
                case FOREST_RANGER_3 ->
                    helper.assertTrue(armorCount == 4, "The third ranger variant must have a full set of armor");
            }
        }
        helper.assertTrue(
                seen.size() == ForestRangerEntity.Appearance.values().length,
                "Expected all ranger appearances, got " + seen);
        helper.assertTrue(
                secondVariantCounts.equals(Set.of(0, 1, 2, 3, 4)),
                "Expected the second variant to spawn with 0 to 4 armor pieces, got " + secondVariantCounts);
        helper.succeed();
    }

    /**
     * 外观随存档保存
     *
     * <p>读档时恢复已保存的外观。缺少外观序号的旧存档使用基础外观。
     */
    @GameTest(template = "ddt_empty")
    public static void forestRangerAppearanceAndHomeSurviveSave(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER_3);
        BlockPos home = ranger.blockPosition();
        ranger.setPos(ranger.position().add(4, 0, 0));
        CompoundTag tag = ranger.saveWithoutId(new CompoundTag());
        ForestRangerEntity loaded = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
        loaded.load(tag);
        helper.assertTrue(
                loaded.getAppearance() == ForestRangerEntity.Appearance.FOREST_RANGER_3,
                "the appearance must survive a save, got " + loaded.getAppearance());
        helper.assertTrue(
                loaded.hasRestriction() && loaded.getRestrictCenter().equals(home),
                "the patrol center must remain at the original position");

        tag.remove("HomePos");
        loaded.load(tag);
        helper.assertTrue(
                loaded.hasRestriction() && loaded.getRestrictCenter().equals(loaded.blockPosition()),
                "a third-variant save without a home must use its loaded position");

        tag.remove("Appearance");
        ForestRangerEntity legacy = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
        legacy.load(tag);
        helper.assertTrue(
                legacy.getAppearance() == ForestRangerEntity.Appearance.FOREST_RANGER && !legacy.hasRestriction(),
                "a save without the appearance tag must fall back to the base appearance, got "
                        + legacy.getAppearance());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 170)
    public static void forestRangerShootsAt100Blocks(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(4, 4, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0);
        target.setHealth(60.0F);
        target.setNoAi(true);
        target.setNoGravity(true);
        ranger.setNoGravity(true);
        ranger.setPos(ranger.getX(), 150.0, ranger.getZ());
        target.setPos(ranger.getX(), ranger.getY() + 101.0, ranger.getZ());
        ranger.setTarget(target);

        BlockPos obstruction = BlockPos.containing(ranger.getX(), ranger.getY() + 4.0, ranger.getZ());
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(!ranger.isUsingItem(), "The ranger must not draw at 101 blocks");
            helper.getLevel().setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
            target.setPos(ranger.getX(), ranger.getY() + 99.0, ranger.getZ());
            ranger.setTarget(target);
        });
        helper.runAtTickTime(50, () -> {
            helper.getLevel().setBlockAndUpdate(obstruction, Blocks.AIR.defaultBlockState());
            helper.assertTrue(!ranger.isUsingItem(), "The ranger must not draw at 99 blocks through a solid block");
            target.setPos(ranger.getX(), ranger.getY() + 100.0, ranger.getZ());
            ranger.setTarget(target);
        });
        helper.succeedWhen(() -> helper.assertTrue(
                target.hasEffect(MobEffects.POISON),
                "The ranger must hit the target at 100 blocks with a poison arrow"));
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 85)
    public static void forestRangerArrowTurnsAndPoisons(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(14, 4, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0);
        target.setHealth(60.0F);
        target.setNoAi(true);
        target.setNoGravity(true);
        ranger.setTarget(target);
        var power = helper.getLevel()
                .registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.POWER);
        ranger.getMainHandItem().enchant(power, 4);
        var sequence = helper.startSequence();
        sequence.thenWaitUntil(() -> helper.assertTrue(
                        ranger.getTicksUsingItem() == BowItem.MAX_DRAW_DURATION - 1, "Expected a nearly drawn bow"))
                .thenExecute(() -> {
                    ranger.setYRot(ranger.getYRot() + 180.0F);
                    ranger.setYBodyRot(ranger.getYRot());
                })
                .thenExecuteAfter(
                        2,
                        () -> helper.assertTrue(
                                ranger.isUsingItem() && findArrow(helper, ranger) == null,
                                "The ranger must hold the drawn bow while turning back toward the target"))
                .thenWaitUntil(() -> helper.assertTrue(findArrow(helper, ranger) != null, "Expected a Seeker Arrow"))
                .thenExecute(() -> target.setPos(target.getX(), target.getY(), target.getZ() + 2.0))
                .thenWaitUntil(() -> {
                    var arrow = findArrow(helper, ranger);
                    helper.assertTrue(
                            arrow != null && arrow.getDeltaMovement().z > 0.05, "Arrow must turn toward its target");
                    helper.assertTrue(
                            arrow.getWeaponItem() != null
                                    && arrow.getWeaponItem().isEnchanted(),
                            "Arrow must retain bow enchantments");
                })
                .thenWaitUntil(() -> {
                    var poison = target.getEffect(MobEffects.POISON);
                    helper.assertTrue(poison != null && poison.getAmplifier() == 0, "Expected Poison I");
                })
                .thenSucceed();
    }

    /**
     * 敌对关系对称：游侠也把友善阵营当作目标
     *
     * <p>铁傀儡的目标里写死了「打所有 {@code Enemy}」，本模组的敌怪若只索敌玩家，就只能单方面挨打。
     * 这条用例放一只不还手的铁傀儡，检查游侠自己把它锁定为目标。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 120)
    public static void forestRangerTargetsFriendlyFaction(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
        Mob golem = still(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(10, 4, 4)));
        helper.succeedWhen(() -> helper.assertTrue(
                ranger.getTarget() == golem,
                "The ranger must take the iron golem as a target, got " + ranger.getTarget()));
    }

    @GameTest(template = "ddt_empty")
    public static void forestRangerRecognizesSteeleafEquipment(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        Player target = helper.makeMockPlayer(GameType.SURVIVAL);
        var armor = Map.of(
                EquipmentSlot.HEAD, TFItems.STEELEAF_HELMET.get(),
                EquipmentSlot.CHEST, TFItems.STEELEAF_CHESTPLATE.get(),
                EquipmentSlot.LEGS, TFItems.STEELEAF_LEGGINGS.get(),
                EquipmentSlot.FEET, TFItems.STEELEAF_BOOTS.get());
        var tools = List.of(
                TFItems.STEELEAF_SWORD.get(),
                TFItems.STEELEAF_AXE.get(),
                TFItems.STEELEAF_PICKAXE.get(),
                TFItems.STEELEAF_SHOVEL.get(),
                TFItems.STEELEAF_HOE.get());
        for (var appearance : ForestRangerEntity.Appearance.values()) {
            ranger.setAppearance(appearance);
            target.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(TFItems.STEELEAF_INGOT.get()));
            helper.assertTrue(ranger.canAttack(target), "A Steeleaf ingot must not protect its holder");
            target.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            for (var piece : armor.entrySet()) {
                target.setItemSlot(piece.getKey(), new ItemStack(piece.getValue()));
                helper.assertTrue(!ranger.canAttack(target), "Expected neutrality to " + piece.getValue());
                target.setItemSlot(piece.getKey(), ItemStack.EMPTY);
            }
            for (var slot : List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND)) {
                for (var tool : tools) {
                    target.setItemSlot(slot, new ItemStack(tool));
                    helper.assertTrue(!ranger.canAttack(target), "Expected neutrality to " + tool + " in " + slot);
                }
                target.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void hiredRangerDefendsEmployer(GameTestHelper helper) {
        var level = helper.getLevel();
        ForestRangerEntity ranger = spawnRanger(helper);
        ServerPlayer owner = addEmployer(ranger, "ranger-employer");
        try {
            CompoundTag saved = ranger.saveWithoutId(new CompoundTag());
            saved.put("RangerContract", permanentContract(owner.getUUID()));
            ranger.load(saved);
            Player attacker = helper.makeMockPlayer(GameType.SURVIVAL);
            attacker.setPos(ranger.position().add(5, 0, 0));
            helper.assertFalse(ranger.canAttack(attacker), "hired ranger must stay neutral to unrelated players");
            owner.setLastHurtByMob(attacker);
            helper.assertTrue(ranger.canAttack(attacker), "hired ranger must retaliate against employer's attacker");
            owner.setLastHurtByMob(null);
            owner.setLastHurtMob(attacker);
            helper.assertTrue(ranger.canAttack(attacker), "hired ranger must assist employer's attack");
            owner.setLastHurtMob(null);
            Mob zombie = still(helper.spawn(EntityType.ZOMBIE, new BlockPos(8, 4, 4)));
            zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(TFItems.STEELEAF_SWORD.get()));
            helper.assertFalse(ranger.canAttack(zombie), "hired ranger must stay neutral to unrelated steeleaf holder");
            owner.setLastHurtByMob(zombie);
            helper.assertTrue(
                    ranger.canAttack(zombie), "hired ranger must retaliate against employer's steeleaf attacker");
            attacker.discard();
            zombie.discard();

            // 牛不会触发主动索敌，雇主离开后也不会因钢叶装备而受到保护。
            Mob cow = still(helper.spawn(EntityType.COW, new BlockPos(8, 4, 4)));
            owner.tickCount = 1;
            owner.setLastHurtByMob(null);
            owner.setLastHurtMob(cow);
            ranger.targetSelector.tick();
            helper.assertTrue(ranger.getTarget() == cow, "hired ranger must start assisting the employer");
            ranger.setTarget(null);
            ranger.targetSelector.tick();
            helper.assertTrue(ranger.getTarget() == cow, "hired ranger must resume pursuit of the assisted target");
        } finally {
            level.removePlayerImmediately(owner, Entity.RemovalReason.DISCARDED);
        }
        ranger.targetSelector.tick();
        helper.assertTrue(ranger.getTarget() == null, "hired ranger must stop assisting after the employer leaves");
        helper.succeed();
    }

    private static ServerPlayer addEmployer(ForestRangerEntity ranger, String name) {
        var level = (net.minecraft.server.level.ServerLevel) ranger.level();
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer owner = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), owner, cookie) {
            @Override
            public void send(Packet<?> packet) {}
        };
        owner.setPos(ranger.position().add(1, 0, 0));
        level.addNewPlayer(owner);
        return owner;
    }

    @GameTest(template = "ddt_empty")
    public static void hiredRangerTracksCombatPerEmployer(GameTestHelper helper) {
        var ranger = spawnRanger(helper);
        var first = addEmployer(ranger, "ranger-first");
        var second = addEmployer(ranger, "ranger-second");
        try {
            int x = 7;
            for (var owner : new ServerPlayer[] {first, second}) {
                var attacker = still(helper.spawn(EntityType.COW, new BlockPos(x, 4, 4)));
                var victim = still(helper.spawn(EntityType.COW, new BlockPos(x++, 4, 6)));
                owner.tickCount = 10;
                owner.setLastHurtByMob(attacker);
                owner.setLastHurtMob(victim);
                var saved = ranger.saveWithoutId(new CompoundTag());
                saved.put("RangerContract", permanentContract(owner.getUUID()));
                ranger.load(saved);
                ranger.targetSelector.tick();
                helper.assertTrue(ranger.getTarget() == attacker, "游侠应优先防卫当前雇主。");
                restartTargetSelection(ranger);
                helper.assertTrue(ranger.getTarget() == victim, "游侠应处理当前雇主的助攻事件，不得重复防卫。");
            }
            restartTargetSelection(ranger);
            helper.assertTrue(ranger.getTarget() == null, "游侠不得重复处理同一雇主的助攻事件。");
        } finally {
            helper.getLevel().removePlayerImmediately(first, Entity.RemovalReason.DISCARDED);
            helper.getLevel().removePlayerImmediately(second, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    private static void restartTargetSelection(ForestRangerEntity ranger) {
        ranger.targetSelector.disableControlFlag(Goal.Flag.TARGET);
        ranger.targetSelector.tick();
        ranger.targetSelector.enableControlFlag(Goal.Flag.TARGET);
        ranger.targetSelector.tick();
    }

    @GameTest(template = "ddt_empty", batch = "ranger_steeleaf", timeoutTicks = 150)
    public static void forestRangerLowersBowForSteeleafUntilAttacked(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Mob golem = still(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(10, 4, 4)));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        ranger.getTarget() == golem && ranger.isUsingItem(),
                        "Expected the ranger to draw at the golem"))
                .thenExecute(() -> golem.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(TFItems.STEELEAF_AXE.get())))
                .thenWaitUntil(() -> helper.assertTrue(
                        ranger.getTarget() == null && !ranger.isUsingItem(), "Expected the ranger to disengage"))
                .thenExecute(() -> ranger.hurt(helper.getLevel().damageSources().mobAttack(golem), 2.0F))
                .thenWaitUntil(() -> helper.assertTrue(ranger.getTarget() == golem, "Expected the ranger to retaliate"))
                .thenSucceed();
    }

    @GameTest(template = "ddt_large", batch = "ranger_patrol", timeoutTicks = 180)
    public static void forestRangerThirdVariantReturnsToPatrolArea(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 0, 3), new BlockPos(30, 0, 24))) {
            helper.setBlock(pos, Blocks.STONE);
        }
        ForestRangerEntity ranger = spawnRangerAt(helper, new BlockPos(3, 1, 13));
        ranger.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER_3);
        ranger.getRandom().setSeed(31920L);
        BlockPos home = ranger.getRestrictCenter();
        helper.assertTrue(ranger.getRestrictRadius() == 12.0F, "Expected a 12-block patrol radius");
        ranger.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(16, 1, 13))));
        helper.assertTrue(!ranger.isWithinRestriction(), "Expected the ranger to start outside its patrol area");
        helper.succeedWhen(() -> helper.assertTrue(
                ranger.isWithinRestriction() && ranger.getRestrictCenter().equals(home),
                "Expected the ranger to return to its original patrol area"));
    }

    /**
     * 索敌范围按圆柱判定：高度差不吃水平射程
     *
     * <p>玩家目标与阵营目标最终都走 {@link CylinderTargetGoal#inRange}，玩家那一档只是候选的枚举方式不同，
     * 因此这里直接量这个判定，不必真的把玩家放进世界。
     */
    @GameTest(template = "ddt_empty")
    public static void forestRangerTargetRangeIgnoresHeight(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        Pig probe = still(helper.spawn(EntityType.PIG, new BlockPos(4, 4, 5)));
        double range = ranger.getAttributeValue(Attributes.FOLLOW_RANGE);
        helper.assertTrue(range == 100.0D, "the ranger must keep a 100-block follow range, got " + range);

        probe.setPos(ranger.getX() + 90.0D, ranger.getY() + 60.0D, ranger.getZ());
        helper.assertTrue(
                CylinderTargetGoal.inRange(ranger, probe, range),
                "a target 90 blocks away and 60 blocks up is inside the cylinder, its 3D distance is "
                        + Math.sqrt(90.0 * 90.0 + 60.0 * 60.0));
        probe.setPos(ranger.getX(), ranger.getY() + 60.0D, ranger.getZ());
        helper.assertTrue(
                CylinderTargetGoal.inRange(ranger, probe, range), "a target straight above is inside the cylinder");
        probe.setPos(ranger.getX() + 101.0D, ranger.getY(), ranger.getZ());
        helper.assertTrue(!CylinderTargetGoal.inRange(ranger, probe, range), "101 blocks horizontally is out of range");
        probe.setPos(ranger.getX(), ranger.getY() + 101.0D, ranger.getZ());
        helper.assertTrue(!CylinderTargetGoal.inRange(ranger, probe, range), "101 blocks vertically is out of range");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void cylinderTargetGoalLimitsCandidateSearch(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        Mob near = still(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(5, 4, 4)));
        Mob far = still(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(5, 24, 4)));
        near.setPos(ranger.getX(), ranger.getY() + 16, ranger.getZ());
        far.setPos(ranger.getX(), ranger.getY() + 24, ranger.getZ());
        var goal = new CylinderTargetGoal<>(
                ranger,
                Mob.class,
                0,
                false,
                candidate -> {
                    helper.assertTrue(candidate != far, "不得将远处的目标传入近距离筛选条件。");
                    return candidate == near;
                },
                16);
        helper.assertTrue(goal.canUse(), "检索范围应包含与游侠相距 16 格的目标。");
        helper.succeed();
    }

    /**
     * 高处的敌人在索敌范围内
     *
     * <p>傀儡站在同一列的 8 格高处：原版把搜索盒竖直只放宽 4 格，这样的目标连候选都不是。
     * 走的是与玩家索敌同一个目标类，区别只在候选的枚举方式。
     * 高度取模板内部，视线才穿过空气，量到的才是搜索盒而不是遮挡。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 120)
    public static void forestRangerTargetsGolemAboveTheOldSearchBox(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        Mob golem = still(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(5, 12, 4)));
        golem.setPos(ranger.getX(), ranger.getY() + 8.0D, ranger.getZ());
        helper.succeedWhen(() -> helper.assertTrue(
                ranger.getTarget() == golem,
                "the ranger must take a golem 8 blocks above as a target, got " + ranger.getTarget()));
    }

    /**
     * 命中飞行中的玩家打断一次飞行
     *
     * <p>箭的真实飞行要求以玩家身份命中，用例改为投递一次伤害结算之后的事件：判定用的正是这条事件，
     * 「伤害确实落地」与「命中来自游侠的箭」两处门槛都在覆盖之内。
     */
    @GameTest(template = "ddt_empty")
    public static void forestRangerArrowInterruptsFlight(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SeekerArrow arrow = new SeekerArrow(TFEntities.SEEKER_ARROW.get(), helper.getLevel());
        arrow.setOwner(ranger);
        DamageSource source = helper.getLevel().damageSources().arrow(arrow, ranger);

        player.getAbilities().flying = true;
        player.startFallFlying();
        helper.assertTrue(player.isFallFlying(), "the mock player must start out gliding");
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(source, 4.0F)));
        helper.assertTrue(!player.getAbilities().flying, "a damaging arrow must switch creative flight off");
        helper.assertTrue(!player.isFallFlying(), "a damaging arrow must end the elytra glide");

        player.getAbilities().flying = true;
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(source, 0.0F)));
        helper.assertTrue(player.getAbilities().flying, "zero damage must not interrupt the flight");

        SeekerArrow foreign = new SeekerArrow(TFEntities.SEEKER_ARROW.get(), helper.getLevel());
        foreign.setOwner(player);
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(
                player, new DamageContainer(helper.getLevel().damageSources().arrow(foreign, player), 4.0F)));
        helper.assertTrue(
                player.getAbilities().flying, "an arrow that is not the ranger's must not interrupt the flight");
        helper.succeed();
    }

    /**
     * 追踪箭穿过同类
     *
     * <p>另一名游侠站在射线正中：箭必须从它身上穿过去打目标，否则同族会互相误伤。
     * 目标中毒说明箭确实飞到了终点，被穿过的那只满血说明途中没有结算伤害。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 140)
    public static void forestRangerArrowPassesThroughFellowRangers(GameTestHelper helper) {
        ForestRangerEntity shooter = spawnRanger(helper);
        shooter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
        ForestRangerEntity blocker = still(helper.spawn(ForestRanger.FOREST_RANGER.get(), new BlockPos(7, 4, 4)));
        Pig target = still(helper.spawn(EntityType.PIG, new BlockPos(11, 4, 4)));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0D);
        target.setHealth(60.0F);
        shooter.setTarget(target);
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    target.hasEffect(MobEffects.POISON), "The arrow must reach the target behind the fellow ranger");
            helper.assertTrue(
                    blocker.getHealth() == blocker.getMaxHealth(),
                    "The fellow ranger must take no arrow damage, health " + blocker.getHealth());
        });
    }

    /**
     * 攀爬：梯子进得了寻路图，游侠也会顺着梯子爬上去
     *
     * <p>寻路那一半先断言「从地面到梯顶上方那一格有可达路线」。
     * 运动那一半每刻把目标钉回梯子——随机漫步会挑别的落脚点，不钉住就会把路线抢走。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 200)
    public static void forestRangerClimbsLadders(GameTestHelper helper) {
        buildTower(helper, true);
        ForestRangerEntity ranger = spawnRangerAt(helper, LADDER_FOOT);
        // 寻路与移动控制吃的是世界坐标，相对坐标必须先换算
        BlockPos top = helper.absolutePos(LADDER_TOP);
        int footY = helper.absolutePos(LADDER_FOOT).getY();
        helper.runAtTickTime(5, () -> {
            Path path = ranger.getNavigation().createPath(top, 1);
            helper.assertTrue(path != null && path.canReach(), "a ladder must be routable, got " + describe(path));
        });
        helper.succeedWhen(() -> {
            Vec3 centre = Vec3.atBottomCenterOf(top);
            ranger.getNavigation().moveTo(centre.x, centre.y, centre.z, 1.0D);
            helper.assertTrue(
                    ranger.getBlockY() >= footY + 4,
                    "the ranger must climb the ladder, still at y=" + ranger.getY() + " from " + footY);
        });
    }

    /**
     * 攀爬不是爬墙：同样一面墙，没有梯子就到不了墙顶
     *
     * <p>这条用例挡住「把 {@code PathType#OPEN} 一律当成可走」的写法：那样墙侧的空格会被当成落脚点，
     * 寻路器会给出爬墙的路线
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 40)
    public static void forestRangerDoesNotClimbBareWalls(GameTestHelper helper) {
        buildTower(helper, false);
        ForestRangerEntity ranger = spawnRangerAt(helper, LADDER_FOOT);
        helper.runAtTickTime(5, () -> {
            Path path = ranger.getNavigation().createPath(helper.absolutePos(TOP_OF_WALL), 1);
            helper.assertTrue(
                    path == null || !path.canReach(), "a bare wall must not be routable, got a reachable path");
            helper.succeed();
        });
    }

    /**
     * 一面八格高的墙，西面可以贴梯子，梯脚垫一块石板
     *
     * <p>梯子的 {@code FACING} 指向背离支撑面的一侧：墙在东，梯子朝西
     */
    private static void buildTower(GameTestHelper helper, boolean withLadder) {
        helper.setBlock(LADDER_FOOT.below(), Blocks.STONE);
        helper.setBlock(new BlockPos(LADDER_X, 0, LANE_Z), Blocks.STONE);
        for (int y = 1; y <= 8; y++) {
            helper.setBlock(new BlockPos(WALL_X, y, LANE_Z), Blocks.STONE);
            if (withLadder && y <= 7) {
                helper.setBlock(
                        new BlockPos(LADDER_X, y, LANE_Z),
                        Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
            }
        }
    }

    private static String describe(Path path) {
        if (path == null) {
            return "no path";
        }
        StringBuilder builder = new StringBuilder(path.canReach() ? "a reached path:" : "an unreached path:");
        for (int i = 0; i < path.getNodeCount(); i++) {
            builder.append(' ').append(path.getNodePos(i).toShortString());
        }
        return builder.toString();
    }

    private static <T extends Mob> T still(T mob) {
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setDeltaMovement(Vec3.ZERO);
        return mob;
    }

    private static ForestRangerEntity spawnRanger(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 4, 4);
        helper.setBlock(pos.below(), Blocks.STONE);
        return spawnRangerAt(helper, pos);
    }

    private static ForestRangerEntity spawnRangerAt(GameTestHelper helper, BlockPos pos) {
        ForestRangerEntity ranger = helper.spawn(ForestRanger.FOREST_RANGER.get(), pos);
        ranger.finalizeSpawn(
                helper.getLevel(),
                helper.getLevel().getCurrentDifficultyAt(ranger.blockPosition()),
                MobSpawnType.COMMAND,
                null);
        return ranger;
    }

    private static SeekerArrow findArrow(GameTestHelper helper, ForestRangerEntity ranger) {
        return helper
                .getLevel()
                .getEntitiesOfClass(
                        SeekerArrow.class, ranger.getBoundingBox().inflate(18.0), arrow -> arrow.getOwner() == ranger)
                .stream()
                .findFirst()
                .orElse(null);
    }
}
