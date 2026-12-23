package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.AnimationState;
import com.dawnduskterminal.geckolib3.core.PlayState;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.builder.AnimationBuilder;
import com.dawnduskterminal.geckolib3.core.controller.AnimationController;
import com.dawnduskterminal.geckolib3.core.event.InstructionKeyFrameExecutor;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.MolangParser;
import com.dawnduskterminal.geckolib3.core.molang.builtin.query.PositionDelta;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.core.molang.context.IContext;
import com.dawnduskterminal.geckolib3.core.molang.storage.VariableStorage;
import com.dawnduskterminal.geckolib3.core.molang.util.StringPool;
import com.dawnduskterminal.geckolib3.core.snapshot.BoneTopLevelSnapshot;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoBone;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;
import com.dawnduskterminal.molang.runtime.Function;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 直接步进运行时控制器，避免依赖客户端窗口或替代动画实现。 */
public final class AnimationControllerTest {
    // 两刻一圈，事件 0、1、2 分别标记起点、中点和末帧。骨骼位置独立反映本圈时间。
    private static final String TIMED = """
            "animation_length":0.1,"bones":{"arm":{"position":["1+q.anim_time*40","v.starts",0]}},
            "timeline":{"0.0":["v.starts=v.starts+1;","probe.event(0);"],"0.05":"probe.event(1);",
              "0.1":["v.end=q.anim_time;","probe.event(2);"]}
            """;
    private static final String CLIPS = """
            {"animations":{
              "swing":{"animation_length":1,"bones":{"arm":{"rotation":["v.jump+v.qh+v.random",0,0]}},
                "timeline":{"0.0":["v.jump=q.anim_time;","v.qh=!v.jump?v.qh+1+(v.qh>=2?-v.qh);",
                  "v.random=math.random(-30,30);","probe.event(1);","v.after=v.after+1;"],"0.1":"probe.event(1);"}},
              "mixed":{"animation_length":1,"bones":{"arm":{"position":["v.x",0,0]}},
                "timeline":{"0.0":["v.x=math.max(1,probe.event(1));","v.x=2;probe.event(1);"]}},
              "unused":{"animation_length":1,"bones":{"arm":{"scale":[1,1,1]}},"timeline":{"0.0":"v.x=1;"}},
              "hold":{"animation_length":0.1,"loop":"hold_on_last_frame","bones":{"arm":{"position":{"0.0":[1,0,0],"0.1":[5,0,0]}}}},
              "loop":{"animation_length":0.1,"loop":true,"bones":{"arm":{"position":{"0.0":[1,0,0],"0.1":[5,0,0]}}}},
              "once":{"animation_length":0.1,"bones":{"arm":{"position":[1,0,0]}}},
              "single":{%s},"held":{"loop":"hold_on_last_frame",%s},"cycle":{"loop":true,%s},
              "cleanup":{"animation_length":0.1,"bones":{"arm":{"position":["probe.pose(v.arm+q.anim_time*10)",0,0]}},
                "timeline":{"0.05":["v.arm=4;","probe.event(1);"],"0.1":["v.arm=0;","probe.event(2);"]}},
              "empty":{"animation_length":0.1,"timeline":{"0.1":"probe.event(2);"}},
              "motion":{"loop":true,"animation_length":0.0101,"timeline":{
                "0":"probe.input(q.anim_time,probe.delta(0),probe.delta(1),probe.delta(2),probe.delta(0));",
                "0.0101":"probe.input(q.anim_time,probe.delta(0),probe.delta(1),probe.delta(2),probe.delta(0));"}},
              "still":{"loop":true,"animation_length":0,"timeline":{"0":"probe.event(0);"}},
              "short":{"loop":true,"animation_length":0.0101,
                "timeline":{"0.0":["v.travel=v.travel+probe.delta(0);","probe.event(0);"]}}
            }}
            """.formatted(TIMED, TIMED, TIMED);

    public static void run() throws Exception {
        transitionTimeline();
        committedPose();
        handClips();
        swingEdges();
        extraReplay();
        System.out.println(
                "PASS transition timeline, committed poses, hand loop modes, swing edges and explicit replay");
        boundaries();
    }

    @FunctionalInterface
    private interface Scenario {
        void run() throws Exception;
    }

    private static void scenario(List<String> failures, String name, Scenario test) throws Exception {
        try {
            test.run();
            System.out.println("PASS " + name);
        } catch (AssertionError error) {
            failures.add(name);
            System.err.println("FAIL " + name + ": " + error.getMessage());
        }
    }

