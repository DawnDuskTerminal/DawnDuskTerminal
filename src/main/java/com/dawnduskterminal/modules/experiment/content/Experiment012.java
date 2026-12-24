package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment012Block;
import com.dawnduskterminal.modules.experiment.item.Experiment012Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment012：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment012 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_012";

    /**
     * 试验物品 012 摆下来的样子：一只杯子，一格最多三只、横着错开摆，行为在 {@link Experiment012Block}
     *
     * <p>属性照「能随手拿起来的小物件」那一档：{@code instabreak}（空手一下就掉）、{@code noOcclusion}
     * （4x6x4 的小模型不该把邻面挡掉）、{@code COLOR_GREEN} 地图色与 {@code STONE} 音效（贴图是海泡菜那种
     * 青绿色，撞起来像陶器）。掉自身走 {@code data/dawnduskterminal/loot_table/blocks/experiment_012.json}，
     * 那一份按 {@code cups} 掉 1~3 个
     */
    public static final DeferredBlock<Experiment012Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment012Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .noOcclusion()
                    .instabreak()
                    .sound(SoundType.STONE));

    /**
     * 试验物品 012：那只杯子的物品形态，放下来就是 {@link #BLOCK}
     *
     * <p>拿着它点已经摆下的杯子就是再叠一只，这条在 {@link com.dawnduskterminal.modules.experiment.block.Experiment012Block}
     * 的 {@code canBeReplaced} 与 {@code getStateForPlacement} 上，物品这边不用另写
     */
    public static final DeferredItem<BlockItem> ITEM =
            ITEMS.register(ID, () -> new Experiment012Item(BLOCK.get(), new Item.Properties()));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment012() {}
}
