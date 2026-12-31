package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.EmissiveRenderTypes;
import com.dawnduskterminal.config.DdtConfig;
import com.dawnduskterminal.geckolib3.core.AnimatableEntity;
import com.dawnduskterminal.geckolib3.core.AnimationState;
import com.dawnduskterminal.geckolib3.core.PlayState;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.builder.AnimationBuilder;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType;
import com.dawnduskterminal.geckolib3.core.controller.AnimationController;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.core.molang.storage.VariableStorage;
import com.dawnduskterminal.geckolib3.core.molang.util.StringPool;
import com.dawnduskterminal.geckolib3.geo.IGeoEntity;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.animated.ILocationModel;
import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import com.dawnduskterminal.modules.creature.client.TestGhast592Pose;
import com.dawnduskterminal.modules.creature.client.TestGhast592Ribbons;
import com.dawnduskterminal.modules.ysm.TestGhast592Ysm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.dawnduskterminal.molang.runtime.HashMapStruct;
import com.dawnduskterminal.registry.AttachmentRegistry;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 一只实体的动画实例：几何、贴图、动画文件的三条路径，加上 YSM 的分层控制器
 *
 * <p>控制器按 YSM 的注册顺序摆放，顺序本身就是语义：
 *
 * <ol>
 *   <li>{@code pre_parallel0..7} 最先注册，作为基础层，主动画会覆盖它们写下的同一通道
 *   <li>{@code main} 居中，按实体状态挑片段
 *   <li>{@code parallel0..7} 最后注册，且控制器名以 {@code parallel_} 开头，因此它们的值是<strong>叠加</strong>在
 *       主动画之上的（{@code AnimationProcessor.tickAnimation} 对这类控制器做累加而不是覆盖）
 * </ol>
 *
 * <p>不存在于动画文件里的层不注册：注册了也只会每帧打一条「找不到片段」的日志。
 */
public abstract class YsmAnimatable<M extends Entity> extends AnimatableEntity<M> implements IGeoEntity {
    /** 实体持有动画，渲染器不保存实体索引；更换渲染器或模型包时替换原实例。 */
    public static <E extends Entity, A extends YsmAnimatable<E>> A cached(
            E entity, Object renderer, Function<E, A> factory) {
        AttachmentRegistry.ClientAnimation state =
                entity.getExistingDataOrNull(AttachmentRegistry.CLIENT_ANIMATION.get());
        A animation = resolve(state, entity, renderer, factory, YsmAnimatable::isCurrent);
        if (state == null || state.animation() != animation) {
            entity.setData(
                    AttachmentRegistry.CLIENT_ANIMATION.get(),
                    new AttachmentRegistry.ClientAnimation(renderer, animation));
        }
        return animation;
    }

    @SuppressWarnings("unchecked")
    static <E extends Entity, A extends YsmAnimatable<E>> A resolve(
            @Nullable AttachmentRegistry.ClientAnimation state,
            E entity,
            Object renderer,
            Function<E, A> factory,
            Predicate<A> current) {
        if (state == null || !(state.animation() instanceof YsmAnimatable<?> previous)) {
            return factory.apply(entity);
        }
        if (state.renderer().refersTo(renderer)
                && previous.generation == YsmPacks.generation()
                && current.test((A) previous)) {
            return (A) previous;
        }
        // 仅继承已消费的序号。实体此刻的序号可能包含离屏期间收到的新动作。
        A replacement = factory.apply(entity);
        previous.sounds.discard();
        ((YsmAnimatable<?>) replacement).seenAction = previous.seenAction;
        return replacement;
    }

    private final ResourceLocation model;
    private final long generation = YsmPacks.generation();
    private long swingSequence;

    public static void onAcceptedSwing(Mob entity) {
        AttachmentRegistry.ClientAnimation state =
                entity.getExistingDataOrNull(AttachmentRegistry.CLIENT_ANIMATION.get());
        if (state != null && state.animation() instanceof YsmAnimatable<?> animation) {
            animation.swingSequence++;
        }
    }

    long swingSequence() {
        return swingSequence;
    }

    @Nullable
    private final ResourceLocation animationFile;

    @Nullable
    private final ResourceLocation texture;

