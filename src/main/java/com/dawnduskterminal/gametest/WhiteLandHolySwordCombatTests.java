package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.WhiteLandHolySword;
import com.dawnduskterminal.modules.equipment.network.WhiteLandHolySwordPayload;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WhiteLandHolySwordCombatTests {
    @GameTest(template = "ddt_empty")
    public static void holdingLaunchesSixteenSwordsAndDealsEightHitsPerSecond(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(7.5, 4, 4.5)), 0, 0);
        player.setNoGravity(true);
        var sword = WhiteLandHolySword.ITEM.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var target = helper.spawnWithNoFreeWill(EntityType.COW, 7, 4, 6);
        target.setPos(player.getEyePosition().add(0, -target.getBbHeight() * 0.5, 2));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);
        target.setHealth(80);
        var outside = helper.spawnWithNoFreeWill(EntityType.COW, 9, 4, 6);
        var behind = helper.spawnWithNoFreeWill(EntityType.COW, 7, 4, 2);
        var far = helper.spawnWithNoFreeWill(EntityType.COW, 7, 4, 9);
        var sounds = new AtomicInteger();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() == level
                    && player.getEyePosition().distanceToSqr(event.getPosition()) < 4
                    && event.getSound() != null
                    && event.getSound().value() == SoundEvents.PLAYER_ATTACK_SWEEP) {
                sounds.incrementAndGet();
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            for (int tap = 0; tap < 3; tap++) {
                sword.use(level, player, InteractionHand.MAIN_HAND);
                player.tick();
                helper.assertTrue(sounds.get() == tap, "首刻应当继续蓄势。");
                player.tick();
                player.releaseUsingItem();
            }
            helper.assertTrue(sounds.get() == 3 && target.getHealth() == 80, "短按两刻只应发出第一把剑，连续短按不应累积伤害。");
            sword.use(level, player, InteractionHand.MAIN_HAND);
            for (int tick = 1; tick <= 20; tick++) {
                player.tick();
                helper.assertTrue(
                        target.getHealth() == 80 - 7 * (tick * 8 / 20) && sounds.get() == 3 + tick * 16 / 20,
                        "每五刻应出剑四次并造成两次伤害，首次伤害在第三刻结算。当前刻为 " + tick);
            }
            helper.assertTrue(sword.getDamageValue() == 8, "每次命中应消耗一点耐久。");
            for (var untouched : List.of(outside, behind, far)) {
                helper.assertTrue(untouched.getHealth() == untouched.getMaxHealth(), "判定范围外的目标不应受伤。");
            }
            target.discard();
            for (int tick = 0; tick < 5; tick++) player.tick();
            helper.assertTrue(sounds.get() == 23 && sword.getDamageValue() == 8, "连续五刻空刺仍须播放四次挥击音效。");
            player.releaseUsingItem();
            for (int tick = 0; tick < 5; tick++) player.tick();
            helper.assertTrue(sounds.get() == 23, "松手后应立即停止出剑。");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void launchedSwordsKeepTheirWorldTrajectories(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "sword_observer"));
        var initial = helper.absoluteVec(new Vec3(7.5, 4, 4.5));
        player.moveTo(initial, 0, 0);
        player.setNoGravity(true);
        var sword = WhiteLandHolySword.ITEM.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        Vec3 firstEye = player.getEyePosition();
        level.addNewPlayer(player);
        try {
            var packets = UpgradePacketProbe.capture(player, () -> {
                sword.use(level, player, InteractionHand.MAIN_HAND);
                player.doTick();
                player.doTick();
                player.moveTo(initial.add(2, 0, 0), 90, 0);
                player.doTick();
                player.releaseUsingItem();
                for (int i = 0; i < 4; i++) player.doTick();
            });
            var blades = bladesIn(packets);
            helper.assertTrue(blades.size() == 2, "长按三刻应发出两条世界轨迹，松手后应停止出剑。");
            var first = blades.getFirst();
            var second = blades.getLast();
            helper.assertTrue(
                    first.entityId() == player.getId()
                            && second.entityId() == player.getId()
                            && first.number() == 1
                            && second.number() == 2,
                    "两把同时在途的剑应分别记录持剑者与各自的出剑序号。");
            helper.assertTrue(
                    first.start().distanceTo(firstEye) < 0.8
                            && second.start().distanceTo(firstEye.add(2, 0, 0)) < 0.8
                            && first.end().z - first.start().z > 2
                            && second.start().x - second.end().x > 2,
                    "移动转身只应改变后发短剑的起点与朝向。");
            for (var blade : blades) {
                helper.assertTrue(blade.impact() == null, "空刺不应触发方块命中效果。");
                double distance = blade.start().distanceTo(blade.end());
                double reach = player.entityInteractionRange();
                helper.assertTrue(distance > reach - 0.75 && distance < reach, "每把剑应向前移动略短于近战触及的距离。");
            }
        } finally {
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    private static List<WhiteLandHolySwordPayload> bladesIn(List<Packet<?>> packets) {
        return packets.stream()
                .filter(ClientboundCustomPayloadPacket.class::isInstance)
                .map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
                .filter(WhiteLandHolySwordPayload.class::isInstance)
                .map(WhiteLandHolySwordPayload.class::cast)
                .toList();
    }

    @GameTest(template = "ddt_empty")
    public static void bladesPierceEntitiesAndStopAtBlockFaces(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "sword_impact"));
        player.moveTo(helper.absoluteVec(new Vec3(7.5, 4, 4.5)), 0, 0);
        player.setNoGravity(true);
        var sword = WhiteLandHolySword.ITEM.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var metalPos = BlockPos.containing(player.getEyePosition().add(0, 0, 2));
        var woodPos = metalPos.west();
        var wood = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        var metal = Blocks.IRON_TRAPDOOR
                .defaultBlockState()
                .setValue(TrapDoorBlock.OPEN, true)
                .setValue(TrapDoorBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(woodPos, wood);
        level.setBlockAndUpdate(metalPos, metal);
        var near = helper.spawnWithNoFreeWill(EntityType.SILVERFISH, 7, 5, 5);
        var far = helper.spawnWithNoFreeWill(EntityType.SILVERFISH, 7, 5, 6);
        var behind = helper.spawnWithNoFreeWill(EntityType.SILVERFISH, 7, 5, 7);
        var path = player.getEyePosition().add(0.4, -near.getBbHeight() * 0.5, 0);
        near.setPos(path.add(0, 0, 0.85));
        far.setPos(path.add(0, 0, 1.65));
        behind.setPos(path.add(0, 0, 2.74));
        level.addNewPlayer(player);
        try {
            var blades = bladesIn(UpgradePacketProbe.capture(player, () -> {
                sword.use(level, player, InteractionHand.MAIN_HAND);
                player.doTick();
                player.doTick();
                player.doTick();
            }));
            helper.assertTrue(blades.size() == 2, "两把剑各应发送一条轨迹。");
            assertImpact(helper, blades.getFirst(), woodPos, wood);
            assertImpact(helper, blades.getLast(), metalPos, metal);
            for (var target : List.of(near, far)) {
                helper.assertTrue(target.getHealth() == target.getMaxHealth() - 7, "同一有效刺击应贯穿挡在铁活板门前的两个目标。");
            }
            helper.assertTrue(behind.getHealth() == behind.getMaxHealth(), "紧贴铁活板门背面的目标应受到遮挡。");
        } finally {
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    private static void assertImpact(
            GameTestHelper helper, WhiteLandHolySwordPayload blade, BlockPos pos, BlockState state) {
        var impact = blade.impact();
        helper.assertTrue(
                impact != null
                        && impact.state().equals(state)
                        && impact.pos().equals(pos)
                        && impact.face() == Direction.NORTH,
                "短剑应记录命中方块的完整状态、方块坐标与实际表面。");
        double surface =
                pos.getZ() + state.getCollisionShape(helper.getLevel(), pos).min(Direction.Axis.Z);
        helper.assertTrue(
                Math.abs(blade.end().z - surface) < 1.0E-6 && impact.fraction() > 0 && impact.fraction() < 1,
                "轨迹应在首次接触碰撞形状时抵达终点。");
    }

    @GameTest(template = "ddt_empty")
    public static void swordObeysPlantTorchFluidAndSlabShapes(GameTestHelper helper) {
        var level = helper.getLevel();
        var target = helper.absolutePos(new BlockPos(7, 5, 7));
        level.setBlockAndUpdate(target.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        var stone = Blocks.STONE.defaultBlockState();
        level.setBlockAndUpdate(target.south(), stone);
        var torch = Blocks.TORCH.defaultBlockState();
        var flower = Blocks.DANDELION.defaultBlockState();
        var water = Blocks.WATER.defaultBlockState();
        var slab = Blocks.OAK_SLAB.defaultBlockState();
        var wetSlab = slab.setValue(SlabBlock.WATERLOGGED, true);
        var upper = new Vec3(0.5, 0.75, 0.5);
        var lower = new Vec3(0.5, 0.25, 0.5);
        record Probe(BlockState placed, Vec3 aim, BlockPos hitPos, BlockState material) {}
        var probes = List.of(
                new Probe(torch, torch.getShape(level, target).bounds().getCenter(), target, torch),
                new Probe(flower, flower.getShape(level, target).bounds().getCenter(), target, flower),
                new Probe(water, lower, target, water),
                new Probe(slab, upper, target.south(), stone),
                new Probe(wetSlab, upper, target, water),
                new Probe(wetSlab, lower, target, wetSlab));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "sword_shapes"));
        player.moveTo(target.getCenter().add(0, -1, -1), 0, 0);
        player.setNoGravity(true);
        var sword = WhiteLandHolySword.ITEM.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        level.addNewPlayer(player);
        try {
            for (var probe : probes) {
                level.setBlockAndUpdate(target, probe.placed());
                Vec3 aim = probe.aim();
                // 水平瞄准测试面，补偿第一把剑在持剑侧的偏移。
                player.moveTo(
                        target.getX() + aim.x + 0.56,
                        target.getY() + aim.y + 0.08 - player.getEyeHeight(),
                        target.getZ() - 0.9,
                        0,
                        0);
                var blades = bladesIn(UpgradePacketProbe.capture(player, () -> {
                    sword.use(level, player, InteractionHand.MAIN_HAND);
                    player.doTick();
                    player.doTick();
                    player.releaseUsingItem();
                }));
                helper.assertTrue(blades.size() == 1, "每次尝试应产生一把剑。");
                var impact = blades.getFirst().impact();
                helper.assertTrue(
                        impact != null
                                && impact.pos().equals(probe.hitPos())
                                && impact.state().equals(probe.material()),
                        "方块 " + probe.placed() + " 在高度 " + aim.y + " 的预期命中材质为 " + probe.material() + "，实际为 " + impact);
            }
        } finally {
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void eachDamagingSwordHitsItsOwnPath(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(7.5, 4, 4.5)), 0, 0);
        player.setNoGravity(true);
        var sword = WhiteLandHolySword.ITEM.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var left = helper.spawnWithNoFreeWill(EntityType.SILVERFISH, 8, 5, 6);
        var right = helper.spawnWithNoFreeWill(EntityType.SILVERFISH, 6, 5, 6);
        var center = player.getEyePosition().add(0, -left.getBbHeight() * 0.5, 2);
        left.setPos(center.add(0.95, 0, 0));
        right.setPos(center.add(-0.95, 0, 0));
        sword.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        player.tick();
        player.tick();
        helper.assertTrue(right.getHealth() == right.getMaxHealth(), "第一把剑从右侧经过目标时只应显示刺击。");
        player.tick();
        helper.assertTrue(
                left.getHealth() == left.getMaxHealth() - 7 && right.getHealth() == right.getMaxHealth(),
                "第二把剑只能刺中左侧目标。");
        var middle = helper.spawnWithNoFreeWill(EntityType.SILVERFISH, 7, 5, 6);
        middle.setPos(center.add(0, -0.4, 0));
        player.tick();
        helper.assertTrue(
                middle.getHealth() == middle.getMaxHealth()
                        && left.getHealth() == left.getMaxHealth() - 7
                        && right.getHealth() == right.getMaxHealth(),
                "第三把剑从中下方穿过新进入轨迹的目标时不应造成伤害。");
        player.tick();
        helper.assertTrue(
                left.getHealth() == left.getMaxHealth() - 7 && right.getHealth() == right.getMaxHealth() - 7,
                "第四把剑只能刺中右侧目标。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void enchantedThrustRespectsCover(GameTestHelper helper) {
        var level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(7.5, 4, 4.5)), 0, 0);
        player.setNoGravity(true);
        var sword = WhiteLandHolySword.ITEM.toStack();
        for (var key : List.of(
                Enchantments.SHARPNESS,
                Enchantments.SMITE,
                Enchantments.BANE_OF_ARTHROPODS,
                Enchantments.KNOCKBACK,
                Enchantments.FIRE_ASPECT,
                Enchantments.LOOTING,
                Enchantments.SWEEPING_EDGE)) {
            var enchantment = registry.getHolderOrThrow(key);
            helper.assertTrue(
                    sword.isEnchantable()
                            && sword.supportsEnchantment(enchantment)
                            && sword.isPrimaryItemFor(enchantment),
                    "白地圣剑应接受近战附魔。" + key.location());
        }
        sword.enchant(registry.getHolderOrThrow(Enchantments.SHARPNESS), 1);
        sword.enchant(registry.getHolderOrThrow(Enchantments.FIRE_ASPECT), 1);
        player.setItemInHand(InteractionHand.OFF_HAND, sword);
        var target = helper.spawnWithNoFreeWill(EntityType.COW, 7, 4, 7);
        target.setPos(player.getEyePosition().add(0, -target.getBbHeight() * 0.5, 2.5));
        var wall = helper.absolutePos(new BlockPos(7, 5, 6));
        var barrier = BlockPos.betweenClosed(wall.offset(-1, -1, 0), wall.offset(1, 1, 0));
        for (var block : barrier) level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
        sword.use(level, player, InteractionHand.OFF_HAND);
        for (int tick = 0; tick < 5; tick++) player.tick();
        helper.assertTrue(
                target.getHealth() == target.getMaxHealth() && sword.getDamageValue() == 0, "被实心方块遮挡的刺击不得伤及目标。");
        for (var block : barrier) level.removeBlock(block, false);
        for (int tick = 0; tick < 3; tick++) player.tick();
        helper.assertTrue(
                target.getHealth() == target.getMaxHealth() - 8 && target.isOnFire(), "副手刺击应按圣剑的锋利与火焰附加结算伤害。");
        var source = target.getLastDamageSource();
        helper.assertTrue(
                source != null
                        && source.is(DamageTypeRegistry.WHITE_LAND_HOLY_SWORD)
                        && source.getEntity() == player
                        && source.getWeaponItem() == sword,
                "刺击伤害应保留持剑者与实际使用的剑。");
        helper.succeed();
    }
}
