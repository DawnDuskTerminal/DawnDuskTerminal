package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.entity.GhastEliteFireball;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class GhastExplosionTests {
    private GhastExplosionTests() {}

    private static LivingEntity target(GameTestHelper h) {
        var pig = h.spawnWithNoFreeWill(EntityType.PIG, 16, 16, 16);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pig.setHealth(100);
        return pig;
    }

    private static void tnt(ServerLevel level, Vec3 center, LivingEntity owner) {
        var tnt = new PrimedTnt(level, center.x, center.y, center.z, owner);
        tnt.setNoGravity(true);
        tnt.setDeltaMovement(Vec3.ZERO);
        tnt.setFuse(1);
        level.addFreshEntity(tnt);
        tnt.tick();
    }

    @GameTest(template = "ddt_large", batch = "tnt_cooldown")
    public static void equalAndStrongerTnt(GameTestHelper h) {
        var level = h.getLevel();
        var pig = target(h);
        var far = pig.position().add(6, 0, 0);
        var near = pig.position().add(4, 0, 0);
        tnt(level, far, null);
        float first = pig.getHealth();
        tnt(level, far, null);
        float second = pig.getHealth();
        tnt(level, near, null);
        float third = pig.getHealth();
        pig.discard();
        var control = target(h);
        tnt(level, near, null);
        float single = control.getHealth();
        com.dawnduskterminal.DawnDuskTerminal.LOGGER.info(
                "TNT 同刻对照：首次 {}，等额追加 {}，更强追加 {}，单独更强 {}。", first, second, third, single);
        h.assertTrue(
                first < 100 && first == second && third < second && Math.abs(third - single) < .001,
                "同刻等额爆炸不应重复扣血，更强的爆炸只应补足差额。");
        h.succeed();
    }

    @GameTest(template = "ddt_large", batch = "elite_cooldown")
    public static void eliteVolley(GameTestHelper h) {
        var pig = target(h);
        var owner = h.spawnWithNoFreeWill(EntityType.GHAST, 4, 16, 16);
        class Shot extends GhastEliteFireball {
            Shot() {
                super(h.getLevel(), owner, new Vec3(1, 0, 0));
            }

            void impact() {
                setPos(pig.position().add(2, 0, 0));
                onHit(new EntityHitResult(pig));
            }
        }
        for (int i = 1; i <= 3; i++) {
            new Shot().impact();
            h.assertTrue(
                    Math.abs(pig.getHealth() - (100 - 11.5F * i)) < .01,
                    "大恶魂的每枚火球应当独立结算一次爆炸伤害，剩余生命值为 " + pig.getHealth());
        }
        h.succeed();
    }
}
