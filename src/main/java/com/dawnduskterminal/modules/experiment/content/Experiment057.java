package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.ITEMS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.register;

import com.dawnduskterminal.modules.experiment.entity.Experiment057BladeEntity;
import com.dawnduskterminal.modules.experiment.item.Experiment057Item;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment057：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment057 {

    /** 这一件的注册名，物品与飞刃都从它拼出来 */
    public static final String ID = "experiment_057";

    /**
     * 试验物品 057：8 点伤害、攻速 1.6 的刀，单击右键打出一片制导飞刃
     *
     * <p>面板值就写在 {@link Experiment057Item#ATTACK_DAMAGE} 与 {@link Experiment057Item#ATTACK_SPEED}，
     * 属性表由 {@link Experiment057Item#createAttributes()} 把面板值换算成修饰符（减掉玩家底数），
     * 这里不再出现与面板对不上的数字。64 点耐久，每发扣 1 点、冷却
     * {@value Experiment057Item#COOLDOWN_TICKS} tick；飞刃本体在
     * {@link com.dawnduskterminal.modules.experiment.entity.Experiment057BladeEntity}
     *
     * <p>可损坏的物品默认不可堆叠（{@code MAX_STACK_SIZE} 缺省是 1），这也正是原版
     * {@code Item#isEnchantable} 认的那一条；附魔值写在 {@link Experiment057Item} 里
     */
    public static final DeferredItem<Experiment057Item> ITEM = ITEMS.register(
            ID,
            () -> new Experiment057Item(new Item.Properties()
                    .durability(Experiment057Item.DURABILITY)
                    .attributes(Experiment057Item.createAttributes())));

    /**
     * 试验物品 057 打出去的那片飞刃
     *
     * <p>碰撞箱取 0.8x0.8：几何最宽处 24 单位 = 1.5 格，箱子比模型收一圈，免得贴墙时还没碰到就弹开。
     * updateInterval 1——它每 tick 都被制导拐向发射者的视线，位置包慢一拍就会看出折线
     */
    public static final DeferredHolder<EntityType<?>, EntityType<Experiment057BladeEntity>> BLADE = register(
            ID + "_blade",
            EntityType.Builder.<Experiment057BladeEntity>of(Experiment057BladeEntity::new, MobCategory.MISC)
                    .sized(0.8F, 0.8F)
                    .clientTrackingRange(4)
                    .updateInterval(1));
    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment057() {}
}
