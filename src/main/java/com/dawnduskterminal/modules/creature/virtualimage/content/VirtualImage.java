package com.dawnduskterminal.modules.creature.virtualimage.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.common.ModColors;
import com.dawnduskterminal.modules.creature.virtualimage.VirtualImageEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 生物模块的「虚像」 */
public final class VirtualImage {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "virtual_image";

    /**
     * 「虚像」。碰撞箱按玩家取 0.6 x 1.8、眼高 1.62：几何是一具玩家比例的人形骨架，
     * 渲染时整体缩到 0.9375，身高正好落在 1.8 格上下
     *
     * <p>类别取 {@code MONSTER}，落点判定与刷怪表因此走敌对生物那一套；
     * 「只站在霞草上」另由 {@link VirtualImageEntity#checkVirtualImageSpawnRules} 补上
     */
    public static final DeferredHolder<EntityType<?>, EntityType<VirtualImageEntity>> VIRTUAL_IMAGE = entity(
            ID,
            EntityType.Builder.of(VirtualImageEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10)
                    .updateInterval(3));

    /** 虚像的刷怪蛋：流体紫（{@code 0x7F159E}）与泪滴蓝白（{@code 0xC7E8F5}） */
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG =
            spawnEgg(VIRTUAL_IMAGE, ModColors.PORTAL_PURPLE, 0xC7E8F5);

    /** 属性表：位置由 {@link com.dawnduskterminal.modules.creature.registry.CreatureRegistry} 按固定顺序调度 */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(VIRTUAL_IMAGE.get(), VirtualImageEntity.createAttributes().build());
    }

    /**
     * 自然生成的位置与判定：同样落在不含树叶的地表上，另外要求脚下是霞草，
     * 见 {@link VirtualImageEntity#checkVirtualImageSpawnRules}
     */
    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                VIRTUAL_IMAGE.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                VirtualImageEntity::checkVirtualImageSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private VirtualImage() {}
}
