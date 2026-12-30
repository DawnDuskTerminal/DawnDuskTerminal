package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.block.entity.ArmorBarrierBlockEntity;
import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import twilightforest.block.BuilderBlock;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFSounds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 手持装备与靴子共用暮色森林的建造方块及其消失逻辑。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class TemporaryBuilder {
    // CarminiteBuilderBlockEntity 停工 60 刻后进入超时状态，4 刻后由 BuilderBlock 开始回收。
    private static final int BUILD_TIMEOUT = 60;
    public static final int ACTIVATION_DELAY = BUILD_TIMEOUT + 4;
    public static final int FADE_TICKS = 10;
    private static final String DATA_NAME = DawnDuskTerminal.MOD_ID + "_temporary_builder";
    private static final SavedData.Factory<Recovery> FACTORY = new SavedData.Factory<>(Recovery::new, Recovery::load);

    private TemporaryBuilder() {}

    @SubscribeEvent
    public static void use(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK) return;
        var player = event.getPlayer();
        var face = event.getFace();
        var gear = event.getItemStack();
        if (player == null
                || face == null
                || player.isShiftKeyDown()
                || gear.getItem() instanceof ExperimentArmorItem
                || UpgradeSlot.get(gear) != TowerRune.CARMINITE_BUILDER) return;
        var pos = event.getPos().relative(face);
        if (!canPlace(player, pos, face, gear)
                || !event.getLevel().isUnobstructed(builtBlock(), pos, CollisionContext.empty())) {
            event.cancelWithResult(ItemInteractionResult.FAIL);
            return;
        }
        if (!event.getLevel().isClientSide()) {
            if (!place(player, pos, face, gear)) {
                event.cancelWithResult(ItemInteractionResult.FAIL);
                return;
            }
            gear.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
        }
        event.cancelWithResult(
                ItemInteractionResult.sidedSuccess(event.getLevel().isClientSide()));
    }

    private static boolean canPlace(Player player, BlockPos pos, Direction face, ItemStack gear) {
        var level = player.level();
        return !player.isSpectator()
                && level.isLoaded(pos)
                && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(player, pos)
                && player.mayUseItemAt(pos, face, gear)
                && level.isEmptyBlock(pos);
    }

    private static BlockState builtBlock() {
        return TFBlocks.BUILT_BLOCK.get().defaultBlockState();
    }

    public static boolean place(Player player, BlockPos pos, Direction face, ItemStack gear) {
        var state = builtBlock();
        if (!(player.level() instanceof ServerLevel level)
                || !level.isUnobstructed(state, pos, CollisionContext.empty())
                || !place(player, pos, face, gear, state)) return false;
        level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME).add(pos, level.getGameTime());
        return true;
    }

    /** 二型屏障允许与所有者重叠。自动放置同样检查领地权限，并允许其他模组否决。 */
    public static boolean place(Player player, BlockPos pos, Direction face, ItemStack gear, BlockState state) {
        if (!(player.level() instanceof ServerLevel level) || !canPlace(player, pos, face, gear)) return false;
        var before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_KNOWN_SHAPE)) return false;
        // 建造事件和客户端收到新屏障时，所有者须已能自由通行。
        if (level.getBlockEntity(pos) instanceof ArmorBarrierBlockEntity barrier) barrier.setOwner(player);
        if (EventHooks.onBlockPlace(player, before, face)) {
            before.restore();
            return false;
        }
        level.sendBlockUpdated(pos, before.getState(), state, Block.UPDATE_CLIENTS);
        level.updateNeighborsAt(pos, state.getBlock());
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, state));
        level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME).playBuildSounds(level, player, pos);
        return true;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var recovery = level.getDataStorage().get(FACTORY, DATA_NAME);
        if (recovery != null) recovery.tick(level);
    }

    /** 装备没有常驻的建造器方块实体，按维度保存连续建造的方格，换维度或退出后仍可回收。 */
    private static final class Recovery extends SavedData {
        private final List<Chain> chains = new ArrayList<>();
        private final Map<UUID, BuildSound> building = new HashMap<>();

        private record BuildSound(BlockPos pos, long tick) {}

        /** 连续搭桥只启动一次。同一刻生成的整面屏障共用一声建造音。 */
        void playBuildSounds(ServerLevel level, Player player, BlockPos pos) {
            long now = level.getGameTime();
            var last = building.put(player.getUUID(), new BuildSound(pos.immutable(), now));
            if (last == null) {
                level.playSound(null, pos, TFSounds.BUILDER_ON.get(), SoundSource.BLOCKS, 0.3F, 0.6F);
            }
            if (last == null || last.tick() != now) {
                level.playSound(null, pos, TFSounds.BUILDER_CREATE.get(), SoundSource.BLOCKS, 0.75F, 1.2F);
            }
        }

        void add(BlockPos pos, long now) {
            Chain connected = null;
            var iterator = chains.iterator();
            while (iterator.hasNext()) {
                Chain chain = iterator.next();
                if (!chain.touches(pos)) continue;
                if (connected == null) {
                    connected = chain;
                } else {
                    connected.blocks.addAll(chain.blocks);
                    iterator.remove();
                }
            }
            if (connected == null) {
                connected = new Chain();
                chains.add(connected);
            }
            connected.blocks.add(pos.immutable());
            connected.next = now + ACTIVATION_DELAY;
            setDirty();
        }

        void tick(ServerLevel level) {
            long now = level.getGameTime();
            building.values().removeIf(last -> {
                if (now - last.tick() < BUILD_TIMEOUT) return false;
                if (level.isLoaded(last.pos())) {
                    level.playSound(null, last.pos(), TFSounds.BUILDER_OFF.get(), SoundSource.BLOCKS, 0.3F, 0.6F);
                }
                return true;
            });
            var iterator = chains.iterator();
            while (iterator.hasNext()) {
                Chain chain = iterator.next();
                if (chain.next > now) continue;
                int previous = chain.blocks.size();
                chain.activateNext(level);
                if (chain.blocks.isEmpty()) iterator.remove();
                if (previous != chain.blocks.size()) setDirty();
                chain.next = now + FADE_TICKS;
            }
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Chain chain : chains) {
                CompoundTag entry = new CompoundTag();
                entry.putLong("Next", chain.next);
                entry.putLongArray(
                        "Blocks",
                        chain.blocks.stream().mapToLong(BlockPos::asLong).toArray());
                list.add(entry);
            }
            tag.put("Chains", list);
            return tag;
        }

        private static Recovery load(CompoundTag tag, HolderLookup.Provider registries) {
            Recovery data = new Recovery();
            for (Tag value : tag.getList("Chains", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) value;
                Chain chain = new Chain();
                chain.next = entry.getLong("Next");
                for (long pos : entry.getLongArray("Blocks")) chain.blocks.add(BlockPos.of(pos));
                if (!chain.blocks.isEmpty()) data.chains.add(chain);
            }
            return data;
        }
    }

    private static final class Chain {
        final LinkedHashSet<BlockPos> blocks = new LinkedHashSet<>();
        long next;

        boolean touches(BlockPos pos) {
            if (blocks.contains(pos)) return true;
            for (Direction face : Direction.values()) {
                if (blocks.contains(pos.relative(face))) return true;
            }
            return false;
        }

        // 暮色森林负责点亮、音效、十刻后的消失及六向传播。逐格复查可在断桥或区块卸载后继续回收。
        void activateNext(ServerLevel level) {
            var iterator = blocks.iterator();
            while (iterator.hasNext()) {
                BlockPos pos = iterator.next();
                if (!level.isLoaded(pos) || !level.shouldTickBlocksAt(pos)) continue;
                iterator.remove();
                if (!level.getBlockState(pos).is(TFBlocks.BUILT_BLOCK.get())) continue;
                BuilderBlock.activateBuiltBlocks(level, pos);
                return;
            }
        }
    }
}
