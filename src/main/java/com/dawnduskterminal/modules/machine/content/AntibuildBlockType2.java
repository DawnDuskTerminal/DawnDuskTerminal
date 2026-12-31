package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 机器模块的反建方块二型：反建器二型的场里生出来的那一格，方块与物品形态在这里一并注册。
 */
public final class AntibuildBlockType2 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "antibuildblock_type2";

    /**
     * 反建方块二型：反建器二型的场里，被破坏掉的那一格换成它
     *
     * <p>方块属性照抄暮色森林的 {@code twilightforest:antibuilt_block}：{@code noLootTable}（挖掉什么都不掉）、
     * {@code noOcclusion}（贴图带透明，邻面要照画）、{@code pushReaction(BLOCK)}、{@code WOOD} 音效、
     * 0.3 点硬度 2000 点抗性。与那一块不同的一点：它有物品形态，主栏目里能直接拿到，
     * 挖掉仍然什么都不掉
     *
     * <p>贴图两层：{@code antibuildblock_type2} 与 {@code antibuildblock_type2_glow}，
     * 后者在模型里按 10 级光画，与暮色森林那一块的发光层同档
     */
    public static final DeferredBlock<Block> BLOCK = BLOCKS.registerSimpleBlock(
            ID,
            BlockBehaviour.Properties.of()
                    .noLootTable()
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.WOOD)
                    .strength(0.3F, 2000.0F));

    /**
     * 反建方块二型：反建器二型的场里生出来的那一块的物品形态，放下来就是 {@link #BLOCK}
     *
     * <p>暮色森林的 {@code antibuilt_block} 没有物品形态，这一块有：主栏目里直接拿得到，
     * 不必为了摆一块去场里炸出来。挖掉仍然什么都不掉
     */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private AntibuildBlockType2() {}
}
