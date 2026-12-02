package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFItems;
import twilightforest.item.SeekerBowItem;

import java.util.EnumSet;

public final class ForestRangerEntity extends Monster {
    private static final int ATTACK_RANGE = 100;

    public ForestRangerEntity(EntityType<? extends ForestRangerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.FOLLOW_RANGE, ATTACK_RANGE)
                .add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new BowAttackGoal());
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.getAttribute(Attributes.FOLLOW_RANGE).removeModifier(RANDOM_SPAWN_BONUS_ID);
        this.setLeftHanded(false);
        if (this.getMainHandItem().isEmpty()) {
            ItemStack bow = new ItemStack(TFItems.SEEKER_BOW.get());
            var enchantments = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            EnchantmentHelper.enchantItem(
                    this.random,
                    bow,
                    5 + this.random.nextInt(21),
                    level.registryAccess(),
                    enchantments.getTag(EnchantmentTags.IN_ENCHANTING_TABLE));
            if (!bow.isEnchanted()) {
                bow.enchant(enchantments.getHolderOrThrow(Enchantments.POWER), 1);
            }
            this.setItemSlot(EquipmentSlot.MAINHAND, bow);
        }
        return data;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    @Nullable
    protected SoundEvent getDeathSound() {
        return null;
    }

    private boolean canShoot(LivingEntity target) {
        return target.isAlive()
                && this.distanceToSqr(target) <= ATTACK_RANGE * ATTACK_RANGE
                && this.getSensing().hasLineOfSight(target);
    }

    private void shoot(LivingEntity target) {
        ItemStack bow = this.getMainHandItem();
        if (!(this.level() instanceof ServerLevel level)
                || !(bow.getItem() instanceof SeekerBowItem seeker)
                || !this.canShoot(target)) {
            return;
        }
        ItemStack ammunition = PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.POISON);
        AbstractArrow arrow = seeker.customArrow(new Arrow(level, this, ammunition, bow), ammunition, bow);
        ((SeekerArrowAccess) arrow).ddt$setRangerTarget(target);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        Vec3 direction = target.getBoundingBox().getCenter().subtract(arrow.position());
        arrow.shoot(direction.x, direction.y, direction.z, 3.0F, 0.0F);
        if (level.addFreshEntity(arrow)) {
            this.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F / (this.random.nextFloat() * 0.4F + 0.8F));
        }
    }

    private final class BowAttackGoal extends Goal {
        private int cooldown;
        private float strafeDirection = 0.5F;
        private int strafeTicks;

        private BowAttackGoal() {
            this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = ForestRangerEntity.this.getTarget();
            return target != null
                    && target.isAlive()
                    && ForestRangerEntity.this.getMainHandItem().getItem() instanceof SeekerBowItem;
        }

        @Override
        public void start() {
            ForestRangerEntity.this.setAggressive(true);
        }

        @Override
        public void stop() {
            ForestRangerEntity.this.setAggressive(false);
            ForestRangerEntity.this.stopUsingItem();
            ForestRangerEntity.this.getNavigation().stop();
            this.cooldown = 0;
            this.strafeTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            ForestRangerEntity ranger = ForestRangerEntity.this;
            LivingEntity target = ranger.getTarget();
            if (target == null) {
                return;
            }
            ranger.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.cooldown = Math.max(0, this.cooldown - 1);
            if (!ranger.canShoot(target)) {
                ranger.stopUsingItem();
                if (ranger.tickCount % 10 == 0) {
                    ranger.getNavigation().moveTo(target, 1.2);
                }
                return;
            }

            ranger.getNavigation().stop();
            double distance = ranger.distanceToSqr(target);
            if (distance < 16.0 * 16.0) {
                if (++this.strafeTicks >= 20) {
                    this.strafeDirection = ranger.random.nextBoolean() ? 0.5F : -0.5F;
                    this.strafeTicks = 0;
                }
                ranger.getMoveControl().strafe(distance < 8.0 * 8.0 ? -0.5F : 0.0F, this.strafeDirection);
            }
            if (ranger.isUsingItem()) {
                if (ranger.getTicksUsingItem() >= BowItem.MAX_DRAW_DURATION) {
                    ranger.stopUsingItem();
                    ranger.shoot(target);
                    this.cooldown = ranger.level().getDifficulty() == Difficulty.HARD ? 20 : 40;
                }
            } else if (this.cooldown == 0) {
                ranger.startUsingItem(InteractionHand.MAIN_HAND);
            }
        }
    }
}
