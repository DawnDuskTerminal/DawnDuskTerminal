package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.client.animation.functions.BonePivotAbs;
import com.dawnduskterminal.client.animation.functions.FirstOrderFunction;
import com.dawnduskterminal.client.animation.functions.SecondOrderFunction;
import com.dawnduskterminal.geckolib3.core.AnimationState;
import com.dawnduskterminal.geckolib3.core.PlayState;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.builder.AnimationBuilder;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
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
import com.dawnduskterminal.geckolib3.resource.GeckoLibCache;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.modules.creature.ghast.client.TowerGhastRenderer;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;
import com.dawnduskterminal.molang.runtime.Function;
import com.dawnduskterminal.molang.runtime.binding.ValueConversions;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;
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
              "script":{"animation_length":0.1,
                "bones":{"arm":{"position":["ysm.play_sound('bone','bad1',true,1,1)","ysm.stop_sound('voice')",0]}},
                "timeline":{"0":["ysm.play_sound('voice','id1',false,probe.event(3),0.75);",
                  "ysm.play_sound('voice','id2',true,1,1);","ysm.play_sound(0,'id3',false,1,1);",
                  "ysm.play_sound('x','id4',1,1);","ysm.play_sound('x','bad1',false,'bad',1);",
                  "ysm.play_sound('x','id5',false,1,0);","ysm.play_sound('x','id6',false,v.invalid,1);",
                  "ysm.stop_sound('0');","probe.event(4);"],"0.05":"ysm.stop_sound('voice');"}},
              "particles":{"loop":true,"animation_length":0.1,
                "bones":{"arm":{"position":["ysm.particle('flame',probe.event(9),0,0,0,0,0,0,1,1)",0,0]}},
                "timeline":{"0":["ysm.particle('flame',probe.event(1),0,0,0,0,0,0,1,probe.event(2));","probe.event(3);"],
                  "0.1":"ysm.abs_particle('flame',0,0,0,0,0,0,0,1,probe.event(4));"}},
              "particleInput":{"animation_length":1,"timeline":{"0":[
                "ysm.abs_particle('minecraft:flame',1,2,3,1,0,-1,2,0,10);",
                "ysm.particle('flame',1,2,3,1,0,-1,2,0,10);",
                "ysm.particle('dust 1 0 0.1 2',0,0,0,0,0,0,0,1);",
                "ysm.particle('dust 1 0 0.1 5',0,0,0,0,0,0,0,1,20);",
                "ysm.particle('dust 1.1 0 0 1',0,0,0,0,0,0,0,1,20);",
                "ysm.particle('dust nan 0 0 1',0,0,0,0,0,0,0,1,20);",
                "ysm.particle('dust 0 0 0 1e999',0,0,0,0,0,0,0,1,20);",
                "ysm.particle('other:flame',0,0,0,0,0,0,0,1,20);",
                "ysm.particle('flame{}',0,0,0,0,0,0,0,1,20);",
                "ysm.particle('flame','1',0,0,0,0,0,0,1,probe.event(5));",
                "ysm.particle('flame',v.invalid,0,0,0,0,0,0,1,20);",
                "ysm.particle('flame',0,0,0,0,0,0,0,61,20);",
                "ysm.particle('flame',0,0,0,0,0,0,0,-1,20);",
                "ysm.particle('flame',0,0,0,0,0,0,0,1,201);","v.after=7;"]}},
              "voices":{"loop":true,"animation_length":0.1,"timeline":{"0":"ysm.play_sound('voice','id1',false,1,1);"},
                "sound_effects":{"0":{"effect":"id7"}}},
              "audibleCycle":{"loop":true,"animation_length":0.1,
                "timeline":{"0":["v.laps=v.laps+1;","ysm.play_sound('voice','start',false,1+0*probe.event(0),1);"],
                  "0.05":"probe.event(1);","0.1":["probe.event(2);","ysm.play_sound(0,'tail',false,1,1);"]},
                "sound_effects":{"0.0":{"effect":"zero"},"0.05":{"effect":"mid"},"0.1":{"effect":"end"}}},
              "audio":{"animation_length":0.1,"bones":{"arm":{"position":["v.x",0,0]}},
                "timeline":{"0":["v.x=v.x+1;","probe.event(0);"],"0.05":"probe.event(1);","0.1":"probe.event(2);"},
                "sound_effects":{"0.1":{"effect":"end"},"0.05":[{"effect":"mid"},null,{},1,{"effect":"next"}],
                  "0":{"effect":"start"},"0.00":{"effect":"second"},"NaN":{"effect":"bad"},"1e400":{"effect":"bad"},
                  "-0.1":{"effect":"bad"},"0.11":{"effect":"bad"},"broken":{},"0.02":{"effect":9},"0.03":null}},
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
              "motion":{"loop":true,"animation_length":0.0101,"sound_effects":{"0.005":{"effect":"unknown"}},"timeline":{
                "0":"probe.input(q.anim_time,probe.delta(0),probe.delta(1),probe.delta(2),probe.delta(0));",
                "0.0101":"probe.input(q.anim_time,probe.delta(0),probe.delta(1),probe.delta(2),probe.delta(0));"}},
              "base":{"loop":true,"bones":{"arm":{"rotation":[0,0,"q.life_time*200"]}}},
              "overlap":{"loop":true,"bones":{"joint":{"rotation":[0,0,"q.life_time*200+0*probe.event(2)"]}}},
              "later":{"loop":true,"bones":{"joint":{"rotation":[0,0,70]}}},
              "wrap":{"loop":true,"bones":{"joint":{"rotation":[0,0,"q.life_time<0.02?179:-179"]}}},
              "chain":{"loop":true,"animation_length":0.0101,
                "bones":{"joint":{"rotation":[0,0,"v.turn"]},"root":{"rotation":[0,0,"0*probe.event(1)"]}},
                "timeline":{"0.0101":["v.point=probe.pivot('tip');","v.turn=v.turn+10;",
                  "v.distinct=(v.point==probe.pivot('tip'))?0:1;","v.pivot=probe.pivot('tip').x;"]}},
              "ribbon":{"loop":true,"animation_length":0.0101,"bones":{"arm":{"position":["v.left",0,0]}},
                "timeline":{"0.0101":["v.laps=v.laps+1;","v.target=30*math.sin(17*v.laps);",
                  "v.left=probe.first_order('tip',v.target,0.04);","v.right=probe.first_order('tip',v.target,0.04);"]}},
              "filter":{"loop":true,"timeline":{"0":["v.left=probe.second_order('hair',v.target,2,0.6,1);",
                "v.right=probe.second_order('hair',v.target,2,0.6,1);"]}},
              "resident":{"loop":true,"bones":{"arm":{"position":[1,0,0]}},"timeline":{"0":"probe.event(0);"}},
              "pre_parallel2":{"loop":true,"bones":{"arm":{"position":[0,"v.roaming.shoe","v.cloth"]}},
                "timeline":{"0":["v.roaming.shoe=1;","v.cloth=2;","probe.event(0);"],
                  "0.05":["v.initial=v.roaming.shoe;","v.roaming.shoe=3;","probe.event(1);"]}},
              "delayed":{"loop":true,"timeline":{"0":"probe.event(0);",
                "0.1":"probe.input(q.anim_time,probe.delta(0),0,0,probe.delta(0));"}},
              "still":{"loop":true,"animation_length":0,"timeline":{"0":"probe.event(0);"}},
              "short":{"loop":true,"animation_length":0.0101,
                "timeline":{"0.0":["v.travel=v.travel+probe.delta(0);","probe.event(0);"]}}
            }}
            """.formatted(TIMED, TIMED, TIMED);

    private static void checkMolangEvaluation() throws Exception {
        var rig = new Rig("script", 0);
        var inner = new MolangParser(Map.of()).parseExpressionUnsafe("t.a=(t.a ?? 0)+1;return t.a;");
        Function nested = (ctx, args) -> inner.evalAsDouble(rig.evaluator);
        Function values = (ctx, args) -> List.of(1D, 2D, 3D);
        var parser = new MolangParser(Map.of("probe", name -> name.equals("values") ? values : nested));
        var failures = new ArrayList<String>();
        record Case(String source, int expected) {}
        for (var test : List.of(
                new Case("t.a=4;v.saved=t.a;return temp.a;", 4),
                new Case("return (t.other ?? 0)+v.saved;", 4),
                new Case("1?{1?{return 7;};v.saved=8;};return 9;", 7),
                new Case("return v.saved;", 4),
                new Case("t.a=5;return probe.nested(0)+probe.nested(0)+t.a;", 7),
                new Case("loop(1,{1?{return 7;};});return 9;", 7),
                new Case("return loop(1,{return 7;});return 9;", 7),
                new Case("return loop(1,{return 0;})+5;return 9;", 0),
                new Case("return for_each(t.x,probe.values(0),{t.x==2?{1?{return t.x;};};});return 9;", 2),
                new Case("loop(2,{loop(2,{return 0;});return 8;});return 9;", 0),
                new Case("loop(2,{probe.nested(0);});return 9;", 9),
                new Case("t.i=0;loop(4,{t.i=t.i+1;t.i==2?{break;};});return t.i;", 2),
                new Case("t.i=0;loop(3,{loop(2,{break;});t.i=t.i+1;1?{continue;};t.i=9;});return t.i;", 3),
                new Case("for_each(t.x,probe.values(0),{t.x==1?{continue;};return t.x;});return 9;", 2),
                new Case("v.n=0;return ((v.n=v.n+1)>0)!=((v.n=v.n+1)>2);", 1),
                new Case("return v.n;", 2),
                new Case("return (1<2)!=(1>2);", 1),
                new Case("return 1==(1<2);", 1),
                new Case("return (1<2)!=(2>1);", 0),
                new Case("return (1<2)==(2>1);", 1))) {
            Object result = parser.parseExpressionUnsafe(test.source()).evalUnsafe(rig.evaluator);
            if (ValueConversions.asFloat(result) != test.expected()) {
                failures.add(test.source() + " expected " + test.expected() + ", got " + result);
            }
        }
        check(failures.isEmpty(), failures.toString());
    }

    public static void run() throws Exception {
        checkMolangEvaluation();
        transitionTimeline();
        committedPose();
        handClips();
        swingEdges();
        extraReplay();
        System.out.println(
                "PASS transition timeline, committed poses, hand loop modes, swing edges and explicit replay");
        soundTimeline();
        towerVoices();
        soundScript();
        soundLifetime();
        particleTimeline();
        towerParticles();
        particleInput();
        boundaries();
    }

    private static void particleTimeline() throws Exception {
        Rig r = new Rig("particles", 0);
        r.frameMotion().sample(0, Vec3.ZERO, 0);
        r.step(0, false);
        r.expectOrder("");
        r.step(0, true);
        r.step(0, true);
        r.expectOrder("123");
        check(r.particles.size() == 1, "duplicate particle at tick zero");
        r.step(4, true);
        r.expectOrder("12341234123");
        check(
                r.particles.stream().map(YsmParticles::lifetime).toList().equals(List.of(2, 8, 10)),
                "expected only the latest boundary and current lap");
        System.out.println("PASS timeline-only particles, argument order, repeated draws and lap catch-up");
    }

    private static void towerParticles() throws Exception {
        Path root = Path.of("src/main/resources/assets/dawnduskterminal/ysm/tower_ghast/animations");
        for (String clip : List.of("attacked", "death", "redstone")) {
            boolean redstone = clip.equals("redstone");
            boolean death = clip.equals("death");
            Path file = root.resolve(redstone ? "extra.animation.json" : "main.animation.json");
            var source = JsonParser.parseString(Files.readString(file))
                    .getAsJsonObject()
                    .getAsJsonObject("animations")
                    .getAsJsonObject(clip);
            source.remove("bones");
            Rig r = new Rig(clip, 0);
            var parser = new MolangParser(Map.of("ysm", YsmBinding.INSTANCE));
            var animation = JsonAnimationUtils.deserializeJsonToAnimation(Map.entry(clip, source), parser);
            r.animations.put(clip, animation);
            if (!redstone) {
                var loop = TowerGhastRenderer.mainLoop(animation);
                check(loop == EDefaultLoopTypes.HOLD_ON_LAST_FRAME, "unexpected tower loop: " + clip);
                check(
                        TowerGhastRenderer.mainLoop(r.animations.get("once")) == EDefaultLoopTypes.LOOP,
                        "tower policy leaked into unrelated clips");
                r.controller = new AnimationController<>(r, "main", 0, event -> {
                    event.getController().setAnimation(new AnimationBuilder().addAnimation(clip, loop));
                    return PlayState.CONTINUE;
                });
            }
            r.frameMotion().sample(0, new Vec3(11.5, 32, -8), 90);
            r.step(0, true);
            r.step(0, true);
            if (death) {
                check(animation.customInstructionKeyframes.getFirst().getStartTick() == 15, "death event moved");
                r.step(14, true);
                check(r.particles.isEmpty(), "death dust fired before tick 15");
                r.step(16, true);
                r.step(16, true);
            }
            check(r.particles.size() == 1, "missing or duplicated dust: " + clip);
            r.step(40, true);
            check(r.particles.size() == 1, "replayed dust: " + clip);
            if (redstone) check(r.value("redstone") == 1, "redstone toggle lost or repeated");
            YsmParticles p = r.particles.getFirst();
            check(
                    p.dust() != null
                            && p.dust().getColor().equals(new Vector3f(1, 0, 0.1f))
                            && p.dust().getScale() == 2
                            && p.center().equals(new Vec3(11.5, 33, -8))
                            && p.delta().equals(new Vec3(0.3, 0.7, 0.3))
                            && p.speed() == 0
                            && p.lifetime() == (death ? 60 : 20)
                            && p.count() == (death ? 60 : (int) (1 + new Random(7).nextDouble() * 11)),
                    "incorrect tower dust: " + clip + " " + p);
            var rng = RandomSource.create(123);
            Vec3 point = p.position(RandomSource.create(123));
            check(
                    point.equals(p.center()
                            .add(rng.nextGaussian() * 0.3, rng.nextGaussian() * 0.7, rng.nextGaussian() * 0.3)),
                    "wrong Gaussian dispersion: " + point);
        }
        System.out.println("PASS original attacked, death (14 -> 16) and redstone particle scripts");
    }

    private static void particleInput() throws Exception {
        Rig r = new Rig("particleInput", 0);
        r.frameMotion().sample(0, new Vec3(10, 64, -5), 90);
        r.storage.setScoped(StringPool.computeIfAbsent("invalid"), Double.NaN);
        r.step(0, true);
        r.step(0, true);
        r.expectOrder("5");
        check(r.value("after") == 7 && r.particles.size() == 2, "invalid particle accepted or later script lost");
        var absolute = r.particles.getFirst();
        var relative = r.particles.getLast();
        var rng = RandomSource.create(1);
        check(
                absolute.position(rng).equals(new Vec3(11, 66, -2))
                        && absolute.velocity(rng).equals(new Vec3(2, 0, -2)),
                "absolute particle was rotated");
        check(
                relative.position(rng).distanceTo(new Vec3(7, 66, -4)) < 1e-5
                        && relative.velocity(rng).distanceTo(new Vec3(2, 0, 2)) < 1e-5,
                "wrong relative particle");
        check(
                YsmParticles.inRange(relative.center(), relative.center().add(0, 32, 0))
                        && !YsmParticles.inRange(
                                relative.center(), relative.center().add(0, 32.1, 0)),
                "wrong camera distance");
        var budget = new YsmParticles.Budget();
        for (int i = 0; i < 4; i++) {
            check(budget.reserve(5, i, 60) && !budget.reserve(5, i, 5) && budget.reserve(5, i, 4), "entity budget");
        }
        check(!budget.reserve(5, 4, 1) && budget.reserve(6, 0, 60), "global budget or tick reset");
        System.out.println("PASS particle direction at 90 degrees, invalid calls and per-entity/global budgets");
    }

    private static void soundTimeline() throws Exception {
        Rig r = new Rig("audio", 2);
        r.controller.registerSoundListener(event -> r.order.append(event.sound));
        r.step(0, true);
        r.step(1, true);
        check(r.value("x") == 1, "transition did not initialize the pose exactly once");
        r.expectOrder("");
        r.step(2, false);
        r.expectOrder("");
        r.step(2, true);
        r.step(2, true);
        r.expectOrder("0startsecond");
        r.step(6, false);
        r.expectOrder("0startsecond");
        r.step(6, true);
        r.step(7, true);
        r.expectOrder("0startsecond1midnext2end");
        check(r.value("x") == 1, "sound replayed the transition assignment");
        System.out.println("PASS sound order, malformed entries, transition, repeated draws and deferred end");
    }

    private static void soundScript() throws Exception {
        Rig r = new Rig("script", 2);
        r.storage.setScoped(StringPool.computeIfAbsent("invalid"), Double.NaN);
        r.controller.registerSoundListener(event -> {
            if (event.sound.equals("id1")) check(event.volume == 1 && event.pitch == 0.75f, "wrong volume or pitch");
            r.order.append(event.id).append(':').append(event.sound).append(event.replay ? '!' : '.');
        });
        r.step(0, true);
        r.step(1, true);
        r.expectOrder("");
        r.step(2, true);
        r.step(2, true);
        r.step(5, true);
        r.expectOrder("3voice:id1.voice:id2!0:id3.4");
        System.out.println("PASS timeline-only play_sound, single argument evaluation and invalid calls");
    }

    private static final class AudioProbe {
        final List<String> log = new ArrayList<>();
        long tick;
        final YsmSounds<YsmAnimatable<Entity>> sounds = new YsmSounds<>(() -> tick, event -> {
            if (event.sound.equals("missing")) return null;
            return new YsmSounds.Voice() {
                boolean active;

                public boolean active() {
                    return active;
                }

                public void start() {
                    active = true;
                    log.add("+" + event.sound);
                }

                public void cancel() {
                    active = false;
                    log.add("-" + event.sound);
                }
            };
        });
    }

    @SuppressWarnings("unchecked")
    private static void soundLifetime() throws Exception {
        Rig r = new Rig("script", 2);
        AudioProbe a = new AudioProbe();
        r.controller.registerSoundListener(a.sounds);
        r.step(0, true);
        r.step(2, true);
        r.step(2, true);
        check(a.log.equals(List.of("+id1", "-id1", "+id2", "+id3")), "replay or bone side effect: " + a.log);
        r.controller.playSound(0, "id4", "voice", false, 1, 1);
        r.controller.playSound(0, "missing", "voice", true, 1, 1);
        AnimationController<YsmAnimatable<Entity>> layer =
                r.getAnimationData().getAnimationControllers().getLast();
        layer.registerSoundListener(a.sounds);
        layer.playSound(0, "id5", "voice", false, 1, 1);
        Rig other = new Rig("voices", 0);
        AudioProbe b = new AudioProbe();
        other.controller.registerSoundListener(b.sounds);
        other.step(0, true);
        other.step(0, true);
        r.step(3, true);
        check(a.log.equals(List.of("+id1", "-id1", "+id2", "+id3", "+id5", "-id2")), "wrong stop: " + a.log);
        r.step(5, true);
        check(a.log.size() == 6 && b.log.equals(List.of("+id1", "+id7")), "natural end crossed owners");
        layer.stopSound("voice");
        check(a.log.getLast().equals("-id5"), "second layer lost its voice");
        a.sounds.discard();
        check(a.log.getLast().equals("-id3"), "detached anonymous sound survived disposal");
        other.step(2, true);
        check(b.log.equals(List.of("+id1", "+id7", "-id7", "-id1", "+id1", "+id7")), "lap: " + b.log);
        other.clip = "once";
        other.step(3, true);
        check(b.log.size() == 8 && b.log.getLast().equals("-id1"), "interruption did not release voices");
        for (int i = 0; i < 100; i++) other.controller.playSound(0, "id4", "0", false, 1, 1);
        check(b.log.size() == 12, "per-entity limit was bypassed");
        b.tick++;
        other.controller.playSound(0, "id4", "0", false, 1, 1);
        check(b.log.size() == 13, "budget did not reset");

        Rig action = new Rig("swing", 2);
        action.animations.put("swing", action.getAnimation("voices"));
        action.controller = action.getAnimationData().getAnimationControllers().getLast();
        AudioProbe c = new AudioProbe();
        action.controller.registerSoundListener(c.sounds);
        for (int seq = 1; seq <= 2; seq++) {
            action.syncUser(new Sync(seq, 0, "mute=1"));
            action.step(seq * 5, true);
            action.syncUser(new Sync(seq, 0, "mute=1"));
            action.step(seq * 5 + 2, true);
            action.step(seq * 5 + 2, true);
            action.step(seq * 5 + 4, true);
        }
        check(c.log.equals(List.of("+id1", "+id7", "-id1", "+id1", "+id7", "-id1")), "manual action: " + c.log);
        System.out.println("PASS sound ownership, replay, stop, anonymous tails, lap, budget and action sequences");
    }

    private static void soundCatchUp(int laps, int phase) throws Exception {
        Rig r = new Rig("audibleCycle", 0);
        AudioProbe probe = new AudioProbe();
        r.controller.registerSoundListener(probe.sounds);
        r.step(0, true);
        r.step(0, true);
        probe.tick++;
        probe.log.clear();
        int target = laps * 2 + phase;
        r.step(target, true);
        if (laps > 64) {
            r.expectOrder("012".repeat(64) + "0");
            check(probe.log.equals(List.of("-zero", "-start")), "overdue audio at lap budget: " + probe.log);
            r.step(target, true);
        }
        r.step(target, true);
        r.expectOrder("012".repeat(laps) + (phase == 0 ? "0" : "01"));
        check(r.value("laps") == laps + 1, "missed script assignments during catch-up");
        List<String> expected = new ArrayList<>(List.of("-zero", "-start", "+tail", "+end", "+start", "+zero"));
        if (phase > 0) expected.add("+mid");
        check(probe.log.equals(expected), "latest boundary and current lap: " + probe.log);
    }

    private static void soundPackIdentity() {
        var implicit = new Sync(0, 0, "", "", 0, "").resolvedPack();
        var explicit = new Sync(0, 0, "", "dawnduskterminal:tower_ghast", 1, "").resolvedPack();
        var repeated = new Sync(0, 0, "", "tower_ghast", 2, "").resolvedPack();
        var alternate = new Sync(0, 0, "", "other:alternate", 2, "").resolvedPack();
        check(
                ResourceLocation.parse("dawnduskterminal:tower_ghast").equals(implicit)
                        && implicit.equals(explicit)
                        && explicit.equals(repeated),
                "equivalent pack declarations resolved different sound banks");
        check(ResourceLocation.parse("other:alternate").equals(alternate), "changed pack retained its sound");
    }

    private static void towerVoices() throws Exception {
        Path assets = Path.of("src/main/resources/assets/dawnduskterminal");
        var sounds = JsonParser.parseString(Files.readString(assets.resolve("sounds.json")))
                .getAsJsonObject();
        var clips = JsonParser.parseString(
                        Files.readString(assets.resolve("ysm/tower_ghast/animations/extra.animation.json")))
                .getAsJsonObject()
                .getAsJsonObject("animations");
        var buttons = JsonParser.parseString(Files.readString(assets.resolve("ysm/tower_ghast/ysm.json")))
                .getAsJsonObject()
                .getAsJsonObject("properties")
                .getAsJsonObject("extra_animation");
        var tower = ResourceLocation.parse("dawnduskterminal:tower_ghast");
        for (String invalid : List.of(
                "id0", "id01", "id8", "bad6", "bad1.ogg", "id1');probe.event(8);", "file:///tmp", "x:../a", ":a")) {
            check(YsmEntitySound.resolve(tower, invalid) == null, "accepted invalid sound: " + invalid);
        }
        String vanilla = "minecraft:entity.ghast.hurt";
        check(ResourceLocation.parse(vanilla).equals(YsmEntitySound.resolve(null, vanilla)), "lost explicit namespace");
        for (String prefix : List.of("id", "bad")) {
            int count = prefix.equals("id") ? 7 : 5;
            String group = "tower_ghast_" + (prefix.equals("id") ? "ambient" : "hurt");
            var random = sounds.getAsJsonObject(group).getAsJsonArray("sounds");
            check(random.size() == count, "lost random voices: " + group);
            for (int i = 1; i <= count; i++) {
                String key = prefix + i;
                check(buttons.has(key), "missing voice button: " + key);
                String path = group + "_" + i;
                check(
                        ResourceLocation.parse("dawnduskterminal:" + path).equals(YsmEntitySound.resolve(tower, key)),
                        "wrong alias: " + key);
                check(YsmEntitySound.resolve(PACK, key) == null, "alias leaked outside tower pack");
                Rig r = new Rig(key, 2);
                r.animations.put(
                        key,
                        JsonAnimationUtils.deserializeJsonToAnimation(
                                Map.entry(key, clips.get(key)), new MolangParser(Map.of())));
                r.controller.registerSoundListener(event -> r.order.append(event.sound));
                r.step(0, true);
                r.step(2, true);
                r.step(2, true);
                r.expectOrder(key);
                var exact = sounds.getAsJsonObject(path).getAsJsonArray("sounds");
                check(
                        exact.size() == 1
                                && exact.get(0).equals(random.get(i - 1))
                                && exact.get(0).getAsString().equals("dawnduskterminal:" + path)
                                && Files.size(assets.resolve("sounds/" + path + ".ogg")) > 0,
                        "wrong voice: " + key);
            }
        }
        System.out.println("PASS all 12 tower voice clips, single-file events and original random groups");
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
        scenario(failures, "fishing rod categories", AnimationControllerTest::fishingRod);
        scenario(failures, "short loop filter inputs", AnimationControllerTest::shortLoopFilter);
        scenario(failures, "short loop pivot feedback", AnimationControllerTest::shortLoopPivot);
        scenario(failures, "overlapping short loop pivot feedback", AnimationControllerTest::overlappingPivot);
        scenario(failures, "overlapping pivot history boundaries", AnimationControllerTest::pivotHistory);
        scenario(failures, "scale evaluation order", AnimationControllerTest::scaleEvaluation);
        scenario(failures, "second-order repeated reads and reset", AnimationControllerTest::secondOrder);
        scenario(failures, "second-order constant input", AnimationControllerTest::secondOrderConstant);
        scenario(failures, "resident zero-frame motion history", AnimationControllerTest::residentMotion);
        scenario(failures, "resident deferred motion", AnimationControllerTest::residentDeferred);
        scenario(failures, "frame admission and reentry", AnimationControllerTest::frameAdmission);
        scenario(failures, "frame time at high entity ages", AnimationControllerTest::framePrecision);
        scenario(failures, "paused frame and model replacement", AnimationControllerTest::pausedModel);
        scenario(failures, "transition model replacement", AnimationControllerTest::transitionModel);
        scenario(failures, "paused motion discontinuity", AnimationControllerTest::pausedMotion);
        scenario(failures, "animation replacement and explicit replay", AnimationControllerTest::frameReplacement);
        scenario(failures, "synchronized appearance at initialization", AnimationControllerTest::appearance);
        scenario(failures, "entity action across reloads", AnimationControllerTest::actionReload);
        scenario(failures, "manual stop keeps automatic layers", AnimationControllerTest::actionStop);
        scenario(failures, "built-in YSM bindings", YsmModelTest::checkBindings);
        scenario(failures, "YSM pack file keys", YsmModelTest::checkFileNames);
        scenario(failures, "YSM metadata fallback", YsmModelTest::checkMetadataFallback);
        scenario(failures, "sound exactly at loop end", () -> soundCatchUp(1, 0));
        scenario(failures, "sound after nine missed laps", () -> soundCatchUp(9, 1));
        scenario(failures, "sound at lap budget", () -> soundCatchUp(64, 0));
        scenario(failures, "sound after lap budget", () -> soundCatchUp(65, 1));
        scenario(failures, "sound pack identity", AnimationControllerTest::soundPackIdentity);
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

    private static final ResourceLocation PACK = ResourceLocation.withDefaultNamespace("test");

    record Sync(int actionSeq, int roamingSeq, String roamingBlob, String ysmPackId, int ysmPackSeq, String actionKey)
            implements YsmPackUser {
        Sync(int actionSeq, int roamingSeq, String roamingBlob) {
            this(actionSeq, roamingSeq, roamingBlob, PACK.toString(), 0, "swing");
        }

        public YsmModel defaultYsmModel() {
            return TowerGhastYsm.MAIN;
        }

        public SynchedEntityData getEntityData() {
            throw new UnsupportedOperationException();
        }

        public EntityDataAccessor<CompoundTag> ysmData() {
            throw new UnsupportedOperationException();
        }
    }

    // 仅替代实体上的附件读写；代次判断、控制器注册、序号消费与骨骼求值均由运行时完成。
    private static Rig reload(AttachmentRegistry.ClientAnimation state, Object renderer, Sync sync, boolean current)
            throws Exception {
        Rig source = new Rig("pre_parallel2", 0);
        GeckoLibCache.getInstance().getAnimations().put(PACK, source.animationFile);
        Rig rig = YsmAnimatable.resolve(state, null, renderer, ignored -> new Rig(source, sync), ignored -> current);
        rig.frame(0, 0, false, 0, 0);
        rig.frame(1, 0, false, 0, 0);
        return rig;
    }

    private static void appearance() throws Exception {
        Object renderer = new Object();
        Rig defaults = reload(null, renderer, new Sync(0, 0, ""), true);
        var arm = defaults.model.bones().get("arm");
        check(arm.getPositionY() == 1 && arm.getPositionZ() == 2, "unspecified defaults lost");
        var sync = new Sync(0, 1, "shoe=0;cloth=4;unknown=9");
        Rig r = reload(null, renderer, sync, true);
        for (int i = 0; i < 2; i++) {
            arm = r.model.bones().get("arm");
            check(arm.getPositionY() == 0 && arm.getPositionZ() == 4, "zero frame overwrote synchronized appearance");
            check(r.frameValue("unknown") == 0, "undeclared setting applied");
            r.frame(2, 0, false, 0, 0);
            r.frame(3, 0, false, 0, 0);
            check(r.frameValue("initial") == 0 && arm.getPositionY() == 3, "script progress overwritten");
            r.source.expectOrder("01");
            if (i == 0) {
                YsmPacks.invalidate();
                r = reload(new AttachmentRegistry.ClientAnimation(renderer, r), renderer, sync, true);
            }
        }
    }

    private static void actionReload() throws Exception {
        Object renderer = new Object();
        Sync first = new Sync(1, 0, "");
        Rig r = reload(null, renderer, first, true);
        check(r.isPlayingAction(), "first action not consumed");
        r.frame(3, 0, false, 0, 0);
        r.frame(24, 0, false, 0, 0);
        r.frame(25, 0, false, 0, 0);
        check(!r.isPlayingAction(), "action did not finish");
        YsmPacks.invalidate();
        Rig next = reload(new AttachmentRegistry.ClientAnimation(renderer, r), renderer, first, true);
        check(next != r && !next.isPlayingAction(), "reload replayed the last action");
        var state = new AttachmentRegistry.ClientAnimation(renderer, next);
        check(state.renderer().refersTo(renderer), "renderer identity was lost");
        state.renderer().clear();
        renderer = new Object();
        Rig other = reload(state, renderer, first, true);
        check(other != next && !other.isPlayingAction(), "renderer replacement replayed the last action");
        YsmPacks.invalidate();
        var second = new Sync(2, 0, "");
        Rig returned = reload(new AttachmentRegistry.ClientAnimation(renderer, other), renderer, second, true);
        check(returned.isPlayingAction(), "offscreen action lost");
        returned.frame(3, 0, false, 0, 0);
        returned.frame(4, 0, false, 0, 0);
        returned.source.expectOrder("011");
        var active = new AttachmentRegistry.ClientAnimation(renderer, returned);
        Rig same = YsmAnimatable.resolve(active, null, renderer, ignored -> null, ignored -> true);
        check(same == returned, "unchanged renderer replaced the active animation");
        Rig changed = reload(active, renderer, second, false);
        check(changed != returned && !changed.isPlayingAction(), "pack replacement retained the pending action");
    }

    private static void actionStop() throws Exception {
        Object renderer = new Object();
        Rig r = reload(null, renderer, new Sync(1, 1, "cloth=4", PACK.toString(), 1, "still"), true);
        var controllers = r.getAnimationData().getAnimationControllers();
        check(r.isPlayingAction(), "undeclared real clip did not start");
        r.frame(3, 0, false, 0, 0);
        r.sync = new Sync(2, 1, "cloth=4", PACK.toString(), 1, "");
        r.frame(4, 0, false, 0, 0);
        check(
                !r.isPlayingAction() && controllers.getLast().getAnimationState() == AnimationState.STOPPED,
                "manual layer survived stop");
        check(
                controllers.getFirst().getAnimationState() == AnimationState.RUNNING && r.frameValue("cloth") == 4,
                "stop disturbed automatic layer or appearance");
        r.sync = new Sync(3, 1, "cloth=4", PACK.toString(), 1, "still");
        r.frame(5, 0, false, 0, 0);
        check(r.isPlayingAction(), "manual clip did not resume on a new request");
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

    private static void fishingRod() throws Exception {
        Rig r = new Rig("hold", 0);
        for (String prefix : List.of("hold_mainhand", "hold_offhand", "swing", "swing_offhand", "use_mainhand")) {
            String standard = prefix + ":fishing_rod";
            String alias = prefix + ":fishing";
            check(YsmHandAnimations.categoryClip(r.animationFile, prefix, "fishing_rod") == null, "missing " + prefix);
            r.animations.put(alias, r.getAnimation("hold"));
            String chosen = YsmHandAnimations.categoryClip(r.animationFile, prefix, "fishing_rod");
            check(prefix.startsWith("hold_") ? alias.equals(chosen) : chosen == null, "wrong alias: " + prefix);
            r.animations.put(standard, r.getAnimation("hold"));
            check(standard.equals(YsmHandAnimations.categoryClip(r.animationFile, prefix, "fishing_rod")), standard);
        }
    }

    // 记录当前运行时的兼容行为。标量表达式按轴求值，不能因三个通道共用表达式而合并随机取样或赋值。
    private static void scaleEvaluation() throws Exception {
        Rig r = new Rig("unused", 0);
        var source = JsonParser.parseString("""
                {"bones":{
                  "constant":{"scale":2.5},
                  "random":{"scale":"math.random(0,1)"},
                  "scalar":{"scale":"v.n=v.n+1;return v.n;"},
                  "axes":{"scale":["v.n=1;return v.n;","v.n=v.n*10+2;return v.n;","v.n=v.n*10+3;return v.n;"]},
                  "split":{"scale":{"0":1,"1":{"pre":"v.i=v.i+1;return v.i;","post":"v.i=v.i+10;return v.i;"}}}
                }}
                """);
        var bones = JsonAnimationUtils.deserializeJsonToAnimation(
                        Map.entry("scale", source), new MolangParser(Map.of()))
                .boneAnimations;
        var rng = new Random(7);
        var expected = List.of(
                new Vector3f(2.5f),
                new Vector3f((float) rng.nextDouble(), (float) rng.nextDouble(), (float) rng.nextDouble()),
                new Vector3f(1, 2, 3),
                new Vector3f(1, 12, 123));
        for (int i = 0; i < expected.size(); i++) {
            var bone = bones.get(i);
            var sampled = bone.scaleKeyFrames.getFirst().getLerpPoint(r.evaluator, 0);
            check(sampled.equals(expected.get(i)), bone.boneName + " scale: " + sampled);
        }
        check(r.context.random().nextDouble() == rng.nextDouble(), "scale changed the random stream");
        var split = bones.getLast().scaleKeyFrames.getLast();
        check(split.getLerpPoint(r.evaluator, 0.5).equals(new Vector3f(1, 1.5f, 2)), "wrong pre scale");
        check(split.getLerpPoint(r.evaluator, 1).equals(new Vector3f(13, 23, 33)), "wrong post scale");
    }

    private static Rig pivotRig(String base) throws Exception {
        Rig r = new Rig("chain", 0);
        GeoBone child = null;
        for (String name : List.of("tip", "joint", "arm", "root")) {
            float y = name.equals("tip") ? 32 : name.equals("joint") ? 16 : 0;
            var bone = new GeoBone(
                    child == null ? List.of() : List.of(child),
                    name,
                    new Vector3f(0, y, 0),
                    new Vector3f(),
                    null,
                    false,
                    0.0,
                    false,
                    false);
            if (child != null) child.setParent(bone);
            child = bone;
        }
        r.model = new AnimatedGeoModel(new GeoModel(List.of(child), null));
        r.getAnimationProcessor().registerModelRenderer(r.model.bones());
        r.getAnimationData().getAnimationControllers().clear();
        r.addAnimationController(new AnimationController<>(r, "parallel_0", 0, e -> YsmHandAnimations.play(e, base)));
        r.addAnimationController(
                new AnimationController<>(r, "parallel_1", 0, e -> YsmHandAnimations.play(e, "chain")));
        return r;
    }

    private static void shortLoopPivot() throws Exception {
        Rig r = pivotRig("base");
        r.frame(0, 0, false, 0, 0);
        r.frame(0, 0.25f, false, 0, 0);
        int events = r.events;
        r.frame(1, 0.25f, false, 0, 0);
        // 第四圈读取第三圈的关节旋转和第四圈事件时刻的基座旋转，最终提交第四圈的结果。
        double base = Math.toRadians((0.25 + 4 * 0.202) * 10);
        double expected = 16 * (Math.sin(base) + Math.sin(base + Math.toRadians(30)));
        check(Math.abs(r.frameValue("pivot") - expected) < 1e-4, "stale pivot: " + r.frameValue("pivot"));
        check(r.frameValue("distinct") == 1, "pivot queries shared a Molang object");
        check(r.events == events + 1, "feedback replayed a bone function");
        check(Math.abs(r.model.bones().get("joint").getRotationZ() - Math.toRadians(40)) < 1e-6, "wrong final pose");
    }

    private static void overlappingPivot() throws Exception {
        Rig r = pivotRig("overlap");
        r.addAnimationController(
                new AnimationController<>(r, "parallel_2", 0, e -> YsmHandAnimations.play(e, "later")));
        r.frame(0, 0, false, 0, 0);
        r.frame(0, 0.25f, false, 0, 0);
        int events = r.events;
        r.frame(0, 0.5f, false, 0, 0);
        // 首圈应排除后层的 70°，第四圈应保留第三圈的 30°。前层每刻旋转 10°。
        checkPivot(r, (0.25 + 0.202) * 10);
        r.frame(1, 0.25f, false, 0, 0);
        checkPivot(r, (0.25 + 4 * 0.202) * 10 + 30);
        check(r.events == events + 4 && r.frameValue("turn") == 40, "replayed a layer or timeline");
        check(Math.abs(r.model.bones().get("joint").getRotationZ() - Math.toRadians(122.5)) < 1e-6, "wrong layer sum");
    }

    private static void pivotHistory() throws Exception {
        Rig r = pivotRig("overlap");
        r.frame(0, 0, false, 0, 0);
        r.frame(0, 0.25f, false, 0, 0);
        r.frame(1, 0, true, 1, 0);
        r.frame(1, 0.25f, false, 1, 0);
        checkPivot(r, 2.5); // 暂停期间发生位移，首圈仍应读取上次提交值。
        r.frame(1, 0.5f, false, 1, 0);
        checkPivot(r, (0.25 + 2 * 0.202) * 10 + 10);
        r.getAnimationData().getAnimationControllers().getFirst().markNeedsReload();
        r.frame(1, 0.75f, false, 1, 0);
        checkPivot(r, 27.5); // 重播前层时不得插值过渡姿态。
        r.model = new AnimatedGeoModel(r.model.geoModel());
        r.getAnimationProcessor().registerModelRenderer(r.model.bones());
        r.frame(2, 0, false, 1, 0);
        checkPivot(r, 0);

        Rig wrap = pivotRig("wrap");
        wrap.frame(0, 0, false, 0, 0);
        wrap.frame(0, 0.25f, false, 0, 0);
        wrap.frame(0, 0.5f, false, 0, 0);
        checkPivot(wrap, 179 + 2 * 0.202 / 0.25);

        Rig delayed = pivotRig("overlap");
        delayed.frame(0, 0, false, 0, 0);
        delayed.frame(0, 0.25f, false, 0, 0);
        delayed.getAnimationData().getAnimationControllers().getLast().setAnimationSpeed(14);
        delayed.frame(1, 0.25f, false, 0, 0);
        check(delayed.frameValue("turn") == 640, "missing lap budget");
        delayed.frame(1, 0.251f, false, 0, 0);
        // 第 69 圈仍属于上一帧，不能用该圈的插值比例在当前帧区间重建旋转。
        checkPivot(delayed, 12.51 + 680);
    }

    private static void checkPivot(Rig r, double degrees) {
        double expected = 16 * Math.sin(Math.toRadians(degrees));
        check(
                Math.abs(r.frameValue("pivot") - expected) < 1e-4,
                "expected " + expected + ", got " + r.frameValue("pivot"));
    }

    private static void shortLoopFilter() throws Exception {
        double[] reference = new double[361];
        for (int stride : new int[] {1, 2, 4}) {
            Rig r = new Rig("ribbon", 0);
            r.bindModel();
            double peak = 0;
            for (int i = 0; i <= 360; i += i < 12 ? 1 : stride) {
                r.frame(i / 6, (i % 6) / 6f, false, 0, 0);
                double tip = r.model.bones().get("arm").getPositionX();
                check(tip == r.frameValue("right"), "same-key reads advanced the filter");
                if (stride == 1) reference[i] = tip;
                if (i >= 120) peak = Math.max(peak, Math.abs(tip - reference[i]));
            }
            check(r.frameValue("laps") == 296 && Math.abs(reference[360]) > 1, "lost motion or laps");
            check(peak < 1e-4, "stride=" + stride + ", peak=" + peak);
        }
    }

    private static void secondOrder() throws Exception {
        Rig r = new Rig("filter", 0);
        for (int target : new int[] {24, -8}) {
            r.storage.setScoped(StringPool.computeIfAbsent("target"), target);
            r.step(0, true);
            r.step(0, true);
            check(
                    r.value("left") == target && r.value("right") == target,
                    "same-key outputs: " + r.value("left") + ", " + r.value("right"));
            r.getPhysicsManager().reset();
            r.controller.markNeedsReload();
        }
    }

    private static void secondOrderConstant() throws Exception {
        Rig r = new Rig("filter", 0);
        r.storage.setScoped(StringPool.computeIfAbsent("target"), 24);
        r.step(0, true);
        r.step(0, true);
        var spring = r.getPhysicsManager().get("hair");
        for (int i = 0; i < 60; i++) {
            spring.update(1f / 60);
            check(spring.getValue() == 24, "constant input drifted to " + spring.getValue());
        }
        spring.setArgs(30, 2, 0.6f, 1);
        spring.update(1f / 60);
        spring.update(1f / 60);
        check(spring.getValue() > 24 && spring.getValue() < 30, "input change bypassed the spring");
    }

    private static void residentMotion() throws Exception {
        Rig r = running("resident");
        check(r.getAnimation("resident").animationLength == Double.MAX_VALUE, "wrong resident clip length");
        for (int tick = 1; tick <= 4100; tick++) {
            r.frameMotion().sample(tick, new Vec3(tick, 0, 0), 0);
            r.step(tick, true);
        }
        r.expect("0", 1);
        r.step(4101, false);
        checkMotionReleased(r);
    }

    private static void residentDeferred() throws Exception {
        Rig r = running("delayed");
        r.frameMotion().sample(1, new Vec3(1, 0, 0), 30);
        r.step(1, true);
        r.frameMotion().sample(2, new Vec3(2, 0, 0), 60);
        r.step(2, false);
        check(r.inputs.isEmpty(), "event delivered before admission");
        r.frameMotion().sample(3, new Vec3(1, 0, 0), 30);
        r.step(3, true);
        r.input(0, 0.1, new Vec3(2, 0, 0), 60);
        checkMotionReleased(r);
    }

    private static void checkMotionReleased(Rig r) throws ReflectiveOperationException {
        var executor = AnimationController.class.getDeclaredField("instructionKeyFrameExecutor");
        executor.setAccessible(true);
        var motion = InstructionKeyFrameExecutor.class.getDeclaredField("motion");
        motion.setAccessible(true);
        check(motion.get(executor.get(r.controller)) == null, "resident clip retained motion history");
    }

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
        final List<YsmParticles> particles = new ArrayList<>();
        double seekTime;
        float rotation, position;
        AnimatedGeoModel model;
        boolean reenter;
        int evaluations;

        Rig source;
        Sync sync;

        Rig(Rig source, Sync sync) {
            super(
                    null,
                    new YsmPack(
                            PACK,
                            Map.of("main", PACK),
                            Map.of("main", PACK),
                            Map.of(),
                            "",
                            1,
                            1,
                            Map.of("swing", "swing"),
                            List.of(
                                    new YsmPack.RoamingOption("roaming.shoe", "", "", 0, 1, 1),
                                    new YsmPack.RoamingOption("cloth", "", "", 0, 4, 1))));
            this.source = source;
            this.sync = sync;
            this.animationFile = source.animationFile;
            bindModel();
        }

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
            Function pivot = new BonePivotAbs() {
                @Override
                protected boolean validateContext(IContext<?> context) {
                    return true;
                }
            };
            Function firstOrder = new FirstOrderFunction() {
                @Override
                protected boolean validateContext(IContext<?> context) {
                    return true;
                }
            };
            Function secondOrder = new SecondOrderFunction() {
                @Override
                protected boolean validateContext(IContext<?> context) {
                    return true;
                }
            };
            Map<String, Function> probe = Map.of(
                    "delta",
                    delta,
                    "input",
                    input,
                    "event",
                    eventFunction,
                    "pose",
                    pose,
                    "first_order",
                    firstOrder,
                    "second_order",
                    secondOrder,
                    "pivot",
                    pivot);
            var parser = new MolangParser(Map.of("probe", probe::get, "ysm", YsmBinding.INSTANCE));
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

        @Override
        void emitParticles(YsmParticles request) {
            particles.add(request);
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
            if (controller != null) {
                getAnimationData().getAnimationControllers().clear();
                addAnimationController(controller);
            }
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
            if (sync != null) {
                syncUser(sync);
                return;
            }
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
