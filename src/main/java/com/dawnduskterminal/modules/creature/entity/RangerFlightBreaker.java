package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import twilightforest.entity.projectile.SeekerArrow;

/**
 * 森林游侠的箭打断飞行
 *
 * <p>命中飞行中的玩家并确实造成伤害时，每一次命中打断一次飞行：鞘翅的滑翔结束，
 * 创造飞行（含在生存模式下开放飞行的模组）关掉飞行开关。打断只针对这一次命中，
 * 飞行权限与飞行开关本身都不改，玩家可以立刻重新起飞，下一次命中再打断一次。
 *
 * <p>判定放在伤害结算之后：{@link LivingDamageEvent.Post} 只在伤害真正落到血量上之后触发，
 * 创造模式的免疫、盾牌完全挡下与零伤害都不会误打断。
 * 毒箭的药水伤害以同一支箭为来源，但伤害类型不是投掷物，判定里排除掉，
 * 否则中毒期间每一跳都会打断一次。
 */
public final class RangerFlightBreaker {
    private RangerFlightBreaker() {}

    public static void onLivingDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0F || !(event.getEntity() instanceof Player player)) {
            return;
        }
        // 飞行状态由服务端裁决，客户端只接收能力表
        if (player.level().isClientSide) {
            return;
        }
        DamageSource source = event.getSource();
        if (!source.is(DamageTypeTags.IS_PROJECTILE)) {
            return;
        }
        if (source.getDirectEntity() instanceof SeekerArrow arrow && arrow.getOwner() instanceof ForestRangerEntity) {
            interrupt(player);
        }
    }

    /**
     * 关掉滑翔与飞行开关
     *
     * <p>与 {@code ServerPlayer} 每刻收回飞行权限的写法相同：改开关后调用
     * {@link Player#onUpdateAbilities()}，由服务端把新的能力表发给客户端；
     * 客户端因此立刻失去飞行，而不是等下一次能力同步。
     */
    private static void interrupt(Player player) {
        if (player.isFallFlying()) {
            player.stopFallFlying();
        }
        Abilities abilities = player.getAbilities();
        if (abilities.flying) {
            abilities.flying = false;
            player.onUpdateAbilities();
        }
    }
}
