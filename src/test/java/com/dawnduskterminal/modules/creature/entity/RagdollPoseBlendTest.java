package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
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
        if (Math.abs(actual - expected) > 1.0e-4) {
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

    public static void main(String[] args) {
        checkArrivalPhase();
        checkEarlyArrival();
        checkLateArrival();
        checkIdentityReset();
        checkMultipleFramesBeforeRender();
        checkStillFrame();
        System.out.println("RagdollPoseBlendTest passed");
    }
}
