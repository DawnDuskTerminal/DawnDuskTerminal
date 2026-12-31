package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.WroughtIronGlassBlock;
import com.dawnduskterminal.modules.terrain.block.WroughtIronGlassPaneBlock;
import com.dawnduskterminal.modules.terrain.block.WroughtIronGlassTrapdoorBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的锻铁玻璃与它的活板门
 *
 * <p>玻璃的竖直连接纹理由 {@code WroughtIronGlassModel} 在客户端画，方块本身不存连接状态；
 * 同种方块之间的内部面由 {@code HalfTransparentBlock} 的 {@code skipRendering} 剔掉，柱子只留最外一圈。
 */
public final class WroughtIronGlass {

    // 是一种玻璃，所以方块类直接用原版玻璃那一支（TransparentBlock：视觉形状为空、天光直穿、
    // 亮度按满亮给），属性逐条照抄原版 Blocks.GLASS 的注册参数——0.3 硬度、GLASS 音效、HAT 乐器，
    // 四条 never 分别关掉刷怪 红石导通 窒息 遮挡视线，noOcclusion 则是半透明整方块的硬要求
    // （会遮挡的方块会剔除邻居的面，没画出来的面就是一个洞）
    public static final DeferredBlock<TransparentBlock> WROUGHT_IRON_GLASS =
            BLOCKS.registerBlock("wrought_iron_glass", WroughtIronGlassBlock::new, glass());

    // 锻铁玻璃的活板门。状态与开合逻辑全走原版 TrapDoorBlock（facing/half/open/powered/waterlogged），
    // 方块组是 BlockSetType.IRON，所以空手点不开、只吃红石，开合声是铁那一档。
    // 纹理分两套：两块 16x16 的大面用整张九宫图（由 WroughtIronGlassModel 按竖直连接裁格），
    // 四条薄边用拆出来的单面图 block/wrought_iron_glass_single 最前几行像素，见
    // WroughtIronGlassTrapdoorBlock 的类注释
    public static final DeferredBlock<WroughtIronGlassTrapdoorBlock> WROUGHT_IRON_GLASS_TRAPDOOR =
            BLOCKS.registerBlock("wrought_iron_glass_trapdoor", WroughtIronGlassTrapdoorBlock::new, glass());

    /** 锻铁玻璃板，供自建建筑的华丽铁窗户板替换使用。 */
    public static final DeferredBlock<WroughtIronGlassPaneBlock> WROUGHT_IRON_GLASS_PANE =
            BLOCKS.registerBlock("wrought_iron_glass_pane", WroughtIronGlassPaneBlock::new, glass());

    public static final DeferredItem<BlockItem> WROUGHT_IRON_GLASS_ITEM =
            ITEMS.registerSimpleBlockItem(WROUGHT_IRON_GLASS);
    public static final DeferredItem<BlockItem> WROUGHT_IRON_GLASS_TRAPDOOR_ITEM =
            ITEMS.registerSimpleBlockItem(WROUGHT_IRON_GLASS_TRAPDOOR);
    public static final DeferredItem<BlockItem> WROUGHT_IRON_GLASS_PANE_ITEM =
            ITEMS.registerSimpleBlockItem(WROUGHT_IRON_GLASS_PANE);

    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.of()
                .instrument(NoteBlockInstrument.HAT)
                .strength(0.3F)
                .sound(SoundType.GLASS)
                .noOcclusion()
                .isValidSpawn(Blocks::never)
                // 原版玻璃这三条写的是 Blocks::never，但 3 参的那个 never 在 Blocks 里是 private，
                // 只有 4 参的刷怪版本是 public，所以红石导通 窒息 遮挡视线三条只能自己写 lambda
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false);
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private WroughtIronGlass() {}
}
