package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.ModCreatures.entity;
import static com.dawnduskterminal.modules.creature.registry.ModCreatures.spawnEgg;

import com.dawnduskterminal.modules.creature.entity.GhastEliteEntity;
import com.dawnduskterminal.modules.creature.entity.GhastEliteFireball;
import com.dawnduskterminal.modules.creature.entity.GhastEliteTear;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 生物模块的「大恶魂」及其泪滴与火球 */
public final class GhastElite {

    /** 这一只的注册名前缀，泪滴、火球与刷怪蛋都从它拼出来 */
    public static final String ID = "ghast_elite";

    /** 泪滴的碰撞箱为 0.8×0.8 格；远距离显示另由视觉消息负责。 */
    public static final DeferredHolder<EntityType<?>, EntityType<GhastEliteTear>> GHAST_ELITE_TEAR = entity(
            ID + "_tear",
            EntityType.Builder.<GhastEliteTear>of(GhastEliteTear::new, MobCategory.MISC)
                    .sized(0.8F, 0.8F)
                    .fireImmune()
                    .clientTrackingRange(4)
                    .updateInterval(1));

    /** 大恶魂的火球：不与其他弹体相撞，见 {@link GhastEliteFireball} */
    public static final DeferredHolder<EntityType<?>, EntityType<GhastEliteFireball>> GHAST_ELITE_FIREBALL = entity(
            ID + "_fireball",
            EntityType.Builder.<GhastEliteFireball>of(GhastEliteFireball::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(4)
                    .updateInterval(10));

    /**
     * 「大恶魂」
     *
     * <p>碰撞箱与恶魂相同，取几何中的主立方体 {@code thehead}：128 单位见方，即 8×8×8 格；
     * 眼高取该立方体的中心（模型 y=64 单位，即 4 格）。触手与腿位于碰撞箱之外，与恶果的裙摆同理，不参与判定。
     *
     * <p>模型按 1:1 绘制，不做缩放；{@code fireImmune()} 与原版恶魂一致。
     */
    public static final DeferredHolder<EntityType<?>, EntityType<GhastEliteEntity>> GHAST_ELITE = entity(
            ID,
            EntityType.Builder.of(GhastEliteEntity::new, MobCategory.MONSTER)
                    .sized(8.0F, 8.0F)
                    .eyeHeight(4.0F)
                    .fireImmune()
                    .clientTrackingRange(10));

    /** 大恶魂的刷怪蛋：暗红（{@code 0x4A0F18}）与灰白（{@code 0xC9C2BD}） */
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(GHAST_ELITE, 0x4A0F18, 0xC9C2BD);

    /** 属性表：位置由 {@link com.dawnduskterminal.modules.creature.registry.ModCreatures} 按固定顺序调度 */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(GHAST_ELITE.get(), GhastEliteEntity.createAttributes().build());
    }

    /** 自然生成的位置与判定，判定见 {@link GhastEliteEntity#checkGhastEliteSpawnRules} */
    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                GHAST_ELITE.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GhastEliteEntity::checkGhastEliteSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private GhastElite() {}
}
