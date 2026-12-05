package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.entity.ai.navigation.PathNavigation;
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
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFItems;
import twilightforest.item.SeekerBowItem;

import java.util.EnumSet;

public final class ForestRangerEntity extends Monster {
    private static final int ATTACK_RANGE = 100;
    private static final double MIN_AIM_DOT = Math.cos(Math.toRadians(10.0));
    /** 沿攀爬方块上行时每刻的抬升速度，与原版贴梯子时的抬升一致 */
    private static final double CLIMB_UP_SPEED = 0.2D;

    /**
     * 外观：几何、贴图与动画各成一套
     *
     * <p>外观只在出生时随机定格一次，序号写进同步数据与存档，只在末尾追加。
     * {@link #FOREST_RANGER_2} 的动画文件只覆盖它自己有改动的片段，其余片段沿用作基础外观的那一份，
     * 合并规则见 {@code client/ForestRangerRenderer}。
     */
    public enum Appearance {
        FOREST_RANGER,
        FOREST_RANGER_2;

        /** {@link #values()} 的缓存，避免每次读取外观时复制一次数组 */
        private static final Appearance[] VALUES = values();

        /** 由同步数据或存档中的数值取得外观，越界时按基础外观处理 */
        public static Appearance of(int ordinal) {
            return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : FOREST_RANGER;
        }

        /** 出生时随机挑一个外观 */
        public static Appearance random(RandomSource random) {
            return VALUES[random.nextInt(VALUES.length)];
        }
    }

    private static final EntityDataAccessor<Byte> DATA_APPEARANCE =
            SynchedEntityData.defineId(ForestRangerEntity.class, EntityDataSerializers.BYTE);

    public ForestRangerEntity(EntityType<? extends ForestRangerEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_APPEARANCE, (byte) Appearance.FOREST_RANGER.ordinal());
    }

    /** 当前外观；客户端读到的是服务端同步下来的值 */
    public Appearance getAppearance() {
        return Appearance.of(this.entityData.get(DATA_APPEARANCE));
    }

    public void setAppearance(Appearance appearance) {
        this.entityData.set(DATA_APPEARANCE, (byte) appearance.ordinal());
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new ClimbNavigation(this, level);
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
        // 100 格索敌不限定高度差：按圆柱判定，见 CylinderTargetGoal
        this.targetSelector.addGoal(2, new CylinderTargetGoal<>(this, Player.class, true, null));
        // 铁傀儡一类的友善阵营原本可以单方面开打，这里补上还手的另一半，见 FriendlyFaction
        FriendlyFaction.addCylinderTargetGoal(this, 3);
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
        this.setAppearance(Appearance.random(this.random));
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
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Appearance", (byte) this.getAppearance().ordinal());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // 存档里没有这一项的是加入外观之前刷出来的实体，按基础外观处理
        this.setAppearance(Appearance.of(tag.getByte("Appearance")));
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    /**
     * 攀爬：沿寻路向上时给竖直速度
     *
     * <p>原版只在实体按着方向键、跳跃或贴着攀爬方块侧面的墙时才给抬升，怪物没有这些都靠不住的输入；
     * 这里按寻路意图接管：路径的下一格在上方就按原版的抬升速度上爬 0.2 格每刻，
     * 往下与横向交给原版，下滑速度由它夹在 0.15 格每刻。
     *
     * <p>动画由 {@code ForestRangerRenderer} 按位移方向选 {@code ladder_up}、{@code ladder_down}
     * 与 {@code ladder_stillness}：上爬时 dy 为正，下滑时 dy 为负，站住不动时 dy 为零。
     */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!this.onClimbable() || !this.climbsUpwards()) {
            return;
        }
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.x, CLIMB_UP_SPEED, motion.z);
    }

    /** 寻路的下一格是否在上方 */
    private boolean climbsUpwards() {
        Path path = this.getNavigation().getPath();
        return path != null && !path.isDone() && path.getNextNodePos().getY() > this.getBlockY();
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

    @Override
    protected float tickHeadTurn(float bodyYaw, float movement) {
        if (this.level().isClientSide
                && this.isAggressive()
                && this.getUseItem().getItem() instanceof SeekerBowItem) {
            // 拉弓横移时，模型沿用服务端同步的射击朝向。
            this.setYBodyRot(this.getYRot());
            return movement;
        }
        return super.tickHeadTurn(bodyYaw, movement);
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
            ranger.lookAt(target, 30.0F, 30.0F);
            ranger.setYBodyRot(ranger.getYRot());
            double distance = ranger.distanceToSqr(target);
            if (distance < 16.0 * 16.0) {
                if (++this.strafeTicks >= 20) {
                    this.strafeDirection = ranger.random.nextBoolean() ? 0.5F : -0.5F;
                    this.strafeTicks = 0;
                }
                ranger.getMoveControl().strafe(distance < 8.0 * 8.0 ? -0.5F : 0.0F, this.strafeDirection);
            }
            Vec3 aim = target.position().subtract(ranger.position());
            if (Vec3.directionFromRotation(0, ranger.getYRot()).dot(aim) < aim.horizontalDistance() * MIN_AIM_DOT) {
                return;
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
