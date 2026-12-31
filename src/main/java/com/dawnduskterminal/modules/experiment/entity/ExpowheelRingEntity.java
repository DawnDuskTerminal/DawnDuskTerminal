package com.dawnduskterminal.modules.experiment.entity;

import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import com.dawnduskterminal.modules.ysm.ExpowheelYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.dawnduskterminal.registry.ParticleRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/** 博览之环随投掷者移动。物品留在原槽位，飞行实体只负责显示与接触判定。 */
public final class ExpowheelRingEntity extends Projectile implements YsmPackUser {
    public static final int DURATION = 10;
    private static final byte UNDECIDED = 0;
    private static final byte SINGLE = 1;
    private static final byte CONTINUOUS = 2;
    private static final EntityDataAccessor<Byte> DATA_MODE =
            SynchedEntityData.defineId(ExpowheelRingEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_ROLL =
            SynchedEntityData.defineId(ExpowheelRingEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_OFF_HAND =
            SynchedEntityData.defineId(ExpowheelRingEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> DATA_YSM =
            SynchedEntityData.defineId(ExpowheelRingEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private int age;
    private int side;
    private float width;
    // 客户端每四刻确认一次持续按压，服务端允许八刻的有效期；明确松开后不再接受续期。
    private int heldUntil;
    private boolean released;
    private boolean soundStarted;
    private boolean launched;
    private ItemStack weapon = ItemStack.EMPTY;

    public ExpowheelRingEntity(EntityType<? extends ExpowheelRingEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static ExpowheelRingEntity launch(Player player, InteractionHand hand) {
        var ring = new ExpowheelRingEntity(ExpowheelFleshbook.ORBIT.get(), player.level());
        ring.setOwner(player);
        boolean right = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        ring.side = right ? 1 : -1;
        ring.weapon = player.getItemInHand(hand).copy();
        ring.entityData.set(DATA_OFF_HAND, hand == InteractionHand.OFF_HAND);
        ring.chooseOrbit(player);
        ring.setPos(ring.orbit(player));
        return ring;
    }

    @Nullable
    public static ExpowheelRingEntity active(Player player) {
        return player
                .level()
                .getEntitiesOfClass(
                        ExpowheelRingEntity.class,
                        player.getBoundingBox().inflate(5),
                        ring -> !ring.isRemoved() && ring.getOwner() == player)
                .stream()
                .findFirst()
                .orElse(null);
    }

    public InteractionHand hand() {
        return entityData.get(DATA_OFF_HAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    public boolean continuous() {
        return entityData.get(DATA_MODE) == CONTINUOUS;
    }

    public boolean beginSound() {
        if (soundStarted || entityData.get(DATA_MODE) == UNDECIDED) return false;
        soundStarted = true;
        return true;
    }

    /** 松开后完成当前一圈。若客户端不再更新按键状态，服务端也会停止连转。 */
    public void setHeld(boolean held) {
        if (released) return;
        if (held) {
            heldUntil = tickCount + 8;
            entityData.set(DATA_MODE, CONTINUOUS);
        } else {
            released = true;
            if (!continuous()) entityData.set(DATA_MODE, SINGLE);
        }
    }

    private boolean repeating() {
        return continuous() && !released && tickCount <= heldUntil;
    }

    public float roll() {
        return entityData.get(DATA_ROLL);
    }

    private void chooseOrbit(Player player) {
        setYRot(player.getYRot());
        setXRot(player.getXRot());
        width = Mth.nextFloat(random, 0.94F, 1.14F);
        entityData.set(DATA_ROLL, Mth.nextFloat(random, -15, 15));
    }

    private Vec3 orbit(Player player) {
        // 第三刻经过准星射线，第八刻贴近背部。连续环绕时仅在首次出手与最终回收时向掌心过渡。
        double extent = launched ? 1 : Math.min(1, age / 2.0);
        if (!repeating()) extent = Math.min(extent, (DURATION - age) / 2.0);
        double phase = 2 * Math.PI * (age - 0.5) / DURATION;
        double forward = 1.05 + 2.1 * Math.sin(phase);
        double across = side * width * Math.cos(phase);
        var hand = player.getBoundingBox().getCenter().add(new Vec3(-side * 0.4, 0, 0).yRot((float)
                        Math.toRadians(-getYRot())));
        var orbit = player.getEyePosition().add(toWorld(new Vec3(-across, 0, forward)));
        return hand.lerp(orbit, extent).add(0, -getBbHeight() * 0.5, 0);
    }

    /** 轨道、轮面与余烬采用同一组发射角。局部正前方为 Z 轴正向。 */
    Vec3 toWorld(Vec3 offset) {
        return offset.zRot((float) Math.toRadians(-roll()))
                .xRot((float) Math.toRadians(-getXRot()))
                .yRot((float) Math.toRadians(-getYRot()));
    }

    private Vec3 toLocal(Vec3 offset) {
        return offset.yRot((float) Math.toRadians(getYRot()))
                .xRot((float) Math.toRadians(getXRot()))
                .zRot((float) Math.toRadians(roll()));
    }

    /** 环的位置由轨道决定。原版射弹会用初始零速度覆盖生成包中的俯仰与朝向。 */
    @Override
    public void lerpMotion(double x, double y, double z) {
        setDeltaMovement(x, y, z);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            // 飞轮贴身回收，降低余烬的上升速度，避免遮挡第一人称视野。
            ExpowheelEntity.spawnTrail(this, ParticleRegistry.EXPOWHEEL_RING_EMBER.get(), 3, 0.2);
            return;
        }
        if (!(getOwner() instanceof Player player)
                || !player.isAlive()
                || player.isSpectator()
                || player.level() != level()) {
            discard();
            return;
        }
        if (player.isUsingItem() && player.getUseItem().is(ExpowheelFleshbook.RING.get())) {
            discard();
            return;
        }
        if (SilenceEffect.blocksLaunch(player)
                || !ItemStack.isSameItemSameComponents(weapon, player.getItemInHand(hand()))) {
            setHeld(false);
        }
        age++;
        Vec3 from = getBoundingBox().getCenter();
        setPos(orbit(player));
        Vec3 to = getBoundingBox().getCenter();
        // 瞬移时只检测新位置，以免沿传送路径造成伤害。
        if (from.distanceToSqr(to) > 16) from = to;
        double radius = getBbWidth() * 0.5;
        double halfHeight = getBbHeight() * 0.5;
        var swept = new AABB(from, to).inflate(Math.hypot(radius, halfHeight));
        Vec3 motion = toLocal(from.subtract(to));
        for (var target : level().getEntitiesOfClass(LivingEntity.class, swept)) {
            if (target == player
                    || !target.isAlive()
                    || target.isSpectator()
                    || (target instanceof Player other && !player.canHarmPlayer(other))) continue;
            // 将目标投影到倾斜的轮面坐标系，沿两刻间的线段检查接触。
            var bounds = target.getBoundingBox();
            var center = toLocal(bounds.getCenter().subtract(to));
            var box = AABB.ofSize(
                            center,
                            span(bounds, toWorld(new Vec3(1, 0, 0))),
                            span(bounds, toWorld(new Vec3(0, 1, 0))),
                            span(bounds, getLookAngle()))
                    .inflate(radius, halfHeight, radius);
            if (!box.contains(motion)
                    && !box.contains(Vec3.ZERO)
                    && box.clip(motion, Vec3.ZERO).isEmpty()) continue;
            if (!EventHooks.onProjectileImpact(this, new EntityHitResult(target))) {
                strike((ServerLevel) level(), player, target);
            }
        }
        // 背部顶点的横向偏移为零，改变滚转角与短半轴不会使轮心横跳。
        if (age == 8 && repeating()) chooseOrbit(player);
        if (age >= DURATION) {
            if (repeating()) {
                age = 0;
                launched = true;
            } else {
                discard();
            }
        }
    }

    private static double span(AABB box, Vec3 axis) {
        return Math.abs(axis.x) * box.getXsize()
                + Math.abs(axis.y) * box.getYsize()
                + Math.abs(axis.z) * box.getZsize();
    }

    private void strike(ServerLevel level, Player player, LivingEntity target) {
        var source = new ContactDamage(this, player);
        float damage = EnchantmentHelper.modifyDamage(level, weapon, target, source, 4.0F);
        if (!target.hurt(source, damage)) return;
        float knockback = EnchantmentHelper.modifyKnockback(level, weapon, target, source, 0);
        if (knockback > 0) {
            target.knockback(knockback * 0.5, player.getX() - target.getX(), player.getZ() - target.getZ());
        }
        EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, weapon);
    }

    @Override
    public ItemStack getWeaponItem() {
        return weapon;
    }

    /** 仅本次飞环接触绕过受击冷却，其他玩家攻击仍按原版规则结算。 */
    private static final class ContactDamage extends DamageSource {
        ContactDamage(ExpowheelRingEntity ring, Player player) {
            super(ring.registryAccess().holderOrThrow(DamageTypes.PLAYER_ATTACK), ring, player);
        }

        // 飞环与投掷者是不同实体，但飞环接触仍属于直接近战攻击。
        @Override
        public boolean isDirect() {
            return true;
        }

        @Override
        public boolean is(TagKey<DamageType> tag) {
            return tag == DamageTypeTags.BYPASSES_COOLDOWN || super.is(tag);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_MODE, UNDECIDED);
        builder.define(DATA_ROLL, 0.0F);
        builder.define(DATA_OFF_HAND, false);
        builder.define(DATA_YSM, new CompoundTag());
    }

    @Override
    public EntityDataAccessor<CompoundTag> ysmData() {
        return DATA_YSM;
    }

    @Override
    public YsmModel defaultYsmModel() {
        return ExpowheelYsm.MAIN;
    }
}
