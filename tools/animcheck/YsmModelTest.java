package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.AnimationControllerTest.Sync;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Bone;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.model.provider.data.EntityModelData;
import com.dawnduskterminal.geckolib3.resource.GeckoLibCache;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.modules.ysm.ExpowheelYsm;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.modules.ysm.GhasbigailYsm;
import com.dawnduskterminal.modules.ysm.GhastFruityYsm;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import com.dawnduskterminal.modules.ysm.StringYsm;
import com.dawnduskterminal.modules.ysm.TestGhast592Ysm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.VirtualImageYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** 仅以文件系统替代客户端资源管理器，使用实际的索引、几何构建和动画合并逻辑。 */
final class YsmModelTest {
    private static final Path ROOT = Path.of("src/main/resources/assets/dawnduskterminal");

    static void checkFileNames() {
        require(
                "main"
                        .equals(YsmPacks.nameFor(
                                "ysm/tower_ghast/animations",
                                "ysm/tower_ghast/animations/main.animation.json",
                                ".json")),
                "animation main key");
        require(
                "extra/sub/main"
                        .equals(YsmPacks.nameFor(
                                "ysm/tower_ghast/animations",
                                "ysm/tower_ghast/animations/extra/sub/main.animation.json",
                                ".json")),
                "animation nested key");
        require(
                "blue"
                        .equals(YsmPacks.nameFor(
                                "ysm/tower_ghast/animations",
                                "ysm/tower_ghast/animations/blue.animation.json",
                                ".json")),
                "animation file key");
        require(
                "blue.animation"
                        .equals(YsmPacks.nameFor(
                                "ysm/tower_ghast/textures", "ysm/tower_ghast/textures/blue.animation.png", ".png")),
                "texture key must keep animation segment");
        require(
                "blue.animation"
                        .equals(YsmPacks.nameFor(
                                "ysm/tower_ghast/models", "ysm/tower_ghast/models/blue.animation.json", ".json")),
                "model key must keep animation segment");
        require(
                "blue.animation"
                        .equals(YsmPacks.nameFor(
                                "ysm/tower_ghast/animations", "ysm/tower_ghast/animations/blue.animation.png", ".png")),
                "animation directory must only strip JSON files");
        require(
                "main".equals(YsmPacks.nameFor("ysm/tower_ghast/models", "ysm/tower_ghast/models/main.json", ".json")),
                "model key");
        System.out.println("PASS pack file keys");
    }