    @Nullable
    private final YsmPack pack;

    @Nullable
    private final YsmPacks.Selection selection;

    @Nullable
    private final YsmModel binding;

    private static boolean allowOverride(Entity entity) {
        return !(entity instanceof Mob mob && DeathRagdoll.active(mob));
    }

    private boolean isCurrent() {
        return selection == null || selection.current((YsmPackUser) entity, allowOverride(entity));
    }

    public final boolean overridden() {
        return selection != null && selection.override() != null;
    }

    public final RenderType renderType() {
        ResourceLocation texture = getTextureLocation();
        if (binding != null && binding.lighting() == YsmModel.Lighting.FLUID_STRIP) {
            return EmissiveRenderTypes.of(AnimatedStripTexture.frameOf(texture));
        }
        return RenderType.entityCutoutNoCull(texture);
    }

    public final int modelLight(int packedLight) {
        return binding != null && binding.lighting() == YsmModel.Lighting.FULL_BRIGHT
                ? LightTexture.FULL_BRIGHT
                : packedLight;
    }

    private final YsmHeadTracking headTracking = new YsmHeadTracking();

    @Nullable
    private TestGhast592Ribbons ribbons;

    private final YsmSounds<YsmAnimatable<M>> sounds =
            new YsmSounds<>(() -> entity == null ? 0 : entity.level().getGameTime(), YsmEntitySound::prepare);

    /** 已经处理过的外观开关序号 */
    private int seenRoaming;

    // 首次取得模型包时即使同步序号仍为零，也须读取当前漫游状态。
    private boolean roamingInitialized;
    private boolean warnedInvalidTowerForm;

    private Map<String, Double> syncedRoaming = Map.of();
    /** 已经处理过的动作序号 */
    private int seenAction;

    /** 正在播放的手动动作片段，{@code null} 表示没有 */
    @Nullable
    private String pendingClip;
    /** 没有长度的片段（例如 {@code statue} 这类姿态）按循环处理，直到下一个动作打断 */
    private boolean pendingLoop;

    private boolean pendingRestart;

    protected YsmAnimatable(
            M entity,
            @Nullable ResourceLocation model,
            @Nullable ResourceLocation animationFile,
            @Nullable ResourceLocation texture) {
        this(entity, model, animationFile, texture, null);
    }

    protected YsmAnimatable(M entity) {
        this(entity, null, null, null, null);
    }

    protected YsmAnimatable(M entity, YsmPack pack) {
        this(entity, null, null, null, pack);
    }

    private YsmAnimatable(
            M entity,
            @Nullable ResourceLocation model,
            @Nullable ResourceLocation animationFile,
            @Nullable ResourceLocation texture,
            @Nullable YsmPack pack) {
        super(entity);
        this.selection = entity instanceof YsmPackUser user
                ? YsmPacks.select(user, allowOverride(entity), YsmPacks::loadOverride)
                : null;
        this.binding = selection == null ? null : selection.binding();
        this.pack = selection == null ? pack : selection.pack();
        this.model = this.pack == null ? model : this.pack.model();
        this.animationFile = this.pack == null ? animationFile : this.pack.animation();
        this.texture = this.pack == null ? texture : this.pack.texture();
        if (this.model == null) {
            // 模型包路径写错时最典型的症状就是「只有阴影、看不到模型」：几何取不到，渲染层直接跳过
            DawnDuskTerminal.LOGGER.error(
                    "{} 没有可用的模型文件，实体只会留下阴影", entity.getType().toShortString());
        }
        this.registerControllers();
    }

    /**
     * 每帧入口：先把实体同步过来的外观开关与手动动作消费掉，再走动画流程
     *
     * <p>放在这里而不是各个渲染器里：所有模型包实体都靠同一个同步通道（值 + 递增序号），
     * 每帧检查序号是否变化，变了才应用，因此不需要逐帧写变量。
     */
    @Override
    public final boolean setCustomAnimations(AnimationContext<?> context, AnimationEvent<?> event) {
        if (entity instanceof Mob mob && DeathRagdoll.active(mob)) {
            if (super.getCurrentModel() == null) updateModel();
            return false;
        }
        return animate(context, event);
    }

