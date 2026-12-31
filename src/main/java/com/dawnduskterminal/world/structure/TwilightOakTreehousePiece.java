package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.modules.creature.ranger.ForestRangerEntity;
import com.dawnduskterminal.registry.StructureRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFBlocks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 树干横截面沿 Y 重复；建筑模板只放一次，所有选择随结构件保存。 */
public final class TwilightOakTreehousePiece extends StructurePiece {
    // 容器装载 NBT 时会临时替换为屏障，不能在此期间使地毯等邻接装饰失去支撑。
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final TwilightOakTreehouses.Part part;
    private final BlockPos origin;
    private final Rotation rotation;
    private final int height;
    private final long seed;

    @Nullable
    private final BlockPos rangerTreehouse;

    private final StructureTemplate template;
    // 藤蔓按整件模板与存档种子重新规划，各区块只放置本区块内的部分，避免生成顺序影响跨界藤蔓。
    private final List<Vine> vines;

    private record Vine(BlockPos base, BlockState state, int length) {}

    public TwilightOakTreehousePiece(
            StructureTemplateManager templates,
            TwilightOakTreehouses.Part part,
            BlockPos anchor,
            Rotation rotation,
            int height,
            long seed) {
        this(templates, part, anchor, rotation, height, seed, null);
    }

    public TwilightOakTreehousePiece(
            StructureTemplateManager templates,
            TwilightOakTreehouses.Part part,
            BlockPos anchor,
            Rotation rotation,
            int height,
            long seed,
            @Nullable BlockPos rangerTreehouse) {
        super(
                StructureRegistry.TWILIGHT_OAK_TREEHOUSE.get(),
                0,
                bounds(part, origin(part, anchor, rotation), rotation, height));
        validateHeight(part, height);
        this.part = part;
        this.origin = origin(part, anchor, rotation);
        this.rotation = rotation;
        this.height = height;
        this.seed = seed;
        this.rangerTreehouse = rangerTreehouse;
        this.template = requireTemplate(templates, part);
        this.vines = this.planVines();
    }