    static void checkMetadataFallback() throws Exception {
        YsmPacks.invalidate();
        var model = ForestRangerYsm.MAIN;
        try {
            cacheAnimations(model);
            JsonObject valid = JsonParser.parseString("""
                    {"properties":{
                      "height_scale":0.8,
                      "width_scale":"1.25",
                      "default_texture":"main",
                      "extra_animation":{"idle":"display"},
                      "extra_animation_buttons":[
                        {"config_forms":[
                          {"value":"v.roaming.hat","type":"checkbox"},
                          {"value":"v.roaming.size","type":"range","title":"Size","min":0,"max":2,"step":0.5}
                        ]}
                      ]
                    }}
                    """).getAsJsonObject();
            var pack = YsmPacks.builtIn(model, valid);
            var validSize = pack.roamingOption("size");
            require(
                    pack.heightScale() == 0.8F
                            && pack.widthScale() == 1.25F
                            && "main".equals(pack.defaultTexture())
                            && "display".equals(pack.extraAnimations().get("idle"))
                            && pack.roamingOptions().size() == 2
                            && validSize != null
                            && "range".equals(validSize.type())
                            && "Size".equals(validSize.title())
                            && validSize.min() == 0
                            && validSize.max() == 2
                            && validSize.step() == 0.5,
                    "valid metadata changed");

            JsonObject malformed = JsonParser.parseString("""
                    {"properties":{
                      "height_scale":"bad",
                      "width_scale":{"value":2},
                      "default_texture":["main"],
                      "extra_animation":{"idle":[]},
                      "extra_animation_buttons":[
                        {"config_forms":[
                          {"value":{}},
                          {"value":"v.roaming.hat","type":{},"title":[]},
                          {"value":"v.roaming.type","min":"bad","max":null,"step":{}},
                          {"value":"v.roaming.size","min":"NaN","max":"Infinity"}
                        ]},
                        {"config_forms":"bad"},
                        "bad"
                      ]
                    }}
                    """).getAsJsonObject();
            YsmPack fallback;
            try {
                fallback = YsmPacks.builtIn(model, malformed);
            } catch (RuntimeException error) {
                throw new AssertionError("malformed metadata escaped: " + error, error);
            }
            var hat = fallback.roamingOption("hat");
            var type = fallback.roamingOption("roaming.type");
            var malformedSize = fallback.roamingOption("size");
            require(
                    fallback.heightScale() == model.scale()
                            && fallback.widthScale() == model.scale()
                            && "main".equals(fallback.defaultTexture())
                            && fallback.extraAnimations().size() == 1
                            && "".equals(fallback.extraAnimations().get("idle"))
                            && fallback.roamingOptions().size() == 3
                            && hat != null
                            && "range".equals(hat.type())
                            && "v.roaming.hat".equals(hat.title())
                            && hat.min() == 0
                            && hat.max() == 1
                            && hat.step() == 1
                            && type != null
                            && type.min() == 0
                            && type.max() == 1
                            && type.step() == 1
                            && malformedSize != null
                            && malformedSize.min() == 0
                            && malformedSize.max() == 1
                            && malformedSize.step() == 1,
                    "malformed metadata did not use safe defaults");

            JsonObject notObject = JsonParser.parseString("{\"properties\":[]}").getAsJsonObject();
            JsonObject wrongButtons = JsonParser.parseString(
                            "{\"properties\":{\"extra_animation_buttons\":{},\"default_texture\":123}}")
                    .getAsJsonObject();
            for (JsonObject meta : List.of(notObject, wrongButtons)) {
                var defaults = YsmPacks.builtIn(model, meta);
                require(
                        defaults.heightScale() == model.scale()
                                && defaults.widthScale() == model.scale()
                                && "main".equals(defaults.defaultTexture())
                                && defaults.extraAnimations().isEmpty()
                                && defaults.roamingOptions().isEmpty(),
                        "malformed container did not use defaults");
            }
            JsonObject invalidScale = JsonParser.parseString(
                            "{\"properties\":{\"height_scale\":-1,\"width_scale\":\"NaN\"}}")
                    .getAsJsonObject();
            var scales = YsmPacks.builtIn(model, invalidScale);
            require(
                    scales.heightScale() == model.scale() && scales.widthScale() == model.scale(),
                    "non-positive or non-finite scales accepted");
            System.out.println("PASS malformed metadata fallback");
        } finally {
            YsmPacks.invalidate();
        }
    }

    static void checkBindings() throws Exception {
        YsmPacks.invalidate();
        for (String id : List.of(
                "forest_ranger",
                "goblin_knight",
                "ghast_elite",
                "ghastfruity",
                "ghasbigail",
                "ghayelliupiter",
                "tower_ghast",
                "test_ghast_592",
                "string",
                "virtual_image",
                "experiment_057_blade",
                "expowheel")) {
            YsmModel model = YsmModel.builtIn(DawnDuskTerminal.id(id));
            require(model != null && model.geometry().getPath().equals("ysm/" + id + "/models/main.json"), id);
            check(model);
        }
        check(ForestRangerYsm.appearance(1));
        check(GoblinKnightYsm.SILVER_WOODSTOCK);
        check(GoblinKnightYsm.PHANTOM);
        check(GoblinKnightYsm.OLIVE_THISTLE);
        check(ForestRangerYsm.appearance(2));
        check(StringYsm.LARGE);
        require(YsmModel.builtIn(ResourceLocation.parse("other:forest_ranger")) == null, "foreign namespace");
        require(
                StringYsm.LARGE.texture().equals(VirtualImageYsm.MAIN.texture())
                        && !StringYsm.MAIN.texture().equals(StringYsm.LARGE.texture()),
                "fluid strips");
        require(GhasbigailYsm.MAIN.animations().equals(GhastFruityYsm.MAIN.animations()), "shared ghast animation");
        require(ExpowheelYsm.MAIN.texture().equals(TowerGhastYsm.MAIN.texture()), "wheel texture");
        YsmPacks.invalidate();
        check(ForestRangerYsm.appearance(2));
        check(ForestRangerYsm.MAIN);
        YsmPacks.invalidate();
        System.out.println(
                "PASS 12 default packs, ranger and goblin variants and arms, shared animation, fluid and borrowed textures");
    }

