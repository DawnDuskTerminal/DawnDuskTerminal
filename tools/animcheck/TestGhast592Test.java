package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.model.provider.data.EntityModelData;
import com.dawnduskterminal.modules.creature.client.TestGhast592Pose;
import com.dawnduskterminal.modules.creature.client.TestGhast592Ribbons;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Set;

final class TestGhast592Test {
    private TestGhast592Test() {}

    static void check(YsmPack pack, GeoModel geometry) {
        var clips = YsmPacks.animations(pack.animation()).animations();
        require(
                clips.keySet().equals(Set.of("idle", "walk", "parallel0", "pre_parallel0", "pre_parallel1")),
                "unexpected inherited layers");
        require(
                clips.values().stream().allMatch(clip -> clip.customInstructionKeyframes.isEmpty()),
                "unexpected timeline");
        require(
                clips.get("parallel0").boneAnimations.stream()
                        .map(b -> b.boneName)
                        .collect(java.util.stream.Collectors.toSet())
                        .equals(Set.of("LeftEyesBase", "RightEyesBase")),
                "gaze must only move the eyes");
        var donor = YsmPacks.animations(TowerGhastYsm.MAIN.animations().getFirst());
        require(
                donor.getAnimation("pre_parallel2") != null
                        && donor.getAnimation("death").boneAnimations.stream()
                                .anyMatch(b -> b.boneName.equals("AllBody")),
                "mutated donor cache");
        var rig = new YsmAnimatable<Entity>(null, pack) {
            String clip = "idle";

            @Override
            protected String mainClip(AnimationEvent<YsmAnimatable<Entity>> event) {
                return clip;
            }

            AnimatedGeoModel step(double tick) {
                var event = new AnimationEvent<>(this, 0, 0, 0, false, List.of());
                var context = new AnimationContext<>(null, this, event, new EntityModelData());
                require(submitFrame(context, event, tick, false, Vec3.ZERO, 0), "skipped frame");
                TestGhast592Pose.fit(getCurrentModel());
                return getCurrentModel();
            }
        };
        var initial = rig.step(0);
        var bones = initial.bones();
        var sleeves = new TestGhast592Ribbons(initial);
        sleeves.update(rig.frameMotion(), 0, 1);
        checkDrape(initial);
        for (var clip : clips.values()) {
            for (var channel : clip.boneAnimations) require(bones.containsKey(channel.boneName), channel.boneName);
        }
        int blinks = 0;
        boolean closed = false;
        float low = 2, high = 0;
        for (int i = 1; i <= 360; i++) {
            if (i == 280) rig.clip = "walk";
            var frame = rig.step(i / 4.0);
            sleeves.update(rig.frameMotion(), i / 4.0, 1);
            checkDrape(frame);
            var left = bones.get("LeftEyelid");
            float open = left.getScaleY();
            require(
                    open >= 0
                            && open <= 1
                            && near(open, bones.get("RightEyelid").getScaleY()),
                    "eyelid mismatch");
            if (!closed && open <= .001F) blinks++;
            closed = open <= .001F;
            for (String side : List.of("Left", "Right")) {
                var lid = bones.get(side + "Eyelid");
                var brow = bones.get(side + "EyeBrow");
                require(bones.get(side + "EyesBase").geoBone().parent() == lid.geoBone(), "pupil detached");
                require(brow.getPositionY() >= -.951F && brow.getPositionY() <= 0, "brow overshoot");
                if (closed)
                    require(near(lid.getPositionY(), .25F) && near(brow.getPositionY(), -.95F), "wrong blink travel");
                if (i == 40) require(near(open, 1) && near(brow.getPositionY(), 0), "blink did not release");
            }
            if (i < 280) {
                float y = bones.get("Root").getPositionY();
                high = Math.max(y, high);
                low = Math.min(y, low);
            }
        }
        require(blinks == 2 && low < .01 && high > 1.99, "blink cycles or floating range");
        require(
                near(bones.get("ear3").getScaleY(), 1.5F)
                        && near(bones.get("ear6").getScaleX(), .7F),
                "lost ear pose");
        checkGaze(geometry);
        checkPhysics(geometry);
        System.out.println(
                "PASS Test Ghast 592 motion, gaze, blink, ear pose, sleeve drop, inertia and body collision");
    }

