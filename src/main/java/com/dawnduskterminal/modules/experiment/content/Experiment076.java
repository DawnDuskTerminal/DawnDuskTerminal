package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment076Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment076BlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment076：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment076 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_076";

    /**
     * 试验物品 076：那个每个面每一刻都在换贴图的异常方块，外观整个在客户端
     * {@code client/Experiment076Renderer}，方块本身只挂一个空方块实体当落点
     *
     * <p>它是<b>光源方块</b>：15 级光，外壳在渲染器那一侧也一律按满亮画（{@link
     * com.dawnduskterminal.modules.experiment.client.Experiment076Cube} 里连光图都不吃），所以不管摆在洞里还是夜里，
     * 六个面都是亮的。这一条是它「发光」的全部来源，别把 {@code lightLevel} 删了
     *
     * <p>剩下的属性：黑这一档地图色、镐子能挖但 5 点硬度、爆炸抗性 1200（与黑曜石同档）、石头音效。
     * 挖掉掉自己，走 {@code data/dawnduskterminal/loot_table/blocks/experiment_076.json}
     */
    public static final DeferredBlock<Experiment076Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment076Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> 15));

    /** 试验物品 076：那个每个面每一刻都在换贴图的异常方块的物品形态，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /**
     * 试验物品 076 的方块实体：没有任何数据，只为让客户端的 {@code Experiment076Renderer} 有个落点。
     * 那个方块的外观每 tick 现算，见 {@link Experiment076BlockEntity}
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment076BlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(Experiment076BlockEntity::new, Experiment076.BLOCK.get())
                            .build(null));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment076() {}
}
