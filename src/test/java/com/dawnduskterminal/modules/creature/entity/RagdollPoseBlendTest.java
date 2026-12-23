package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.PoseBlend;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RagdollPoseBlendTest {
    private static final RagdollSkeleton SKELETON = RagdollSkeleton.LIVING_ARMOR;
    private static final UUID SOURCE = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static Frame frame(double x, UUID source, boolean still) {
        List<Part> parts = new ArrayList<>(SKELETON.size());
        for (int i = 0; i < SKELETON.size(); i++) {
            parts.add(new Part(0, 0, 0, new Quaternionf()));
        }
        return new Frame(SKELETON, new Vec3(x, 0, 0), List.copyOf(parts), source, 0, still);
    }

    private static Frame frame(double x) {
        return frame(x, SOURCE, false);
    }

    private static void near(double actual, double expected, String message) {
        if (!Double.isFinite(actual) || Math.abs(actual - expected) > 1.0e-4) {
            throw new AssertionError(message + " 实际 " + actual + " 期望 " + expected);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void checkArrivalPhase() {
        for (float phase : new float[] {0.0F, 0.25F, 0.4F, 0.75F, 0.99F}) {
            RagdollCorpseEntity.PoseBlend blend = new RagdollCorpseEntity.PoseBlend();
            blend.offer(frame(0));
            blend.at(10.0F);
            blend.offer(frame(2));
            float arrival = 12.0F + phase;
            Frame first = blend.at(arrival);
            near(first.root().x, 0.0, "收包首帧不应按全局相位跳进 " + phase);
            near(blend.at(arrival + 0.5F).root().x, 0.5, "四分之一进度 " + phase);
            near(blend.at(arrival + 1.0F).root().x, 1.0, "半程 " + phase);
            near(blend.at(arrival + 2.0F).root().x, 2.0, "两刻后到达目标 " + phase);
        }
    }

    private static void checkLateArrival() {
        RagdollCorpseEntity.PoseBlend blend = new RagdollCorpseEntity.PoseBlend();
        blend.offer(frame(0));
        blend.at(0.0F);
        blend.offer(frame(2));
        blend.at(2.0F);
        blend.at(4.5F);
        blend.offer(frame(3));
        near(blend.at(4.5F).root().x, 2.0, "迟到的帧应从已经走完的上一帧平滑续接");
        near(blend.at(5.5F).root().x, 2.5, "迟到帧的半程");
        near(blend.at(6.5F).root().x, 3.0, "迟到帧到达目标");
    }

    private static void checkEarlyArrival() {
        RagdollCorpseEntity.PoseBlend blend = new RagdollCorpseEntity.PoseBlend();
        blend.offer(frame(0));
        blend.at(0.0F);
        blend.offer(frame(2));
        blend.at(10.0F);
        double shown = blend.at(11.5F).root().x;
        near(shown, 1.5, "新帧到达前显示的位置");
        blend.offer(frame(6));
        near(blend.at(11.5F).root().x, shown, "新帧提前到达时应从当前显示位置续接");
        near(blend.at(12.5F).root().x, 3.75, "续接后半程");
        near(blend.at(13.5F).root().x, 6.0, "续接到达新目标");
    }

    private static void checkIdentityReset() {
        RagdollCorpseEntity.PoseBlend blend = new RagdollCorpseEntity.PoseBlend();
        blend.offer(frame(0));
        blend.at(0.0F);
        blend.offer(frame(2));
        blend.at(2.0F);
        blend.offer(frame(9, OTHER, false));
        near(blend.at(2.1F).root().x, 9.0, "不同来源应直接切换");
        check(blend.latest().source().equals(OTHER), "最新帧应切换为新的来源");
    }

    private static void checkMultipleFramesBeforeRender() {
        RagdollCorpseEntity.PoseBlend blend = new RagdollCorpseEntity.PoseBlend();
        blend.offer(frame(0));
        blend.at(0.0F);
        blend.offer(frame(2));
        blend.offer(frame(6));
        near(blend.at(2.0F).root().x, 0.0, "未渲染的中间帧不应被显示");
        near(blend.at(3.0F).root().x, 3.0, "应朝最新帧插值");
        near(blend.at(4.0F).root().x, 6.0, "两刻后到达最新帧");
    }

    private static void checkStillFrame() {
        RagdollCorpseEntity.PoseBlend blend = new RagdollCorpseEntity.PoseBlend();
        blend.offer(frame(0));
        blend.at(0.0F);
        blend.offer(frame(1, SOURCE, true));
        near(blend.at(1.5F).root().x, 0.0, "静止帧首帧从原位置开始");
        near(blend.at(2.5F).root().x, 0.5, "静止帧平滑收敛");
        Frame settled = blend.at(3.5F);
        near(settled.root().x, 1.0, "静止帧两刻后到位");
        check(settled.still(), "静止帧应保留静止标记");
    }

    private static void checkTimedMotion() {
        long base = Long.MAX_VALUE - 16;
        PoseBlend blend = new PoseBlend();
        Frame first = frame(0);
        Frame second = frame(2);
        blend.offer(first, base, 0);
        check(blend.at(0) == first, "首帧应当立即显示");
        blend.offer(second, base + 2, 2);
        near(blend.at(2).root().x, 0, "首次运动应当从原姿态起步");
        near(blend.at(2.5F).root().x, 1.0 / 3, "首次运动应当在起步时建立缓冲");
        double x = blend.at(4).root().x;
        double before = blend.at(4.5F).root().x;
        near(before - x, 1.0 / 3, "迟到半刻期间不应停顿");
        Frame third = frame(4);
        blend.offer(third, base + 4, 4);
        check(blend.latest() == third && blend.older() == second, "权威姿态与粒子取样不应等待回放");
        near(blend.at(4.5F).root().x, before, "收到迟到帧时不应跳变");
        double previous = blend.at(5).root().x;
        near(previous, 2, "回放应当经过第二帧");
        for (float clock = 5.25F; clock <= 11; clock += 0.25F) {
            if (clock == 6) blend.offer(frame(6), base + 6, 6);
            if (clock == 7) blend.offer(frame(8), base + 8, 7);
            if (clock == 10.75F) blend.offer(frame(10), base + 10, 10);
            double current = blend.at(clock).root().x;
            near(current - previous, 0.25, "早到或迟到不应改变连续运动的速度，时刻为 " + clock);
            previous = current;
        }
        near(blend.at(13).root().x, 10, "正常回放应当仅额外延迟一刻");
    }

    private static void checkTimedPhase() {
        PoseBlend blend = new PoseBlend();
        blend.offer(frame(0), 0, 0);
        blend.at(0.75F);
        List<Part> parts = new ArrayList<>(frame(2).parts());
        parts.set(1, new Part(1, 0, 0, new Quaternionf().rotationY((float) Math.PI / 2)));
        blend.offer(new Frame(SKELETON, new Vec3(2, 0, 0), parts, SOURCE, 0, false), 2, 2);
        near(blend.at(2.75F).root().x, 0, "首段不应因渲染相位而跳进");
        Part half = blend.at(4.25F).parts().get(1);
        near(half.x(), 0.5, "段偏移应当与根位置同步插值");
        near(half.rotation().y(), Math.sin(Math.PI / 8), "段旋转应当按四元数插值");
        double x = blend.at(5).root().x;
        double before = blend.at(5.5F).root().x;
        near(before - x, 1.0 / 3, "非整数相位的迟到帧不应造成停顿");
        blend.offer(frame(4), 4, 5);
        blend.offer(frame(6), 6, 5);
        near(blend.at(5.5F).root().x, before, "连续收到两帧时位置不应跳变");
        near(blend.at(5.625F).root().x - before, 1.0 / 12, "当前段结束前应当继续匀速移动");
        near(blend.at(5.75F).root().x, 2, "早到帧不应截断刻内相位");
        near(blend.at(6.75F).root().x, 3, "刻内相位不应改变稳定回放速度");
        check(blend.at(0) == blend.latest(), "客户端时钟大幅回退后不应继续等待原时限");
    }

    private static void checkTimedTurns() {
        PoseBlend blend = new PoseBlend();
        blend.offer(frame(0), 0, 0);
        blend.offer(frame(2), 2, 2);
        blend.offer(frame(0), 4, 2);
        near(blend.at(2).root().x, 0, "批量到达时应当从首帧开始回放");
        near(blend.at(3).root().x, 1, "批量回放应当保留去程");
        near(blend.at(4).root().x, 2, "批量回放应当保留转折");
        near(blend.at(5).root().x, 1, "批量回放应当保留返程");
        for (int tick = 6; tick <= 200; tick += 2) blend.offer(frame(tick), tick, 6);
        near(blend.at(10).root().x, 200, "集中收包后不应重演全部历史");
        blend.offer(frame(202), 202, 10);
        near(blend.at(100).root().x, 202, "离屏后恢复时不应回放过期姿态或继续外推");
    }

    private static void checkTimedSleep() {
        PoseBlend blend = new PoseBlend();
        blend.offer(frame(0), 0, 0);
        blend.offer(frame(2), 2, 2);
        blend.at(2);
        blend.offer(frame(3), 3, 3);
        Frame asleep = frame(2.5, SOURCE, true);
        blend.offer(asleep, 3, 3);
        near(blend.at(5).root().x, 2, "同刻修正不应改变上一帧的时限");
        near(blend.at(5.5F).root().x, 2.25, "奇数刻的休眠边沿应当使用实际间隔");
        check(blend.at(6) == asleep && blend.at(99) == asleep, "应当准确停留在休眠终点");
        blend.offer(frame(5.5), 100, 100);
        check(blend.at(100) == asleep, "唤醒时应当从休眠姿态开始");
        near(blend.at(101).root().x, 3.5, "唤醒不应重演静止期");
        near(blend.at(103).root().x, 5.5, "唤醒应当在正常回放期限内完成");
    }

    private static void checkTimedReset() {
        PoseBlend blend = new PoseBlend();
        blend.offer(frame(0), 0, 0);
        blend.offer(frame(2), 2, 2);
        blend.at(2);
        Frame other = frame(9, OTHER, false);
        blend.offer(other, 4, 4);
        check(blend.at(4) == other && blend.older() == other, "来源切换应当清除旧姿态");
        Frame fresh = frame(30, OTHER, false);
        blend.offer(fresh, 200, 5);
        check(blend.at(5) == fresh, "服务端采样长时间中断后应当直接显示新姿态");
        Frame legacy = frame(40, OTHER, false);
        blend.offer(legacy);
        check(blend.at(6) == legacy, "缺少采样刻时不应沿用旧时间线");
    }

    public static void main(String[] args) {
        checkArrivalPhase();
        checkEarlyArrival();
        checkLateArrival();
        checkIdentityReset();
        checkMultipleFramesBeforeRender();
        checkStillFrame();
        checkTimedMotion();
        checkTimedPhase();
        checkTimedTurns();
        checkTimedSleep();
        checkTimedReset();
        System.out.println("RagdollPoseBlendTest passed");
    }
}
