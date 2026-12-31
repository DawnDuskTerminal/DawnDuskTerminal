package com.dawnduskterminal.modules.creature.ghast.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.modules.creature.ghast.TowerGhastEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 生物模块的「高塔恶魂」 */
public final class TowerGhast {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "tower_ghast";

    // 碰撞箱与玩家同尺寸（0.6 x 1.8，眼高 1.62）：模型本体比这大得多（头发 袖子伸出去，
    // 量出来约 3.6 x 3.8），拿模型外廓做碰撞箱会让它庞大得不好打，所以按感觉对齐玩家
    public static final DeferredHolder<EntityType<?>, EntityType<TowerGhastEntity>> TOWER_GHAST = entity(
            ID,
            EntityType.Builder.of(TowerGhastEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10)
                    .updateInterval(3));

    /**
     * 高塔恶魂的刷怪蛋：两个颜色就是 {@code template_spawn_egg} 的两层染色，底与斑点
     *
     * <p>走 NeoForge 的 {@link DeferredSpawnEggItem}：原版 {@code SpawnEggItem} 的构造器要一个现成的
     * {@code EntityType}，而物品注册跑在实体类型之前；这个子类收的是 {@code Supplier}，
     * 第一次真正取值（放生、刷怪箱、创造栏取色）时注册表已经就绪，同时它自己把发射器行为与
     * 两层染色的注册也接上了，不用另写客户端代码
     */
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(TOWER_GHAST, 0x4A3B5C, 0xD8C6A0);

    /** 属性表：位置由 {@link com.dawnduskterminal.modules.creature.registry.CreatureRegistry} 按固定顺序调度 */
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(TOWER_GHAST.get(), TowerGhastEntity.createAttributes().build());
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private TowerGhast() {}
}
