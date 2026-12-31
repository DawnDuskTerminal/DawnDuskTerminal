package com.dawnduskterminal.modules.fluid.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.fluid.block.WaterfallBlock;
import com.dawnduskterminal.modules.fluid.content.Waterfall;
import com.dawnduskterminal.modules.fluid.enums.WaterfallFluid;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongMaps;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;

import java.util.HashMap;
import java.util.Map;

/**
 * 在客户端区块网格内将瀑布视作连续流体，世界中仍然只有装饰锚点
 *
 * <p>每种流体一格几何由原版流体渲染器绘制，因此贴图、选面、光照与深度规则都随流体种类而变：
 * 不稳定液体另换竖直下落贴图，热情暮光、水与岩浆各自沿用自身的流动贴图
 */
public final class WaterfallMesh implements AddSectionGeometryEvent.AdditionalSectionRenderer {
    // 流体渲染补丁只应读取当前构建线程的瀑布视图，离开该区段的渲染调用时须恢复先前的视图。
    private static final ThreadLocal<RenderView> ACTIVE_VIEW = new ThreadLocal<>();
    // 每格从低位起依次存放总长度、深度与流体编号。前两项各占六位，须能容纳瀑布的最大长度。
    private static final int FADE_BITS = 6;
    private static final int FADE_MASK = (1 << FADE_BITS) - 1;
    private static final int FLUID_BITS = 2;
    private static final int FLUID_SHIFT = 2 * FADE_BITS;
    private static final int FLUID_MASK = (1 << FLUID_BITS) - 1;
    private static final long ABSENT = -1L;
    private static final net.minecraft.resources.ResourceLocation TEXTURE =
            DawnDuskTerminal.id("block/unstable_liquid_fall");

    /** 区块构建在多个工作线程上进行，数组建好之后整体发布，因此读侧只需一次 volatile 读 */
    private static volatile BlockState[] fallingStates;

    private final BlockPos origin;
    private final Long2LongMap cells;

    private WaterfallMesh(BlockPos origin, Long2LongMap cells) {
        this.origin = origin;
        this.cells = cells;
    }

