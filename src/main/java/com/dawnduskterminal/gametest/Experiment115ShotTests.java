package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.e115.Experiment115Shot;
import com.dawnduskterminal.modules.experiment.e115.content.Experiment115Pillar;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.Experiment115Block;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class Experiment115ShotTests {
    private static final class Flight implements GameTestListener {
        private final List<Vec3> samples = new ArrayList<>();
        // 全局事件总线不会随测试结束而清空，成功与失败回调均须用注册时的监听器实例解除订阅。
        private final Consumer<EntityJoinLevelEvent> join;
        private final Consumer<ProjectileImpactEvent> impact;
        private final Consumer<ExplosionEvent.Detonate> detonate;
        private final Vec3 targetCenter;
        // 仅在入场时按世界和起点筛选，后续撞击与爆炸必须来自同一射弹实例。
        private Experiment115Shot shot;
        private boolean hitTarget;
        private Vec3 explosion;

        Flight(GameTestHelper helper, Vec3 start, Entity target) {
            targetCenter = target.getBoundingBox().getCenter();
            join = event -> {
                if (shot == null
                        && event.getLevel() == helper.getLevel()
                        && event.getEntity() instanceof Experiment115Shot candidate
                        && candidate.position().equals(start)) {
                    shot = candidate;
                }
            };
            impact = event -> {
                if (event.getProjectile() == shot && event.getRayTraceResult() instanceof EntityHitResult hit) {
                    hitTarget = hit.getEntity() == target;
                }
            };
            detonate = event -> {
                if (shot != null
                        && event.getLevel() == helper.getLevel()
                        && event.getExplosion().getDirectSourceEntity() == shot) {
                    explosion = event.getExplosion().center();
                }
            };
            helper.testInfo.addListener(this);
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, join);
            NeoForge.EVENT_BUS.addListener(ProjectileImpactEvent.class, impact);
            NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, detonate);
            helper.onEachTick(() -> {
                if (shot != null && !shot.isRemoved()) {
                    samples.add(shot.position().subtract(start));
                }
            });
        }

        void assertImpact(GameTestHelper helper) {
            helper.assertTrue(hitTarget, "柱顶发射的射弹应当直接命中指定的雪傀儡。");
            helper.assertTrue(explosion != null, "柱顶发射的射弹应当引发爆炸。");
            double miss = explosion.distanceTo(targetCenter);
            helper.assertTrue(miss < 1.5, "爆炸中心距目标中心应当不足一格半，实测距离为 " + miss);
            helper.assertTrue(shot.isRemoved(), "射弹爆炸后应当被移除。");
        }

        private void unregister() {
            NeoForge.EVENT_BUS.unregister(join);
            NeoForge.EVENT_BUS.unregister(impact);
            NeoForge.EVENT_BUS.unregister(detonate);
        }

        @Override
        public void testPassed(GameTestInfo test, GameTestRunner runner) {
            unregister();
        }

        @Override
        public void testFailed(GameTestInfo test, GameTestRunner runner) {
            unregister();
        }

        @Override
        public void testStructureLoaded(GameTestInfo testInfo) {}

        @Override
        public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) {}
    }

    /** 雪傀儡位于柱顶正东，水平距离与中心高差按参数给出。 */
    private static Flight launch(GameTestHelper helper, double distance, double rise) {
        var base = new BlockPos(3, 2, 7);
        var pos = helper.absolutePos(base);
        helper.setBlock(base.below(), Experiment115Pillar.PILLAR.get());
        helper.setBlock(
                base, Experiment115Pillar.CAP.get().defaultBlockState().setValue(Experiment115Block.BITES_TAKEN, 0));
        var target = helper.spawn(EntityType.SNOW_GOLEM, base.east((int) Math.floor(distance)));
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setPos(
                pos.getX() + 0.5 + distance, pos.getY() + 0.5 + rise - target.getBbHeight() / 2, pos.getZ() + 0.5);

        return new Flight(helper, Vec3.atCenterOf(pos), target);
    }

    private static double apex(List<Vec3> flight, double distance, double rise) {
        return flight.stream()
                .mapToDouble(p -> p.y - rise * (p.x / distance))
                .max()
                .orElse(Double.NaN);
    }

    /** 与柱顶等高的八格目标：四十二度仰角，飞行二十三刻，撞上目标时被消耗 */
    @GameTest(template = "ddt_empty", timeoutTicks = 200)
    public static void experiment115CapArcsAtEightBlocks(GameTestHelper helper) {
        var launch = launch(helper, 8.0, 0.0);
        var flight = launch.samples;
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(flight.size() >= 15, "八格等高目标应当被飞行二十刻左右，实测采样 " + flight.size());
            double apex = apex(flight, 8.0, 0.0);
            helper.assertTrue(apex > 1.0, "八格等高的路径应当上拱一格以上，实测拱高 " + apex);
            var last = flight.getLast();
            double miss = last.distanceTo(new Vec3(8.0, 0.0, 0.0));
            helper.assertTrue(miss < 1.5, "柱顶应当撞在目标上，实测落点距目标 " + miss);
            launch.assertImpact(helper);
            helper.succeed();
        });
    }

    /** 目标中心比柱顶中心高九成格，即玩家站在地面上的高度，同样应当被四十二度抛中 */
    @GameTest(template = "ddt_empty", timeoutTicks = 200)
    public static void experiment115CapArcsAtRaisedTarget(GameTestHelper helper) {
        var launch = launch(helper, 7.9, 0.9);
        var flight = launch.samples;
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(flight.size() >= 15, "八格外的抬高目标应当被抛中，实测采样 " + flight.size());
            double apex = apex(flight, 7.9, 0.9);
            helper.assertTrue(apex > 1.0, "八格高九成的路径应当上拱一格以上，实测拱高 " + apex);
            launch.assertImpact(helper);
            helper.succeed();
        });
    }

    /** 近距目标：同样以四十二度抛射出手，不得退化成水平直射 */
    @GameTest(template = "ddt_empty", timeoutTicks = 200)
    public static void experiment115CapLobsNearTargets(GameTestHelper helper) {
        var launch = launch(helper, 3.0, 0.0);
        var flight = launch.samples;
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(flight.size() >= 8, "三格目标应当被抛中，实测采样 " + flight.size());
            var first = flight.stream().filter(p -> p.x > 1.0E-3).findFirst().orElse(Vec3.ZERO);
            double elevation = Math.toDegrees(Math.atan2(first.y, first.x));
            helper.assertTrue(elevation > 35.0, "三格目标的发射仰角应当接近四十二度，实测 " + elevation);
            double apex = apex(flight, 3.0, 0.0);
            helper.assertTrue(apex > 0.5, "三格目标的路径应当上拱半格以上，实测拱高 " + apex);
            launch.assertImpact(helper);
            helper.succeed();
        });
    }

    private Experiment115ShotTests() {}
}
