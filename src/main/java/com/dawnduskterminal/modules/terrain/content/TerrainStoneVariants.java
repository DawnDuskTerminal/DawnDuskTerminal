package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 七种石材的台阶、楼梯与墙
 *
 * <p>涵盖 {@link TerrainStones} 中除榴辉岩、橙大理石以外的整块石材：苍穹石、赭石、绿片岩、
 * 切制绿片岩、暮光石、粉砂岩与紫苏岩。三方块注册名分别是本体的 id 加 {@code _slab}、{@code _stairs}、
 * {@code _wall}。
 *
 * <p>属性一律由本体复制（{@code ofFullCopy}），因为三者在本体之外只多两件事：墙要 {@code forceSolidOn}
 * 以免被当成可穿过的方块，楼梯要把本体的默认状态交给 {@link StairBlock} 用于形状判定。
 * 复制本体的前提是本体已注册，所以 {@code touch()} 必须在 {@code TerrainStones} 之后调用，
 * 见 {@code TerrainRegistry#register}。
 */
public final class TerrainStoneVariants {

    /** 一件石材的三件变体物品，顺序是台阶、楼梯、墙 */
    public record Family(DeferredItem<BlockItem> slab, DeferredItem<BlockItem> stairs, DeferredItem<BlockItem> wall) {}

    /**
     * 七种石材的变体物品，按本体的 id 索引
     *
     * <p>创造栏是一张手写的白名单，注册了却没写进去的方块在游戏里整个不出现：
     * 创造栏里没有，JEI 照创造栏取列表，同样没有，所以物品句柄要交出去，
     * 好让 {@code CreativeTabRegistry} 把三件变体摆在本体后面
     */
    public static final Map<String, Family> FAMILIES = new LinkedHashMap<>();

    static {
        registerFamily(TerrainStones.CANOPY_STONE);
        registerFamily(TerrainStones.OCHRE);
        registerFamily(TerrainStones.GREENSCHIST);
        registerFamily(TerrainStones.CUT_GREENSCHIST);
        registerFamily(TerrainStones.TWILIGHT_STONE);
        registerFamily(TerrainStones.SILTSTONE);
        registerFamily(TerrainStones.CHARNOCKITE);
    }

    /** 取一件石材的三件变体，{@code base} 是本体的注册名，例如 {@code canopy_stone} */
    public static Family of(String base) {
        Family family = FAMILIES.get(base);
        if (family == null) {
            throw new IllegalArgumentException("no stone variant family for base " + base);
        }
        return family;
    }

    /** 为一整块石材注册台阶、楼梯与墙，连同各自的物品 */
    private static void registerFamily(DeferredBlock<Block> base) {
        String id = base.getId().getPath();
        DeferredBlock<SlabBlock> slab =
                BLOCKS.register(id + "_slab", () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(base.get())));
        DeferredBlock<StairBlock> stairs = BLOCKS.register(
                id + "_stairs",
                () -> new StairBlock(base.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(base.get())));
        DeferredBlock<WallBlock> wall = BLOCKS.register(
                id + "_wall",
                () -> new WallBlock(
                        BlockBehaviour.Properties.ofFullCopy(base.get()).forceSolidOn()));
        FAMILIES.put(
                id,
                new Family(
                        ITEMS.registerSimpleBlockItem(slab),
                        ITEMS.registerSimpleBlockItem(stairs),
                        ITEMS.registerSimpleBlockItem(wall)));
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private TerrainStoneVariants() {}
}
