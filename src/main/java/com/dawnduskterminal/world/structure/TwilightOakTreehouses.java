package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import twilightforest.world.components.structures.hollowtree.HollowTreePiece;
import twilightforest.world.components.structures.hollowtree.HollowTreeRoot;
import twilightforest.world.components.structures.hollowtree.HollowTreeTrunk;

import java.util.ArrayList;
import java.util.List;

/** 七格粗高大暮色橡树的条件接管；不改变原结构的选址、树高与树根。 */
public final class TwilightOakTreehouses {
    private static final long TREEHOUSE_SALT = 0x5d3f7a2698bc104eL;

    /** 尺寸与挂接点均来自作者模板，坐标从零开始。 */
    public enum Part {
        TRUNK("tree", new Vec3i(7, 1, 7), new BlockPos(3, 0, 3)),
        CROWN("crown", new Vec3i(43, 43, 44), new BlockPos(21, 4, 20)),
        BALCONY_01("balcony_01", new Vec3i(12, 13, 14), new BlockPos(5, 0, 3)),
        BALCONY_02("balcony_02", new Vec3i(7, 6, 13), new BlockPos(3, 5, 6));

        private final ResourceLocation id;
        private final Vec3i size;
        private final BlockPos anchor;

        Part(String name, Vec3i size, BlockPos anchor) {
            this.id = DawnDuskTerminal.id("twilight_oak_treehouse/" + name);
            this.size = size;
            this.anchor = anchor;
        }

        public ResourceLocation id() {
            return this.id;
        }

        public Vec3i size() {
            return this.size;
        }

        public BlockPos anchor() {
            return this.anchor;
        }
    }

    private TwilightOakTreehouses() {}

    /** 实际七格树干的 radius=3，原结构件包围盒跨度为九格，而不是七格。 */
    public static boolean isSelected(BoundingBox trunk, long seed) {
        return trunk.getXSpan() == 9
                && trunk.getZSpan() == 9
                && random(trunk, seed).nextBoolean();
    }

    private static RandomSource random(BoundingBox trunk, long seed) {
        return new XoroshiroRandomSource(seed ^ TREEHOUSE_SALT ^ Mth.getSeed(trunk.minX(), trunk.minY(), trunk.minZ()));
    }

    /** 两个生成入口共用；未接管时完整保留原件，竖井仍按原有独立概率追加。 */
    public static List<StructurePiece> extend(
            List<StructurePiece> original, StructureTemplateManager templates, long seed, LevelHeightAccessor heights) {
        HollowTreeTrunk trunk = null;
        for (StructurePiece piece : original) {
            if (piece instanceof HollowTreeTrunk found) {
                if (trunk != null) {
                    return new ArrayList<>(original);
                }
                trunk = found;
            }
        }
        if (trunk == null) {
            return new ArrayList<>(original);
        }
        BoundingBox box = trunk.getBoundingBox();
        List<TwilightOakTreehousePiece> replacement = List.of();
        // 不删除其他模组注入的未知结构件。
        if (original.stream().allMatch(piece -> piece instanceof HollowTreePiece)) {
            replacement = plan(box, templates, seed, heights);
        }
        List<StructurePiece> result = new ArrayList<>();
        if (replacement.isEmpty()) {
            result.addAll(original);
        } else {
            original.stream().filter(piece -> piece instanceof HollowTreeRoot).forEach(result::add);
            result.add(replacement.getFirst());
        }
        HollowTreeShaftPiece shaft = HollowTreeShafts.maybeBuild(box, seed);
        if (shaft != null) {
            result.add(shaft);
        }
        if (!replacement.isEmpty()) {
            result.addAll(replacement.subList(1, replacement.size()));
        }
        return result;
    }

    /** 所有抽签与碰撞检查在结构规划时完成，落块时不重新抽样。 */
    public static List<TwilightOakTreehousePiece> plan(
            BoundingBox trunk, StructureTemplateManager templates, long seed, LevelHeightAccessor heights) {
        if (!isSelected(trunk, seed) || trunk.minY() < heights.getMinBuildHeight()) {
            return List.of();
        }
        // 树冠从接口向上延伸 38 格，藤蔓还可向下延伸四格。
        if (trunk.maxY() + 38 >= heights.getMaxBuildHeight() || trunk.getYSpan() > 512) {
            return List.of();
        }
        for (Part part : Part.values()) {
            var template = templates.get(part.id());
            if (template.isEmpty() || !template.get().getSize().equals(part.size())) {
                DawnDuskTerminal.LOGGER.error("树屋模板缺失或尺寸不符，保留原树：{}", part.id());
                return List.of();
            }
        }
        Rotation rotation = Rotation.NONE;
        for (Rotation candidate : Rotation.values()) {
            if (candidate.rotate(net.minecraft.core.Direction.WEST) == HollowTreeShafts.vineDirection(trunk, seed)) {
                rotation = candidate;
                break;
            }
        }
        int centerX = trunk.minX() + 4;
        int centerZ = trunk.minZ() + 4;
        RandomSource random = random(trunk, seed);
        random.nextBoolean();
        long decorationSeed = random.nextLong();
        List<TwilightOakTreehousePiece> result = new ArrayList<>();
        result.add(new TwilightOakTreehousePiece(
                templates,
                Part.TRUNK,
                new BlockPos(centerX, trunk.minY(), centerZ),
                rotation,
                trunk.getYSpan(),
                decorationSeed));
        BlockPos crownAnchor = new BlockPos(centerX, trunk.maxY(), centerZ);
        TwilightOakTreehousePiece crown = new TwilightOakTreehousePiece(
                templates, Part.CROWN, crownAnchor, rotation, 1, decorationSeed, crownAnchor);
        int wanted = 1 + random.nextInt(3);
        List<TwilightOakTreehousePiece> balconies = new ArrayList<>();
        for (int attempt = 0; attempt < 48 && balconies.size() < wanted; attempt++) {
            Part part = random.nextBoolean() ? Part.BALCONY_01 : Part.BALCONY_02;
            int minimum = trunk.minY() + 8;
            int maximum = crown.getBoundingBox().minY() - part.size().getY() - 2;
            if (maximum < minimum) {
                continue;
            }
            int bottom = minimum + random.nextInt(maximum - minimum + 1);
            TwilightOakTreehousePiece balcony = new TwilightOakTreehousePiece(
                    templates,
                    part,
                    new BlockPos(centerX, bottom + part.anchor().getY(), centerZ),
                    rotation,
                    1,
                    decorationSeed,
                    balconies.isEmpty() ? crownAnchor : null);
            BoundingBox candidate = balcony.getBoundingBox();
            boolean collides = candidate.intersects(crown.getBoundingBox());
            for (TwilightOakTreehousePiece placed : balconies) {
                BoundingBox other = placed.getBoundingBox();
                if (candidate.minY() <= other.maxY() + 2 && candidate.maxY() >= other.minY() - 2) {
                    collides = true;
                }
            }
            if (!collides) {
                balconies.add(balcony);
            }
        }
        result.addAll(balconies);
        result.add(crown);
        return result;
    }
}
