package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.e115.Experiment115Shot;
import com.dawnduskterminal.modules.experiment.e115.content.Experiment115Pillar;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.Experiment115Block;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class Experiment115ShotTests {
    /**
     * 柱顶的抛射：目标是柱顶正东的雪傀儡，水平距离与中心高差按参数给出。
     * 采样的是整条飞行路径，相对柱顶中心。
     */
    private static List<Vec3> launch(GameTestHelper helper, double distance, double rise) {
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

        var start = Vec3.atCenterOf(pos);
        var flight = new ArrayList<Vec3>();
        helper.onEachTick(() -> helper.getLevel()
                .getEntitiesOfClass(Experiment115Shot.class, new AABB(pos).inflate(16))
                .forEach(shot -> flight.add(shot.position().subtract(start))));
        return flight;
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
        var flight = launch(helper, 8.0, 0.0);
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(flight.size() >= 15, "八格等高目标应当被飞行二十刻左右，实测采样 " + flight.size());
            double apex = apex(flight, 8.0, 0.0);
            helper.assertTrue(apex > 1.0, "八格等高的路径应当上拱一格以上，实测拱高 " + apex);
            var last = flight.getLast();
            double miss = last.distanceTo(new Vec3(8.0, 0.0, 0.0));
            helper.assertTrue(miss < 1.5, "柱顶应当撞在目标上，实测落点距目标 " + miss);
            helper.succeed();
        });
    }

    /** 目标中心比柱顶中心高九成格，即玩家站在地面上的高度，同样应当被四十二度抛中 */
    @GameTest(template = "ddt_empty", timeoutTicks = 200)
    public static void experiment115CapArcsAtRaisedTarget(GameTestHelper helper) {
        var flight = launch(helper, 7.9, 0.9);
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(flight.size() >= 15, "八格外的抬高目标应当被抛中，实测采样 " + flight.size());
            double apex = apex(flight, 7.9, 0.9);
            helper.assertTrue(apex > 1.0, "八格高九成的路径应当上拱一格以上，实测拱高 " + apex);
            helper.succeed();
        });
    }

    /** 近距目标：同样以四十二度抛射出手，不得退化成水平直射 */
    @GameTest(template = "ddt_empty", timeoutTicks = 200)
    public static void experiment115CapLobsNearTargets(GameTestHelper helper) {
        var base = new BlockPos(3, 2, 7);
        var pos = helper.absolutePos(base);
        helper.setBlock(base.below(), Experiment115Pillar.PILLAR.get());
        helper.setBlock(
                base, Experiment115Pillar.CAP.get().defaultBlockState().setValue(Experiment115Block.BITES_TAKEN, 0));
        var target = helper.spawn(EntityType.SNOW_GOLEM, base.east(3));
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setPos(pos.getX() + 3.5, pos.getY() + 0.5 - target.getBbHeight() / 2, pos.getZ() + 0.5);

        var start = Vec3.atCenterOf(pos);
        var flight = new ArrayList<Vec3>();
        helper.onEachTick(() -> helper.getLevel()
                .getEntitiesOfClass(Experiment115Shot.class, new AABB(pos).inflate(6))
                .forEach(shot -> flight.add(shot.position().subtract(start))));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(flight.size() >= 8, "三格目标应当被抛中，实测采样 " + flight.size());
            var first = flight.stream().filter(p -> p.x > 1.0E-3).findFirst().orElse(Vec3.ZERO);
            double elevation = Math.toDegrees(Math.atan2(first.y, first.x));
            helper.assertTrue(elevation > 35.0, "三格目标的发射仰角应当接近四十二度，实测 " + elevation);
            double apex = apex(flight, 3.0, 0.0);
            helper.assertTrue(apex > 0.5, "三格目标的路径应当上拱半格以上，实测拱高 " + apex);
            helper.succeed();
        });
    }

    private Experiment115ShotTests() {}
}
