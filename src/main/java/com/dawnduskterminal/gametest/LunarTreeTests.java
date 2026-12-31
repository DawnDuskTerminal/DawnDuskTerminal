package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.LunarLog;
import com.dawnduskterminal.modules.terrain.world.LunarTree;
import com.dawnduskterminal.modules.terrain.world.LunarTreeRasterizer;
import com.dawnduskterminal.world.structure.LunarTreeStructure;
import com.dawnduskterminal.world.structure.StructureExclusions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class LunarTreeTests {
    @GameTest(template = "ddt_empty")
    public static void lunarTreeSurvivesReloadAndClipping(GameTestHelper helper) {
        helper.assertTrue(StructureExclusions.isAllowed(DawnDuskTerminal.id(LunarTreeStructure.ID)), "晨昏线必须允许生成月木巨树。");
        var level = helper.getLevel();
        var structure = level.registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .get(DawnDuskTerminal.id(LunarTreeStructure.ID));
        helper.assertTrue(
                structure instanceof LunarTreeStructure
                        && structure.biomes().size() == 1
                        && structure.biomes().get(0).is(DawnDuskTerminal.id("blue_desert")),
                "月木应仅在蓝色沙漠生成。");
        BlockPos base = helper.absolutePos(new BlockPos(7, 7, 7));
        var tree = LunarTree.grow(42, 7);
        var piece = new LunarTreeStructure.Piece(base, 42, 7, tree);
        var context = StructurePieceSerializationContext.fromLevel(level);
        var tag = piece.createTag(context);
        var loaded = new LunarTreeStructure.Piece(tag);
        helper.assertTrue(tag.equals(loaded.createTag(context)), "月木结构件的存档往返结果不一致。");
        var expected = new HashSet<BlockPos>();
        for (var segment : tree)
            LunarTreeRasterizer.draw(segment, (x, y, z, axis) -> expected.add(base.offset(x, y, z)));
        level.setBlock(base.below(), Blocks.BEDROCK.defaultBlockState(), 2);
        for (int side : new int[] {1, -1}) {
            var clip = BoundingBox.fromCorners(
                    base.offset(side > 0 ? 0 : -6, -6, -6), base.offset(side > 0 ? 6 : -1, 6, 6));
            var part = side > 0 ? loaded : piece;
            part.postProcess(
                    level,
                    level.structureManager(),
                    level.getChunkSource().getGenerator(),
                    level.random,
                    clip,
                    new ChunkPos(base),
                    base);
            if (side > 0) helper.assertFalse(level.getBlockState(base.west()).is(LunarLog.LOG.get()), "月木超出裁切范围。");
        }
        helper.assertTrue(LunarLog.LOG.get().defaultBlockState().getProperties().isEmpty(), "月木原木应当没有朝向属性。");
        helper.assertTrue(level.getBlockState(base).getLightEmission(level, base) == 7, "月木原木应提供 7 级方块光照。");
        helper.assertTrue(level.getBlockState(base).emissiveRendering(level, base), "月木原木必须按满亮度渲染。");
        for (var pos : BlockPos.betweenClosed(base.offset(-6, -6, -6), base.offset(6, 6, 6)))
            helper.assertTrue(
                    level.getBlockState(pos).is(LunarLog.LOG.get()) == expected.contains(pos), "月木分区生成结果与完整骨架不符。");
        helper.succeed();
    }
}