    private static void check(YsmModel model) throws Exception {
        var raw = Converter.fromJsonString(
                Files.readString(ROOT.resolve(model.geometry().getPath())));
        var geometry = YsmPacks.buildGeometry(model.geometry(), raw);
        require(!geometry.topLevelBones().isEmpty(), "empty geometry");
        require(Files.size(ROOT.resolve(model.texture().getPath())) > 0, "empty texture");
        cacheAnimations(model);
        var cache = GeckoLibCache.getInstance();
        var first = cache.getAnimations().get(model.animations().getFirst());
        var meta = ROOT.resolve("ysm/" + model.id().getPath() + "/ysm.json");
        var pack = YsmPacks.builtIn(
                model,
                Files.exists(meta)
                        ? JsonParser.parseString(Files.readString(meta)).getAsJsonObject()
                        : null);
        require(
                pack.id().equals(model.id())
                        && pack.model().equals(model.geometry())
                        && pack.texture().equals(model.texture())
                        && pack.heightScale() == model.scale()
                        && pack.widthScale() == model.scale(),
                "wrong binding: " + model.id());
        if (model == YsmModel.builtIn(model.id())) checkSelection(pack, model);
        require(pack.extraClip("no_such_clip") == null, "unknown clip");
        for (var clip : first.animations().entrySet()) {
            require(
                    clip.getKey().equals(pack.extraClip(clip.getKey()))
                            && YsmPacks.animations(pack.animation()).getAnimation(clip.getKey()) == clip.getValue(),
                    "lost or shadowed clip: " + clip.getKey());
        }
        if (model.id().equals(ForestRangerYsm.MAIN.id())) {
            require(
                    "idle".equals(pack.extraClip("idle"))
                            && "swing:sword".equals(pack.extraClip("swing:sword"))
                            && "use_mainhand:bow".equals(pack.extraClip("use_mainhand:bow")),
                    "ranger fallback");
        }
        if (model.id().equals(GoblinKnightYsm.MAIN.id())) {
            for (String name : List.of(
                    "idle",
                    "walk",
                    "run",
                    "jump",
                    "swim_stand",
                    "attacked",
                    "swing_hand",
                    "swing:sword",
                    "use_offhand:shield",
                    "parallel0",
                    "pre_parallel1")) {
                require(name.equals(pack.extraClip(name)), "missing goblin knight clip: " + name);
            }
            var rig = java.util.Arrays.stream(raw.getMinecraftGeometry()[0].getBones())
                    .collect(java.util.stream.Collectors.toMap(Bone::getName, bone -> bone));
            require(rig.keySet().containsAll(List.of("Allbody", "RightHandLocator", "LeftHandLocator")), "goblin rig");
            if (model == GoblinKnightYsm.MAIN) checkGoblinPhysics(model, rig);
        }
        if (model == TestGhast592Ysm.MAIN) {
            cache.getGeoModels().put(model.geometry(), geometry);
            TestGhast592Test.check(pack, geometry);
        }
        if (model == TowerGhastYsm.MAIN) {
            require(
                    "statue".equals(pack.extraClip("statue"))
                            && "id1".equals(pack.extraClip("id1"))
                            && "walk".equals(pack.extraClip("walk"))
                            && pack.roamingOption("hat") != null,
                    "tower metadata");
            cache.getGeoModels().put(model.geometry(), geometry);
            checkTowerSize(pack, "", 1);
            checkTowerSize(pack, "size2=0", 1);
            checkTowerSize(pack, "size2=1.5", 1.5F);
            var aliases = new YsmPack(
                    ResourceLocation.parse("other:tower_ghast"),
                    pack.models(),
                    pack.animations(),
                    pack.textures(),
                    pack.defaultTexture(),
                    1,
                    1,
                    Map.of("button", "walk", "id1", "walk"),
                    pack.roamingOptions());
            require(
                    "walk".equals(aliases.extraClip("button")) && "id1".equals(aliases.extraClip("id1")),
                    "button priority");
            checkTowerSize(aliases, "size2=1.5", 0);
            checkTowerForms(pack, aliases);
        } else {
            require(pack.roamingOption("hat") == null, "undeclared option");
        }
    }

