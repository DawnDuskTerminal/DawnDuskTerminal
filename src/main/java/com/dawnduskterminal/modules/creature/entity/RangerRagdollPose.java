package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import twilightforest.init.TFItems;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** 服务端只记录主动作的起点，死亡时才读取四肢局部 X 轴曲线。 */
final class RangerRagdollPose {
    private enum Action {
        WALK,
        RUN,
        JUMP,
        ATTACKED,
        BOW
    }

    private record Clock(Action action, int start) {}

    // 值不持有实体或维度。卸载且不再被引用的游侠不会因计时而驻留。
    private static final Map<ForestRangerEntity, Clock> CLOCKS = new WeakHashMap<>();
    private static final int TRANSITION_TICKS = 2;
    private static final RagdollSkeleton SKELETON = RagdollSkeleton.FOREST_RANGER;
    static final RangerRagdollPose BIND = new RangerRagdollPose();
    private final float[] pitch = new float[SKELETON.size()];
    private final float[] rates = new float[pitch.length];

    // 每条链至多叠加两段俯仰和一次转身，为倾倒与碰撞保留角速度余量。
    static float angularRate(float radiansPerTick) {
        return Float.isFinite(radiansPerTick) ? Mth.clamp(radiansPerTick * 20, -6, 6) : 0;
    }

    boolean moving() {
        for (float rate : rates) {
            if (rate != 0) return true;
        }
        return false;
    }

    float rate(Segment part) {
        return rates[SKELETON.index(part)];
    }

    /** 绑定姿势没有对应的局部摆动，查询时也不得套用游侠骨架的段序。 */
    static float localRate(RangerRagdollPose pose, Segment part) {
        return pose == BIND ? 0 : pose.rate(part);
    }

    float pitch(Segment part) {
        return pitch[SKELETON.index(part)];
    }

    static void observe(ForestRangerEntity ranger) {
        Clock previous = CLOCKS.get(ranger);
        Action action = ranger.isAlive() && supported(ranger) ? main(ranger, previous, true) : null;
        if (previous != null && previous.action == action) return;
        if (action == null) {
            if (previous != null) CLOCKS.remove(ranger);
        } else {
            CLOCKS.put(ranger, new Clock(action, ranger.tickCount));
        }
    }

    private static boolean supported(ForestRangerEntity ranger) {
        return !ranger.isPassenger()
                && !ranger.isSleeping()
                && !ranger.isAutoSpinAttack()
                && !ranger.isFallFlying()
                && !ranger.isInWater()
                && ranger.getPose() != Pose.SWIMMING
                && !ranger.onClimbable()
                && !ranger.isCrouching();
    }

    private static Action main(ForestRangerEntity ranger, Clock clock, boolean aliveSample) {
        if (ranger.tickCount == 0) return null;
        Action previous = clock == null ? null : clock.action;
        // 致命伤本身也会写入 hurtTime 并将步幅设为 1.5，不能将其视为存活时的动作输入。
        if (ranger.hurtTime > 0 && (aliveSample || previous == Action.ATTACKED)) return Action.ATTACKED;
        if (!ranger.onGround()) {
            // 跳跃顶点的垂直位移可能接近零，此时不应重置起点。
            return previous == Action.JUMP || Math.abs(ranger.getY() - ranger.yOld) > 0.01 ? Action.JUMP : null;
        }
        if (ranger.isSprinting()) return Action.RUN;
        if (aliveSample ? ranger.walkAnimation.speed() > 0.05F : previous == Action.WALK) return Action.WALK;
        double dx = ranger.getX() - ranger.xOld;
        double dz = ranger.getZ() - ranger.zOld;
        return dx * dx + dz * dz > 0.05 * 0.05 ? Action.WALK : null;
    }

    static RangerRagdollPose capture(ForestRangerEntity ranger) {
        if (!supported(ranger)) return BIND;
        boolean bow = ranger.isUsingItem();
        if (bow
                && (ranger.getUsedItemHand() != InteractionHand.MAIN_HAND
                        || !ranger.getUseItem().is(TFItems.SEEKER_BOW.get()))) return BIND;
        Clock clock = CLOCKS.get(ranger);
        Action action = main(ranger, clock, false);
        if (action == null && !bow) return BIND;
        RangerRagdollPose pose = new RangerRagdollPose();
        int elapsed = clock != null && clock.action == action ? ranger.tickCount - clock.start : 0;
        // 两次采样使用相同的覆盖顺序和关节限位，不跨越动作切换外推速度。
        if (action != null) pose.sample(action, Math.max(0, elapsed - 1));
        if (bow) pose.sample(Action.BOW, Math.max(0, ranger.getTicksUsingItem() - 1));
        System.arraycopy(pose.pitch, 0, pose.rates, 0, pose.pitch.length);
        if (action != null) pose.sample(action, elapsed);
        if (bow) pose.sample(Action.BOW, ranger.getTicksUsingItem());
        for (int i = 0; i < pose.pitch.length; i++) {
            pose.rates[i] = angularRate(pose.pitch[i] - pose.rates[i]);
        }
        return pose;
    }