    private static void boundaries() throws Exception {
        List<String> failures = new ArrayList<>();
        record Sample(String clip, double tick, String order, double position) {}
        for (Sample s : List.of(
                new Sample("single", 1, "01", 3),
                new Sample("single", 2, "012", 5),
                new Sample("single", 3.5, "012", 5),
                new Sample("held", 2, "012", 5),
                new Sample("held", 8, "012", 5),
                new Sample("cycle", 2, "0120", 1),
                new Sample("cycle", 2.5, "0120", 2),
                new Sample("cycle", 3, "01201", 3),
                new Sample("cycle", 4.8, "0120120", 2.6),
                new Sample("cycle", 8, "0120120120120", 1))) {
            scenario(failures, s.clip + " @ " + s.tick, () -> {
                Rig r = running(s.clip);
                if (s.tick == 2) r.step(1, true);
                r.step(s.tick, true);
                r.expect(s.order, s.position);
                if (s.order.contains("2")) check(Math.abs(r.value("end") - 0.1) < 1e-6, "wrong end time");
                if (s.clip.equals("single") && s.tick >= 2)
                    check(r.controller.getAnimationState() == AnimationState.STOPPED, "single still running");
            });
        }
        scenario(failures, "stopped single does not resubmit", () -> {
            Rig r = running("single");
            r.step(2, true);
            for (double tick : new double[] {2, 3, 5}) {
                r.step(tick, true);
                check(r.writes == 0 && r.controller.getAnimationState() == AnimationState.STOPPED, "resubmitted");
            }
            r.expectOrder("012");
        });
        for (String clip : List.of("held", "cycle")) {
            scenario(failures, clip + " repeated boundary", () -> {
                Rig r = running(clip);
                r.step(2, true);
                r.step(2, true);
                if (clip.equals("held")) r.expect("012", 5);
                else r.expect("0120", 1);
            });
        }
        for (String next : new String[] {null, "cycle"}) {
            scenario(failures, "interrupt single with " + next, () -> {
                Rig r = running("single");
                r.clip = next;
                r.step(3, true);
                r.step(3, true);
                r.expectOrder(next == null ? "0" : "00");
            });
        }
        scenario(failures, "explicit replay during playback", () -> {
            Rig r = running("single");
            r.step(1, true);
            r.controller.markNeedsReload();
            r.step(1, true);
            r.step(1, true);
            r.expect("010", 1);
        });
        scenario(failures, "same name requires explicit replay", () -> {
            Rig r = running("single");
            r.step(2, true);
            r.step(3, true);
            r.controller.markNeedsReload();
            r.step(4, true);
            r.step(4, true);
            r.expect("0120", 1);
        });
        scenario(failures, "transition prefix consumed only on first lap", () -> {
            Rig r = new Rig("cycle", 2);
            r.step(0, false);
            check(r.value("starts") == 1 && r.events == 0, "prefix not isolated");
            r.step(2, true);
            r.step(4, true);
            r.expect("0120", 1);
            check(r.value("starts") == 2, "wrong number of initializations");
        });
        for (String clip : List.of("single", "held", "cycle")) {
            scenario(failures, clip + " deferred events", () -> {
                Rig r = running(clip);
                r.step(3, false);
                r.expectOrder("0");
                if (clip.equals("single")) check(r.writes == 0, "premature final pose");
                r.step(3, true);
                if (clip.equals("cycle")) r.expect("01201", 3);
                else r.expect("012", 5);
            });
        }
        for (int fps : new int[] {30, 60, 144, 240}) {
            scenario(failures, "cycle at " + fps + " FPS", () -> {
                Rig r = running("cycle");
                for (int i = 1; i * 20 < fps * 5; i++) r.step(i * 20.0 / fps, true);
                r.step(5, true);
                r.expect("01201201", 3);
            });
        }
        for (int laps : new int[] {1, 4}) {
            scenario(failures, "10.1 ms motion x" + laps, () -> {
                Rig r = running("short");
                r.frameMotion().sample(0, Vec3.ZERO, 0);
                double tick = r.getAnimation("short").animationLength * laps;
                r.frameMotion().sample(tick, new Vec3(0.5, 0, 0), 0);
                r.step(tick, true);
                r.step(tick, true);
                check(Math.abs(r.value("travel") - 0.5) < 1e-6, "travel=" + r.value("travel"));
                r.expectOrder("0".repeat(laps + 1));
            });
        }
        scenario(failures, "extra action after two-tick transition", () -> {
            Rig r = new Rig("single", 2);
            r.controller = r.getAnimationData().getAnimationControllers().getLast();
            check(r.playOnce("single"), "extra rejected");
            for (int tick = 0; tick <= 4; tick++) r.step(tick, true);
            r.expect("012", 5);
            r.step(5, true);
            check(!r.isPlayingAction() && r.writes == 0, "finished extra not released");
        });
        for (double tick : new double[] {2, 3.5}) {
            scenario(failures, "final pose before cleanup @ " + tick, () -> {
                Rig r = running("cleanup");
                r.order.setLength(0);
                r.step(tick, false);
                r.expectOrder("");
                r.step(tick, true);
                r.expect("1p2", 5);
                check(r.value("arm") == 0, "cleanup not executed");
                r.step(tick, true);
                r.expectOrder("1p2");
                check(r.writes == 0, "duplicate final pose");
            });
        }
        scenario(failures, "cleanup without bones", () -> {
            Rig r = running("empty");
            r.step(3, true);
            r.step(4, true);
            r.expectOrder("2");
        });
        scenario(failures, "queue handoff", AnimationControllerTest::queueHandoff);
        scenario(failures, "budget and replay", AnimationControllerTest::lapBudget);
        scenario(failures, "speed, pause and invalid time", AnimationControllerTest::speedChanges);
        scenario(failures, "short loop motion and residual", AnimationControllerTest::motionResidual);
        scenario(failures, "deferred motion and discontinuities", AnimationControllerTest::motionPath);
        scenario(failures, "independent motion cursors", AnimationControllerTest::independentMotion);
        scenario(failures, "frame admission and reentry", AnimationControllerTest::frameAdmission);
        scenario(failures, "frame time at high entity ages", AnimationControllerTest::framePrecision);
        scenario(failures, "paused frame and model replacement", AnimationControllerTest::pausedModel);
        scenario(failures, "transition model replacement", AnimationControllerTest::transitionModel);
        scenario(failures, "paused motion discontinuity", AnimationControllerTest::pausedMotion);
        scenario(failures, "animation replacement and explicit replay", AnimationControllerTest::frameReplacement);
        check(failures.isEmpty(), failures.size() + " controller failures: " + failures);
    }