    public static void addSectionGeometry(AddSectionGeometryEvent event) {
        if (!(event.getLevel() instanceof ClientLevel level)
                || !level.dimension().equals(DimensionRegistry.CHRONO)) {
            return;
        }
        BlockPos origin = event.getSectionOrigin();
        int minX = origin.getX() - 1;
        int maxX = origin.getX() + 16;
        int minY = origin.getY() - 1;
        int maxY = origin.getY() + 16;
        int minZ = origin.getZ() - 1;
        int maxZ = origin.getZ() + 16;
        Long2LongMap cells = null;
        for (int cx = SectionPos.blockToSectionCoord(minX); cx <= SectionPos.blockToSectionCoord(maxX); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(minZ); cz <= SectionPos.blockToSectionCoord(maxZ); cz++) {
                var chunk = level.getChunkSource().getChunk(cx, cz, false);
                if (chunk == null) {
                    continue;
                }
                for (BlockPos anchor : chunk.getBlockEntities().keySet()) {
                    if (anchor.getX() < minX
                            || anchor.getX() > maxX
                            || anchor.getZ() < minZ
                            || anchor.getZ() > maxZ
                            || anchor.getY() < minY
                            || anchor.getY() - WaterfallBlock.MAX_LENGTH + 1 > maxY) {
                        continue;
                    }
                    BlockState state = chunk.getBlockState(anchor);
                    if (!state.is(Waterfall.BLOCK.get())) {
                        continue;
                    }
                    int length = WaterfallFade.visibleLength(
                            state.getValue(WaterfallBlock.LENGTH), anchor.getY(), level.getMinBuildHeight());
                    int variant = state.getValue(WaterfallBlock.FLUID).ordinal();
                    int bottom = Math.max(minY, anchor.getY() - length + 1);
                    int top = Math.min(maxY, anchor.getY());
                    if (bottom > top) {
                        continue;
                    }
                    if (cells == null) {
                        cells = new Long2LongOpenHashMap();
                        cells.defaultReturnValue(ABSENT);
                    }
                    for (int y = bottom; y <= top; y++) {
                        int depth = anchor.getY() - y;
                        cells.put(
                                BlockPos.asLong(anchor.getX(), y, anchor.getZ()),
                                (long) variant << FLUID_SHIFT | (depth << FADE_BITS) | length);
                    }
                }
            }
        }
        if (cells != null) {
            event.addRenderer(new WaterfallMesh(origin.immutable(), cells));
        }
    }

    public static void dirtyIfChanged(ClientLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
        int oldLength = length(oldState);
        int newLength = length(newState);
        if ((oldLength != newLength
                        || (oldLength != 0
                                && oldState.getValue(WaterfallBlock.FLUID) != newState.getValue(WaterfallBlock.FLUID)))
                && Minecraft.getInstance().level == level) {
            Minecraft.getInstance()
                    .levelRenderer
                    .setBlocksDirty(
                            pos.getX() - 1,
                            pos.getY() - Math.max(oldLength, newLength),
                            pos.getZ() - 1,
                            pos.getX() + 1,
                            pos.getY() + 1,
                            pos.getZ() + 1);
        }
    }

    private static int length(BlockState state) {
        return state.is(Waterfall.BLOCK.get()) ? state.getValue(WaterfallBlock.LENGTH) : 0;
    }

    public static RenderView activeView() {
        return ACTIVE_VIEW.get();
    }

    public static void setActiveView(RenderView view) {
        if (view == null) {
            ACTIVE_VIEW.remove();
        } else {
            ACTIVE_VIEW.set(view);
        }
    }

    public RenderView view(BlockAndTintGetter region) {
        return new RenderView(region, cells);
    }

    public static TextureAtlasSprite[] waterfallSprites(TextureAtlasSprite[] original) {
        var sprites = original.clone();
        sprites[1] = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(TEXTURE);
        return sprites;
    }

    /** 每种流体用来绘制装饰段的下落态方块：等级 8 且带 {@code falling}，与原版流体渲染的入口一致 */
    private static BlockState[] fallingStates() {
        BlockState[] states = fallingStates;
        if (states == null) {
            WaterfallFluid[] types = WaterfallFluid.values();
            states = new BlockState[types.length];
            for (WaterfallFluid type : types) {
                states[type.ordinal()] = type.flowing().getFlowing(8, true).createLegacyBlock();
            }
            fallingStates = states;
        }
        return states;
    }

    @Override
    public void render(AddSectionGeometryEvent.SectionRenderingContext context) {
        RenderView view = activeView();
        if (view == null) {
            view = view(context.getRegion());
        }
        var renderer = Minecraft.getInstance().getBlockRenderer();
        // 同一区块内可能同时存在多种流体的锚点，而渲染层随流体种类而变（水为半透明，岩浆与热情暮光为实体层），
        // 因此按渲染层分别取缓冲
        Map<RenderType, VertexConsumer> buffers = new HashMap<>();
        for (var entry : Long2LongMaps.fastIterable(cells)) {
            BlockPos pos = BlockPos.of(entry.getLongKey());
            if (SectionPos.blockToSectionCoord(pos.getX()) != SectionPos.blockToSectionCoord(origin.getX())
                    || SectionPos.blockToSectionCoord(pos.getY()) != SectionPos.blockToSectionCoord(origin.getY())
                    || SectionPos.blockToSectionCoord(pos.getZ()) != SectionPos.blockToSectionCoord(origin.getZ())
                    || !view.canRenderAt(pos)) {
                continue;
            }
            long cell = entry.getLongValue();
            BlockState falling = RenderView.falling(cell);
            FluidState fluid = falling.getFluidState();
            VertexConsumer buffer = buffers.computeIfAbsent(
                    ItemBlockRenderTypes.getRenderLayer(fluid), context::getOrCreateChunkBuffer);
            var fading = new FadeVertices(
                    buffer, pos.getY() & 15, (int) (cell >> FADE_BITS & FADE_MASK), (int) (cell & FADE_MASK));
            renderer.renderLiquid(pos, view, fading, falling, fluid);
        }
    }

    public static final class RenderView implements BlockAndTintGetter {
        private final BlockAndTintGetter region;
        private final Long2LongMap cells;

        private RenderView(BlockAndTintGetter region, Long2LongMap cells) {
            this.region = region;
            this.cells = cells;
        }

        /** 不稳定液体按世界中的邻格绘制侧面与液面，装饰段之间仍按连续流体选面。 */
        public BlockAndTintGetter neighborsFor(BlockPos pos, FluidState fluid) {
            return WaterfallFluid.UNSTABLE_LIQUID.flowing().isSame(fluid.getType()) && !usesWaterfallSprite(pos)
                    ? region
                    : this;
        }

        public boolean usesWaterfallSprite(BlockPos pos) {
            long cell = cells.get(pos.asLong());
            return cell != ABSENT
                    && (int) (cell >> FLUID_SHIFT & FLUID_MASK) == WaterfallFluid.UNSTABLE_LIQUID.ordinal()
                    && canRenderAt(pos);
        }

        private static BlockState falling(long cell) {
            return fallingStates()[(int) (cell >> FLUID_SHIFT & FLUID_MASK)];
        }

        private boolean canRenderAt(BlockPos pos) {
            BlockState real = region.getBlockState(pos);
            return real.isAir() || real.is(Waterfall.BLOCK.get());
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            long cell = cells.get(pos.asLong());
            return cell != ABSENT && canRenderAt(pos) ? falling(cell) : region.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return region.getBlockEntity(pos);
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return region.getShade(direction, shade);
        }

        @Override
        public float getShade(float x, float y, float z, boolean shade) {
            return region.getShade(x, y, z, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return region.getLightEngine();
        }

        /**
         * Sodium 交给区块构建线程的是 LevelSlice，它的 getLightEngine 直接抛异常，
         * 光照只能按层取值，因此下方两个方法不得经过光照引擎。
         */
        @Override
        public int getBrightness(LightLayer layer, BlockPos pos) {
            return region.getBrightness(layer, pos);
        }

        @Override
        public int getRawBrightness(BlockPos pos, int amount) {
            return region.getRawBrightness(pos, amount);
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return region.getBlockTint(pos, resolver);
        }

        @Override
        public int getHeight() {
            return region.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return region.getMinBuildHeight();
        }
    }

    private static final class FadeVertices extends VertexConsumerWrapper {
        private final int baseY;
        private final int depth;
        private final int length;
        private float opacity;

        private FadeVertices(VertexConsumer parent, int baseY, int depth, int length) {
            super(parent);
            this.baseY = baseY;
            this.depth = depth;
            this.length = length;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            opacity = WaterfallFade.opacity(length, depth, y - baseY);
            return super.addVertex(x, y, z);
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return super.setColor(red, green, blue, Math.round(alpha * opacity));
        }
    }
}
