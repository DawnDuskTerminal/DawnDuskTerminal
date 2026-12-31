package com.dawnduskterminal.modules.creature.ghast.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;

import com.dawnduskterminal.modules.creature.ghast.GhasbigailEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 生物模块的「恶果」 */
public final class Ghasbigail {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "ghasbigail";

    /**
     * 「恶果」。碰撞箱照几何里的 {@code Root_spin_M}：那个立方体是 24 单位见方，即 1.5x1.5x1.5 格，
     * 眼高取这个立方体的中心（模型 y=12 单位 = 0.75 格）
     *
     * <p>模型按 1:1 绘制，不做任何缩放（见 {@code GhasbigailRenderer}）；{@code fireImmune()}
     * 照抄原版恶魂 —— 这只生物自己就在喷火球，会烧伤反而奇怪
     */
    public static final DeferredHolder<EntityType<?>, EntityType<GhasbigailEntity>> DRONE = entity(
            ID,
            EntityType.Builder.of(GhasbigailEntity::new, MobCategory.MONSTER)
                    .sized(2.5F, 2.5F)
                    .eyeHeight(1.25F)
                    .fireImmune()
                    .clientTrackingRange(10));

    /** 恶果的刷怪蛋：暗红果肉（{@code 0x5B1420}）与米白果皮（{@code 0xF0DCD2}） */

    /** 属性表：位置由 {@link com.dawnduskterminal.modules.creature.registry.CreatureRegistry} 按固定顺序调度 */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(DRONE.get(), GhasbigailEntity.createAttributes().build());
    }

    /**
     * 自然生成的位置与判定
     *
     * <p>和原版恶魂一样落在「地表」上（{@code ON_GROUND} + 不含树叶的高度图），
     * 于是它出生在树冠间的空地或地面上，再自己飘起来；判定见 {@link GhasbigailEntity#checkGhasbigailSpawnRules}
     *
     * <p>{@code REPLACE} 只是给新注册的实体类型填表用的：这张表里原本没有 ghasbigail，
     * 事件实现会直接把这条判定放进去，不涉及别的模组
     */
    public static void touch() {}

    private Ghasbigail() {}
}
