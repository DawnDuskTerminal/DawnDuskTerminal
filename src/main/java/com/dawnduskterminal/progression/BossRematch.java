package com.dawnduskterminal.progression;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;
import twilightforest.entity.EnforcedHomePoint;
import twilightforest.entity.boss.Hydra;
import twilightforest.entity.boss.SnowQueen;
import twilightforest.entity.boss.UrGhast;
import twilightforest.util.entities.EntityUtil;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 暮色森林三只首领的再挑战。
 *
 * <p>首领死亡后记录其死亡宝箱的位置与一分钟的截止刻。计时到期后，若宝箱仍在原位、
 * 箱中恰好只剩一个对应的本模组首领战利品并且附近有存活玩家，则消耗该战利品并在宝箱上方复活首领。
 */
public final class BossRematch {
    /** 首领死亡到可以复活之间的等待刻数，一分钟。 */
    public static final int REVIVE_DELAY_TICKS = 1200;

    /** 判定附近有玩家所用的半径。 */
    public static final double NEARBY_PLAYER_RADIUS = 32.0D;

    private static final String DATA_NAME = "dawnduskterminal_boss_rematches";

    /** 复活检查时寻找同种首领的范围。 */
    private static final double EXISTING_BOSS_RADIUS = 64.0D;

    private static final SavedData.Factory<Rematches> FACTORY =
            new SavedData.Factory<>(Rematches::new, Rematches::load, null);

    private BossRematch() {}