    private static void frameAdmission() throws Exception {
        Rig r = new Rig("cycle", 0);
        check(!r.frame(10, 0, false, 0, 0), "missing model was committed");
        r.bindModel();
        r.reenter = true;
        check(r.frame(10, 0, false, 0, 0), "first sample was skipped");
        check(!r.frame(10, 0, false, 1, 0) && r.evaluations == 1, "duplicate frame was evaluated");
        check(r.frame(10, 0.25f, false, 1, 0), "sub-frame sample was lost");
        r.expectOrder("0");
        check(!r.frame(10, 0, false, 4, 0), "clock moved backwards");
        check(!r.frame(10, Float.NaN, false, 4, 0), "invalid time accepted");
        check(r.frame(12, 0.25f, false, 2, 0), "loop boundary was skipped");
        check(!r.frame(12, 0.25f, false, 3, 0), "duplicate loop boundary was evaluated");
        r.expectOrder("0120");
        check(r.evaluations == 3 && r.getSeekTime() == 2.25, "incorrect frame count or time");
    }

    private static void framePrecision() throws Exception {
        for (int rate : new int[] {60, 120, 144, 240}) {
            Rig r = new Rig("cycle", 0);
            r.bindModel();
            int age = 1_000_000_000;
            for (int i = 0; i <= rate; i++) {
                int tick = i * 20 / rate;
                float partial = (i * 20 % rate) / (float) rate;
                check(r.frame(age + tick, partial, false, 0, 0), "lost sample at " + rate + " FPS: " + i);
            }
            check(r.getSeekTime() == 20 && r.evaluations == rate + 1, "time drift at " + rate + " FPS");
            check(r.frame(age + 20, 1, false, 0, 0), "partial tick 1 was replaced");
            check(!r.frame(age + 21, 0, false, 0, 0) && r.getSeekTime() == 21, "duplicate tick boundary");
        }
    }

