package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.register;

import com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import com.dawnduskterminal.modules.experiment.item.ExpowheelFleshbookItem;
import com.dawnduskterminal.modules.experiment.item.ExpowheelRingItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的血肉之书：物品形态与它打出的飞轮在这里注册，注册名与属性同屏。
 */
public final class ExpowheelFleshbook {

    /** 飞轮的注册名，书与飞轮都从它拼出来 */
    public static final String ID = "expowheel";

    public static final DeferredItem<ExpowheelRingItem> RING = ITEMS.register(ID + "_ring", ExpowheelRingItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<ExpowheelRingEntity>> ORBIT = register(
            ID + "_ring",
            EntityType.Builder.of(ExpowheelRingEntity::new, MobCategory.MISC)
                    .sized(1.5F, 0.4F)
                    .clientTrackingRange(4)
                    .updateInterval(1)
                    .noSave()
                    .noSummon());

    /**
     * 血肉之书：试验物品 057 的加强版，右键打出一片会自己找目标的飞轮
     *
     * <p>注册 ID 不带序号：它的图标是 {@code expowheel_fleshbook.png}，与 057 那种「试验物品NNN」的
     * 命名不是一个体系。行为全在 {@link ExpowheelFleshbookItem} 与
     * {@link com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity} 里；这里只给 64 点耐久，
     * 不再挂 {@code createAttributes()}——近战那一套整个摘掉了
     */
    public static final DeferredItem<ExpowheelFleshbookItem> ITEM = ITEMS.register(
            ID + "_fleshbook",
            () -> new ExpowheelFleshbookItem(new Item.Properties().durability(ExpowheelFleshbookItem.DURABILITY)));

    /**
     * 博览轮舞打出去的那片飞轮（试验物品 057 的加强版）
     *
     * <p>碰撞箱 2.0 x 0.5：几何的 {@code visible_bounds_width} 写的就是 4 格、最外圈 {@code ysmGlowIn}
     * 是 15 单位，摆出来是一片直径两格上下的薄轮子，所以箱子取「宽 2 格、厚半格」的扁盒，与模型的外轮廓
     * 对得上；0.8 见方的方盒比模型小一半，得等中心点擦到才算命中。updateInterval 1——它每 tick 都被
     * 索敌或制导拐一次，位置包慢一拍就会看出折线；跟踪范围沿用 057 的 4
     */
    public static final DeferredHolder<EntityType<?>, EntityType<ExpowheelEntity>> EXPOWHEEL = register(
            ID,
            EntityType.Builder.of(ExpowheelEntity::new, MobCategory.MISC)
                    .sized(2.0F, 0.5F)
                    .clientTrackingRange(4)
                    .updateInterval(1));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private ExpowheelFleshbook() {}
}
