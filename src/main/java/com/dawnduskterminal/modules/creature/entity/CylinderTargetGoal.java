package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * 圆柱索敌：水平射程取跟随范围，竖直方向不因高度差缩短射程
 *
 * <p>原版 {@link NearestAttackableTargetGoal} 的射程是一颗 3D 球体。跟随范围取 100 格时，
 * 水平 95 格、高 40 格的玩家 3D 距离已是 103 格，不在球体内；高 5 格的傀儡更是连候选都不是，
 * 因为原版给非玩家目标只把搜索盒竖直放宽 4 格。本模组的索敌要求不限定高度差，
 * 因此这里改按圆柱判定：水平距离与竖直距离分别不超过跟随范围。
 *
 * <p>三处与超类不同，缺任何一处圆柱都不成立：
 *
 * <ol>
 *   <li>射程判定：超类交给 {@link TargetingConditions} 的是 3D 球体，这里换成「不设距离」并自行判定，
 *       否则水平 100 格、高 10 格的目标在候选阶段就被剔掉
 *   <li>{@link #getFollowDistance()}：超类的 {@code canContinueToUse} 用 3D 距离复核目标，
 *       这里返回圆柱的外接距离，否则已锁定的高处目标会被丢掉
 *   <li>{@link #getTargetSearchArea}：搜索盒竖直方向一起放宽，否则非玩家目标进不了候选列表
 * </ol>
 *
 * <p>潜行与隐身对手的可见度仍参与判定，与原版一致。
 */
public final class CylinderTargetGoal<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
    /** 可见度缩到极小时仍保留的距离，与 {@link TargetingConditions} 里的下限一致 */
    private static final double MIN_RANGE = 2.0D;

    private static final int DEFAULT_RANDOM_INTERVAL = 10;

    private final double searchRadiusLimit;

    /** 调用方附加的筛选条件，与阵营判定之类并列，可为空 */
    @Nullable
    private final Predicate<LivingEntity> filter;

    public CylinderTargetGoal(Mob mob, Class<T> targetType, boolean mustSee, @Nullable Predicate<LivingEntity> filter) {
        this(mob, targetType, DEFAULT_RANDOM_INTERVAL, mustSee, filter);
    }

    public CylinderTargetGoal(
            Mob mob,
            Class<T> targetType,
            int randomInterval,
            boolean mustSee,
            @Nullable Predicate<LivingEntity> filter) {
        this(mob, targetType, randomInterval, mustSee, filter, Double.POSITIVE_INFINITY);
    }

    public CylinderTargetGoal(
            Mob mob,
            Class<T> targetType,
            int randomInterval,
            boolean mustSee,
            @Nullable Predicate<LivingEntity> filter,
            double searchRadiusLimit) {
        super(mob, targetType, randomInterval, mustSee, false, null);
        this.searchRadiusLimit = searchRadiusLimit;
        this.filter = filter;
        // 距离交给 inRange：超类的 3D 球体会把圆柱内的目标剔掉，因此这里关掉它自己的距离判定
        this.targetConditions = TargetingConditions.forCombat().range(-1.0D).selector(this::acceptable);
    }

    /**
     * 水平与竖直距离是否都在给定范围内
     *
     * <p>潜行与隐身按玩家的可见度收缩范围，与原版发现目标时一致。
     * 抽成静态方法是为了能直接测，见 {@code gametest/ForestRangerTests}。
     */
    public static boolean inRange(Mob mob, LivingEntity candidate, double range) {
        double effective = Math.max(range * candidate.getVisibilityPercent(mob), MIN_RANGE);
        return withinCylinder(mob, candidate, effective);
    }

    /** 圆柱本身：水平距离与竖直距离分别不超过给定范围 */
    private static boolean withinCylinder(Mob mob, LivingEntity candidate, double range) {
        double dx = candidate.getX() - mob.getX();
        double dz = candidate.getZ() - mob.getZ();
        return dx * dx + dz * dz <= range * range && Math.abs(candidate.getY() - mob.getY()) <= range;
    }

    private boolean acceptable(LivingEntity candidate) {
        return inRange(this.mob, candidate, this.followRange()) && (this.filter == null || this.filter.test(candidate));
    }

    /** 跟随范围；属性随时可能被修改，因此每次都读 */
    private double followRange() {
        return this.mob.getAttributeValue(Attributes.FOLLOW_RANGE);
    }

    /**
     * 超类用 3D 距离复核射程，这里返回圆柱的外接距离
     *
     * <p>圆柱内的目标最远出现在水平与竖直同时取满处，即 {@code √2 × 范围}；
     * 真正的范围由 {@link #canContinueToUse} 里的圆柱判定负责。
     */
    @Override
    protected double getFollowDistance() {
        double range = super.getFollowDistance();
        return Math.hypot(range, range);
    }

    /** 竖直方向与水平方向一样放宽到跟随范围，原版只放宽 4 格 */
    @Override
    protected AABB getTargetSearchArea(double distance) {
        // 仅缩小候选检索范围，不改变锁定目标后的追击距离。
        double range = Math.min(this.followRange(), this.searchRadiusLimit);
        return this.mob.getBoundingBox().inflate(range, range, range);
    }

    /**
     * 已经锁定的目标也要按圆柱复核
     *
     * <p>超类的 3D 距离下限是圆柱的外接距离，因此水平 130 格的目标在超类看来仍在范围内。
     * 复核只量距离，不掺杂可见度与筛选条件：目标一旦被发现，蹲下或换形态都不该把它丢掉，
     * 原版的 {@code canContinueToUse} 同样只看距离。
     */
    @Override
    public boolean canContinueToUse() {
        LivingEntity current = this.mob.getTarget();
        if (current != null && !withinCylinder(this.mob, current, this.followRange())) {
            return false;
        }
        return super.canContinueToUse();
    }
}
