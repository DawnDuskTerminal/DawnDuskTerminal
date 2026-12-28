package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.client.animation.FrameMotion;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.modules.ysm.TestGhast592Ysm;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 活体飘带沿用 YYHQ 的末端质点思路。先取得主动画和视线产生的骨架，再由根至梢逐段求解。
 * 运算使用渲染器的镜像 X 轴与模型像素，所有状态只属于当前实体的动画实例。
 */
public final class TestGhast592Ribbons {
    private final AnimatedGeoModel model;
    private final List<Frame> skeleton = new ArrayList<>();
    private final List<Box> boxes = new ArrayList<>();
    private final List<Strand> strands = new ArrayList<>();
    private final Vector3f movement = new Vector3f();
    private final Vector3f probe = new Vector3f();
    private final Vector3f normal = new Vector3f();
    private final Quaternionf swing = new Quaternionf();
    private final Quaternionf local = new Quaternionf();
    private long segment;
    private double lastTick;
    private float yaw;

    public TestGhast592Ribbons(AnimatedGeoModel model) {
        this.model = model;
        Map<String, Frame> frames = new HashMap<>();
        for (var root : model.topLevelBones()) bind(root, null, frames);

        // 各盒的中心偏移与半尺寸均以所在骨骼的枢轴为基准。
        box(frames, "Head", 4.7F, 3.15F, 3.4F, 3.15F);
        box(frames, "UpperBody", 3.5F, 3.25F, 3.5F, 2.35F);
        box(frames, "DownBody", -3.2F, 3.5F, 3.2F, 2.35F);
        for (String side : List.of("Left", "Right")) {
            box(frames, side + "Arm", -3.1F, 1.1F, 3.1F, 1.1F);
            box(frames, side + "ForeArm", -3.1F, 1, 3.1F, 1);
            box(frames, side + "Leg", -5.25F, 1.65F, 5.25F, 1.65F);
            box(frames, side + "LowerLeg", -5, 1.4F, 5, 1.4F);
        }

        // 相邻枢轴决定各段长度。仅末段以可见几何的末端补足，袖带沿 +Z 延伸。
        chain(frames, 17, 0.55F, 0, -5, 0, "pieceF", "pieceF2", "pieceF3");
        chain(frames, 14, 0.55F, 0, -7.5F, 0, "pieceB", "pieceB2", "pieceB3");
        chain(frames, 21, 0.35F, 0, -3.5F, 0, "pieceR");
        for (String side : List.of("L", "R")) {
            String sleeve = "sleeve" + side;
            chain(frames, 12, 0.55F, 0, 0, 5, sleeve, sleeve + "2");
            chain(frames, 10, 0.55F, 0, 0, 5, sleeve + "3", sleeve + "4", sleeve + "5");
            chain(frames, 23, 0.65F, 0, -6, 0, "hair" + side);
            chain(frames, 24, 0.65F, 0, -5.5F, 0, "hairF" + side);
        }
        chain(frames, 16, 0.65F, 0, -12, 0, "hairB");
    }

    public boolean boundTo(AnimatedGeoModel current) {
        return model == current;
    }

    private void bind(AnimatedGeoBone bone, Frame parent, Map<String, Frame> frames) {
        Frame frame = new Frame(bone, parent);
        frames.put(bone.getName(), frame);
        skeleton.add(frame);
        for (var child : bone.children()) bind(child, frame, frames);
    }

    private void box(Map<String, Frame> frames, String name, float y, float w, float h, float d) {
        Frame frame = frames.get(name);
        if (frame != null) boxes.add(new Box(frame, y, new Vector3f(w, h, d), name.endsWith("Leg")));
    }

    private void chain(
            Map<String, Frame> frames, float rate, float radius, float x, float y, float z, String... names) {
        for (String name : names) if (!frames.containsKey(name)) return;
        for (int i = 0; i < names.length; i++) {
            Frame frame = frames.get(names[i]);
            Vector3f offset =
                    i + 1 < names.length ? new Vector3f(frames.get(names[i + 1]).offset) : new Vector3f(x, y, z);
            if (offset.lengthSquared() > 0) strands.add(new Strand(frame, offset, rate, radius));
        }
    }

    public void update(FrameMotion motion, double tick, float speed) {
        boolean reset = segment != motion.segment() || tick - lastTick > 5 || tick <= lastTick;
        float dt = (float) (tick - lastTick) * speed / 20;
        float turn = (float) Math.toRadians(motion.bodyYaw() - yaw);
        var d = motion.delta();
        movement.set((float) d.x, (float) -d.y, (float) d.z)
                .rotateY((float) Math.toRadians(motion.bodyYaw()))
                .mul(16 / TestGhast592Ysm.MAIN.scale());
        for (int i = 0; i < skeleton.size(); i++) skeleton.get(i).update();
        for (int i = 0; i < strands.size(); i++) strands.get(i).advance(reset, dt, turn);
        segment = motion.segment();
        lastTick = tick;
        yaw = motion.bodyYaw();
    }

    private static final class Frame {
        final AnimatedGeoBone bone;
        final Frame parent;
        final Vector3f offset;
        final Vector3f pivot = new Vector3f();
        final Quaternionf rotation = new Quaternionf();