    @Override
    public AnimatedGeoModel getCurrentModel() {
        var live = super.getCurrentModel();
        if (live != null && entity instanceof Mob mob && DeathRagdoll.active(mob)) {
            return DeathRagdoll.modelFor(mob, live, binding);
        }
        return live;
    }

    protected boolean animate(AnimationContext<?> context, AnimationEvent<?> event) {
        this.headTracking.restore();
        boolean updated = super.setCustomAnimations(context, event);
        var model = this.getCurrentModel();
        if (overridden() && binding != null && model != null) {
            for (String name : binding.hiddenBones()) {
                var bone = model.bones().get(name);
                if (bone != null) bone.setHidden(true);
            }
        }
        if (this.entity instanceof LivingEntity && model != null && model.head() != null) {
            this.headTracking.apply(model.head(), context.data());
        }
        if (updated && model != null && TestGhast592Ysm.MAIN.id().equals(packId())) {
            TestGhast592Pose.fit(model);
            if (ribbons == null || !ribbons.boundTo(model)) ribbons = new TestGhast592Ribbons(model);
            ribbons.update(frameMotion(), event.getAnimationTick(), (float) DdtConfig.ribbonSpeed());
        }
        return updated;
    }

    @Override
    protected void beforeEvaluation() {
        if (this.entity instanceof YsmPackUser user && (!selection.requested() || overridden())) {
            syncUser(user);
        }
        if (getAnimationData().isFirstTick && TowerGhastYsm.MAIN.id().equals(packId())) {
            setRoaming("roaming.size", TowerGhastYsm.initialSize(syncedRoaming));
        }
        if (TestGhast592Ysm.MAIN.id().equals(packId())) {
            setRoaming("forward", TestGhast592Pose.forward(frameMotion()));
        }
    }

    final void syncUser(YsmPackUser user) {
        int roamingSeq = user.roamingSeq();
        if (this.pack != null && (!this.roamingInitialized || roamingSeq != this.seenRoaming)) {
            this.roamingInitialized = true;
            this.seenRoaming = roamingSeq;
            this.syncedRoaming = new HashMap<>();
            YsmPackUser.parseRoaming(user.roamingBlob()).forEach((key, value) -> {
                YsmPack.RoamingOption option = this.pack.roamingOption(key);
                if (option == null) {
                    DawnDuskTerminal.LOGGER.warn("模型包 {} 没有声明外观开关 {}", this.packId(), key);
                } else {
                    this.syncedRoaming.put(option.variable(), syncedValue(option, value));
                }
            });
            this.applySyncedRoaming();
        }
        int actionSeq = user.actionSeq();
        if (actionSeq != this.seenAction) {
            this.seenAction = actionSeq;
            String key = user.actionKey();
            if (key.isEmpty()) {
                this.pendingClip = null;
                this.pendingRestart = false;
            } else {
                this.playOnce(key);
            }
        }
    }

    private double syncedValue(YsmPack.RoamingOption option, double value) {
        if ("roaming.type".equals(option.variable())
                && TowerGhastYsm.MAIN.id().equals(packId())
                && "range".equals(option.type())
                && option.min() == 0
                && option.max() == 2
                && option.step() == 1
                && value != 0
                && value != 1
                && value != 2) {
            if (!warnedInvalidTowerForm) {
                warnedInvalidTowerForm = true;
                DawnDuskTerminal.LOGGER.warn("模型包 {} 收到无效的形态值 {}，已恢复为形态 0。", packId(), value);
            }
            return 0;
        }
        return value;
    }

    private void applySyncedRoaming() {
        this.syncedRoaming.forEach(this::setRoaming);
    }

    /** 主动画此刻应播放的片段名；返回 null 表示不播 */
    @Nullable
    protected abstract String mainClip(AnimationEvent<YsmAnimatable<M>> event);

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void addAnimationController(AnimationController controller) {
        controller.registerSoundListener(sounds);
        super.addAnimationController(controller);
    }

    void emitParticles(YsmParticles particles) {
        particles.spawn(entity);
    }