    private static void pausedModel() throws Exception {
        Rig r = new Rig("cycle", 0);
        r.bindModel();
        check(r.frame(10, 0, true, 0, 0), "missing initial pose while paused");
        check(r.frame(11, 0, false, 1, 0), "first active frame was skipped");
        r.expectOrder("0");
        check(!r.frame(11, 0, true, 1, 0), "paused pose changed");
        r.bindModel();
        check(r.frame(11, 0, true, 1, 0), "replacement model was not initialized");
        check(!r.frame(11, 0, true, 1, 0), "replacement model was initialized twice");
        r.expectOrder("0");
        check(r.frame(12, 0, false, 2, 0), "resume was skipped");
        r.expectOrder("01");
        check(r.frameMotion().delta().x == 1 && r.getSeekTime() == 2, "stationary pause discarded motion");
        check(r.model.bones().get("arm").getPositionY() == 1, "geometry change cleared v.starts");
    }

    private static void transitionModel() throws Exception {
        Rig r = new Rig("cycle", 2);
        r.bindModel();
        r.frame(10, 0, false, 0, 0);
        check(r.frameValue("starts") == 1, "missing initial transition assignment");
        r.frame(11, 0, false, 0, 0);
        r.bindModel();
        r.frame(11, 0, true, 0, 0);
        check(r.frameValue("starts") == 1, "transition assignment was repeated on rebind");
        check(r.model.bones().get("arm").getPositionY() == 0, "replacement did not start from the new bone");
        r.frame(12, 0, false, 0, 0);
        r.expectOrder("");
        r.frame(13, 0, false, 0, 0);
        r.expectOrder("0");
        check(r.model.bones().get("arm").getPositionY() == 1, "transition did not retain its first assignment");
    }

    private static void frameReplacement() throws Exception {
        Rig r = new Rig("cycle", 0);
        r.bindModel();
        r.frame(10, 0, false, 0, 0);
        r.frame(11, 0, false, 0, 0);
        r.expectOrder("0");
        Rig replacement = new Rig("cycle", 0);
        r.animationFile = replacement.animationFile;
        check(r.frame(11, 0, true, 0, 0), "replacement animation not committed");
        check(r.frameValue("synchronized") == r.evaluations, "newly synchronized value was cleared");
        r.frame(12, 0, false, 0, 0);
        r.expectOrder("0");
        replacement.expectOrder("0");
        check(r.model.bones().get("arm").getPositionY() == 1, "new animation inherited old v.starts");
        r.controller.markNeedsReload();
        r.frame(13, 0, false, 0, 0);
        r.frame(14, 0, false, 0, 0);
        replacement.expectOrder("00");
        check(r.model.bones().get("arm").getPositionY() == 2, "explicit replay cleared v.starts");
        r.clip = null;
        r.frame(17, 0, false, 0, 0);
        replacement.expectOrder("00");
        check(r.controller.getAnimationState() == AnimationState.STOPPED, "interrupted clip still running");
    }

    private static void pausedMotion() throws Exception {
        for (boolean turnOnly : new boolean[] {false, true}) {
            Rig r = new Rig("motion", 0);
            r.bindModel();
            r.frame(0, 0, false, 0, 179);
            r.frame(1, 0, false, 1, -179);
            int events = r.inputs.size();
            int x = turnOnly ? 1 : 4;
            float yaw = turnOnly ? 30 : -179;
            check(!r.frame(21, 0, true, x, yaw), "paused motion was committed");
            check(r.inputs.size() == events && r.getSeekTime() == 1, "pause consumed events or time");
            check(r.frame(22, 0, false, x, yaw), "first resume sample was skipped");
            FrameMotion motion = r.frameMotion();
            check(
                    motion.groundSpeed() == 0
                            && motion.bodyYaw() == yaw
                            && motion.delta().equals(Vec3.ZERO),
                    "resume consumed the paused displacement or turn");
            check(r.frame(23, 0, false, x + 1, yaw), "second resume sample was skipped");
            double delivered = r.inputs.subList(events, r.inputs.size()).stream()
                    .mapToDouble(input -> input.delta.x)
                    .sum();
            check(Math.abs(delivered - (9 * 0.202 - 1)) < 1e-6, "motion crossed the pause break: " + delivered);
            check(motion.delta().x == 1 && motion.groundSpeed() > 0 && r.getSeekTime() == 3, "motion did not resume");
        }
    }

