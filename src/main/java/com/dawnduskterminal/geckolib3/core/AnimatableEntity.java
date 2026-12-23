package com.dawnduskterminal.geckolib3.core;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.PhysicsManager;
import com.dawnduskterminal.client.animation.FrameMotion;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.controller.AnimationController;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.manager.AnimationData;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.core.processor.AnimationProcessor;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.resource.GeckoLibCache;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("unchecked,rawtypes")
public abstract class AnimatableEntity<E extends Entity> {
    private final AnimationData manager = new AnimationData();
    private final AnimationProcessor animationProcessor;

    protected final E entity;
    protected final PhysicsManager physicsManager;
    private final FrameMotion frameMotion = new FrameMotion();

    public FrameMotion frameMotion() {
        return frameMotion;
    }

    private AnimatedGeoModel currentModel;
    private AnimatedGeoModel committedModel;
    private AnimationFile committedAnimations;
    private boolean evaluating;
    private double seekTime;
    private double lastGameTickTime;

    public AnimatableEntity(E entity) {
        this.entity = entity;
        this.animationProcessor = new AnimationProcessor(this);
        this.physicsManager = new PhysicsManager();
    }

    /**
     * 注册动画控制器
     */
    public void addAnimationController(AnimationController value) {
        this.manager.addAnimationController(value);
    }

    public AnimationData getAnimationData() {
        return manager;
    }

    public abstract ResourceLocation getModelLocation();

    public abstract ResourceLocation getTextureLocation();

    public boolean setCustomAnimations(AnimationContext<?> ctx, @NotNull AnimationEvent<?> animationEvent) {
        float partial = animationEvent.getPartialTick();
        float yaw = entity instanceof LivingEntity living
                ? Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot) : 0;
        return submitFrame(ctx, animationEvent, getCurrentTick(animationEvent), Minecraft.getInstance().isPaused(),
                entity.getPosition(partial), yaw);
    }

    /** 同一实例的同刻渲染复用已提交姿态；换模时仍须为新骨骼求值一次。 */
    protected final boolean submitFrame(AnimationContext<?> ctx, AnimationEvent<?> event, double currentTick,
                                        boolean paused, Vec3 position, float yaw) {
        if (evaluating || !Double.isFinite(currentTick) || !updateModel() || animationProcessor.isModelRendererEmpty()) {
            return false;
        }
        AnimatedGeoModel model = getCurrentModel();
        AnimationFile animations = getAnimationFile();
        boolean resetVariables = committedModel == null || committedAnimations != animations;
        boolean rebind = committedModel != model || resetVariables;
        if (manager.startTick == -1) {
            manager.startTick = currentTick;
            lastGameTickTime = currentTick;
        }
        boolean frozen = paused && !manager.shouldPlayWhilePaused;
        if (frozen) {
            lastGameTickTime = currentTick;
            frameMotion.observePause(position, yaw);
        }
        double elapsed = Math.max(0, currentTick - lastGameTickTime);
        event.animationTick = seekTime;
        if (elapsed == 0 && !rebind) return false;

        evaluating = true;
        try {
            // 仅重绑几何时继续使用已初始化的变量；换动画时先清空，再写入本次同步状态。
            if (resetVariables) animationProcessor.resetAnimationStorage();
            beforeEvaluation();
            manager.tick = Math.max(manager.tick, currentTick);
            seekTime += elapsed;
            lastGameTickTime = Math.max(lastGameTickTime, currentTick);
            if (!frozen) codeAnimations(event);
            event.animationTick = seekTime;
            frameMotion.sample(seekTime, position, yaw);
            getPhysicsManager().update((float) seekTime);
            animationProcessor.tickAnimation(seekTime, event, ctx);
            committedModel = model;
            committedAnimations = animations;
            return true;
        } finally {
            evaluating = false;
        }
    }

    protected void beforeEvaluation() {
    }

    public void codeAnimations(AnimationEvent<?> customPredicate) {
    }

    public AnimationProcessor getAnimationProcessor() {
        return this.animationProcessor;
    }

    @Nullable
    protected AnimationFile getAnimationFile() {
        return GeckoLibCache.getInstance().getAnimations().get(getAnimationFileLocation());
    }

    @Nullable
    public Animation getAnimation(String name) {
        AnimationFile animation = getAnimationFile();
        if (animation == null) {
            DawnDuskTerminal.LOGGER.debug("{}: Could not find animation file. Please double check name.", this.getAnimationFileLocation());
            return null;
        }
        return animation.getAnimation(name);
    }

    public abstract ResourceLocation getAnimationFileLocation();

    public boolean updateModel() {
        var model = GeckoLibCache.getInstance().getGeoModels().get(getModelLocation());
        if (model == null) {
            return false;
        }
        if (this.currentModel == null || model != this.currentModel.geoModel()) {
            this.currentModel = new AnimatedGeoModel(model);
            this.animationProcessor.registerModelRenderer(this.currentModel.bones());
            physicsManager.reset();
        }
        return true;
    }

    @Nullable
    public AnimatedGeoModel getCurrentModel() {
        return currentModel;
    }

    public double getCurrentTick(AnimationEvent<?> animationEvent) {
        return frameTime(entity.tickCount, animationEvent.getPartialTick());
    }

    protected static double frameTime(int tickCount, float partialTick) {
        // 先提升整刻精度，避免长寿命实体在浮点加法中丢失帧内时刻。
        return (double) tickCount + partialTick;
    }

    public void setMolangQueries(double seekTime) {
    }

    public E getEntity() {
        return entity;
    }

    public double getSeekTime() {
        return seekTime;
    }

    public PhysicsManager getPhysicsManager() {
        return physicsManager;
    }
}
