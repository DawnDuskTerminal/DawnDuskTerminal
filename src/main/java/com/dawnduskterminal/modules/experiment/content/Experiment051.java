package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.ITEMS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.MENUS;

import com.dawnduskterminal.modules.experiment.block.Experiment051Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment051BlockEntity;
import com.dawnduskterminal.modules.experiment.inventory.Experiment051Menu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment051：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment051 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_051";

    /**
     * 试验物品 051：拆解台那台机器
     *
     * <p>方块属性逐条照版暮色森林的 {@code twilightforest:uncrafting_table} 的注册参数
     * （{@code ignitedByLava}、{@code mapColor(FIRE)}、{@code sound(WOOD)}、{@code strength(2.5)}），
     * 也一起进 {@code #minecraft:mineable/axe}。与拆解台的功能差别见
     * {@link com.dawnduskterminal.modules.experiment.block.entity.Experiment051BlockEntity} 的类注释
     *
     * <p>掉自身走 {@code data/dawnduskterminal/loot_table/blocks/experiment_051.json}；
     * 里面 11 格的内容物由方块自己的 {@code onRemove} 撒出来
     */
    public static final DeferredBlock<Experiment051Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment051Block::new,
            BlockBehaviour.Properties.of()
                    .ignitedByLava()
                    .mapColor(MapColor.FIRE)
                    .sound(SoundType.WOOD)
                    .strength(2.5F)
                    // 烧起来时发 13 级光，数字与原版熔炉的 litBlockEmission(13) 一致；
                    // 原版那个辅助方法写死了 BlockStateProperties.LIT，我们用的是 active，只能自己写一行
                    .lightLevel(state -> state.getValue(Experiment051Block.ACTIVE) ? 13 : 0));

    /** 试验物品 051：拆解台那台机器的物品形态，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM =
            ITEMS.register(ID, () -> ExperimentItemSupport.describedBlock(BLOCK.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment051BlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(Experiment051BlockEntity::new, Experiment051.BLOCK.get())
                            .build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<Experiment051Menu>> MENU =
            MENUS.register(ID, () -> IMenuTypeExtension.create(Experiment051Menu::fromNetwork));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment051() {}
}
