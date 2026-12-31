package com.dawnduskterminal.modules.trophy.content;

import static com.dawnduskterminal.modules.trophy.registry.TrophyRegistry.register;

import com.dawnduskterminal.modules.trophy.entity.GhastPaintingEntity;
import com.dawnduskterminal.modules.trophy.registry.PaintingVariantRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 奖杯模块的恶魂画：一幅画一个实体类型，各自只认自己那一幅变体，见 {@link GhastPaintingEntity}
 *
 * <p>尺寸与 updateInterval 照抄原版画：画不会移动，{@code sized} 只是占位，
 * 真正的包围盒由 {@code Painting#calculateBoundingBox} 按变体在 JSON 里写的宽高算出来
 * （{@code data/dawnduskterminal/painting_variant/} 下的条目，从 1x2 到 6x4）；
 * updateInterval 拉到 {@link Integer#MAX_VALUE} 是原版的做法，非初始同步不发位置包
 */
public final class Paintings {

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_1 =
            painting(PaintingVariantRegistry.GHAST_1);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_2 =
            painting(PaintingVariantRegistry.GHAST_2);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_2_SUB =
            painting(PaintingVariantRegistry.GHAST_2_SUB);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_3 =
            painting(PaintingVariantRegistry.GHAST_3);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_4 =
            painting(PaintingVariantRegistry.GHAST_4);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_5 =
            painting(PaintingVariantRegistry.GHAST_5);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_6 =
            painting(PaintingVariantRegistry.GHAST_6);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_7 =
            painting(PaintingVariantRegistry.GHAST_7);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_8 =
            painting(PaintingVariantRegistry.GHAST_8);

    public static final DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> PAINTING_GHAST_9 =
            painting(PaintingVariantRegistry.GHAST_9);

    /**
     * 一幅画一个实体类型。注册名直接取变体名（{@code painting_ghast_1} 等），
     * 种类由 lambda 带进构造，实体与物品、变体三处的配对因此只有一处来源
     */
    private static DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>> painting(
            PaintingVariantRegistry.Kind kind) {
        String name = kind.variant().location().getPath();
        return register(
                name,
                EntityType.Builder.<GhastPaintingEntity>of(
                                (type, level) -> new GhastPaintingEntity(type, level, kind), MobCategory.MISC)
                        .sized(0.5F, 0.5F)
                        .clientTrackingRange(10)
                        .updateInterval(Integer.MAX_VALUE));
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Paintings() {}
}
