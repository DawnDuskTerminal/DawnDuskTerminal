package com.dawnduskterminal.world;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.LivingArmor;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFEntities;

/** 黑森林腹地按脚下方块划分地面与树冠两层，生成权重由群系数据决定。 */
public final class DarkForestSpawns {
    public static final ResourceKey<Biome> BIOME =
            ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("dark_forest"));

    private DarkForestSpawns() {}

    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        MobSpawnType spawnType = event.getSpawnType();
        if (spawnType != MobSpawnType.NATURAL && spawnType != MobSpawnType.CHUNK_GENERATION) {
            return;
        }
        Mob mob = event.getEntity();
        if (!event.getLevel().getBiome(mob.blockPosition()).is(BIOME)) {
            return;
        }
        if (!allowsOn(
                mob.getType(),
                event.getLevel().getBlockState(mob.blockPosition().below()))) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    public static boolean isCanopyMob(EntityType<?> type) {
        return type == TFEntities.CARMINITE_GHASTLING.get() || type == TFEntities.CARMINITE_GHASTGUARD.get();
    }

    public static boolean isCanopy(BlockState ground) {
        return ground.is(TFBlocks.DARK_LEAVES.get()) || ground.is(TFBlocks.HARDENED_DARK_LEAVES.get());
    }

    public static boolean allowsOn(EntityType<?> type, BlockState ground) {
        if (isCanopyMob(type)) {
            return isCanopy(ground);
        }
        if (type == LivingArmor.LIVING_ARMOR.get()
                || type == TFEntities.KING_SPIDER.get()
                || type == TFEntities.PINCH_BEETLE.get()) {
            return ground.is(RosyGround.ROSY_GRASS.get()) || ground.is(RosyGround.ROSY_DIRT.get());
        }
        return true;
    }
}
