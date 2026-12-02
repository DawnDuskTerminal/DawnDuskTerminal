package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.ITEMS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.register;

import com.dawnduskterminal.modules.experiment.entity.Experiment011PlateEntity;
import com.dawnduskterminal.modules.experiment.item.Experiment011Item;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment011：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment011 {

    /** 这一件的注册名，物品与盘子都从它拼出来 */
    public static final String ID = "experiment_011";

    /**
     * 试验物品 011：那只盘子，右键在方块顶面摆下一张会展示东西的薄片
     *
     * <p>摆法与三条判定（只能向上、高度按脚下的碰撞箱、放不下就不放）在 {@link Experiment011Item}，
     * 盘子本身是 {@link com.dawnduskterminal.modules.experiment.entity.Experiment011PlateEntity}，外形与贴图在
     * {@code client/Experiment011PlateRenderer}
     */
    public static final DeferredItem<Experiment011Item> ITEM =
            ITEMS.register(ID, () -> new Experiment011Item(new Item.Properties()));

    /**
     * 试验物品 011 摆下来的那只盘子
     *
     * <p>尺寸就是外形：14 像素见方、1 像素厚（{@code 14/16 x 1/16 x 14/16}）。它是一张不会动、不走重力的
     * 薄片，位置在摆下来那一刻由 {@link Experiment011Item} 按脚下那块方块的碰撞箱定好，所以
     * {@code updateInterval} 给 20 就够：不动的东西只有「盘子上换了东西」这一件事要同步，
     * 而那一条走的是 {@code SynchedEntityData}，与位置包无关
     */
    public static final DeferredHolder<EntityType<?>, EntityType<Experiment011PlateEntity>> PLATE = register(
            ID + "_plate",
            EntityType.Builder.<Experiment011PlateEntity>of(Experiment011PlateEntity::new, MobCategory.MISC)
                    .sized(14.0F / 16.0F, 1.0F / 16.0F)
                    .clientTrackingRange(10)
                    .updateInterval(20));
    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment011() {}
}
