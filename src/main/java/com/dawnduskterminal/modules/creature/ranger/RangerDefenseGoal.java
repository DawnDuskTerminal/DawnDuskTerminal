package com.dawnduskterminal.modules.creature.ranger;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

final class RangerDefenseGoal extends TargetGoal {
    private final ForestRangerEntity ranger;
    // 雇主受击与主动攻击的时间戳分别去重，仅在同一玩家实体实例内比较。
    private int lastDefense;
    private int lastAssist;
    private Player owner;

    RangerDefenseGoal(ForestRangerEntity ranger) {
        super(ranger, true);
        this.ranger = ranger;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        Player employer = ranger.contract.employer(ranger);
        if (owner != employer) {
            // 受击与攻击时间戳均以各自玩家实体的存活刻数为准。
            owner = employer;
            lastDefense = -1;
            lastAssist = -1;
        }
        if (owner == null || !owner.isAlive()) return false;
        if (owner.getLastHurtByMobTimestamp() != lastDefense) {
            lastDefense = owner.getLastHurtByMobTimestamp();
            if (select(owner.getLastHurtByMob())) return true;
        }
        if (owner.getLastHurtMobTimestamp() != lastAssist) {
            lastAssist = owner.getLastHurtMobTimestamp();
            return select(owner.getLastHurtMob());
        }
        return false;
    }

    private boolean select(LivingEntity candidate) {
        if (candidate == null
                || candidate == ranger
                || candidate.level() != ranger.level()
                || !candidate.isAlive()
                || !ranger.canAttack(candidate)
                || owner.isAlliedTo(candidate)
                || ranger.distanceToSqr(candidate) > getFollowDistance() * getFollowDistance()) return false;
        targetMob = candidate;
        return true;
    }

    @Override
    public void start() {
        ranger.setTarget(targetMob);
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = ranger.getTarget();
        if (target == null) target = targetMob;
        return owner != null
                && owner.isAlive()
                && ranger.contract.employer(ranger) == owner
                && target != null
                && target.level() == ranger.level()
                && super.canContinueToUse();
    }
}