        Frame(AnimatedGeoBone bone, Frame parent) {
            this.bone = bone;
            this.parent = parent;
            offset = new Vector3f(bone.geoBone().pivot());
            if (parent != null) offset.sub(parent.bone.geoBone().pivot());
        }

        void update() {
            pivot.set(offset).add(-bone.getPositionX(), bone.getPositionY(), bone.getPositionZ());
            rotation.identity();
            if (parent != null) {
                rotation.set(parent.rotation).transform(pivot);
                pivot.add(parent.pivot);
            }
            rotation.rotateZYX(bone.getRotationZ(), bone.getRotationY(), bone.getRotationX());
        }
    }

    private record Box(Frame frame, float centerY, Vector3f half, boolean leg) {
        /** 在盒的局部空间内沿穿入最浅的轴推出采样点。 */
        boolean push(Vector3f point, float radius, int panel, Vector3f correction) {
            frame.rotation.transformInverse(point.sub(frame.pivot));
            point.y -= centerY;
            float dx = half.x + radius - Math.abs(point.x);
            float dy = half.y + radius - Math.abs(point.y);
            float dz = half.z + radius - Math.abs(point.z);
            // 衣摆宽五像素，中线从双腿之间通过。覆盖两侧边缘，并保持前后片各自在腿的同一侧。
            if (leg && panel != 0) {
                if (dx + 2.5F <= 0 || dy <= 0 || dz <= 0) return false;
                correction.set(0, 0, panel * (half.z + radius) - point.z);
                frame.rotation.transform(correction);
                return true;
            }
            if (dx <= 0 || dy <= 0 || dz <= 0) return false;
            if (dx <= dy && dx <= dz) correction.set(Math.copySign(dx, point.x), 0, 0);
            else if (dy <= dz) correction.set(0, Math.copySign(dy, point.y), 0);
            else correction.set(0, 0, Math.copySign(dz, point.z));
            frame.rotation.transform(correction);
            return true;
        }
    }

    private final class Strand {
        final Frame frame;
        final Vector3f offset, rest = new Vector3f(), tip = new Vector3f(), velocity = new Vector3f();
        final float length, rate, radius, drape;
        final int panel;

        Strand(Frame frame, Vector3f offset, float rate, float radius) {
            this.frame = frame;
            this.offset = offset;
            this.length = offset.length();
            this.rate = rate;
            this.radius = radius;
            String name = frame.bone.getName();
            // 袖根从横向的绑定姿态向下弯折，后续各段继承父段方向，逐渐趋向竖直。
            drape = name.startsWith("sleeve") ? (frame.parent.bone.getName().endsWith("Arm") ? 2.2F : .8F) : 0;
            panel = name.startsWith("pieceF") ? -1 : name.startsWith("pieceB") ? 1 : 0;
        }

        void advance(boolean reset, float dt, float turn) {
            // 父段可能刚刚转动，必须从新枢轴出发。每帧从绑定角求解，防止叠加上一帧的偏转。
            Vector3f bind = frame.bone.geoBone().rotation();
            frame.bone.setRotation(bind.x, bind.y, bind.z);
            frame.update();
            frame.rotation.transform(offset, rest);
            if (drape > 0) rest.add(0, -length * drape, 0).normalize(length);
            Vector3f root = frame.pivot;
            if (reset) {
                velocity.zero();
                tip.set(root).add(rest);
            } else {
                // 临界阻尼弹簧的解析解。位移和转向仅部分传给末端，避免快速转身时绕过躯干。
                tip.rotateY(turn * 0.45F).fma(0.4F, movement);
                velocity.rotateY(turn * 0.45F);
                float decay = (float) Math.exp(-rate * dt);
                probe.set(tip).sub(root).sub(rest);
                if (drape == 0) probe.y += 240 / (rate * rate);
                normal.set(velocity).fma(rate, probe);
                tip.fma(decay - 1, probe).fma(dt * decay, normal);
                velocity.fma(-rate * dt, normal).mul(decay);
            }

            tip.sub(root);
            constrain();
            for (int pass = 0; pass < 2; pass++) {
                boolean contact = false;
                for (int i = 0; i < boxes.size(); i++) {
                    Box box = boxes.get(i);
                    if (box.frame == frame.parent) continue;
                    for (int sample = 1; sample <= 2; sample++) {
                        float fraction = sample * 0.5F;
                        if (!box.push(probe.set(root).fma(fraction, tip), radius, panel, normal)) continue;
                        tip.fma(1 / fraction, normal);
                        constrain();
                        contact = true;
                    }
                }
                if (!contact) break;
                velocity.mul(0.55F);
            }

            frame.rotation.transformInverse(tip, probe);
            swing.rotationTo(offset, probe);
            frame.rotation.mul(swing);
            local.rotationZYX(bind.z, bind.y, bind.x).mul(swing).getEulerAnglesZYX(probe);
            frame.bone.setRotation(probe.x, probe.y, probe.z);
            tip.add(root);
        }

        private void constrain() {
            if (tip.lengthSquared() < 1E-6F) tip.set(rest);
            tip.normalize(length);
            // 两个等长向量的弦长不超过段长的 0.8 倍，单节偏角因而小于 48°。
            probe.set(tip).sub(rest);
            if (probe.lengthSquared() > 0.64F * length * length) {
                tip.set(rest).add(probe.normalize(0.8F * length)).normalize(length);
            }
        }
    }
}
