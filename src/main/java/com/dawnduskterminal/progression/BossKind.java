package com.dawnduskterminal.progression;

import com.dawnduskterminal.modules.trophy.content.Trophies;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFEntities;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * 本模组进度要认的三个暮色森林 boss
 *
 * <p>实体类型直接指向 {@code TFEntities} 的注册项，注册名由注册表反查：
 * 暮色森林改 ID 或改注册顺序时这里跟着变，不用手工同步字符串
 */
public enum BossKind {
    HYDRA(TFEntities.HYDRA::get, () -> Trophies.HYDRA_TROPHY.get(), () -> TFBlocks.MANGROVE_CHEST.get()),
    UR_GHAST(TFEntities.UR_GHAST::get, () -> Trophies.UR_GHAST_TROPHY.get(), () -> TFBlocks.DARK_CHEST.get()),
    SNOW_QUEEN(
            TFEntities.SNOW_QUEEN::get,
            () -> Trophies.SNOW_QUEEN_TROPHY.get(),
            () -> TFBlocks.TWILIGHT_OAK_CHEST.get());

    private final Supplier<EntityType<?>> entityType;
    private final Supplier<Item> trophy;
    private final Supplier<Block> chestBlock;

    BossKind(Supplier<EntityType<?>> entityType, Supplier<Item> trophy, Supplier<Block> chestBlock) {
        this.entityType = entityType;
        this.trophy = trophy;
        this.chestBlock = chestBlock;
    }

    public EntityType<?> entityType() {
        return this.entityType.get();
    }

    public Item trophy() {
        return this.trophy.get();
    }

    public Block chestBlock() {
        return this.chestBlock.get();
    }

    public ResourceLocation entityId() {
        return BuiltInRegistries.ENTITY_TYPE.getKey(this.entityType.get());
    }

    @Nullable
    public static BossKind of(ResourceLocation entityId) {
        for (BossKind kind : values()) {
            if (kind.entityId().equals(entityId)) {
                return kind;
            }
        }
        return null;
    }
}
