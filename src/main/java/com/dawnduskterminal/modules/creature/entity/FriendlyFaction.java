package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Predicate;

/**
 * 友善阵营：与玩家同处一方、会主动攻击本模组敌怪的原版生物
 *
 * <p>铁傀儡与雪傀儡的目标选择里各写了一条「打所有 {@code Enemy}」，本模组继承 {@code Monster}
 * 的敌怪因此单方面挨打：它们原本只索敌玩家，被傀儡盯上时既不还手也不主动应对。这里给出同一份名单，
 * 由各敌怪在目标选择表里补一条「也打友善阵营」，敌对关系因而对称，与原版僵尸、骷髅对傀儡的关系一致。
 *
 * <p>名单只收会主动攻击敌怪的生物。村民与流浪商人站在友善一方，但不在此列：它们从不攻击敌怪，
 * 敌怪也不会学着僵尸去袭击村庄。
 */
public final class FriendlyFaction {
    /** 阵营成员 */
    private static final Set<EntityType<?>> MEMBERS = Set.of(EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM);

    private FriendlyFaction() {}

    /** 给定的实体是否属于友善阵营 */
    public static boolean isMember(@Nullable Entity entity) {
        return entity != null && MEMBERS.contains(entity.getType());
    }

    /** 给敌怪补一条索敌，不带附加条件 */
    public static void addTargetGoal(Mob mob, int priority) {
        addTargetGoal(mob, priority, candidate -> true);
    }

    /**
     * 给敌怪补一条索敌，并在阵营判定之外附加调用方自己的条件
     *
     * <p>优先级由调用方给出，通常排在索敌玩家之后，玩家仍是第一优先的目标。
     * {@code randomInterval} 取 10，与各敌怪索敌玩家那一档相同：不能每刻扫一遍整个索敌范围。
     */
    public static void addTargetGoal(Mob mob, int priority, Predicate<LivingEntity> filter) {
        mob.targetSelector.addGoal(
                priority,
                new NearestAttackableTargetGoal<>(
                        mob,
                        LivingEntity.class,
                        10,
                        false,
                        false,
                        candidate -> isMember(candidate) && filter.test(candidate)));
    }

    /**
     * 给敌怪补一条索敌，范围按圆柱判定
     *
     * <p>与 {@link #addTargetGoal(Mob, int)} 相同，区别是竖直方向不因高度差缩短射程，
     * 见 {@link CylinderTargetGoal}。森林游侠的 100 格索敌要求不限定高度差，因此用这一条。
     */
    public static void addCylinderTargetGoal(Mob mob, int priority) {
        mob.targetSelector.addGoal(
                priority, new CylinderTargetGoal<>(mob, LivingEntity.class, 10, false, FriendlyFaction::isMember));
    }
}
