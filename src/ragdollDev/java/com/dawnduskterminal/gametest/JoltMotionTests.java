package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.GhastFruity;
import com.dawnduskterminal.modules.creature.content.LivingArmor;
import com.dawnduskterminal.modules.creature.content.Strings;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;

import java.util.LinkedHashMap;
import java.util.List;

@GameTestHolder("dawnduskterminaljoltrigs")
@PrefixGameTestTemplate(false)
public final class JoltMotionTests {
    @GameTest(template = "ddt_large", batch = "jolt_turn", timeoutTicks = 60)
    public static void dyingBodiesKeepWrappedTurnWithoutTranslation(GameTestHelper helper) {
        var small = helper.spawn(Strings.STRING.get(), new Vec3(5, 9, 25));
        var large = helper.spawn(Strings.STRING.get(), new Vec3(24, 9, 25));
        small.setVariant(false, 1);
        large.setVariant(true, 1);
        List<Mob> sources = List.of(
                helper.spawn(LivingArmor.LIVING_ARMOR.get(), new Vec3(5, 8, 5)),
                helper.spawn(GhastFruity.GHASTFRUITY.get(), new Vec3(24, 8, 5)),
                helper.spawn(GhastElite.GHAST_ELITE.get(), new Vec3(16, 21, 16)),
                small,
                large);
        for (var source : sources) {
            source.setNoAi(true);
            source.setNoGravity(true);
        }
        helper.runAfterDelay(3, () -> {
            for (var source : sources) {
                source.yBodyRotO = 175;
                source.yBodyRot = -175;
                source.hurt(helper.getLevel().damageSources().genericKill(), 1000);
                source.setDeltaMovement(Vec3.ZERO);
                helper.assertTrue(source.isDeadOrDying(), "致命伤未生效。" + source.getType());
            }
        });
        helper.runAfterDelay(4, () -> {
            var frames = new LinkedHashMap<RagdollCorpseEntity, RagdollCorpseEntity.Frame>();
            var area = AABB.ofSize(helper.absoluteVec(new Vec3(16, 16, 16)), 32, 32, 32);
            for (var source : sources) {
                var matches = helper.getLevel()
                        .getEntitiesOfClass(
                                RagdollCorpseEntity.class,
                                area,
                                body -> body.currentPose() != null
                                        && source.getUUID()
                                                .equals(body.currentPose().source()));
                helper.assertTrue(matches.size() == 1, "未产生唯一的尸体。" + source.getType());
                var body = matches.getFirst();
                helper.assertTrue(RagdollPhysicsWorld.ownsJoltRig(body), "尸体未由 Jolt 接管。");
                frames.put(body, body.currentPose());
            }
            helper.runAfterDelay(RagdollCorpseEntity.SNAPSHOT_INTERVAL, () -> {
                frames.forEach((body, first) -> {
                    var next = body.currentPose();
                    var id = first.skeleton().id();
                    float turn = new Quaternionf(next.parts().getFirst().rotation())
                            .div(first.parts().getFirst().rotation())
                            .y;
                    double drift = center(first).subtract(center(next)).horizontalDistance();
                    DawnDuskTerminal.LOGGER.info("JOLT_TURN {} turn={} drift={}", id, turn, drift);
                    helper.assertTrue(turn < -0.05F && turn > -0.25F, id + " 的转身方向或幅度异常：" + turn);
                    helper.assertTrue(drift < 0.001, id + " 的转身引入了额外平移动量：" + drift);
                    body.discard();
                });
                helper.succeed();
            });
        });
    }

    private static Vec3 center(RagdollCorpseEntity.Frame frame) {
        Vec3 sum = Vec3.ZERO;
        double mass = 0;
        for (int i = 0; i < frame.parts().size(); i++) {
            var part = frame.parts().get(i);
            double weight = frame.skeleton().bone(i).shape().mass();
            sum = sum.add(part.x() * weight, part.y() * weight, part.z() * weight);
            mass += weight;
        }
        return frame.root().add(sum.scale(1 / mass));
    }
}