    private static void queueHandoff() throws Exception {
        Rig r = new Rig("single", 0);
        var queue = new AnimationBuilder().playOnce("single").playAndHold("held");
        r.controller = new AnimationController<>(r, "queue", 0, event -> {
            event.getController().setAnimation(queue);
            return PlayState.CONTINUE;
        });
        r.step(0, true);
        r.step(0, true);
        r.step(3, false);
        check(r.writes == 0, "queue advanced early");
        r.step(3, true);
        r.expect("012", 5);
        r.step(4, true);
        r.step(4, true);
        r.expect("0120", 1);
        r.step(7, true);
        r.step(8, true);
        r.expect("012012", 5);
    }

    private static void lapBudget() throws Exception {
        Rig r = running("cycle");
        for (int laps : new int[] {64, 128, 130}) {
            r.step(261, true);
            r.expect("012".repeat(laps) + (laps == 130 ? "01" : "0"), 3);
        }
        r.step(600, true);
        String delivered = r.order.toString();
        r.controller.markNeedsReload();
        r.step(600, true);
        r.step(600, true);
        r.expect(delivered + "0", 1);
        Rig silent = running("loop");
        silent.step(200_001, true);
        silent.expect("", 3);
    }

    private static void speedChanges() throws Exception {
        Rig r = running("cycle");
        r.controller.setAnimationSpeed(2);
        r.step(1.25, true);
        r.expect("0120", 2);
        r.controller.setAnimationSpeed(0);
        r.step(10, true);
        r.expect("0120", 2);
        r.step(Double.NaN, true);
        r.step(8, true);
        r.controller.setAnimationSpeed(0.5);
        r.step(11, true);
        r.expect("01201", 3);
        Rig still = running("still");
        still.step(600, true);
        still.expectOrder("0");
    }

    private record Input(double time, Vec3 delta, float yaw) {}

    private static void motionResidual() throws Exception {
        Rig r = running("motion");
        Vec3 end = new Vec3(1, 2, -1);
        r.frameMotion().sample(0.505, end, 20);
        r.step(0.505, true);
        r.step(0.505, true);
        check(r.inputs.size() == 5, "expected two full laps");
        r.input(0, 0, Vec3.ZERO, 0);
        r.input(1, 0.0101, end.scale(0.4), 8);
        r.input(2, 0, Vec3.ZERO, 8);
        r.input(3, 0.0101, end.scale(0.4), 16);
        r.input(4, 0, Vec3.ZERO, 16);
        check(r.context.animationControllerContext().eventMotion() == null, "motion leaked into pose");
        check(Math.abs(r.context.animationControllerContext().animTime() - 0.00505) < 1e-8, "phase not restored");
        r.frameMotion().sample(0.606, end, 20);
        r.step(0.606, true);
        r.input(5, 0.0101, end.scale(0.2), 20);
        r.input(6, 0, Vec3.ZERO, 20);
    }

    private static void motionPath() throws Exception {
        Rig r = new Rig("motion", 0);
        r.frameMotion().sample(0, Vec3.ZERO, 179);
        r.step(0, true);
        r.step(0, true);
        Vec3 turn = new Vec3(1, 0, 0);
        r.frameMotion().sample(0.202, turn, -179);
        r.step(0.202, false);
        r.frameMotion().sample(0.404, Vec3.ZERO, -177);
        r.step(0.404, true);
        r.input(1, 0.0101, turn, 181);
        r.input(3, 0.0101, turn.scale(-1), 183);
        r.frameMotion().sample(0.606, new Vec3(20, 0, 0), 90);
        r.step(0.606, true);
        r.input(5, 0.0101, Vec3.ZERO, 90);
        r.frameMotion().sample(6.06, new Vec3(21, 0, 0), 95);
        r.step(6.06, true);
        check(r.inputs.size() == 61, "motion break lost events");
        for (Input input : r.inputs.subList(5, 61)) check(input.delta.length() < 1e-8, "interpolated across break");
    }

    private static void independentMotion() throws Exception {
        Rig r = running("motion");
        var first = r.controller;
        r.controller = new AnimationController<>(r, "other", 0, e -> YsmHandAnimations.play(e, "motion"));
        r.step(0, true);
        r.step(0, true);
        Vec3 end = new Vec3(1, 0, 0);
        r.frameMotion().sample(0.202, end, 25);
        r.step(0.202, true);
        r.controller = first;
        r.step(0.202, true);
        r.input(2, 0.0101, end, 25);
        r.input(4, 0.0101, end, 25);
    }

