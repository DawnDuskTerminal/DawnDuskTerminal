package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment114Block;
import com.dawnduskterminal.modules.experiment.item.Experiment114Item;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment114：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment114 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_114";

    /**
     * 试验物品 114 摆下来的那一块：整块照抄暮色森林的试验物品 115 方块
     *
     * <p>方块属性逐条照搬 115 的注册参数（{@code noLootTable}、{@code pushReaction(DESTROY)}、
     * {@code strength(0.5)}、{@code WOOL}），只有 {@code randomTicks()} 没跟：115 的随机刻只用于给
     * {@code regenerate} 那版补片，我们那版不补片而是收到红石信号响一声，所以没有随机刻要做的事
     */
    public static final DeferredBlock<Experiment114Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment114Block::new,
            BlockBehaviour.Properties.of()
                    .noLootTable()
                    .pushReaction(PushReaction.DESTROY)
                    .sound(SoundType.WOOL)
                    .strength(0.5F));

    /**
     * 试验物品 114：能吃能摆
     *
     * <p>食物数值就是一个 {@link Experiment114Item#FOOD_VALUE}：8 片 × 每片 4 点饥饿、2.4 点饱和度，
     * 即 32 点饥饿与 19.2 点饱和度（系数 0.3）；摆下来的那一块每片也是 4 点饥饿、2.4 点饱和度，
     * 所以吃一个 114、吃光一块摆着的 114、吃 8 个 115 是同一件事
     */
    public static final DeferredItem<Experiment114Item> ITEM = ITEMS.register(
            ID,
            () -> new Experiment114Item(
                    BLOCK.get(),
                    new Item.Properties()
                            .food(new FoodProperties.Builder()
                                    .nutrition(Experiment114Item.FOOD_VALUE.nutrition())
                                    .saturationModifier(Experiment114Item.FOOD_VALUE.saturationModifier())
                                    .build())));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment114() {}
}
