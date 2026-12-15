package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

final class RangerDefenseGoal extends TargetGoal {
    private final ForestRangerEntity ranger;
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
        owner = ranger.contract.employer(ranger);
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
        return ranger.contract.owns(owner) && super.canContinueToUse();
    }
}