    private static Rig running(String clip) throws Exception {
        Rig r = new Rig(clip, 0);
        r.frameMotion().sample(0, Vec3.ZERO, 0);
        r.step(0, true);
        r.step(0, true);
        return r;
    }

    private static void transitionTimeline() throws Exception {
        Rig r = new Rig("swing", 2);
        r.step(0, false);
        check(r.value("qh") == 1 && r.events == 0, "transition did not isolate zero-time assignments");
        double random = r.value("random");
        r.step(1, true);
        check(Math.abs(r.rotation + Math.toRadians(1 + random) / 2) < 1e-5, "wrong transition target");
        r.step(2, false);
        check(r.events == 0 && r.value("after") == 0, "unscheduled events");
        r.step(2, true);
        r.step(2, true);
        check(
                r.events == 1 && r.value("after") == 1 && r.value("qh") == 1 && r.value("random") == random,
                "duplicate or skipped zero-time instruction");
        r.step(4, true);
        check(r.events == 2, "positive-time instruction");
        r.controller.markNeedsReload();
        r.step(5, true);
        check(r.value("qh") == 2 && r.events == 2, "explicit same-name restart");
        var timeline = new InstructionKeyFrameExecutor(r.getAnimation("swing").customInstructionKeyframes);
        timeline.initializeTransition(r.evaluator, variable -> true);
        check(r.value("qh") == 1 && r.events == 2, "another executor inherited the first cursor");
        timeline.executeRemaining(r.evaluator);
        check(r.value("qh") == 1 && r.events == 4, "remaining instructions replayed initialization");
        timeline.reset();
        timeline.executeTo(r.evaluator, 0);
        check(r.value("qh") == 2 && r.events == 5, "loop did not reset instruction cursor");
        Rig mixed = new Rig("mixed", 2);
        mixed.step(0, true);
        check(mixed.events == 0 && mixed.value("x") == 0, "nested event ran early");
        mixed.step(2, true);
        check(mixed.events == 2 && mixed.value("x") == 2, "mixed program was reordered");
        Rig unused = new Rig("unused", 2);
        unused.step(0, true);
        check(unused.value("x") == 0, "unrelated variable ran early");
        Rig immediate = new Rig("swing", 0);
        immediate.step(0, true);
        check(immediate.value("qh") == 0, "zero-duration transition changed scheduling");
    }

    private static void committedPose() throws Exception {
        Rig a = new Rig("swing", 2);
        Rig b = new Rig("swing", 2);
        a.bone.rotationValueX = 0.7f;
        a.bone.positionOffsetX = 4;
        a.bone.scaleValueX = 2;
        a.bone.commit();
        a.bone.rotationValueX = 0;
        a.bone.positionOffsetX = 0;
        a.bone.scaleValueX = 1;
        b.bone.rotationValueX = 1;
        b.step(0, true);
        a.step(0, true);
        var start = a.controller.getBoneAnimationQueues().getFirst().snapshot();
        check(
                Math.abs(a.rotation - 0.5) < 1e-6 && start.positionOffsetX == 4 && start.scaleValueX == 2,
                "partial layer replaced committed pose");
        check(
                b.rotation == 0
                        && b.controller.getBoneAnimationQueues().getFirst().snapshot().scaleValueX == 1,
                "first frame or entity isolation");
        a.bone.commit();
        check(start.rotationValueX == 0.7f, "transition origin aliased a later commit");
        a.bone = Rig.bone();
        a.dirty = true;
        a.step(1, true);
        check(a.rotation == 0, "model replacement reused old pose");
    }

    private static void handClips() throws Exception {
        for (String clip : List.of("hold", "loop", "once")) {
            Rig r = new Rig(clip, 0);
            r.step(0, true);
            r.step(1, true);
            r.step(4, true);
            if (clip.equals("once")) {
                check(r.controller.getAnimationState() == AnimationState.STOPPED, "single clip repeated");
            } else {
                // 第 1 刻开始播放，第 4 刻时已播放一圈加半圈。
                check(r.position == (clip.equals("hold") ? 5 : 3), "wrong loop mode: " + clip);
            }
            r.clip = null;
            r.step(5, true);
            check(r.controller.getAnimationState() == AnimationState.STOPPED, "cancel did not release layer");
            r.clip = clip;
            r.step(6, true);
            check(r.position == 1, "same hand clip did not resume");
        }
    }