    private static void checkGoblinPhysics(YsmModel model, Map<String, Bone> rig) throws Exception {
        for (var file : model.animations()) {
            var clips = JsonParser.parseString(Files.readString(ROOT.resolve(file.getPath())))
                    .getAsJsonObject()
                    .getAsJsonObject("animations");
            for (var clip : clips.entrySet()) {
                require(
                        !clip.getKey().startsWith("hold_") && !clip.getKey().equals("death"),
                        "unused goblin clip: " + clip.getKey());
                var bones = clip.getValue().getAsJsonObject().getAsJsonObject("bones");
                require(rig.keySet().containsAll(bones.keySet()), "missing goblin bone in " + clip.getKey());
            }
            if (!clips.has("parallel0")) continue;
            for (String action : List.of("idle", "walk", "run", "jump", "swim_stand", "attacked")) {
                var bones = clips.getAsJsonObject(action).getAsJsonObject("bones");
                require(bones.toString().contains("v.bv="), "missing motion input for " + action);
            }
            var parallel = clips.getAsJsonObject("parallel0");
            var layer = parallel.getAsJsonObject("bones");
            require(!parallel.has("timeline"), "goblin physics must run in bone keyframes");
            var panels = List.of("Front", "FR", "East", "BR", "Back", "BL", "West", "FL");
            var moving = new java.util.ArrayList<>(panels);
            moving.addAll(List.of("EastTail", "WestTail"));
            for (String name : moving) {
                var base = rig.get(name + "Base");
                var joint = rig.get(name);
                int index = panels.indexOf(name);
                require(
                        base != null
                                && base.getName().equals(joint.getParent())
                                && (index < 0 ? "Hair" : "Pumpkin").equals(base.getParent())
                                && java.util.Arrays.equals(base.getPivot(), joint.getPivot())
                                && java.util.Arrays.equals(joint.getRotation(), new double[3])
                                && !layer.has(base.getName()),
                        "invalid local axis for " + name);
                var axes = layer.getAsJsonObject(name).getAsJsonArray("rotation");
                String x = axes.get(0).getAsString();
                String z = axes.get(2).getAsString();
                require(
                        x.contains("q.vertical_speed")
                                && x.contains("ysm.second_order(")
                                && z.contains("q.body_y_rotation")
                                && z.contains("ysm.second_order(")
                                && (x + z).contains("q.ground_speed"),
                        "missing direct motion input for " + name);
                if (index < 0) {
                    require(
                            base.getRotation()[2] * (name.equals("EastTail") ? 1 : -1) > 0
                                    && x.contains("ysm.head_pitch")
                                    && axes.get(1).getAsDouble() == 0
                                    && z.contains("q.body_y_rotation-ysm.head_yaw"),
                            "incorrect hair axis or head response for " + name);
                    continue;
                }
                var belly = rig.get(name + "Belly");
                double[] origin = joint.getPivot();
                double[] end = belly.getPivot();
                // 首级局部负 Y 轴应指向本瓣的下级枢轴。
                require(
                        base.getRotation()[1] == (index <= 4 ? index : index - 8) * 45
                                && base.getRotation()[0] < 0
                                && name.equals(belly.getParent())
                                && end[1] < origin[1]
                                && Math.hypot(end[0] - origin[0], end[2] - origin[2]) < 0.0001,
                        "skirt axis does not follow the panel: " + name);
                var child = layer.getAsJsonObject(belly.getName()).getAsJsonArray("rotation");
                for (int axis : List.of(0, 2)) {
                    String rotation = child.get(axis).getAsString();
                    String source = "ysm.bone_rot('" + name + "')." + "xyz".charAt(axis);
                    require(
                            rotation.contains("ysm.second_order(")
                                    && rotation.contains(source)
                                    && rotation.contains("-" + source)
                                    && !rotation.contains("q.")
                                    && !rotation.contains("v."),
                            "invalid second-stage input for " + source);
                }
                require(!layer.has(name + "Return") && !layer.has(name + "Hem"), "extra physics on " + name);
            }
        }
    }

    private static void cacheAnimations(YsmModel model) throws Exception {
        var cache = GeckoLibCache.getInstance();
        for (ResourceLocation file : model.animations()) {
            if (cache.getAnimations().containsKey(file)) continue;
            AnimationFile parsed = new AnimationFile();
            var json = JsonParser.parseString(Files.readString(ROOT.resolve(file.getPath())))
                    .getAsJsonObject();
            for (var clip : JsonAnimationUtils.getAnimations(json)) {
                parsed.putAnimation(clip.getKey(), JsonAnimationUtils.deserializeJsonToAnimation(clip, cache.parser));
            }
            cache.getAnimations().put(file, parsed);
        }
    }

