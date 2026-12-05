package com.dawnduskterminal.modules.terrain.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.block.PottedFlowerBlock;
import com.dawnduskterminal.modules.terrain.block.entity.PottedFlowerBlockEntity;
import com.dawnduskterminal.modules.terrain.content.Sunflowers;
import com.dawnduskterminal.modules.terrain.world.SunflowerPlant;
import com.dawnduskterminal.world.ChronoLine;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.ChronoSun;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 花盆里那株向日葵的自绘渲染
 *
 * <h2>画的是哪一版几何</h2>
 *
 * <p>用的是<b>一格高</b>的那一版：{@link SunflowerRenderer#buildBody} 传 {@code segment 0}、{@code head true}，
 * 柱身高 8 像素、花盘坐在 8 像素处，与地上恰好长成一格的植株逐顶点相同。
 * 花盆只有一格，再高的版本（两格、三格的顶段）在盆里放不下
 *
 * <p>叶片固定取模板表里片数最多的那一组（{@link SunflowerPlant#fullestTemplate}），现在就是四片。
 * 盆里只有一株，叶片太少会显得秃，所以不按地面那一套随机抽片数
 *
 * <h2>摆放</h2>
 *
 * <p>花盆的土面在 4 像素处、盆沿到 6 像素，几何本身占 0~13.5 像素。
 * 原点挪到方格中心与土面下方 2 像素处：柱身下半截藏在盆壁里，花盘压在盆沿上方，
 * 整株仍在 16 像素之内，不会穿进上面那一格
 *
 * <p>不套用地面植株的随机水平偏移（{@link SunflowerPlant#offsetX}）：
 * 花盆外径只有 6 像素，±4 像素的偏移会把柱身挪到盆壁外面
 *
 * <h2>花盘朝向</h2>
 *
 * <p>由玩家栽进花盆时，花盘<b>面朝放置者</b>：方向取放置者视线方向的反向，连同视线里的仰角一起存成
 * 一个单位向量，见 {@code PottedFlowerBlockEntity#placementFacing} 与
 * {@code mixin/FlowerPotPlacementMixin}。玩家栽花时低头看花盆，反向之后花盘就朝人抬起
 *
 * <p>没有记录时（结构、指令或世界生成直接摆出来的花盆）退回按太阳或月亮摆，与地面上那几块一致
 *
 * <p>贴图按花盆里栽的那朵花定：向日葵用 {@code block/sunflower}，月葵用 {@code block/sunflower_night}。
 * 花盘走 {@link #HEAD_LAYER}，不参与背面剔除：盆里那一株朝向固定，
 * 从背面看与从正面看一样常见，任何一面都不该缺
 */
public final class PottedFlowerRenderer implements BlockEntityRenderer<PottedFlowerBlockEntity> {
    private static final ResourceLocation DAY_TEXTURE = DawnDuskTerminal.id("block/sunflower");

    private static final ResourceLocation NIGHT_TEXTURE = DawnDuskTerminal.id("block/sunflower_night");

    /** 几何原点的抬升，单位格：土面下方 2 像素，见类注释的「摆放」一节 */
    private static final double BASE_HEIGHT = 2.0D / 16.0D;

    /** 花盆里那一株恒为一格高：段号 0、带花盘 */
    private static final int SEGMENT = 0;

    /**
     * 花盘的渲染层：与 {@link RenderType#cutout()} 逐项相同（同一个着色器、同一张图集、同一份光图），
     * 只把背面剔除换成 {@link RenderStateShard#NO_CULL}
     *
     * <p>光图那一项不能省：着色器按顶点里的 UV2 取光，缺了 {@link RenderStateShard#LIGHTMAP}
     * 花盘会整块变黑。这一条踩过一次，改这一层时逐项对着原版 {@code cutout()} 核一遍
     */
    private static final RenderType HEAD_LAYER = RenderType.create(
            "dawnduskterminal_potted_sunflower_head",
            DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS,
            1536,
            true,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_CUTOUT_SHADER)
                    .setTextureState(RenderStateShard.BLOCK_SHEET)
                    .setLightmapState(RenderStateShard.LIGHTMAP)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(true));

    public PottedFlowerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            PottedFlowerBlockEntity blockEntity,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay) {
        BlockState state = blockEntity.getBlockState();
        if (!(state.getBlock() instanceof PottedFlowerBlock potted)) {
            return;
        }
        BlockPos pos = blockEntity.getBlockPos();
        long seed = SunflowerPlant.seed(pos);
        float[] body = blockEntity.body();
        if (body == null) {
            body = SunflowerRenderer.buildBody(
                    seed, SEGMENT, true, SunflowerPlant.fullestTemplate(seed, SunflowerLeaves.templates()));
            blockEntity.setBody(body);
        }
        boolean night = potted.getPotted() == Sunflowers.MOONFLOWER.get();
        TextureAtlasSprite sprite = SunflowerRenderer.sprite(night ? NIGHT_TEXTURE : DAY_TEXTURE);
        VertexConsumer bodyConsumer = buffers.getBuffer(RenderType.cutout());

        poses.pushPose();
        poses.translate(0.5D, BASE_HEIGHT, 0.5D);
        SunflowerRenderer.emitBody(bodyConsumer, poses.last(), body, sprite, packedLight, packedOverlay);
        // 栽进花盆时定下了花盘朝向：面朝放置者，连同视线里的仰角；没有记录就照太阳或月亮摆
        Vec3 target = blockEntity.hasPlacementFacing() ? blockEntity.placementFacing() : headDirection(pos);
        SunflowerRenderer.emitHead(
                buffers.getBuffer(HEAD_LAYER), poses.last(), seed, target, sprite, packedLight, packedOverlay);
        poses.popPose();
    }

    /** 没有放置者方向时的那一套：与地面植株同一条判据 */
    private static Vec3 headDirection(BlockPos pos) {
        ChronoLine line = ChronoLineState.clientLine();
        return ChronoSun.headDirection(line, pos.getX() + 0.5D, pos.getZ() + 0.5D);
    }
}
