package com.dawnduskterminal.modules.creature.ghast.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.modules.creature.ghast.CarminiteFireball;
import com.dawnduskterminal.modules.creature.ghast.GhayelliupiterEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 生物模块的「恶果」 */
public final class Ghayelliupiter {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "ghayelliupiter";

    /**
     * 「恶果」。碰撞箱照几何里的 {@code Root_spin_M}：那个立方体是 24 单位见方，即 1.5x1.5x1.5 格，
     * 眼高取这个立方体的中心（模型 y=12 单位 = 0.75 格）
     *
     * <p>模型按 1:1 绘制，不做任何缩放（见 {@code GhayelliupiterRenderer}）；{@code fireImmune()}
     * 照抄原版恶魂 —— 这只生物自己就在喷火球，会烧伤反而奇怪
     */
    public static final DeferredHolder<EntityType<?>, EntityType<GhayelliupiterEntity>> MOTHER = entity(
            ID,
            EntityType.Builder.of(GhayelliupiterEntity::new, MobCategory.MONSTER)
                    .sized(8F, 7F)
                    .eyeHeight(3.5F)
                    .fireImmune()
                    .clientTrackingRange(10));

    /** 恶果的刷怪蛋：暗红果肉（{@code 0x5B1420}）与米白果皮（{@code 0xF0DCD2}） */
    public static final DeferredHolder<EntityType<?>, EntityType<CarminiteFireball>> FIREBALL = entity(
            ID + "_fireball",
            EntityType.Builder.<CarminiteFireball>of(CarminiteFireball::new, MobCategory.MISC)
                    .sized(1F, 1F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .updateInterval(1));

    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(MOTHER, 0x5B1420, 0xF0DCD2);

    /** 属性表：位置由 {@link com.dawnduskterminal.modules.creature.registry.CreatureRegistry} 按固定顺序调度 */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(MOTHER.get(), GhayelliupiterEntity.createAttributes().build());
    }

    /**
     * 自然生成的位置与判定
     *
     * <p>和原版恶魂一样落在「地表」上（{@code ON_GROUND} + 不含树叶的高度图），
     * 于是它出生在树冠间的空地或地面上，再自己飘起来；判定见 {@link GhayelliupiterEntity#checkGhayelliupiterSpawnRules}
     *
     * <p>{@code REPLACE} 只是给新注册的实体类型填表用的：这张表里原本没有 ghayelliupiter，
     * 事件实现会直接把这条判定放进去，不涉及别的模组
     */
    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                MOTHER.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GhayelliupiterEntity::checkGhayelliupiterSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Ghayelliupiter() {}
}