    private void registerControllers() {
        for (int index = 0; index < 8; index++) {
            this.loopIfPresent("pre_parallel_" + index, "pre_parallel" + index);
        }
        this.addAnimationController(new AnimationController<>(this, "main", 2, this::mainState));
        ResourceLocation file = this.getAnimationFileLocation();
        if (this.entity instanceof LivingEntity living
                && file != null
                && YsmPacks.animations(file).animations().keySet().stream()
                        .anyMatch(name ->
                                name.startsWith("hold_") || name.startsWith("use_") || name.startsWith("swing"))) {
            new YsmHandAnimations(this, living).register();
        }
        for (int index = 0; index < 8; index++) {
            this.loopIfPresent("parallel_" + index, "parallel" + index);
        }
        if (!overridden()) registerHostControllers();
        // 手动动作最后注册：控制器名不是 parallel_，因此它覆盖主动画与并行层，播完即退
        this.addAnimationController(new AnimationController<>(this, "extra", 2, this::extraState));
    }

    /** 宿主专用的自动层必须先于手动层注册，不能作用于其他骨架。 */
    protected void registerHostControllers() {}

    /** 请求播放声明的按钮动作或合并后的实际片段。 */
    public boolean playOnce(String key) {
        String clip = this.pack == null ? key : this.pack.extraClip(key);
        if (clip == null) {
            DawnDuskTerminal.LOGGER.warn("模型包 {} 没有手动动作 {}。", this.packId(), key);
            return false;
        }
        Animation animation = this.getAnimation(clip);
        if (animation == null) {
            DawnDuskTerminal.LOGGER.warn("动画文件里找不到片段 {}", clip);
            return false;
        }
        this.pendingClip = clip;
        this.pendingRestart = true;
        this.pendingLoop = animation.animationLength <= 0.0D;
        return true;
    }

    /**
     * 写一个外观开关的取值，例如 {@code hat=1}、{@code cloth=2}
     *
     * <p>模型包的 {@code pre_parallel2} 读 {@code v.roaming.<键>} 决定部件缩放，因此这里写的就是
     * Molang 的 {@code v}（scoped 存储）。{@code roaming.*} 走结构体，{@code cloth} / {@code read}
     * 这类是顶层变量，两种都支持。
     */
    public void setRoaming(String variable, double value) {
        VariableStorage storage = (VariableStorage) this.getAnimationProcessor().getPublicVariableStorage();
        if (variable.startsWith("roaming.")) {
            int roamingKey = StringPool.computeIfAbsent("roaming");
            HashMapStruct struct =
                    storage.getScoped(roamingKey) instanceof HashMapStruct current ? current : new HashMapStruct();
            struct.putProperty(StringPool.computeIfAbsent(variable.substring("roaming.".length())), value);
            storage.setScoped(roamingKey, struct);
        } else {
            storage.setScoped(StringPool.computeIfAbsent(variable), value);
        }
    }

    /** 本实体绑定的模型包；非模型包的实体返回 null */
    @Nullable
    public YsmPack pack() {
        return this.pack;
    }

    /** 本实体绑定的模型包 id；非模型包的实体返回 null */
    @Nullable
    public ResourceLocation packId() {
        return this.pack == null ? null : this.pack.id();
    }

    /** 手动动作是否正在播放 */
    public boolean isPlayingAction() {
        return this.pendingClip != null;
    }

    private PlayState extraState(AnimationEvent<YsmAnimatable<M>> event) {
        if (this.pendingClip == null) {
            return PlayState.STOP;
        }
        if (this.pendingRestart) {
            event.getController().markNeedsReload();
            this.pendingRestart = false;
        } else if (!this.pendingLoop && event.getController().getAnimationState() == AnimationState.STOPPED) {
            // 过渡与未获准执行的更新均可能推迟末帧交付，以控制器实际完成为准。
            this.pendingClip = null;
            return PlayState.STOP;
        }
        event.getController()
                .setAnimation(new AnimationBuilder()
                        .addAnimation(
                                this.pendingClip,
                                this.pendingLoop
                                        ? ILoopType.EDefaultLoopTypes.LOOP
                                        : ILoopType.EDefaultLoopTypes.PLAY_ONCE));
        return PlayState.CONTINUE;
    }

