package com.dawnduskterminal.modules.creature.ghast;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.content.GhastElite;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * 大恶魂的火球：<strong>不与其他弹体相撞</strong>、<strong>不造成直接命中伤害</strong>、<strong>爆炸威力为 2</strong>、
 * <strong>爆炸伤害不受目标受击冷却限制</strong>
 *
 * <p>实现方式参照暮色森林的 {@code UrGhastFireball}：本类自带威力常量并重写 {@code onHit}，
 * 先按命中类型分派（命中生物、命中方块并触发 {@code PROJECTILE_LAND} 游戏事件），
 * 再以自身威力执行爆炸，最后丢弃实体。
 *
 * <p>三枚火球分别触发原版爆炸结算。专用伤害类型带有 {@code minecraft:bypasses_cooldown} 标签，
 * 因此三次等额伤害均可生效。普通爆炸在受击冷却期间只补足高于上一次伤害的差额。
 */
public class GhastEliteFireball extends LargeFireball {
    /** 爆炸威力：原版恶魂为 1，此处取两倍以匹配首领定位。公开以供游戏测试断言该数值 */
    public static final int EXPLOSION_POWER = 2;

    /** 列入 {@code minecraft:bypasses_cooldown} 标签，见 data/dawnduskterminal/damage_type/ghast_elite_explosion.json */
    public static final ResourceKey<DamageType> EXPLOSION_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("ghast_elite_explosion"));

    public GhastEliteFireball(EntityType<? extends GhastEliteFireball> type, Level level) {
        super(type, level);
    }

    /**
     * 出膛方式与 {@code AbstractHurtingProjectile(EntityType, LivingEntity, Vec3, Level)} 一致：
     * 方向归一化后按 {@code accelerationPower}（0.1）起飞，{@code hasImpulse} 置为真，
     * 此后每 tick 自行加速，速度因此与原版恶魂、暮色恶魂的火球一致。
     */
    public GhastEliteFireball(Level level, LivingEntity owner, Vec3 direction) {
        super(GhastElite.GHAST_ELITE_FIREBALL.get(), level);
        this.setOwner(owner);
        this.setRot(owner.getYRot(), owner.getXRot());
        this.setDeltaMovement(direction.normalize().scale(this.accelerationPower));
        this.hasImpulse = true;
    }

    /** 不与其他弹体相撞：一轮齐射三颗，相互碰撞会在途中将彼此抵消 */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return !(entity instanceof AbstractHurtingProjectile) && super.canHitEntity(entity);
    }

    /** 不造成直接命中伤害，理由见类注释 */
    @Override
    protected void onHitEntity(EntityHitResult result) {}

    @Override
    protected void onHit(HitResult result) {
        switch (result.getType()) {
            case ENTITY -> {
                this.onHitEntity((EntityHitResult) result);
                this.level()
                        .gameEvent(GameEvent.PROJECTILE_LAND, result.getLocation(), GameEvent.Context.of(this, null));
            }
            case BLOCK -> {
                BlockHitResult blockHit = (BlockHitResult) result;
                this.onHitBlock(blockHit);
                this.level()
                        .gameEvent(
                                GameEvent.PROJECTILE_LAND,
                                blockHit.getBlockPos(),
                                GameEvent.Context.of(this, this.level().getBlockState(blockHit.getBlockPos())));
            }
            default -> {
                // 未命中任何目标时不产生爆炸
                return;
            }
        }

        if (!this.level().isClientSide) {
            Level level = this.level();
            Vec3 center = this.position();
            DamageSource source = level.damageSources().source(EXPLOSION_DAMAGE, this, this.getOwner());
            boolean grief = EventHooks.canEntityGrief(level, this.getOwner());
            level.explode(
                    this,
                    source,
                    null,
                    center.x,
                    center.y,
                    center.z,
                    EXPLOSION_POWER,
                    grief,
                    Level.ExplosionInteraction.MOB);

            this.discard();
        }
    }
}