    private static void swingEdges() throws Exception {
        Rig r = new Rig("swing", 2);
        r.hand = new YsmHandAnimations.SwingState();
        r.swinging = true;
        for (double t : new double[] {0, 1, 1.3, 1.6, 2}) r.step(t, true);
        check(r.value("qh") == 1 && r.events == 1, "one swing restarted during rendering");
        r.sequence++;
        r.step(5, true);
        r.step(5.5, true);
        check(r.value("qh") == 2 && r.controller.tickOffset == 5, "missed a new accepted swing");
        r.swinging = false;
        r.step(7, true);
        check(r.controller.getAnimationState() == AnimationState.RUNNING, "single swing lost tail");
        r.sleeping = true;
        r.step(8, true);
        r.sleeping = false;
        r.swinging = true;
        r.step(9, true);
        check(r.controller.getAnimationState() == AnimationState.STOPPED, "interrupted swing resumed");
        r.sequence++;
        r.clip = null;
        r.step(10, true);
        r.clip = "swing";
        r.step(11, true);
        check(r.controller.getAnimationState() == AnimationState.STOPPED, "missing clip resumed an old swing");
        for (String clip : List.of("loop", "hold")) {
            r.sequence++;
            r.clip = clip;
            r.swinging = true;
            r.step(10 + r.sequence, true);
            check(r.controller.getCurrentAnimation().animationName.equals(clip), "new swing did not start");
            r.swinging = false;
            r.step(10.5 + r.sequence, true);
            check(r.controller.getAnimationState() == AnimationState.STOPPED, "persistent swing did not release");
        }
    }

