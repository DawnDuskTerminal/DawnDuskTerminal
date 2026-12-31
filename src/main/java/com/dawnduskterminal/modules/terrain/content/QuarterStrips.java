package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.QuarterStripBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 自建建筑迁移用的四分条
 *
 * <p>源材质与注册名分别指定，拆解台材质对应精致四分条。
 * 贴图按伪装半阶的裁切规则从对应材质整方块的上下边缘截取并固化到项目。
 */
public final class QuarterStrips {

    public static final Map<String, DeferredBlock<QuarterStripBlock>> BY_MATERIAL;

    static {
        Map<String, DeferredBlock<QuarterStripBlock>> map = new LinkedHashMap<>();
        map.put("dawnduskterminal:encased_towerbeam", register("towerbeam_quarter_strip"));
        map.put("minecraft:stripped_birch_wood", register("birch_quarter_strip"));
        map.put("twilightforest:canopy_log", register("canopy_quarter_strip"));
        map.put("twilightforest:uncrafting_table", register("refined_quarter_strip"));
        map.put("dawnduskterminal:blazing_block", register("blazing_quarter_strip"));
        BY_MATERIAL = Collections.unmodifiableMap(map);
    }

    private static DeferredBlock<QuarterStripBlock> register(String id) {
        DeferredBlock<QuarterStripBlock> block = BLOCKS.registerBlock(
                id,
                QuarterStripBlock::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.WOOD)
                        .strength(2.0F)
                        .sound(SoundType.WOOD)
                        .noOcclusion()
                        // 非整方块的碰撞体积小于原版“实心”判定阈值；不打开强固标记会被流动的水替换。
                        .forceSolidOn());
        ITEMS.registerSimpleBlockItem(id, block);
        return block;
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private QuarterStrips() {}
}
