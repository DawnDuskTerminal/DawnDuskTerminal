package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.NativeGeoMesh;
import com.dawnduskterminal.client.NativeMesh;
import com.dawnduskterminal.client.NativeMeshBatch;
import com.dawnduskterminal.geckolib3.core.processor.ILocationBone;
import com.dawnduskterminal.geckolib3.core.util.Color;
import com.dawnduskterminal.geckolib3.geo.GeoReplacedEntityRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoMesh;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 本模组所有 Bedrock 模型实体的渲染器基类：每只实体一份动画实例 + native 网格捷径
 *
 * <p>动画实例由实体的非持久化附件持有，保留跨帧状态；渲染器不保存实体索引。
 *
 * <p>native 路径与 Java 路径的关系：{@code renderCubesOfBone} 是「把某根骨骼的立方体写进
 * {@link VertexConsumer}」的唯一出口，native 可用时这里改为把立方体编号与骨骼姿势攒进
 * {@link NativeMeshBatch}，一次 JNI 算完再写出去；native 不可用或失败时仅几何输出走 Java 实现，
 * 不重复实体事件、动画推进或附加渲染。两条路的顶点顺序、UV、法线与法线取反标志都相同，
 * 见 {@link NativeGeoMesh}。
 */
public abstract class YsmEntityRenderer<T extends Mob, A extends YsmAnimatable<T>>
        extends GeoReplacedEntityRenderer<T, A> {

    private final Function<T, A> factory;
    private final ItemInHandRenderer itemInHandRenderer;

    private final NativeMeshBatch nativeBatch = new NativeMeshBatch();

    /**
     * 几何 → native 网格：建表按几何分别缓存
     *
     * <p>一个渲染器要服务多份几何：游侠的两种外观、弦的大小两型、恶果的持块变体。
     * 只留一份的话，两种外观在视野里交替出现时每一帧都要重建网格，
     * 而一次 build 就是整份模型的顶点数组分配加一次 JNI 上传。
     */
    private final Map<GeoModel, NativeGeoMesh> nativeMeshes = new IdentityHashMap<>();

    private long meshGeneration = YsmPacks.generation();

    /** 已经确认没有可渲染立方体的模型：不要再每帧重试 build */
    private final Set<GeoModel> emptyNativeModels = Collections.newSetFromMap(new IdentityHashMap<>());

    protected YsmEntityRenderer(EntityRendererProvider.Context context, Function<T, A> factory) {
        super(context);
        this.factory = factory;
        this.itemInHandRenderer = context.getItemInHandRenderer();
    }

    @Override
    public A getAnimatableEntity(T entity) {
        return YsmAnimatable.cached(entity, this, this.factory);
    }

    @Nullable
    private YsmAnimatable<?> overrideAnimation() {
        return currentAnimatable instanceof YsmAnimatable<?> animation && animation.overridden() ? animation : null;
    }

    protected final boolean overridden() {
        return overrideAnimation() != null;
    }

    @Override
    public RenderType getRenderType(
            T entity,
            float partialTick,
            PoseStack poseStack,
            @Nullable MultiBufferSource bufferSource,
            @Nullable VertexConsumer buffer,
            int packedLight,
            ResourceLocation texture) {
        return getAnimatableEntity(entity).renderType();
    }

    @Override
    public void render(
            T entity,
            A animatable,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight) {
        try {
            super.render(
                    entity,
                    animatable,
                    entityYaw,
                    partialTick,
                    poseStack,
                    bufferSource,
                    animatable.modelLight(packedLight));
        } finally {
            // 父类仅在本次渲染期间需要该引用，结束后不得继续持有实体及其世界。
            this.currentAnimatable = null;
        }
    }

    /**
     * 把手上的物品画到模型的手部 Locator 上
     *
     * <p>YSM 的模型包自带 {@code RightHandLocator} / {@code LeftHandLocator} 骨骼，就是给这件事用的
     * （高塔恶魂的包里还有 {@code BladeLocator}、{@code RifleLocator} 等，供拔刀与枪械模组使用）。
     * 沿用 TouhouLittleMaid 的手部定位方式，在模型的朝向和缩放矩阵内逐级应用手部骨骼变换。
     * 按挂点校正物品位置和角度后，交给原版 {@link ItemInHandRenderer} 绘制。
     *
     * <p>骨骼缩放到 0（模型包用它隐藏部件）时不画，否则物品会留在原地。
     * 仅在本体获准绘制后调用，附加持物应直接使用当前模型矩阵。
     */
    protected void renderHeldItems(
            T entity, AnimatedGeoModel model, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        ItemStack mainHand = DeathRagdoll.heldItem(entity, EquipmentSlot.MAINHAND);
        ItemStack offHand = DeathRagdoll.heldItem(entity, EquipmentSlot.OFFHAND);
        if (mainHand.isEmpty() && offHand.isEmpty()) {
            return;
        }

        if (!mainHand.isEmpty()) {
            this.renderInHand(
                    entity,
                    mainHand,
                    model.rightHandBones(),
                    ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    false,
                    poseStack,
                    bufferSource,
                    packedLight);
        }
        if (!offHand.isEmpty()) {
            this.renderInHand(
                    entity,
                    offHand,
                    model.leftHandBones(),
                    ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                    true,
                    poseStack,
                    bufferSource,
                    packedLight);
        }
    }

    private void renderInHand(
            T entity,
            ItemStack stack,
            List<? extends ILocationBone> hand,
            ItemDisplayContext displayContext,
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight) {
        poseStack.pushPose();
        if (prepareHeldItemPose(poseStack, hand)) {
            this.itemInHandRenderer.renderItem(
                    entity, stack, displayContext, leftHand, poseStack, bufferSource, packedLight);
        }
        poseStack.popPose();
    }

    /** 应用手部挂点与物品校正，使持物绘制和双手接触点计算使用相同的变换；不可见时返回 false。 */
    public static boolean prepareHeldItemPose(PoseStack poseStack, List<? extends ILocationBone> hand) {
        if (hand.isEmpty()) {
            return false;
        }
        // 与几何绘制保持一致：平面仍可见，退化为线或点的骨骼及其子树不可见。
        boolean planar = false;
        for (ILocationBone bone : hand) {
            int axes =
                    (bone.getScaleX() == 0 ? 0 : 1) + (bone.getScaleY() == 0 ? 0 : 1) + (bone.getScaleZ() == 0 ? 0 : 1);
            if (axes < 2) return false;
            if (axes == 2) planar = true;
        }
        if (planar) {
            preparePlanarLocator(poseStack, hand);
        } else if (RenderUtils.prepMatrixForLocator(poseStack, hand)) {
            return false;
        }
        poseStack.translate(0.0D, -0.0625D, -0.1D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        return true;
    }

    private static void preparePlanarLocator(PoseStack poseStack, List<? extends ILocationBone> hand) {
        for (int i = 0; i < hand.size(); i++) {
            var bone = hand.get(i);
            RenderUtils.translateMatrixToBone(poseStack, bone);
            RenderUtils.translateAndRotateMatrixForBone(poseStack, bone);
            float x = bone.getScaleX();
            float y = bone.getScaleY();
            float z = bone.getScaleZ();
            // 仅将零轴压缩应用于顶点，以免法线变换计算零的倒数。
            poseStack.scale(x == 0 ? 1 : x, y == 0 ? 1 : y, z == 0 ? 1 : z);
            if (x == 0 || y == 0 || z == 0) {
                poseStack.last().pose().scale(x == 0 ? 0 : 1, y == 0 ? 0 : 1, z == 0 ? 0 : 1);
            }
            if (i < hand.size() - 1) RenderUtils.translateAwayFromPivotPoint(poseStack, bone);
        }
    }

    @Override
    public void render(
            AnimatedGeoModel model,
            T entity,
            float partialTick,
            RenderType type,
            PoseStack poseStack,
            @Nullable MultiBufferSource bufferSource,
            @Nullable VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha) {
        if (DeathRagdoll.active(entity))
            packedOverlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        Runnable restore = DeathRagdoll.active(entity)
                ? DeathRagdoll.pose(entity, partialTick).apply(model)
                : null;
        try {
            NativeGeoMesh mesh = NativeMesh.isAvailable() ? this.ensureNativeMesh(model.geoModel()) : null;
            if (mesh != null) {
                try {
                    this.nativeBatch.begin(mesh);
                } catch (NativeMesh.NativeMeshException failure) {
                    this.forgetNativeMesh(mesh);
                    mesh = null;
                }
            }
            try {
                // 实体事件与动画推进位于调用方；这里只执行一次几何准备。
                super.render(
                        model,
                        entity,
                        partialTick,
                        type,
                        poseStack,
                        bufferSource,
                        buffer,
                        packedLight,
                        packedOverlay,
                        red,
                        green,
                        blue,
                        alpha);
                if (this.nativeBatch.isActive()) {
                    this.nativeBatch.end();
                    VertexConsumer target = bufferSource == null ? buffer : bufferSource.getBuffer(type);
                    try {
                        this.nativeBatch.flush(target);
                    } catch (NativeMesh.NativeMeshException failure) {
                        if (mesh != null) {
                            this.forgetNativeMesh(mesh);
                        }
                        // 提交尚未写出顶点；按相同骨骼姿态重试几何，不重新派发事件或推进动画。
                        for (AnimatedGeoBone root : model.topLevelBones()) {
                            this.renderRecursively(
                                    root, poseStack, target, packedLight, packedOverlay, red, green, blue, alpha);
                        }
                    }
                }
            } finally {
                this.nativeBatch.discard();
            }
            // 模型渲染已施加缩放，此处仍位于同一实体姿势矩阵内。
            if (bufferSource != null && !entity.isSpectator()) {
                this.renderHeldItems(entity, model, poseStack, bufferSource, packedLight);
            }
        } finally {
            if (restore != null) restore.run();
        }
    }

    @Override
    public void renderCubesOfBone(
            AnimatedGeoBone bone,
            PoseStack poseStack,
            VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha) {
        if (!this.nativeBatch.isActive()) {
            super.renderCubesOfBone(bone, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            return;
        }
        GeoMesh mesh = bone.geoBone().cubes();
        if (bone.isHidden() || bone.cubesAreHidden() || mesh == null) {
            return;
        }
        int colour = Color.ofRGBA(red, green, blue, alpha).getColor();
        for (int index = 0; index < mesh.getCubeCount(); index++) {
            this.nativeBatch.add(mesh, index, poseStack, buffer, packedLight, packedOverlay, colour);
        }
    }

    /**
     * @return 可用的 native 网格；加载或建表失败时返回 null，调用方改走 Java 路径
     */
    private NativeGeoMesh ensureNativeMesh(GeoModel model) {
        if (this.meshGeneration != YsmPacks.generation()) {
            // 重载时已关闭旧代句柄，此处只丢弃本地索引。
            this.nativeMeshes.clear();
            this.emptyNativeModels.clear();
            this.meshGeneration = YsmPacks.generation();
        }
        NativeGeoMesh cached = this.nativeMeshes.get(model);
        if (cached != null) {
            return cached;
        }
        if (this.emptyNativeModels.contains(model)) {
            return null;
        }
        if (!NativeMesh.isAvailable()) {
            return null;
        }
        try {
            NativeGeoMesh mesh = YsmPacks.buildNativeMesh(model);
            this.nativeMeshes.put(model, mesh);
            return mesh;
        } catch (NativeMesh.NativeMeshException failure) {
            // 熔断与计数由 NativeMesh 内部处理，这里只是这一份几何没有网格可用
            return null;
        } catch (IllegalStateException emptyModel) {
            // 空模型是模型资源本身的问题，native 没坏：不能让它熔断，也不能每帧重试
            this.emptyNativeModels.add(model);
            DawnDuskTerminal.LOGGER.warn(
                    "{} 的模型没有可渲染的立方体，回退 Java 路径", this.getClass().getSimpleName());
            return null;
        }
    }

    /** 提交失败或句柄失效的网格不得复用：关闭并移出缓存 */
    private void forgetNativeMesh(NativeGeoMesh mesh) {
        this.nativeMeshes.values().removeIf(candidate -> candidate == mesh);
        YsmPacks.forgetNativeMesh(mesh);
    }

    @Override
    public float getWidthScale(T entity) {
        return scale(entity, true);
    }

    @Override
    public float getHeightScale(T entity) {
        return scale(entity, false);
    }

    private float scale(T entity, boolean width) {
        A animation = getAnimatableEntity(entity);
        YsmPack pack = animation.pack();
        float intrinsic = width ? pack.widthScale() : pack.heightScale();
        if (!animation.overridden()) intrinsic *= scaleOf(entity);
        return modelScale(intrinsic, entity.getScale(), DeathRagdoll.active(entity));
    }

    /** 仅在模型首趟绘制时合并比例。本地布娃娃按既有骨架定位，不再叠加实体比例。 */
    public static float modelScale(float intrinsicScale, float entityScale, boolean localRagdoll) {
        return localRagdoll ? intrinsicScale : intrinsicScale * entityScale;
    }

    /** 默认模型的个体体型倍率，不作用于覆盖包。 */
    protected float scaleOf(T entity) {
        return 1.0F;
    }

    /** 宿主仅决定默认模型是否保留原版倒地旋转。 */
    protected boolean suppressDefaultDeathRotation() {
        return false;
    }

    // setupRotations 先于本帧的动画求值，覆盖模型须与主控制器共用死亡片段的选择条件。
    static boolean suppressDeathRotation(boolean suppressDefault, @Nullable YsmAnimatable<?> override, boolean dying) {
        return override == null ? suppressDefault : override.selectsDeathClip(dying);
    }

    private boolean suppressDeathRotation(T entity) {
        return suppressDeathRotation(suppressDefaultDeathRotation(), overrideAnimation(), entity.isDeadOrDying());
    }

    @Override
    protected void setupRotations(
            T entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTicks, float scale) {
        int deathTime = entity.deathTime;
        boolean active = DeathRagdoll.active(entity);
        if (active) {
            DeathRagdoll.pose(entity, partialTicks).transform(entity, poseStack);
            return;
        }
        // 原版倒置时以实体比例除去碰撞箱高度中的缩放。此处尚未缩放矩阵，须保留世界高度。
        if (deathTime <= 0 || !this.suppressDeathRotation(entity)) {
            super.setupRotations(entity, poseStack, ageInTicks, rotationYaw, partialTicks, 1.0F);
            return;
        }
        entity.deathTime = 0;
        try {
            super.setupRotations(entity, poseStack, ageInTicks, rotationYaw, partialTicks, 1.0F);
        } finally {
            entity.deathTime = deathTime;
        }
    }
}