    private static void checkTowerSize(YsmPack pack, String roaming, float expected) {
        var sync = new Sync(0, roaming.isEmpty() ? 0 : 1, roaming, pack.id().toString(), 0, "");
        var animation = new TowerAnimation(pack);
        float first = animation.rootScale(sync, 0);
        require(first == expected, "first Root scale: " + pack.id() + " " + roaming + " got " + first);
        animation.setRoaming("roaming.size", 0.5);
        require(animation.rootScale(sync, 1) == 0.5F, "overwrote explicit tower scale after initialization");
    }

    private static void checkTowerForms(YsmPack pack, YsmPack aliases) {
        var animation = new TowerAnimation(pack);
        animation.checkForm(0, "type=1;size2=1.5", "Ghast");
        animation.checkForm(1, "type=0.5;size2=1.5", "Root");
        animation.checkForm(2, "type=2;size2=1.5", "Experiment115");
        animation.checkForm(3, "roaming.type=-1;size2=1.5", "Root");
        animation.checkForm(4, "type=0;size2=1.5", "Root");
        new TowerAnimation(pack).checkForm(0, "type=3;size2=1.5", "Root");

        var alias = new TowerAnimation(aliases);
        alias.rootScale(new Sync(0, 0, ""), 0);
        alias.setRoaming("roaming.size", 1.5);
        alias.checkForm(1, "type=1", "Ghast");
        alias.checkForm(2, "type=0.5", "");
        var custom = new YsmPack(
                pack.id(),
                pack.models(),
                pack.animations(),
                pack.textures(),
                pack.defaultTexture(),
                1,
                1,
                pack.extraAnimations(),
                List.of(new YsmPack.RoamingOption("roaming.type", "range", "形态", 0, 2, 0.5)));
        new TowerAnimation(custom).checkForm(0, "type=0.5", "");
    }

    private static final class TowerAnimation extends YsmAnimatable<Entity> {
        // 测试没有宿主实体，因此将本帧的同步快照留到求值前注入。
        private Sync sync;

        TowerAnimation(YsmPack pack) {
            super(null, pack);
        }

        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<Entity>> event) {
            return null;
        }

        @Override
        protected void beforeEvaluation() {
            syncUser(sync);
            super.beforeEvaluation();
        }

        float rootScale(Sync sync, int tick) {
            this.sync = sync;
            var event = new AnimationEvent<>(this, 0, 0, 0, false, List.of());
            var context = new AnimationContext<>(null, this, event, new EntityModelData());
            require(submitFrame(context, event, tick, false, Vec3.ZERO, 0), "skipped tower frame");
            return getCurrentModel().bones().get("Root").getScaleX();
        }

        void checkForm(int tick, String roaming, String visible) {
            float root = rootScale(new Sync(0, tick, roaming, packId().toString(), 0, ""), tick);
            if (visible.equals("Root")) require(root == 1.5F, "lost tower size: " + roaming);
            for (String name : List.of("Root", "Ghast", "Experiment115")) {
                var bone = getCurrentModel().bones().get(name);
                require(bone != null, "missing tower bone: " + name);
                float scale = bone.getScaleX();
                require(visible.equals(name) ? scale > 0 : scale == 0, roaming + " " + name + " scale: " + scale);
            }
        }
    }

    private static void checkSelection(YsmPack pack, YsmModel model) {
        String id = model.id().toString();
        var request = new Sync(1, 1, "", id, 1, "idle");
        var selected = YsmPacks.select(request, true, key -> key.equals(model.id()) ? pack : null);
        require(
                selected.override() == pack && selected.pack() == pack && selected.binding() == model,
                "override: " + id);
        require(selected.current(request, true) && !selected.current(request, false), "active ragdoll reused override");
        require(!selected.current(new Sync(2, 2, "", id, 2, ""), true), "same-pack request did not replace instance");
        var reset = new Sync(2, 2, "", "", 2, "");
        require(!selected.current(reset, true), "reset reused override");
        var original = YsmPacks.select(reset, true, ignored -> pack);
        require(!original.requested() && original.binding() == TowerGhastYsm.MAIN, "reset did not restore default");
        var missing = YsmPacks.select(request, true, ignored -> null);
        require(
                missing.requested()
                        && missing.override() == null
                        && missing.binding() == TowerGhastYsm.MAIN
                        && missing.current(request, true),
                "missing pack did not fall back stably");
        var corpse = YsmPacks.select(request, false, ignored -> pack);
        require(!corpse.requested() && corpse.binding() == TowerGhastYsm.MAIN, "corpse used override skeleton");
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
