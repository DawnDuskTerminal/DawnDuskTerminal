package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.experiment.world.Experiment069Field;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TowerToolTests {
    private static FakePlayer equip(GameTestHelper helper, ItemStack tool, TowerRune rune) {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "tower_tool"));
        player.moveTo(helper.absoluteVec(new Vec3(7.5, 4, 4.25)), 0, 0);
        helper.assertTrue(UpgradeSlot.install(tool, new ItemStack(TowerRunes.block(rune))), "工具应能安装相应符文。");
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    private static void use(GameTestHelper helper, FakePlayer player, BlockPos target) {
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(target.above()), Direction.UP, target, false);
        var result = player.gameMode.useItemOn(
                player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(result.consumesAction(), "高塔工具应成功作用于首个方块。");
    }

    @GameTest(template = "ddt_empty")
    public static void towerToolTrapReachAndDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        var tool = Experiment037.ITEM.toStack();
        var player = equip(helper, tool, TowerRune.GHAST_TRAP);
        var pos = helper.absolutePos(new BlockPos(7, 5, 13));
        helper.assertTrue(
                player.blockInteractionRange() == GhastTrapProcess.LENGTH && player.canInteractWithBlock(pos, 0),
                "恶魂陷阱符文应将工具的方块作用距离延伸至第 066 号试验物品的射程。");
        helper.assertFalse(player.canInteractWithBlock(pos.south(9), 0), "超出射程的方块不可操作。");
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        Vec3 at = Vec3.atCenterOf(pos.north(2));
        var item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.EMERALD));
        level.addFreshEntity(item);
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(
                level.isEmptyBlock(pos) && item.isAlive() && item.getDeltaMovement().z < 0, "远程挖掘应吸引视线上的掉落物并保留物品。");
        item.discard();
        UpgradeSlot.remove(tool);
        helper.assertFalse(player.canInteractWithBlock(pos, 0), "卸下符文后应立即恢复原有方块作用距离。");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void towerToolRemoteMiningRechecksReachAndTool(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = equip(helper, Experiment037.ITEM.toStack(), TowerRune.GHAST_TRAP);
        var target = helper.absolutePos(new BlockPos(7, 5, 13));
        var beyond = target.south(8);
        level.setBlockAndUpdate(target, Blocks.STONE.defaultBlockState());
        helper.assertFalse(player.canInteractWithEntity(new AABB(target), 0), "陷阱工具不可延长实体交互距离。");
        helper.assertFalse(player.canInteractWithBlock(beyond, 1.0D), "服务端的距离补偿不可将方块作用范围扩展到十六格以外。");
        var mode = player.gameMode;
        int height = level.getMaxBuildHeight();
        mode.handleBlockBreakAction(target, Action.START_DESTROY_BLOCK, Direction.NORTH, height, 1);
        mode.handleBlockBreakAction(target, Action.STOP_DESTROY_BLOCK, Direction.NORTH, height, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        for (int i = 0; i < 60; i++) mode.tick();
        helper.assertTrue(level.getBlockState(target).is(Blocks.STONE), "切换主手后应取消已进入延迟阶段的远程挖掘。");

        var next = equip(helper, Experiment037.ITEM.toStack(), TowerRune.GHAST_TRAP);
        next.gameMode.handleBlockBreakAction(target, Action.START_DESTROY_BLOCK, Direction.NORTH, height, 1);
        next.gameMode.handleBlockBreakAction(target, Action.STOP_DESTROY_BLOCK, Direction.NORTH, height, 2);
        for (int i = 0; i < 60; i++) next.gameMode.tick();
        helper.assertTrue(level.isEmptyBlock(target), "持续持有陷阱工具时，延迟结算的远程挖掘应正常完成。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerToolMiningUsesReachDurabilityAndBreakEvents(GameTestHelper helper) {
        var level = helper.getLevel();
        var tool = Experiment037.ITEM.toStack();
        var player = equip(helper, tool, TowerRune.REAPPEARING_BLOCK);
        var first = helper.absolutePos(new BlockPos(7, 5, 6));
        for (int i = 0; i < 4; i++) level.setBlockAndUpdate(first.south(i), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(first.east(), Blocks.STONE.defaultBlockState());
        var breaks = UpgradePacketProbe.capture(player, () -> player.gameMode.destroyBlock(first)).stream()
                .filter(ClientboundLevelEventPacket.class::isInstance)
                .map(ClientboundLevelEventPacket.class::cast)
                .filter(packet -> packet.getType() == LevelEvent.PARTICLES_DESTROY_BLOCK)
                .toList();
        helper.assertTrue(
                breaks.stream()
                                .map(ClientboundLevelEventPacket::getPos)
                                .toList()
                                .equals(List.of(first.south(), first.south(2)))
                        && breaks.stream()
                                .allMatch(packet ->
                                        Block.stateById(packet.getData()).is(Blocks.STONE)),
                "操作者应仅收到两个连带挖掘位置的石头破坏音与粒子。");
        helper.assertTrue(
                level.isEmptyBlock(first) && level.isEmptyBlock(first.south()) && level.isEmptyBlock(first.south(2)),
                "一次挖掘应破坏视线穿过的所有可及方块。");
        helper.assertTrue(
                tool.getDamageValue() == 3 && !level.isEmptyBlock(first.south(3)) && !level.isEmptyBlock(first.east()),
                "耐久应逐格扣除，且不得影响侧面或超出交互距离的方块。");

        for (int i = 0; i < 3; i++) level.setBlockAndUpdate(first.south(i), Blocks.STONE.defaultBlockState());
        Consumer<BlockEvent.BreakEvent> protect = event -> {
            if (event.getPlayer() == player && event.getPos().equals(first.south())) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, protect);
        try {
            var canceled = UpgradePacketProbe.capture(player, () -> player.gameMode.destroyBlock(first));
            helper.assertFalse(
                    canceled.stream()
                            .anyMatch(packet -> packet instanceof ClientboundLevelEventPacket event
                                    && event.getType() == LevelEvent.PARTICLES_DESTROY_BLOCK),
                    "受保护方块不得发出破坏音或粒子。");
            helper.assertTrue(
                    tool.getDamageValue() == 4
                            && !level.isEmptyBlock(first.south())
                            && !level.isEmptyBlock(first.south(2)),
                    "连带挖掘应在保护事件取消时停止。");
        } finally {
            NeoForge.EVENT_BUS.unregister(protect);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerToolRowsFollowGroundAndLogAxis(GameTestHelper helper) {
        var level = helper.getLevel();
        var first = helper.absolutePos(new BlockPos(7, 3, 6));
        for (var tool : new ItemStack[] {Experiment038.ITEM.toStack(), Experiment040.ITEM.toStack()}) {
            var player = equip(helper, tool, TowerRune.REAPPEARING_BLOCK);
            player.setXRot(60);
            for (int i = 0; i < 4; i++) level.setBlockAndUpdate(first.south(i), Blocks.DIRT.defaultBlockState());
            var sound = tool.is(Experiment038.ITEM) ? SoundEvents.HOE_TILL : SoundEvents.SHOVEL_FLATTEN;
            checkRowSounds(helper, player, first, sound, first.south(), first.south(2));
            var expected = tool.is(Experiment038.ITEM) ? Blocks.FARMLAND : Blocks.DIRT_PATH;
            helper.assertTrue(
                    tool.getDamageValue() == 3
                            && level.getBlockState(first.south(2)).is(expected)
                            && level.getBlockState(first.south(3)).is(Blocks.DIRT),
                    "耕地与铺路操作应沿水平方向延伸，且不得超过方块交互距离。");
        }

        var axe = Experiment041.ITEM.toStack();
        var player = equip(helper, axe, TowerRune.REAPPEARING_BLOCK);
        var trunk = first.above(2);
        var log = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int x = -1; x <= 1; x++) level.setBlockAndUpdate(trunk.east(x), log);
        level.setBlockAndUpdate(trunk.east(2), Blocks.OAK_LOG.defaultBlockState());
        checkRowSounds(helper, player, trunk, SoundEvents.AXE_STRIP, trunk.east(), trunk.west());
        helper.assertTrue(
                axe.getDamageValue() == 3
                        && level.getBlockState(trunk.west()).is(Blocks.STRIPPED_OAK_LOG)
                        && level.getBlockState(trunk.east()).is(Blocks.STRIPPED_OAK_LOG)
                        && level.getBlockState(trunk.east(2)).is(Blocks.OAK_LOG),
                "去皮操作应沿原木轴线向两侧延伸，并在原木方向改变时停止。");
        helper.succeed();
    }

    private static void checkRowSounds(
            GameTestHelper helper, FakePlayer player, BlockPos origin, SoundEvent sound, BlockPos next, BlockPos last) {
        var positions = UpgradePacketProbe.capture(player, () -> use(helper, player, origin)).stream()
                .filter(ClientboundSoundPacket.class::isInstance)
                .map(ClientboundSoundPacket.class::cast)
                .filter(packet -> packet.getSound().value() == sound && packet.getSource() == SoundSource.BLOCKS)
                .map(packet -> soundPosition(helper, packet))
                .toList();
        helper.assertTrue(
                positions.equals(List.of(Vec3.atCenterOf(next), Vec3.atCenterOf(last))),
                "操作者应在两个连带操作位置各听到一次工具音，首格不得重复。实际位置为 " + positions);
    }

    /** 原版坐标访问器以单精度除以八，远处会丢失半格偏移。直接检查封包中八分之一格的定点坐标。 */
    private static Vec3 soundPosition(GameTestHelper helper, ClientboundSoundPacket packet) {
        var buffer = RegistryFriendlyByteBuf.decorator(helper.getLevel().registryAccess(), ConnectionType.OTHER)
                .apply(Unpooled.buffer());
        try {
            ClientboundSoundPacket.STREAM_CODEC.encode(buffer, packet);
            SoundEvent.STREAM_CODEC.decode(buffer);
            buffer.readEnum(SoundSource.class);
            return new Vec3(buffer.readInt() / 8.0, buffer.readInt() / 8.0, buffer.readInt() / 8.0);
        } finally {
            buffer.release();
        }
    }

    @GameTest(template = "ddt_large")
    public static void explosivePickRequiresActualBlockRemoval(GameTestHelper helper) {
        var tool = Experiment037.ITEM.toStack();
        var player = equip(helper, tool, TowerRune.EXPERIMENT_052);
        var target = helper.absolutePos(new BlockPos(16, 16, 16));
        player.moveTo(Vec3.atBottomCenterOf(target.north(3).below()), 0, 0);
        player.gameMode.destroyBlock(target);
        helper.assertTrue(UpgradeSlot.get(tool) == TowerRune.EXPERIMENT_052, "挖掘空格不得消耗符文。");
        helper.setBlock(16, 16, 16, Blocks.STONE);
        Consumer<BlockEvent.BreakEvent> protect = event -> {
            if (event.getPlayer() == player) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, protect);
        try {
            player.gameMode.destroyBlock(target);
            helper.assertBlockPresent(Blocks.STONE, 16, 16, 16);
            helper.assertTrue(UpgradeSlot.get(tool) == TowerRune.EXPERIMENT_052, "挖掘被取消时不得消耗符文。");
        } finally {
            NeoForge.EVENT_BUS.unregister(protect);
        }
        var nearby = helper.spawn(EntityType.PIG, 17, 16, 16);
        player.gameMode.destroyBlock(target);
        var damage = nearby.getLastDamageSource();
        helper.assertTrue(
                UpgradeSlot.ingredient(tool).isEmpty()
                        && damage != null
                        && damage.is(DamageTypeTags.IS_EXPLOSION)
                        && damage.getEntity() == player,
                "成功挖掘后应立即消耗符文引爆，并保留挖掘者作为伤害来源。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerToolSuppressesOnlyCurrentOperation(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(7, 5, 6));
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.above(), Blocks.TORCH.defaultBlockState());
        var player = equip(helper, Experiment037.ITEM.toStack(), TowerRune.EXPERIMENT_069);
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(
                level.getBlockState(pos.above()).is(Blocks.TORCH)
                        && !Experiment069Field.suppressesNeighbor(level, pos.above()),
                "第 069 号符文应在挖掘期间保护相邻火把，操作结束后须解除抑制。");
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        level.removeBlock(pos, false);
        helper.assertTrue(level.isEmptyBlock(pos.above()), "下一次普通更新应使失去支撑的火把脱落。");

        level.setBlockAndUpdate(pos.north(), Blocks.OAK_FENCE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
        var hoe = equip(helper, Experiment038.ITEM.toStack(), TowerRune.EXPERIMENT_069);
        use(helper, hoe, pos);
        helper.assertTrue(
                level.getBlockState(pos).is(Blocks.FARMLAND)
                        && level.getBlockState(pos.north()).getValue(FenceBlock.SOUTH),
                "耕地时也应抑制相邻栅栏的形状更新。");
        helper.succeed();
    }
}
