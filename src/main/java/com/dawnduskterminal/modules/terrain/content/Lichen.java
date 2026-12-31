package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import com.dawnduskterminal.modules.terrain.block.CharnockiteLichenBlock;
import com.dawnduskterminal.modules.terrain.block.LichenSheetBlock;
import com.dawnduskterminal.modules.terrain.block.MimicBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GlowLichenBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的地衣与模仿者：紫苏岩皮、地衣片、天衣与模仿者
 *
 * <p>前三块都自带 4 级光照，方块类见 {@link CharnockiteLichenBlock} 与 {@link LichenSheetBlock}；
 * 模仿者见 {@link MimicBlock}。
 */
public final class Lichen {

    /** 紫苏岩上那层会自己掉落的皮，掉落与重新附着的行为见 {@link CharnockiteLichenBlock} */
    public static final DeferredBlock<CharnockiteLichenBlock> CHARNOCKITE_LICHEN = BLOCKS.registerBlock(
            "charnockite_lichen",
            CharnockiteLichenBlock::new,
            TerrainProperties.stone(MapColor.DEEPSLATE, 5.0F, SoundType.DEEPSLATE)
                    .lightLevel(state -> 4));

    public static final DeferredBlock<LichenSheetBlock> LICHEN_SHEET = BLOCKS.registerBlock(
            "lichen_sheet",
            LichenSheetBlock::new,
            TerrainProperties.copied(Blocks.GLOW_LICHEN).lightLevel(GlowLichenBlock.emission(4)));

    // 天衣：地衣片的天空版本。除贴图以外与地衣片完全相同——同一个方块类、同一套多面附着与蔓延、
    // 同样自带光照 4，所以它沿用原版发光地衣的配置特征类型，只挂在天门群系（floatrees）
    public static final DeferredBlock<LichenSheetBlock> SKY_LICHEN = BLOCKS.registerBlock(
            "sky_lichen",
            LichenSheetBlock::new,
            TerrainProperties.copied(Blocks.GLOW_LICHEN).lightLevel(GlowLichenBlock.emission(4)));

    public static final DeferredBlock<MimicBlock> MIMIC = BLOCKS.registerBlock(
            "mimic",
            MimicBlock::new,
            TerrainProperties.copied(Blocks.GLOW_LICHEN)
                    .lightLevel(state -> 0)
                    .strength(2.5F)
                    .sound(SoundType.STONE)
                    .noLootTable());

    public static final DeferredItem<BlockItem> CHARNOCKITE_LICHEN_ITEM =
            ITEMS.registerSimpleBlockItem(CHARNOCKITE_LICHEN);
    public static final DeferredItem<BlockItem> LICHEN_SHEET_ITEM = ITEMS.registerSimpleBlockItem(LICHEN_SHEET);
    public static final DeferredItem<BlockItem> SKY_LICHEN_ITEM = ITEMS.registerSimpleBlockItem(SKY_LICHEN);
    public static final DeferredItem<BlockItem> MIMIC_ITEM = ITEMS.registerSimpleBlockItem(MIMIC);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Lichen() {}
}