    /** 首领死亡时记录复活计时，宝箱位置取暮色森林放置死亡容器的那一格。 */
    public static void onBossKilled(ServerLevel level, LivingEntity dead) {
        if (!(dead instanceof Mob mob)) {
            return;
        }
        BossKind kind = BossKind.of(BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()));
        if (kind == null) {
            return;
        }
        BlockPos chestPos = chestLocation(kind, mob);
        if (chestPos == null) {
            return;
        }
        schedule(level, kind, chestPos, level.getGameTime() + REVIVE_DELAY_TICKS);
    }

    /** 登记一条复活记录，截止刻与所在维度的游戏刻对应。 */
    public static void schedule(ServerLevel level, BossKind kind, BlockPos chestPos, long dueTick) {
        Rematches.get(level).schedule(level.dimension().location(), kind, chestPos, dueTick);
    }

    /** 服务端每刻检查所有尚未完成的复活记录。 */
    public static void tick(MinecraftServer server) {
        Rematches data = server.overworld().getDataStorage().get(FACTORY, DATA_NAME);
        if (data != null) {
            data.tick(server);
        }
    }

    /**
     * 检查宝箱与附近玩家是否符合条件，符合时消耗一个战利品并复活首领。
     *
     * @param nearbyPlayer 附近是否已有存活玩家，由调用方按 {@link #NEARBY_PLAYER_RADIUS} 判定
     * @return 确实复活了首领时返回 {@code true}
     */
    public static boolean tryRevive(ServerLevel level, BossKind kind, BlockPos chestPos, boolean nearbyPlayer) {
        if (!nearbyPlayer || !level.isLoaded(chestPos)) {
            return false;
        }
        BlockState state = level.getBlockState(chestPos);
        if (!state.is(kind.chestBlock()) || !(level.getBlockEntity(chestPos) instanceof Container container)) {
            return false;
        }
        if (!containsOnlySingleTrophy(container, kind) || hasLivingBoss(level, kind, chestPos)) {
            return false;
        }

        BlockPos spawnPos = chestPos.above();
        EntityType<?> type = kind.entityType();
        if (!(type.create(level) instanceof Mob boss)) {
            return false;
        }
        boss.moveTo(
                spawnPos.getX() + 0.5D,
                spawnPos.getY(),
                spawnPos.getZ() + 0.5D,
                level.getRandom().nextFloat() * 360.0F,
                0.0F);
        EventHooks.finalizeMobSpawn(boss, level, level.getCurrentDifficultyAt(spawnPos), MobSpawnType.SPAWNER, null);
        if (boss instanceof EnforcedHomePoint home) {
            home.setRestrictionPoint(GlobalPos.of(level.dimension(), spawnPos));
        }
        if (!level.addFreshEntity(boss)) {
            return false;
        }

        consumeOneTrophy(container, kind);
        container.setChanged();
        return true;
    }

    private static BlockPos chestLocation(BossKind kind, Mob mob) {
        return switch (kind) {
            case HYDRA -> mob instanceof Hydra hydra ? EntityUtil.bossChestLocation(hydra) : null;
            case UR_GHAST -> mob instanceof UrGhast ghast ? EntityUtil.bossChestLocation(ghast) : null;
            case SNOW_QUEEN -> mob instanceof SnowQueen queen ? EntityUtil.bossChestLocation(queen) : null;
        };
    }

    /** 整个箱子只放着一个对应的战利品，其他任何物品都使再挑战不成立。 */
    private static boolean containsOnlySingleTrophy(Container container, BossKind kind) {
        boolean found = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (!stack.is(kind.trophy()) || stack.getCount() != 1 || found) {
                return false;
            }
            found = true;
        }
        return found;
    }

    private static void consumeOneTrophy(Container container, BossKind kind) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.is(kind.trophy())) {
                continue;
            }
            stack.shrink(1);
            container.setItem(slot, stack);
            return;
        }
    }

    private static boolean hasLivingBoss(ServerLevel level, BossKind kind, BlockPos chestPos) {
        AABB area = new AABB(chestPos).inflate(EXISTING_BOSS_RADIUS);
        return !level.getEntitiesOfClass(Mob.class, area, mob -> mob.isAlive() && mob.getType() == kind.entityType())
                .isEmpty();
    }

    /** 主世界数据存储中的待复活记录。 */
    private static final class Rematches extends SavedData {
        private final Map<Key, Long> pending = new LinkedHashMap<>();

        private static Rematches get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
        }

        void schedule(ResourceLocation dimension, BossKind kind, BlockPos chestPos, long dueTick) {
            pending.put(new Key(dimension, kind, chestPos.immutable()), dueTick);
            setDirty();
        }

        void tick(MinecraftServer server) {
            boolean changed = false;
            Iterator<Map.Entry<Key, Long>> iterator = pending.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<Key, Long> entry = iterator.next();
                Key key = entry.getKey();
                ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, key.dimension()));
                if (level == null) {
                    iterator.remove();
                    changed = true;
                    continue;
                }
                if (level.getGameTime() < entry.getValue() || !level.isLoaded(key.chestPos())) {
                    continue;
                }
                BlockPos chestPos = locateChest(level, key.kind(), key.chestPos());
                if (chestPos == null || !(level.getBlockEntity(chestPos) instanceof Container)) {
                    iterator.remove();
                    changed = true;
                    continue;
                }
                boolean nearbyPlayer = level.hasNearbyAlivePlayer(
                        chestPos.getX() + 0.5D, chestPos.getY() + 0.5D, chestPos.getZ() + 0.5D, NEARBY_PLAYER_RADIUS);
                if (tryRevive(level, key.kind(), chestPos, nearbyPlayer)) {
                    iterator.remove();
                    changed = true;
                }
            }
            if (changed) {
                setDirty();
            }
        }

        /**
         * 死亡容器在预定格被占用时会被暮色森林逐格向上挪，这里沿同一列找回最终落点。
         *
         * @return 找不到对应容器方块时返回 {@code null}
         */
        private static BlockPos locateChest(ServerLevel level, BossKind kind, BlockPos expected) {
            for (int y = expected.getY(); y < level.getMaxBuildHeight(); y++) {
                BlockPos candidate = new BlockPos(expected.getX(), y, expected.getZ());
                if (level.getBlockState(candidate).is(kind.chestBlock())) {
                    return candidate;
                }
            }
            return null;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Map.Entry<Key, Long> entry : pending.entrySet()) {
                CompoundTag record = new CompoundTag();
                record.putString("Dimension", entry.getKey().dimension().toString());
                record.putString("Boss", entry.getKey().kind().name());
                record.putLong("Chest", entry.getKey().chestPos().asLong());
                record.putLong("Due", entry.getValue());
                list.add(record);
            }
            tag.put("Rematches", list);
            return tag;
        }

        private static Rematches load(CompoundTag tag, HolderLookup.Provider registries) {
            Rematches data = new Rematches();
            for (Tag element : tag.getList("Rematches", Tag.TAG_COMPOUND)) {
                CompoundTag record = (CompoundTag) element;
                BossKind kind;
                try {
                    kind = BossKind.valueOf(record.getString("Boss"));
                } catch (IllegalArgumentException ignored) {
                    continue;
                }
                ResourceLocation dimension = ResourceLocation.tryParse(record.getString("Dimension"));
                if (dimension == null) {
                    continue;
                }
                data.pending.put(new Key(dimension, kind, BlockPos.of(record.getLong("Chest"))), record.getLong("Due"));
            }
            return data;
        }
    }

    private record Key(ResourceLocation dimension, BossKind kind, BlockPos chestPos) {
        Key {
            chestPos = chestPos.immutable();
        }
    }
}