    public TwilightOakTreehousePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(StructureRegistry.TWILIGHT_OAK_TREEHOUSE.get(), tag);
        this.part = TwilightOakTreehouses.Part.valueOf(tag.getString("part"));
        this.rotation = Rotation.valueOf(tag.getString("rotation"));
        int[] position = tag.getIntArray("origin");
        if (position.length != 3 || !tag.contains("seed", Tag.TAG_LONG)) {
            throw new IllegalArgumentException("树屋结构件缺少原点或随机种子");
        }
        this.origin = new BlockPos(position[0], position[1], position[2]);
        this.height = tag.getInt("height");
        validateHeight(this.part, this.height);
        this.seed = tag.getLong("seed");
        this.rangerTreehouse = tag.contains(ForestRangerEntity.TREEHOUSE_TAG, Tag.TAG_LONG)
                ? BlockPos.of(tag.getLong(ForestRangerEntity.TREEHOUSE_TAG))
                : null;
        this.template = requireTemplate(context.structureTemplateManager(), this.part);
        if (!this.boundingBox.equals(bounds(this.part, this.origin, this.rotation, this.height))) {
            throw new IllegalArgumentException("树屋结构件的包围盒与模板不一致");
        }
        this.vines = this.planVines();
    }

    private static void validateHeight(TwilightOakTreehouses.Part part, int height) {
        if (height < 1 || height > 512 || (part != TwilightOakTreehouses.Part.TRUNK && height != 1)) {
            throw new IllegalArgumentException("树屋结构件的重复高度无效：" + height);
        }
    }

    private static StructureTemplate requireTemplate(
            StructureTemplateManager templates, TwilightOakTreehouses.Part part) {
        StructureTemplate template =
                templates.get(part.id()).orElseThrow(() -> new IllegalStateException("缺少树屋模板：" + part.id()));
        if (!template.getSize().equals(part.size())) {
            throw new IllegalStateException("树屋模板尺寸改变，不能按原接口放置：" + part.id());
        }
        return template;
    }

    private static BlockPos origin(TwilightOakTreehouses.Part part, BlockPos anchor, Rotation rotation) {
        return anchor.subtract(StructureTemplate.transform(part.anchor(), Mirror.NONE, rotation, BlockPos.ZERO));
    }

    private static BoundingBox geometry(
            TwilightOakTreehouses.Part part, BlockPos origin, Rotation rotation, int height) {
        int y = part == TwilightOakTreehouses.Part.TRUNK
                ? height - 1
                : part.size().getY() - 1;
        BlockPos far = StructureTemplate.transform(
                        new BlockPos(part.size().getX() - 1, y, part.size().getZ() - 1),
                        Mirror.NONE,
                        rotation,
                        BlockPos.ZERO)
                .offset(origin);
        return BoundingBox.fromCorners(origin, far);
    }

    private static BoundingBox bounds(TwilightOakTreehouses.Part part, BlockPos origin, Rotation rotation, int height) {
        BoundingBox box = geometry(part, origin, rotation, height);
        if (part == TwilightOakTreehouses.Part.TRUNK) {
            return box;
        }
        // 额外藤蔓可伸到模板外一格、向下四格；相邻区块也必须调度这一件。
        return new BoundingBox(
                box.minX() - 1, box.minY() - 4, box.minZ() - 1, box.maxX() + 1, box.maxY(), box.maxZ() + 1);
    }

    public TwilightOakTreehouses.Part part() {
        return this.part;
    }

    public BlockPos anchor() {
        return StructureTemplate.transform(this.part.anchor(), Mirror.NONE, this.rotation, BlockPos.ZERO)
                .offset(this.origin);
    }

    public Rotation rotation() {
        return this.rotation;
    }

    boolean containsBuilding(BlockPos pos) {
        return this.part != TwilightOakTreehouses.Part.TRUNK
                && geometry(this.part, this.origin, this.rotation, this.height).isInside(pos);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("part", this.part.name());
        tag.putString("rotation", this.rotation.name());
        tag.putIntArray("origin", new int[] {this.origin.getX(), this.origin.getY(), this.origin.getZ()});
        tag.putInt("height", this.height);
        tag.putLong("seed", this.seed);
        if (this.rangerTreehouse != null) {
            tag.putLong(ForestRangerEntity.TREEHOUSE_TAG, this.rangerTreehouse.asLong());
        }
    }

    @Override
    public void postProcess(
            WorldGenLevel level,
            StructureManager manager,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox writeableBounds,
            ChunkPos chunkPos,
            BlockPos pivot) {
        if (!this.boundingBox.intersects(writeableBounds)) {
            return;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(this.rotation)
                .setBoundingBox(writeableBounds)
                .setKnownShape(true)
                .setFinalizeEntities(true)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK)
                .addProcessor(new TwilightOakTreehouseProcessor(this.seed, this.rangerTreehouse));
        int first = this.part == TwilightOakTreehouses.Part.TRUNK
                ? Math.max(0, writeableBounds.minY() - this.origin.getY())
                : 0;
        int last = this.part == TwilightOakTreehouses.Part.TRUNK
                ? Math.min(this.height - 1, writeableBounds.maxY() - this.origin.getY())
                : 0;
        // 模板按区块放置并为箱子写入种子，每个区块应使用独立且可复现的随机序列。
        RandomSource lootRandom = new XoroshiroRandomSource(this.seed ^ chunkPos.toLong());
        for (int row = first; row <= last; row++) {
            BlockPos at = this.origin.above(row);
            this.template.placeInWorld(level, at, at, settings, lootRandom, PLACE_FLAGS);
        }
        for (Vine vine : this.vines) {
            for (int below = 0; below < vine.length(); below++) {
                BlockPos position = vine.base().below(below);
                if (!writeableBounds.isInside(position)) {
                    continue;
                }
                if (!level.getBlockState(position).isAir()) {
                    break;
                }
                level.setBlock(position, vine.state(), PLACE_FLAGS);
            }
        }
    }

    /** 根据完整模板规划藤蔓，不能只查看当前区块内的叶子，否则区块边界会缺藤。 */
    private List<Vine> planVines() {
        if (this.part == TwilightOakTreehouses.Part.TRUNK) {
            return List.of();
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(this.rotation);
        Set<BlockPos> outside = new HashSet<>();
        for (var block : this.template.filterBlocks(this.origin, settings, Blocks.STRUCTURE_VOID)) {
            outside.add(block.pos());
        }
        BoundingBox model = geometry(this.part, this.origin, this.rotation, this.height);
        BlockPos center = this.anchor();
        List<Vine> result = new ArrayList<>();
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (var leaf : this.template.filterBlocks(this.origin, settings, TFBlocks.TWILIGHT_OAK_LEAVES.get())) {
            int roll = TwilightOakTreehouseProcessor.randomAt(leaf.pos(), this.seed ^ 0x713ab48cde02659fL);
            if (Math.floorMod(roll, 10) != 0) {
                continue;
            }
            int start = Math.floorMod(roll >>> 8, 4);
            for (int side = 0; side < 4; side++) {
                Direction direction = sides[(start + side) % 4];
                BlockPos base = leaf.pos().relative(direction);
                if (!outside(model, outside, base)
                        || Math.max(Math.abs(base.getX() - center.getX()), Math.abs(base.getZ() - center.getZ()))
                                <= 3) {
                    continue;
                }
                int wanted = 1 + Math.floorMod(roll >>> 16, 4);
                int length = 1;
                while (length < wanted && outside(model, outside, base.below(length))) {
                    length++;
                }
                BlockState state = Blocks.VINE
                        .defaultBlockState()
                        .setValue(VineBlock.getPropertyForFace(direction.getOpposite()), true);
                result.add(new Vine(base, state, length));
                break;
            }
        }
        return List.copyOf(result);
    }

    private static boolean outside(BoundingBox model, Set<BlockPos> outside, BlockPos position) {
        return !model.isInside(position) || outside.contains(position);
    }
}
