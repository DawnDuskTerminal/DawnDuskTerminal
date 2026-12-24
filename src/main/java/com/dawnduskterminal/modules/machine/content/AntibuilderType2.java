package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;

import com.dawnduskterminal.modules.machine.block.AntibuilderType2Block;
import com.dawnduskterminal.modules.machine.block.entity.AntibuilderType2BlockEntity;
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
 * 机器模块的反建器二型：方块、物品形态与方块实体在这里一并注册。
 */
public final class AntibuilderType2 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "antibuilder_type2";

    /**
     * 反建器二型：照暮色森林的 {@code twilightforest:antibuilder} 做的那台反建器的第二型，
     * 行为与那四条差别见 {@link AntibuilderType2Block}
     *
     * <p>方块属性照抄暮色森林那一台的注册参数：{@code noLootTable}（挖掉什么都不掉）、
     * {@code pushReaction(BLOCK)}、{@code mapColor(SAND)}、{@code requiresCorrectToolForDrops}、
     * {@code WOOD} 音效、10 点硬度 6 点抗性、开着时 10 级光（收到红石信号关机就熄灯）。
     * 进 {@code #minecraft:mineable/pickaxe}。
     * 那两条状态是这一台自己的东西：{@code RANGE}（场的半边长，1~8，右键可调）与 {@code POWERED}（红石关机）
     *
     * <p>贴图两层：{@code antibuilder_type2} 与 {@code antibuilder_type2_glow}，后者在模型里按满亮画；
     * 关机时换成不带发光层的 {@code block/antibuilder_type2_off}，看起来才是真的关了。
     * 它没有战利品表，与暮色森林那一台一样只能从创造栏或命令取得
     */
    public static final DeferredBlock<AntibuilderType2Block> BLOCK = BLOCKS.registerBlock(
            ID,
            AntibuilderType2Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .noLootTable()
                    .pushReaction(PushReaction.BLOCK)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.WOOD)
                    .strength(10.0F, 6.0F)
                    .lightLevel(state -> state.getValue(AntibuilderType2Block.POWERED) ? 0 : 10));

    /** 反建器二型：照暮色森林反建器做的那台机器的物品形态，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 反建器二型的方块实体：没有数据，只为在区块载入/卸载时登记与撤掉那张场的场心，见 {@link AntibuilderType2BlockEntity} */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AntibuilderType2BlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    BLOCK.getId().getPath(),
                    () -> BlockEntityType.Builder.of(AntibuilderType2BlockEntity::new, BLOCK.get())
                            .build(null));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private AntibuilderType2() {}
}