    private void sample(Action action, int elapsed) {
        Clip clip = Assets.CLIPS.get(action);
        if (clip == null) return;
        // main 与 use 控制器均在两刻过渡结束时重新归零。
        // 行走要等客户端插值位置产生步幅，疾跑由同步标志直接切换。这里只估计可见起点，不补偿网络延迟。
        int startDelay = switch (action) {
            case WALK, JUMP -> 3;
            case RUN -> 1;
            default -> 0;
        };
        float seconds = Math.max(0, elapsed - TRANSITION_TICKS - startDelay) / 20F;
        if (action == Action.WALK || action == Action.RUN) seconds %= clip.length;
        // 离地初期客户端仍在从上一动作过渡，以绑定姿势近似未知起点。
        float weight = action == Action.JUMP ? Mth.clamp((elapsed - startDelay) / (float) TRANSITION_TICKS, 0, 1) : 1;
        for (var entry : clip.tracks.entrySet()) {
            Segment part = entry.getKey();
            float radians = -interpolate(entry.getValue(), seconds) * Mth.DEG_TO_RAD * weight;
            int index = SKELETON.index(part);
            if (action == Action.JUMP && (part == Segment.LEFT_THIGH || part == Segment.RIGHT_THIGH)) {
                pitch[index] = radians;
                continue;
            }
            // Bedrock 与物理局部 X 轴方向相反；ODE 按父体相对于子体计角，保留限位余量。
            pitch[index] = clamp(part, radians);
        }
        // 同比例压缩双髋，避免分别截断后丢失左右腿的前后关系。
        if (action == Action.JUMP) {
            int left = SKELETON.index(Segment.LEFT_THIGH);
            int right = SKELETON.index(Segment.RIGHT_THIGH);
            float peak = Math.max(Math.abs(pitch[left]), Math.abs(pitch[right]));
            if (peak > 0.8F) {
                pitch[left] *= 0.8F / peak;
                pitch[right] *= 0.8F / peak;
            }
        }
    }

    /** 前臂与小臂只朝一个方向折，其余段保留 ±0.8 弧度的余量。 */
    private static float clamp(Segment part, float radians) {
        if (part == Segment.LEFT_FOREARM || part == Segment.RIGHT_FOREARM) return Mth.clamp(radians, 0, 1.6F);
        if (part == Segment.LEFT_SHIN || part == Segment.RIGHT_SHIN) return Mth.clamp(radians, -1.6F, 0);
        return Mth.clamp(radians, -0.8F, 0.8F);
    }

    private record Key(float time, float degrees, boolean spline) {}

    private record Clip(float length, Map<Segment, Key[]> tracks) {}

    private static float interpolate(Key[] keys, float seconds) {
        for (int i = 1; i < keys.length; i++) {
            Key a = keys[i - 1];
            Key b = keys[i];
            if (seconds > b.time) continue;
            float t = (seconds - a.time) / (b.time - a.time);
            if (!a.spline) return Mth.lerp(t, a.degrees, b.degrees);
            return Mth.catmullrom(
                    t,
                    keys[Math.max(0, i - 2)].degrees,
                    a.degrees,
                    b.degrees,
                    keys[Math.min(keys.length - 1, i + 1)].degrees);
        }
        return keys[keys.length - 1].degrees;
    }

    private static final class Assets {
        static final Map<Action, Clip> CLIPS = new EnumMap<>(Action.class);

        static {
            load("forest_ranger", Action.WALK, Action.RUN, Action.JUMP, Action.ATTACKED);
            load("forest_ranger_arm", Action.BOW);
        }

        private static void load(String name, Action... actions) {
            String path = "/assets/dawnduskterminal/animations/" + name + ".animation.json";
            try (var input = Assets.class.getResourceAsStream(path)) {
                if (input == null) throw new IOException(path);
                JsonObject animations = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                        .getAsJsonObject()
                        .getAsJsonObject("animations");
                for (Action action : actions) {
                    String id = action == Action.BOW
                            ? "use_mainhand:bow"
                            : action.name().toLowerCase(java.util.Locale.ROOT);
                    JsonObject animation = animations.getAsJsonObject(id);
                    float length = animation.get("animation_length").getAsFloat();
                    if (!Float.isFinite(length) || length <= 0) throw new IllegalArgumentException(id);
                    JsonObject bones = animation.getAsJsonObject("bones");
                    Map<Segment, Key[]> tracks = new HashMap<>();
                    for (int index = 0; index < SKELETON.size(); index++) {
                        Segment part = SKELETON.segment(index);
                        String bone = SKELETON.bone(index).bone();
                        if (part == Segment.TORSO || part == Segment.HEAD || !bones.has(bone)) continue;
                        JsonObject rotation = bones.getAsJsonObject(bone).getAsJsonObject("rotation");
                        tracks.put(part, keys(rotation));
                    }
                    CLIPS.put(action, new Clip(length, tracks));
                }
            } catch (IOException | RuntimeException error) {
                DawnDuskTerminal.LOGGER.warn("无法读取游侠动画，未载入的片段将使用绑定姿势：{}", path, error);
            }
        }

        private static Key[] keys(JsonObject rotation) {
            Key[] keys = new Key[rotation.size()];
            int i = 0;
            for (var entry : rotation.entrySet()) {
                float time = Float.parseFloat(entry.getKey());
                var value = entry.getValue();
                boolean spline = value.isJsonObject()
                        && "catmullrom"
                                .equals(value.getAsJsonObject().get("lerp_mode").getAsString());
                if (spline) value = value.getAsJsonObject().get("post");
                float degrees = value.getAsJsonArray().get(0).getAsFloat();
                if (!Float.isFinite(time)
                        || !Float.isFinite(degrees)
                        || (i == 0 ? time != 0 : time <= keys[i - 1].time))
                    throw new IllegalArgumentException(entry.getKey());
                keys[i++] = new Key(time, degrees, spline);
            }
            if (keys.length == 0) throw new IllegalArgumentException("缺少旋转关键帧");
            return keys;
        }
    }
}
