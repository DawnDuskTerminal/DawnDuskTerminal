package com.dawnduskterminal.modules.equipment.entity;

import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** 仅受小飞蛾追击的敌怪临时获得此任务。敌怪原有的目标任务均可优先执行。 */
final class NightMothDefenseGoal extends Goal {
    private static final TargetingConditions VISIBLE =
            TargetingConditions.forCombat().range(6.0);
    private final Mob mob;
    // 追击同一敌怪的小飞蛾共用一个防御任务，最后一只离开后才可移除该任务。
    private final List<NightMothEntity> attackers = new ArrayList<>();

    @Nullable
    private NightMothEntity target;

    private NightMothDefenseGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    Mob defender() {
        return mob;
    }

    static NightMothDefenseGoal attach(Mob mob, NightMothEntity moth) {
        for (var entry : mob.targetSelector.getAvailableGoals()) {
            if (entry.getGoal() instanceof NightMothDefenseGoal existing) {
                existing.attackers.add(moth);
                return existing;
            }
        }
        var goal = new NightMothDefenseGoal(mob);
        goal.attackers.add(moth);
        mob.targetSelector.addGoal(Integer.MAX_VALUE - 1, goal);
        return goal;
    }

    void detach(NightMothEntity moth) {
        attackers.remove(moth);
        if (!attackers.isEmpty()) return;
        // 小飞蛾可能在敌怪执行任务时被移除，须等本次遍历结束后再修改目标选择器。
        var server = ((ServerLevel) mob.level()).getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (attackers.isEmpty()) mob.targetSelector.removeGoal(this);
        }));
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null) return false;
        target = mob.level().getNearestEntity(attackers, VISIBLE, mob, mob.getX(), mob.getY(), mob.getZ());
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && mob.getTarget() == target && attackers.contains(target) && VISIBLE.test(mob, target);
    }

    @Override
    public void start() {
        mob.setTarget(target);
    }

    @Override
    public void stop() {
        if (mob.getTarget() == target) mob.setTarget(null);
        target = null;
    }
}
