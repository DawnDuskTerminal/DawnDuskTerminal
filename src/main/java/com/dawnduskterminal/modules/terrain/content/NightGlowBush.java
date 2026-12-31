package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import com.dawnduskterminal.modules.terrain.block.NightGlowBushBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的夜光灌木：贴图是枯死的灌木调成仙灵石竹的配色，光照 7、满亮度渲染
 */
public final class NightGlowBush {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "night_glow_bush";

    public static final DeferredBlock<NightGlowBushBlock> NIGHT_GLOW_BUSH =
            BLOCKS.registerBlock(ID, NightGlowBushBlock::new, nightGlowBush());

    public static final DeferredItem<BlockItem> NIGHT_GLOW_BUSH_ITEM = ITEMS.registerSimpleBlockItem(NIGHT_GLOW_BUSH);

    /**
     * 夜光灌木栽进花盆里的样子
     *
     * <p>原版 {@code FlowerPotBlock} 构造时把自己连同被栽的方块一起登记进那张私有静态表，
     * 因此这里注册原版的 {@link FlowerPotBlock}，被栽的方块是 {@link #NIGHT_GLOW_BUSH}。
     * 模型是静态的，不挂方块实体；敲下来掉「空花盆 + 夜光灌木」，没有物品形态
     */
    public static final DeferredBlock<FlowerPotBlock> POTTED = BLOCKS.registerBlock(
            "potted_" + ID,
            properties -> new FlowerPotBlock(NIGHT_GLOW_BUSH.get(), properties),
            TerrainProperties.pottedFlower());

    // 原版 Blocks.DEAD_BUSH 的属性：可被替换、无碰撞、一碰即碎、草类音效、随机 XZ 偏移；
    // 这里再加上光照 7 与满亮度渲染
    private static BlockBehaviour.Properties nightGlowBush() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .replaceable()
                .noCollission()
                .instabreak()
                .sound(SoundType.GRASS)
                .lightLevel(state -> NightGlowBushBlock.LIGHT)
                .emissiveRendering((state, level, pos) -> true)
                .offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.DESTROY);
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private NightGlowBush() {}
}