    @SuppressWarnings("unchecked")
    private static void extraReplay() throws Exception {
        Rig r = new Rig("swing", 2);
        r.controller = r.getAnimationData().getAnimationControllers().getLast();
        check(r.playOnce("swing"), "extra rejected");
        r.step(0, true);
        r.step(1, true);
        check(r.playOnce("swing"), "second extra rejected");
        r.step(2, true);
        r.step(3, true);
        check(r.value("qh") == 2 && r.controller.tickOffset == 2, "extra request not consumed exactly once");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Rig extends YsmAnimatable<Entity> {
        final Map<String, Animation> animations = new java.util.HashMap<>();
        AnimationFile animationFile = new AnimationFile(animations);
        final VariableStorage storage = new VariableStorage();
        final AnimationEvent<YsmAnimatable<Entity>> event = new AnimationEvent<>(this, 0, 0, 0, false, List.of());
        final AnimationContext<?> context = new AnimationContext<>(null, this, event, null);
        final ExpressionEvaluator<AnimationContext<?>> evaluator = ExpressionEvaluator.evaluator(context);
        AnimationController<YsmAnimatable<Entity>> controller;
        BoneTopLevelSnapshot bone = bone();
        YsmHandAnimations.SwingState hand;
        String clip;
        boolean dirty = true, swinging, sleeping;
        long sequence;
        int events, writes;
        final StringBuilder order = new StringBuilder();
        final List<Input> inputs = new ArrayList<>();
        double seekTime;
        float rotation, position;
        AnimatedGeoModel model;
        boolean reenter;
        int evaluations;

        Rig(String clip, int transition) throws Exception {
            super(null, ResourceLocation.withDefaultNamespace("test"), null, null);
            this.clip = clip;
            Function eventFunction = (ctx, args) -> {
                order.append(args.getAsInt(ctx, 0));
                return ++events;
            };
            // 无窗口夹具没有实体，仅跳过实体类型检查，位移仍由运行时查询读取。
            Function delta = new PositionDelta() {
                @Override
                protected boolean validateContext(IContext<?> context) {
                    return true;
                }
            };
            Function input = (ctx, args) -> {
                double x = args.getAsDouble(ctx, 1);
                Vec3 movement = new Vec3(x, args.getAsDouble(ctx, 2), args.getAsDouble(ctx, 3));
                check(x == args.getAsDouble(ctx, 4), "multiple reads changed the input");
                inputs.add(new Input(
                        args.getAsDouble(ctx, 0),
                        movement,
                        ((IContext<?>) ctx.entity())
                                .animationControllerContext()
                                .eventMotion()
                                .bodyYaw()));
                return 0;
            };
            Function pose = (ctx, args) -> {
                order.append('p');
                return args.getAsDouble(ctx, 0);
            };
            Map<String, Function> probe = Map.of("delta", delta, "input", input, "event", eventFunction, "pose", pose);
            var parser = new MolangParser(Map.of("probe", probe::get));
            var root = JsonParser.parseString(CLIPS).getAsJsonObject();
            for (var entry : root.getAsJsonObject("animations").entrySet()) {
                animations.put(entry.getKey(), JsonAnimationUtils.deserializeJsonToAnimation(entry, parser));
            }
            context.setStorage(storage);
            context.setRandom(new Random(7));
            controller = new AnimationController<>(
                    this,
                    "hand",
                    transition,
                    e -> hand == null
                            ? YsmHandAnimations.play(e, this.clip)
                            : hand.play(e.getController(), sequence, swinging, sleeping, this.clip));
        }

        static BoneTopLevelSnapshot bone() {
            var geo = new GeoBone(
                    List.of(), "arm", new Vector3f(), new Vector3f(0.2f, 0, 0), null, false, 0.0, false, false);
            return new BoneTopLevelSnapshot(new AnimatedGeoBone(geo, null));
        }

        void bindModel() {
            var arm = new GeoBone(List.of(), "arm", new Vector3f(), new Vector3f(), null, false, 0.0, false, false);
            model = new AnimatedGeoModel(new GeoModel(List.of(arm), null));
            getAnimationProcessor().registerModelRenderer(model.bones());
            getAnimationData().getAnimationControllers().clear();
            addAnimationController(controller);
        }

        @Override
        public boolean updateModel() {
            return model != null;
        }

        @Override
        public AnimatedGeoModel getCurrentModel() {
            return model;
        }

        double frameValue(String name) {
            var variables = (VariableStorage) getAnimationProcessor().getPublicVariableStorage();
            Object value = variables.getScoped(StringPool.computeIfAbsent(name));
            return value instanceof Number number ? number.doubleValue() : 0;
        }

        @Override
        protected void beforeEvaluation() {
            evaluations++;
            setRoaming("synchronized", evaluations);
            if (reenter) {
                reenter = false;
                check(!frame(10, 0, false, 0, 0), "recursive evaluation entered an uncommitted model");
            }
        }

        boolean frame(int tick, float partial, boolean paused, double x, float yaw) {
            var sample = new AnimationEvent<>(this, 0, 0, partial, false, List.of());
            var ctx = new AnimationContext<>(null, this, sample, null);
            return submitFrame(ctx, sample, frameTime(tick, partial), paused, new Vec3(x, 0, 0), yaw);
        }

        @Override
        public double getSeekTime() {
            return model == null ? seekTime : super.getSeekTime();
        }

        void input(int index, double time, Vec3 delta, float yaw) {
            Input input = inputs.get(index);
            check(
                    Math.abs(input.time - time) < 1e-8
                            && input.delta.distanceTo(delta) < 1e-6
                            && Math.abs(input.yaw - yaw) < 1e-5,
                    "input " + index + ": " + input);
        }

        void expectOrder(String expected) {
            check(expected.contentEquals(order), "expected events=" + expected + ", got=" + order);
        }

        void expect(String expected, double x) {
            check(
                    expected.contentEquals(order) && writes == 1 && Math.abs(position - x) < 1e-5,
                    "expected events=" + expected + ", x=" + x + "; got events=" + order + ", writes=" + writes
                            + (writes == 0 ? "" : ", x=" + position));
        }

        void step(double tick, boolean scheduled) {
            seekTime = tick;
            writes = 0;
            event.setController(controller);
            controller.process(tick, event, evaluator, List.of(bone), false, dirty, scheduled);
            dirty = false;
            for (var queue : controller.getBoneAnimationQueues()) {
                if (!queue.rotationQueue().isEmpty())
                    rotation = queue.rotationQueue().remove().getLerpPoint(evaluator).x;
                writes += queue.positionQueue().size();
                if (!queue.positionQueue().isEmpty())
                    position = queue.positionQueue().remove().getLerpPoint(evaluator).x;
                if (!queue.scaleQueue().isEmpty()) queue.scaleQueue().remove().getLerpPoint(evaluator);
            }
        }

        double value(String name) {
            Object value = storage.getScoped(StringPool.computeIfAbsent(name));
            return value instanceof Number number ? number.doubleValue() : 0;
        }

        @Override
        protected AnimationFile getAnimationFile() {
            return animationFile;
        }

        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<Entity>> event) {
            return null;
        }
    }
}