    private static void checkGaze(GeoModel geometry) {
        for (float input : new float[] {-1, -.1F, 0, .1F, 1}) {
            var model = new AnimatedGeoModel(geometry);
            for (String name : List.of("LeftEyesBase", "RightEyesBase")) {
                model.bones().get(name).setPosition(input, input, 0);
            }
            TestGhast592Pose.fit(model);
            for (String name : List.of("LeftEyesBase", "RightEyesBase")) {
                var eye = model.bones().get(name);
                float center = eye.getPositionY() + .55F * (eye.getScaleY() - 1);
                require(
                        near(eye.getPositionX(), Math.clamp(input, -.25F, .25F))
                                && near(center, Math.clamp(input, -.125F, .125F))
                                && Math.abs(center) + .625F * eye.getScaleY() <= .6251F,
                        "iris outside eyelid");
            }
        }
    }

    // 独立按渲染顺序累积骨骼旋转，检查袖口端点相对袖根的实际垂直落差。
    private static float drop(AnimatedGeoModel model, String... names) {
        var bones = model.bones();
        float result = 0;
        for (int i = 0; i < names.length; i++) {
            var bone = bones.get(names[i]).geoBone();
            Vector3f length = i + 1 < names.length
                    ? new Vector3f(bones.get(names[i + 1]).geoBone().pivot()).sub(bone.pivot())
                    : new Vector3f(0, 0, 5);
            for (; bone != null; bone = bone.parent()) {
                var part = bones.get(bone.name());
                new Quaternionf()
                        .rotationZYX(part.getRotationZ(), part.getRotationY(), part.getRotationX())
                        .transform(length);
            }
            result -= length.y;
        }
        return result;
    }

    private static void checkDrape(AnimatedGeoModel model) {
        for (String sleeve : List.of("sleeveL", "sleeveR")) {
            float shortDrop = drop(model, sleeve, sleeve + "2");
            float longDrop = drop(model, sleeve + "3", sleeve + "4", sleeve + "5");
            require(
                    shortDrop > 7 && longDrop > 12,
                    sleeve + " insufficient vertical drop " + shortDrop + " / " + longDrop);
        }
    }

    private static void checkPhysics(GeoModel geometry) {
        var model = new AnimatedGeoModel(geometry);
        var ribbons = new TestGhast592Ribbons(model);
        var motion = new FrameMotion();
        var sleeve = model.bones().get("sleeveL3");
        var panel = model.bones().get("pieceF3");
        motion.sample(0, Vec3.ZERO, 0);
        ribbons.update(motion, 0, 1);
        checkDrape(model);
        float rest = sleeve.getRotationY();
        float front = panel.getRotationX();
        model.bones().get("LeftLeg").setRotationX(.5F);
        motion.sample(1, Vec3.ZERO, 0);
        ribbons.update(motion, 1, 1);
        require(panel.getRotationX() > front + .02F, "front panel missed the raised leg: " + panel.getRotationX());
        motion.sample(2, new Vec3(.3, 0, 0), 25);
        ribbons.update(motion, 2, 1);
        require(!near(rest, sleeve.getRotationY()), "sleeve did not follow motion");
        model.bones().get("LeftLeg").setRotationX(0);
        motion.sample(3, new Vec3(20, 0, 0), 25);
        ribbons.update(motion, 3, 1);
        checkDrape(model);
        require(near(rest, sleeve.getRotationY()) && near(front, panel.getRotationX()), "teleport retained inertia");
        for (int i = 4; i < 304; i++) {
            motion.sample(i, new Vec3(20 + Math.sin(i * .25), 0, Math.cos(i * .25)), i * 12);
            ribbons.update(motion, i, 3);
            for (var b : model.bones().values())
                require(Float.isFinite(b.getRotationX() + b.getRotationY() + b.getRotationZ()), b.getName());
        }
        for (int i = 304; i < 364; i++) {
            motion.sample(i, new Vec3(20, 0, 0), 0);
            ribbons.update(motion, i, 1);
        }
        checkDrape(model);
        System.out.println("Sleeve rest drop in pixels L/R: " + drop(model, "sleeveL", "sleeveL2") + " / "
                + drop(model, "sleeveR", "sleeveR2") + ", " + drop(model, "sleeveL3", "sleeveL4", "sleeveL5") + " / "
                + drop(model, "sleeveR3", "sleeveR4", "sleeveR5"));
    }

    private static boolean near(float actual, float expected) {
        return Math.abs(actual - expected) < .001F;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
