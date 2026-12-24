package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 恶果的尸体：与 {@link RangerCorpse} 同一套实体类，体型由 {@link RagdollSkeleton#GHAST_FRUITY} 决定。
 *
 * <p>构造时的尺寸只影响注册阶段的占位包围盒；实际包围盒按当前姿态加 0.3 格余量生成，见
 * {@code RagdollCorpseEntity#makeBoundingBox}。持块变体与点燃状态由同步帧的 appearance 表示。
 */
public final class GhastFruityCorpse {
    public static final String ID = "ghast_fruity_corpse";
    public static final DeferredHolder<EntityType<?>, EntityType<RagdollCorpseEntity>> TYPE = entity(
            ID,
            EntityType.Builder.<RagdollCorpseEntity>of(
                            (type, level) -> RagdollCorpseEntity.create(type, level, RagdollSkeleton.GHAST_FRUITY),
                            MobCategory.MISC)
                    .sized(1.5F, 1.5F)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(10)
                    .updateInterval(2));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private GhastFruityCorpse() {}
}
