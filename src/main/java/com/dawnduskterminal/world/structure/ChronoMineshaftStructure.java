package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.registry.StructureRegistry;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

import java.util.Optional;

/**
 * 晨昏线自己的废弃矿井
 *
 * <p>复制自 1.21.1 的 {@code MineshaftStructure}，不做拼图、不摆件模板，件由
 * {@link ChronoMineshaftPieces} 现场长出来。与原版的三处差别：
 * <ul>
 *   <li>木材套组由中心房间那一列的地表群系决定（{@link ChronoMineshaftWoods#atSurface}），原版只有
 *       {@code mineshaft_type} 那两个值</li>
 *   <li>整条矿井被压进 y {@link #BAND_MIN_Y} 到 {@link #BAND_MAX_Y}：设定里 y<0 是地下浮岛区，矿井不该
 *       顶到海平面。若无法同时容纳所有结构件与地板，则不生成该矿井。</li>
 *   <li>JSON 里没有 {@code mineshaft_type} 字段，一个结构 id 走遍全维度</li>
 *   <li>群系名单是整个调色板（{@code #dawnduskterminal:palette_biomes}），不是一张挑过的群系表：
 *       原版与这里的群系判定都取「结构起点那一格的群系」，而起点落在 y -62 到 -10，那一层是洞穴群系
 *       （滴水石洞、繁茂洞穴、深暗），拿它筛就等于让矿井由地下群系决定生不生。整张调色板进名单以后，
 *       这个判定对任何一格都成立，矿井只由 placement 决定（见 {@code data/dawnduskterminal/tags/}）</li>
 * </ul>
 *
 * <p>件的战利品表换成 {@code dawnduskterminal:chests/chrono_mineshaft}，见
 * {@link ChronoMineshaftPieces#LOOT}。
 */
public class ChronoMineshaftStructure extends Structure {
    public static final MapCodec<ChronoMineshaftStructure> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(settingsCodec(instance)).apply(instance, ChronoMineshaftStructure::new));

    /** 晨昏线的结构可写下界为 -63，结构件下方还须预留一层地板。 */
    public static final int BAND_MIN_Y = -62;

    public static final int BAND_MAX_Y = -10;

    public ChronoMineshaftStructure(Structure.StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        context.random().nextDouble();
        ChunkPos chunk = context.chunkPos();
        BlockPos origin =
                new BlockPos(chunk.getMiddleBlockX(), ChronoMineshaftPieces.MAGIC_START_Y, chunk.getMinBlockZ());
        StructurePiecesBuilder builder = new StructurePiecesBuilder();

        WorldgenRandom random = context.random();
        ChronoMineshaftWoods woods = ChronoMineshaftWoods.atSurface(context);
        ChronoMineshaftPieces.MineShaftRoom room =
                new ChronoMineshaftPieces.MineShaftRoom(0, random, chunk.getBlockX(2), chunk.getBlockZ(2), woods);
        builder.addPiece(room);
        room.addChildren(room, builder, random);

        var box = builder.getBoundingBox();
        int minY = Math.max(BAND_MIN_Y, context.heightAccessor().getMinBuildHeight() + 2);
        int slack = BAND_MAX_Y - minY + 1 - box.getYSpan();
        if (slack < 0) {
            return Optional.empty();
        }
        int delta = minY + random.nextInt(slack + 1) - box.minY();
        builder.offsetPiecesVertically(delta);
        return Optional.of(new Structure.GenerationStub(origin.offset(0, delta, 0), Either.right(builder)));
    }

    @Override
    public StructureType<?> type() {
        return StructureRegistry.MINESHAFT.get();
    }
}
