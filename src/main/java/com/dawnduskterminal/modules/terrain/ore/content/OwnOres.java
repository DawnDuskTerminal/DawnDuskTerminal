package com.dawnduskterminal.modules.terrain.ore.content;

import static com.dawnduskterminal.modules.terrain.ore.registry.ChronoOreRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.ore.registry.ChronoOreRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.DiracOreBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的四块自有矿石：赤钼矿、carid 矿、狄拉克矿与易矿
 */
public final class OwnOres {

    public static final DeferredBlock<Block> DEEP_SCARLET = BLOCKS.registerSimpleBlock(
            "charnockite_scarlet_molybdenum_ore",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .requiresCorrectToolForDrops()
                    .strength(5F, 9.0F)
                    .sound(SoundType.DEEPSLATE));

    public static final DeferredBlock<Block> CARID_ORE = BLOCKS.registerSimpleBlock(
            "carid_ore",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .requiresCorrectToolForDrops()
                    .strength(3.0F, 9.0F)
                    .sound(SoundType.STONE));

    // 狄拉克矿只生成在深层石头里，贴图底色也是紫苏岩那种暗色，音效跟着紫苏岩走深板岩那一套
    public static final DeferredBlock<DiracOreBlock> DIRAC_ORE = BLOCKS.registerBlock(
            "dirac_ore",
            DiracOreBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .requiresCorrectToolForDrops()
                    .strength(6.0F, 9.0F)
                    .sound(SoundType.DEEPSLATE));

    public static final DeferredItem<BlockItem> DEEP_SCARLET_ITEM = ITEMS.registerSimpleBlockItem(DEEP_SCARLET);
    public static final DeferredItem<BlockItem> CARID_ORE_ITEM = ITEMS.registerSimpleBlockItem(CARID_ORE);
    public static final DeferredItem<BlockItem> DIRAC_ORE_ITEM = ITEMS.registerSimpleBlockItem(DIRAC_ORE);

    /**
     * 易矿：挖下来掉 {@code Materials.TRANSFORE}，烧成暮色森林的转换粉（{@code twilightforest:transformation_powder}）
     *
     * <p>只长在上层那一档宿主石里（{@code dawnduskterminal:stone_ore_replaceables}），
     * 高度带 y10~280、数量少，见 {@code data/dawnduskterminal/worldgen/placed_feature/ore_transfore.json}。
     * 属性照苍穹石这一档的矿石抄：硬度 2.5、爆炸抗性 9、普通石头音效、需要正确工具（铁镐）
     *
     * <p>它不是 {@code DropExperienceBlock}：掉落物是材料而不是方块本身，与原版粗矿那一类一样不给经验，
     * 战利品表在 {@code loot_table/blocks/transfore_ore.json}
     */
    public static final DeferredBlock<Block> TRANSFORE_ORE = BLOCKS.registerSimpleBlock(
            "transfore_ore",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(2.5F, 9.0F)
                    .sound(SoundType.STONE));

    public static final DeferredItem<BlockItem> TRANSFORE_ORE_ITEM = ITEMS.registerSimpleBlockItem(TRANSFORE_ORE);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private OwnOres() {}
}
