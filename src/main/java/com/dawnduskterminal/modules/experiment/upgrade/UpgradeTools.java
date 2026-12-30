package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.modules.experiment.network.TowerToolPulsePayload;
import com.dawnduskterminal.modules.experiment.world.Experiment069Field;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.function.Function;

/** 高塔工具保留原有的破坏和使用流程。沿线操作逐格结算权限、掉落与耐久。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class UpgradeTools {
    private UpgradeTools() {}

    public static TowerRune rune(ItemStack stack) {
        return UpgradeSlot.isTool(stack) ? UpgradeSlot.get(stack) : TowerRune.NONE;
    }

    public static boolean remote(Player player, BlockPos pos) {
        double reach = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        return new AABB(pos).distanceToSqr(player.getEyePosition()) >= reach * reach;
    }

    /** 仅主手工具获得额外距离，防止副手方块或其他物品借用该距离。 */
    @SubscribeEvent
    public static void checkHand(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() == InteractionHand.OFF_HAND
                && rune(player.getMainHandItem()) == TowerRune.GHAST_TRAP
                && remote(player, event.getPos())) event.setCanceled(true);
    }

    public static void pullOnMiss(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive() || rune(player.getMainHandItem()) != TowerRune.GHAST_TRAP) return;
        Vec3 drop = TrapItemPull.capture(player, UpgradeCombat.trapEndpoint(player));
        if (drop != null) pulse(player, drop);
    }

    /** 开始和完成挖掘时立即发送反馈。中间每四刻刷新一次，结束时一并牵引新产生的掉落物。 */
    public static void pullAtBlock(ServerPlayer player, BlockPos pos, boolean immediate) {
        if (!player.isAlive()
                || player.isSpectator()
                || (!immediate && player.tickCount % 4 != 0)
                || new AABB(pos).distanceToSqr(player.getEyePosition())
                        > GhastTrapProcess.LENGTH * GhastTrapProcess.LENGTH) return;
        Vec3 target = Vec3.atCenterOf(pos);
        Vec3 drop = TrapItemPull.capture(player, target);
        if (remote(player, pos)) pulse(player, target);
        else if (drop != null) pulse(player, drop);
    }

    private static void pulse(ServerPlayer player, Vec3 target) {
        UpgradeCombat.trapParticles(player, target);
        TowerToolPulsePayload.send(player);
    }

    public static boolean mine(ServerPlayer player, BlockPos origin, Function<BlockPos, Boolean> destroy) {
        ItemStack tool = player.getMainHandItem();
        if (!UpgradeSlot.isHandGear(tool)) return destroy.apply(origin);
        TowerRune rune = UpgradeSlot.get(tool);
        Level level = player.level();
        if (rune == TowerRune.EXPERIMENT_069) {
            return Experiment069Field.withoutNeighborUpdates(level, origin, () -> destroy.apply(origin));
        }
        // 剑与工具均可在挖掘时引爆 052，其余挖掘强化仅限工具。
        boolean enhancedTool =
                UpgradeSlot.isTool(tool) && (rune == TowerRune.REAPPEARING_BLOCK || rune == TowerRune.GHAST_TRAP);
        if (rune != TowerRune.EXPERIMENT_052 && !enhancedTool) return destroy.apply(origin);
        if (rune == TowerRune.GHAST_TRAP && !player.canInteractWithBlock(origin, 0)) return false;
        BlockState before = level.getBlockState(origin);
        boolean result = destroy.apply(origin);
        if (!result || before.isAir() || level.getBlockState(origin) == before) return result;
        if (rune == TowerRune.EXPERIMENT_052) {
            UpgradeCombat.detonate(player, tool, Vec3.atCenterOf(origin));
            return true;
        }
        if (rune == TowerRune.GHAST_TRAP) {
            pullAtBlock(player, origin, true);
            return true;
        }

        // 使用与原版射线相同的体素遍历。只有命中首格之后的方块可以连带破坏。
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(player.blockInteractionRange()));
        var cells = new ArrayList<BlockPos>();
        BlockGetter.traverseBlocks(
                eye,
                end,
                cells,
                (line, pos) -> {
                    line.add(pos.immutable());
                    return null;
                },
                line -> null);
        int first = cells.indexOf(origin);
        if (first < 0) return true;
        for (int i = first + 1; i < cells.size(); i++) {
            BlockPos pos = cells.get(i);
            if (!canContinue(player, tool, InteractionHand.MAIN_HAND, pos)) break;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getBlock() instanceof LiquidBlock) continue;
            if (state.getDestroySpeed(level, pos) < 0.0F || !destroy.apply(pos) || level.getBlockState(pos) == state)
                break;
            // 首格已有客户端预测。后续各格仅在服务端破坏，原版广播会排除操作者。
            player.connection.send(new ClientboundLevelEventPacket(
                    LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state), false));
        }
        return true;
    }

    private static boolean canContinue(Player player, ItemStack tool, InteractionHand hand, BlockPos pos) {
        Level level = player.level();
        return !tool.isEmpty()
                && player.getItemInHand(hand) == tool
                && player.canInteractWithBlock(pos, 0.0D)
                && level.isLoaded(pos)
                && level.mayInteract(player, pos);
    }

    public static InteractionResult use(UseOnContext context, Function<UseOnContext, InteractionResult> apply) {
        ItemStack tool = context.getItemInHand();
        TowerRune rune = rune(tool);
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        if (rune == TowerRune.EXPERIMENT_069) {
            return Experiment069Field.withoutNeighborUpdates(level, origin, () -> apply.apply(context));
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)
                || (rune != TowerRune.REAPPEARING_BLOCK && rune != TowerRune.GHAST_TRAP)) {
            return apply.apply(context);
        }
        if (rune == TowerRune.GHAST_TRAP && !player.canInteractWithBlock(origin, 0)) return InteractionResult.FAIL;
        BlockState before = level.getBlockState(origin);
        InteractionResult result = apply.apply(context);
        if (!result.consumesAction() || level.getBlockState(origin) == before) return result;
        if (rune == TowerRune.GHAST_TRAP) {
            pullAtBlock(player, origin, true);
        } else if (tool.getItem() instanceof AxeItem && before.hasProperty(RotatedPillarBlock.AXIS)) {
            Direction direction = Direction.fromAxisAndDirection(
                    before.getValue(RotatedPillarBlock.AXIS), Direction.AxisDirection.POSITIVE);
            continueUse(player, context, direction, ItemAbilities.AXE_STRIP, apply);
            continueUse(player, context, direction.getOpposite(), ItemAbilities.AXE_STRIP, apply);
        } else if (tool.getItem() instanceof HoeItem) {
            continueUse(player, context, player.getDirection(), ItemAbilities.HOE_TILL, apply);
        } else if (tool.getItem() instanceof ShovelItem
                && before.getToolModifiedState(context, ItemAbilities.SHOVEL_FLATTEN, true) != null) {
            continueUse(player, context, player.getDirection(), ItemAbilities.SHOVEL_FLATTEN, apply);
        }
        return result;
    }

    private static void continueUse(
            ServerPlayer player,
            UseOnContext context,
            Direction direction,
            ItemAbility ability,
            Function<UseOnContext, InteractionResult> apply) {
        InteractionHand hand = context.getHand();
        BlockPos origin = context.getClickedPos();
        BlockPos pos = origin.relative(direction);
        while (canContinue(player, context.getItemInHand(), hand, pos)) {
            BlockState state = player.level().getBlockState(pos);
            if (ability == ItemAbilities.AXE_STRIP
                    && (!state.hasProperty(RotatedPillarBlock.AXIS)
                            || state.getValue(RotatedPillarBlock.AXIS) != direction.getAxis())) break;
            Vec3 location = context.getClickLocation().add(Vec3.atLowerCornerOf(pos.subtract(origin)));
            BlockHitResult hit = new BlockHitResult(location, context.getClickedFace(), pos, context.isInside());
            UseOnContext next = new UseOnContext(player, hand, hit);
            if (state.getToolModifiedState(next, ability, true) == null) break;
            var event = CommonHooks.onRightClickBlock(player, hand, pos, hit);
            if (event.isCanceled()
                    || event.getUseItem().isFalse()
                    || !apply.apply(next).consumesAction()
                    || player.level().getBlockState(pos) == state) break;
            // 原版已向旁人播放音效，仅为操作者补发该格的工具音。
            var sound = ability == ItemAbilities.AXE_STRIP
                    ? SoundEvents.AXE_STRIP
                    : ability == ItemAbilities.HOE_TILL ? SoundEvents.HOE_TILL : SoundEvents.SHOVEL_FLATTEN;
            player.connection.send(new ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                    SoundSource.BLOCKS,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    1.0F,
                    1.0F,
                    player.getRandom().nextLong()));
            pos = pos.relative(direction);
        }
    }
}
