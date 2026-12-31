package com.dawnduskterminal.modules.terrain.ore.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.ScarletMolybdenumOre;
import com.dawnduskterminal.modules.terrain.ore.content.OverworldOres;
import com.dawnduskterminal.modules.terrain.ore.content.OwnOres;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/**
 * 地形模块的矿石注册表：方块与物品各一张表
 *
 * <p>前半是四块自有矿（赤钼矿、carid 矿、狄拉克矿与易矿），见 {@link OwnOres}；
 * 后半是主世界六种矿石的两档调色板副本，见 {@link OverworldOres}。
 *
 * <p>{@code DeferredRegister} 的条目在字段初始化时收集，所以两个内容类都必须被调用一次
 * {@code touch()} 才会注册。
 */
public final class ChronoOreRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);

    public static void register(IEventBus bus) {
        OwnOres.touch();
        OverworldOres.touch();
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    /** 空心矿山与模仿者共用全部以苍穹石为背景的矿石，排列顺序决定既有模仿者的外观。 */
    public static List<Supplier<? extends Block>> canopyStoneOres() {
        return List.of(
                OverworldOres.CANOPY_STONE_COPPER_ORE,
                OverworldOres.CANOPY_STONE_IRON_ORE,
                OverworldOres.CANOPY_STONE_GOLD_ORE,
                OverworldOres.CANOPY_STONE_REDSTONE_ORE,
                OverworldOres.CANOPY_STONE_LAPIS_ORE,
                OverworldOres.CANOPY_STONE_DIAMOND_ORE,
                ScarletMolybdenumOre.SCARLET_MOLYBDENUM_ORE,
                OwnOres.CARID_ORE,
                OwnOres.TRANSFORE_ORE);
    }

    /** 十二块主世界矿石的副本，顺序是「苍穹石一档六块，再紫苏岩一档六块」 */
    public static List<DeferredBlock<? extends Block>> overworldOres() {
        return OverworldOres.blocks();
    }

    /** {@link #overworldOres()} 对应的十二个方块物品，顺序相同 */
    public static List<DeferredItem<BlockItem>> overworldOreItems() {
        return OverworldOres.items();
    }

    private ChronoOreRegistry() {}
}
