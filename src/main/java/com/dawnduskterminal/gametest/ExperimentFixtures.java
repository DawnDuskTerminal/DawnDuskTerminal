package com.dawnduskterminal.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class ExperimentFixtures {
    private ExperimentFixtures() {}

    /** 同步假玩家的头部、身体与上一刻的姿态，保证视线射线与指定方向一致。 */
    static void aim(Player player, float yaw, float pitch) {
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        player.setOldPosAndRot();
    }

    /** 仅清理当前结构内除施法者以外的生物，避免干扰同批次的相邻测试。 */
    static void clearAround(GameTestHelper helper, Player caster) {
        for (LivingEntity stray : helper.getLevel()
                .getEntitiesOfClass(LivingEntity.class, helper.getBounds().deflate(0.5D), other -> other != caster)) {
            stray.discard();
        }
    }

    static Mob stillMob(Mob mob) {
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setDeltaMovement(Vec3.ZERO);
        return mob;
    }

    /** 按服务端每刻的执行顺序，先推进存活实体，再推进过程。 */
    static void tickProcess(Runnable process, int ticks, Entity... entities) {
        for (int i = 0; i < ticks; i++) {
            for (Entity entity : entities) {
                if (entity.isAlive()) {
                    entity.tick();
                }
            }
            process.run();
        }
    }
}
