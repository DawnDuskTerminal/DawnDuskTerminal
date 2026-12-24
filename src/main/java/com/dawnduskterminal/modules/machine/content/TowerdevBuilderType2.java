package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;

import com.dawnduskterminal.modules.machine.block.TowerdevBuilderType2Block;
import com.dawnduskterminal.modules.machine.block.entity.TowerdevBuilderType2BlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 机器模块的砷铅铁建造器二型：方块、物品形态与方块实体在这里一并注册。
 */
public final class TowerdevBuilderType2 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "towerdev_builder_type2";

    /**
     * 砷铅铁建造器二型：照暮色森林的 {@code twilightforest:carminite_builder} 做的那台的第二型，
     * 与那三条差别见 {@link TowerdevBuilderType2Block}
     *
     * <p>方块属性照抄暮色森林那一台的注册参数：{@code pushReaction(BLOCK)}、{@code mapColor(SAND)}、
     * {@code requiresCorrectToolForDrops}、{@code WOOD} 音效、10 点硬度 6 点抗性、通着电时 4 级光。
     * 进 {@code #minecraft:mineable/pickaxe}。那一台有战利品表（挖掉掉自己），这一台照办
     *
     * <p>贴图两层：{@code towerdev_builder_type2_on} 与 {@code towerdev_builder_type2_on_glow}，
     * 后者在模型里按满亮画；关机时换成一整套 {@code _off} 的那两张
     */
    public static final DeferredBlock<TowerdevBuilderType2Block> BLOCK = BLOCKS.registerBlock(
            ID,
            TowerdevBuilderType2Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .pushReaction(PushReaction.BLOCK)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.WOOD)
                    .strength(10.0F, 6.0F)
                    .lightLevel(state -> state.getValue(TowerdevBuilderType2Block.ACTIVE) ? 4 : 0));

    /**
     * 砷铅铁建造器二型：照暮色森林砷铅铁建造器做的那台机器的物品形态，放下来就是 {@link #BLOCK}
     *
     * <p>暮色森林那一台本来就有物品形态（{@code twilightforest:carminite_builder}），这一台照办
     */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 砷铅铁建造器二型的方块实体：建造进度（数到第几 tick、造到哪一格）都在它身上，见 {@link TowerdevBuilderType2BlockEntity} */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TowerdevBuilderType2BlockEntity>>
            BLOCK_ENTITY = BLOCK_ENTITIES.register(
                    BLOCK.getId().getPath(),
                    () -> BlockEntityType.Builder.of(TowerdevBuilderType2BlockEntity::new, BLOCK.get())
                            .build(null));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private TowerdevBuilderType2() {}
}