    protected ILoopType mainLoop(String clip) {
        return ILoopType.EDefaultLoopTypes.LOOP;
    }

    private PlayState mainState(AnimationEvent<YsmAnimatable<M>> event) {
        String clip = overridden() ? overrideClip(event) : this.mainClip(event);
        if (clip == null || !hasClip(clip)) {
            return PlayState.STOP;
        }
        ILoopType loop = overridden() ? getAnimation(clip).loop : this.mainLoop(clip);
        event.getController().setAnimation(new AnimationBuilder().addAnimation(clip, loop));
        return PlayState.CONTINUE;
    }

    final boolean selectsDeathClip(boolean dying) {
        return dying && hasClip("death");
    }

    @Nullable
    private String overrideClip(AnimationEvent<?> event) {
        if (entity instanceof LivingEntity living) {
            if (selectsDeathClip(living.isDeadOrDying())) return "death";
            if (living.hurtTime > 0 && hasClip("attacked")) return "attacked";
            if (living.isSprinting() && hasClip("run")) return "run";
            if ((event.getLimbSwingAmount() > 0.05F || living.getDeltaMovement().horizontalDistance() > 0.02D)
                    && hasClip("walk")) return "walk";
        }
        if (hasClip("idle")) return "idle";
        return hasClip("main") ? "main" : null;
    }

    /** 片段存在才注册；层在第一帧之前就固定下来，避免逐帧判断 */
    private void loopIfPresent(String controllerName, String clip) {
        if (!this.hasClip(clip)) {
            return;
        }
        var controller = new AnimationController<>(this, controllerName, 0, event -> {
            event.getController()
                    .setAnimation(new AnimationBuilder().addAnimation(clip, ILoopType.EDefaultLoopTypes.LOOP));
            return PlayState.CONTINUE;
        });
        if (this.pack != null && clip.equals("pre_parallel2")) {
            // 外观层的零帧会写入默认值；只在初始化完成时恢复显式同步项，后续仍由脚本推进。
            controller.afterZeroFrame(this::applySyncedRoaming);
        }
        this.addAnimationController(controller);
    }

    protected final boolean hasClip(String clip) {
        ResourceLocation file = this.getAnimationFileLocation();
        if (file == null) {
            return false;
        }
        return YsmPacks.animations(file).getAnimation(clip) != null;
    }

    /**
     * 先把几何与动画读进缓存，再交给基类切换模型
     *
     * <p>{@link AnimatableEntity#updateModel} 只查缓存，不负责解析文件；几何与动画是运行期读的资源，
     * 这里是唯一的装载点，缺少这一步的后果是「实体渲染出来但永远是静止的初始姿势」。
     *
     * <p>装载的是 {@link #getModelLocation()} 与 {@link #getAnimationFileLocation()}，
     * <strong>不是构造时写死的那两个</strong>：一个实体可以按状态换几何（弦的小型与大型、
     * 恶果的普通与持块），这两个 getter 才是「这一帧真正要用的文件」。
     * 早先按构造参数装载，于是变体用到的第二份几何永远没进缓存，渲染器拿不到模型、整帧一个顶点都不画。
     */
    @Override
    public boolean updateModel() {
        ResourceLocation model = this.getModelLocation();
        if (model != null) {
            YsmPacks.geometry(model);
        }
        ResourceLocation animations = this.getAnimationFileLocation();
        if (animations != null) {
            YsmPacks.animations(animations);
        }
        return super.updateModel();
    }

    @Override
    public ResourceLocation getModelLocation() {
        return this.model;
    }

    @Override
    public ResourceLocation getTextureLocation() {
        return this.texture;
    }

    @Override
    public ResourceLocation getAnimationFileLocation() {
        return this.animationFile;
    }

    @Override
    public ILocationModel getGeoModel() {
        return this.getCurrentModel();
    }

    @Override
    public void setYsmModel(String modelId, String texture) {
        // 换包由服务端同步快照控制，模型脚本不能改写宿主选择。
    }

    @Override
    public void updateRoamingVars(Object2FloatOpenHashMap<String> roamingVars) {
        // 声明过的外观变量由 syncUser 在求值前写入。
    }
}
