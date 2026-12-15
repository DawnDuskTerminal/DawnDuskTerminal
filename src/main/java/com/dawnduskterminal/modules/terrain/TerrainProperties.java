package com.dawnduskterminal.modules.terrain;

import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * 地形模块方块共用的属性构造：石材、原木、台面、树叶、树苗、草方块、泥土与雪层
 *
 * <p>这些方法从 {@code registry/ModTerrainBlocks} 迁入地形模块后，仅在该模块内直接使用。
 */
public final class TerrainProperties {

    /**
     * 原样复用某个原版方块的 {@link BlockBehaviour.Properties}，让晨昏线方块在维度里替换谁就像谁
     *
     * <p>注意 {@code ofFullCopy} 会连源方块的战利品表引用一起带过来。如果源方块构建时没调过
     * {@code noLootTable()} 或 {@code dropsLike(...)}，那个引用就是 {@code null}，副本会回退到本方块
     * 自己的 {@code data/dawnduskterminal/loot_table/blocks/<id>.json}，这个文件本模组随包提供
     */
    public static BlockBehaviour.Properties copied(BlockBehaviour source) {
        return BlockBehaviour.Properties.ofFullCopy(source);
    }

    /** 石头类方块的共同属性：全部用锡、爆炸抗性 9、石头音效，只有硬度与地图色不同 */
    public static BlockBehaviour.Properties stone(MapColor color, float hardness) {
        return stone(color, hardness, SoundType.STONE);
    }

    /** 同上，音效另给。深板岩那一套（紫苏岩）用 {@link SoundType#DEEPSLATE} */
    public static BlockBehaviour.Properties stone(MapColor color, float hardness, SoundType sound) {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .requiresCorrectToolForDrops()
                .strength(hardness, 9.0F)
                .sound(sound);
    }

    public static BlockBehaviour.Properties log(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2.0F).sound(SoundType.WOOD);
    }

    /** 台面的属性：跟原木一档，徒手可挖、吃斧更快 */
    public static BlockBehaviour.Properties countertop() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(2.0F)
                .sound(SoundType.WOOD);
    }

    public static BlockBehaviour.Properties leaves() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .strength(0.2F)
                .randomTicks()
                .sound(SoundType.GRASS)
                .noOcclusion()
                .ignitedByLava()
                .pushReaction(PushReaction.DESTROY);
    }

    public static BlockBehaviour.Properties sapling() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .noCollission()
                .randomTicks()
                .instabreak()
                .sound(SoundType.GRASS)
                .pushReaction(PushReaction.DESTROY);
    }

    /** 模组盆栽方的共同属性，照原版 {@code Blocks#flowerPot}：一碰即碎、不遮挡、活塞一推就毁 */
    public static BlockBehaviour.Properties pottedFlower() {
        return BlockBehaviour.Properties.of().instabreak().noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    // 原版 Blocks.GRASS_BLOCK 的属性，逐字照拄 1.21.1
    // 行为来自 SnowyDirtBlock（原版 PODZOL 用的那个类）：snowy 状态加放置/更新形状，不带原版
    // GrassBlock/SpreadingSnowyDirtBlock 那些写死逻辑（它会退化成 Blocks.DIRT 并传播
    // Blocks.GRASS_BLOCK）
    public static BlockBehaviour.Properties grassBlock() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.GRASS)
                .randomTicks()
                .strength(0.6F)
                .sound(SoundType.GRASS);
    }

    // 原版 Blocks.DIRT 的属性，逐字照拄 1.21.1
    public static BlockBehaviour.Properties dirt() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(0.5F)
                .sound(SoundType.GRAVEL);
    }

    // 原版 Blocks.SNOW（net.minecraft.world.level.block.SnowLayerBlock）的属性，逐字照拄 1.21.1
    public static BlockBehaviour.Properties snowLayer() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.SNOW)
                .replaceable()
                .forceSolidOff()
                .randomTicks()
                .strength(0.1F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.SNOW)
                .isViewBlocking((state, level, pos) -> state.getValue(SnowLayerBlock.LAYERS) >= 8)
                .pushReaction(PushReaction.DESTROY);
    }

    private TerrainProperties() {}
}
