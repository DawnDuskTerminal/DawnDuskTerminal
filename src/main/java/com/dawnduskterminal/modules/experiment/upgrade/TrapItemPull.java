package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.modules.experiment.network.TowerToolPulsePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

/** 陷阱符文仅在捕获时检查准星，随后逐刻牵引原掉落物，碰撞和拾取仍由原版处理。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public record TrapItemPull(ServerPlayer player, long until, boolean tool) {
    private static final double MAX_SPEED = 0.24;
    private static final double RANGE_SQUARED = GhastTrapProcess.LENGTH * GhastTrapProcess.LENGTH;

    /** 返回牵引路径上最远的掉落物位置，供只吸到物品的挥击定位粒子。 */
    @Nullable
    static Vec3 capture(ServerPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        Vec3 farthest = null;
        double farthestDistance = 0;
        var level = player.serverLevel();
        var pull = new TrapItemPull(
                player,
                level.getGameTime() + GhastTrapProcess.TOTAL_TICKS,
                UpgradeSlot.isTool(player.getMainHandItem()));
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(eye, target).inflate(1.25))) {
            AABB box = item.getBoundingBox().inflate(1.0);
            double distance = eye.distanceToSqr(item.position());
            if (!item.isAlive()
                    || item.isPassenger()
                    || distance > RANGE_SQUARED
                    || (!box.contains(target) && box.clip(eye, target).isEmpty())
                    || !player.hasLineOfSight(item)
                    || !pull.steer(item)) continue;
            item.setData(Experiment036.TRAP_PULL, pull);
            if (distance > farthestDistance) {
                farthestDistance = distance;
                farthest = item.position();
            }
        }
        return farthest;
    }

    @SubscribeEvent
    public static void beforeMove(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ItemEntity item) || item.level().isClientSide) return;
        var pull = item.getExistingDataOrNull(Experiment036.TRAP_PULL);
        if (pull == null) return;
        var player = pull.player;
        long now = item.level().getGameTime();
        if (now >= pull.until
                || !player.isAlive()
                || player.isSpectator()
                || player.level() != item.level()
                || item.isPassenger()
                || player.getEyePosition().distanceToSqr(item.position()) > RANGE_SQUARED
                || !pull.steer(item)) {
            item.removeData(Experiment036.TRAP_PULL);
        } else if (pull.tool && now % 4 == 0) {
            TowerToolPulsePayload.send(player);
        }
    }

    private boolean steer(ItemEntity item) {
        Vec3 delta = player.getBoundingBox().getCenter().subtract(item.position());
        double distance = delta.length();
        if (distance < 0.3) {
            item.setDeltaMovement(Vec3.ZERO);
            item.hasImpulse = true;
            return false;
        }
        // 远处限速，接近玩家时沿用 066 的比例减速。仅补偿本刻重力，不改变实体的重力开关。
        Vec3 step = delta.scale(Math.min(GhastTrapProcess.PULL, MAX_SPEED / distance));
        if (!item.isInWater() && !item.isInLava()) step = step.add(0, item.getGravity(), 0);
        item.setDeltaMovement(step);
        item.hasImpulse = true;
        return true;
    }
}
