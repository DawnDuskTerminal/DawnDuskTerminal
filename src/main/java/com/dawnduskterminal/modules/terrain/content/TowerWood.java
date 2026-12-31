package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.EncasedTowerBeamBanisterBlock;
import com.dawnduskterminal.modules.terrain.block.TowerWoodBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的暮色森林塔木系列：镶边、封装塔木梁、錾制塔木梁、警示塔木，以及塔木形状方块
 *
 * <p>前四块都是实心整方块；连接纹理的边框与图集由客户端模型绘制，方块状态仅记录装饰符文。
 * 后面的台阶、楼梯、墙、横栏杆与窗户使用项目里的封装塔木梁与塔木木板。
 * 硬度 3、爆炸抗性 9、徒手可挖，挂进 {@code mineable/axe} 以便用斧更快。
 */
public final class TowerWood {

    public static final DeferredBlock<Block> MOUNTED_TOWERWOOD =
            BLOCKS.registerBlock("mounted_towerwood", TowerWoodBlock::new, towerWood());
    public static final DeferredBlock<Block> ENCASED_TOWERBEAM =
            BLOCKS.registerBlock("encased_towerbeam", TowerWoodBlock::new, towerWood());
    public static final DeferredBlock<Block> CHISELED_TOWERBEAM =
            BLOCKS.registerBlock("chiseled_towerbeam", TowerWoodBlock::new, towerWood());
    public static final DeferredBlock<Block> WARNING_TOWERWOOD =
            BLOCKS.registerBlock("warning_towerwood", TowerWoodBlock::new, towerWood());

    public static final DeferredBlock<SlabBlock> TOWERWOOD_SLAB =
            BLOCKS.registerBlock("towerwood_slab", SlabBlock::new, towerWood());
    public static final DeferredBlock<WallBlock> TOWERWOOD_WALL =
            BLOCKS.registerBlock("towerwood_wall", WallBlock::new, towerWood());
    public static final DeferredBlock<SlabBlock> ENCASED_TOWERBEAM_SLAB =
            BLOCKS.registerBlock("encased_towerbeam_slab", SlabBlock::new, towerWood());
    public static final DeferredBlock<StairBlock> ENCASED_TOWERBEAM_STAIRS = BLOCKS.register(
            "encased_towerbeam_stairs", () -> new StairBlock(Blocks.OAK_PLANKS.defaultBlockState(), towerWood()));
    public static final DeferredBlock<WallBlock> ENCASED_TOWERBEAM_WALL =
            BLOCKS.registerBlock("encased_towerbeam_wall", WallBlock::new, towerWood());
    public static final DeferredBlock<EncasedTowerBeamBanisterBlock> ENCASED_TOWERBEAM_BANISTER =
            BLOCKS.registerBlock("encased_towerbeam_banister", EncasedTowerBeamBanisterBlock::new, towerWood());
    public static final DeferredBlock<TransparentBlock> TOWERWOOD_WINDOW =
            BLOCKS.registerBlock("towerwood_window", TransparentBlock::new, towerWindow());

    public static final DeferredItem<BlockItem> MOUNTED_TOWERWOOD_ITEM =
            ITEMS.registerSimpleBlockItem(MOUNTED_TOWERWOOD);
    public static final DeferredItem<BlockItem> ENCASED_TOWERBEAM_ITEM =
            ITEMS.registerSimpleBlockItem(ENCASED_TOWERBEAM);
    public static final DeferredItem<BlockItem> CHISELED_TOWERBEAM_ITEM =
            ITEMS.registerSimpleBlockItem(CHISELED_TOWERBEAM);
    public static final DeferredItem<BlockItem> WARNING_TOWERWOOD_ITEM =
            ITEMS.registerSimpleBlockItem(WARNING_TOWERWOOD);
    public static final DeferredItem<BlockItem> TOWERWOOD_SLAB_ITEM = ITEMS.registerSimpleBlockItem(TOWERWOOD_SLAB);
    public static final DeferredItem<BlockItem> TOWERWOOD_WALL_ITEM = ITEMS.registerSimpleBlockItem(TOWERWOOD_WALL);
    public static final DeferredItem<BlockItem> ENCASED_TOWERBEAM_SLAB_ITEM =
            ITEMS.registerSimpleBlockItem(ENCASED_TOWERBEAM_SLAB);
    public static final DeferredItem<BlockItem> ENCASED_TOWERBEAM_STAIRS_ITEM =
            ITEMS.registerSimpleBlockItem(ENCASED_TOWERBEAM_STAIRS);
    public static final DeferredItem<BlockItem> ENCASED_TOWERBEAM_WALL_ITEM =
            ITEMS.registerSimpleBlockItem(ENCASED_TOWERBEAM_WALL);
    public static final DeferredItem<BlockItem> ENCASED_TOWERBEAM_BANISTER_ITEM =
            ITEMS.registerSimpleBlockItem(ENCASED_TOWERBEAM_BANISTER);
    public static final DeferredItem<BlockItem> TOWERWOOD_WINDOW_ITEM = ITEMS.registerSimpleBlockItem(TOWERWOOD_WINDOW);

    private static BlockBehaviour.Properties towerWood() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(3.0F, 9.0F)
                .sound(SoundType.WOOD);
    }

    private static BlockBehaviour.Properties towerWindow() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(0.3F)
                .sound(SoundType.GLASS)
                .noOcclusion()
                .isValidSpawn(Blocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false);
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private TowerWood() {}
}
