package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.AnimationControllerTest.Sync;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.model.provider.data.EntityModelData;
import com.dawnduskterminal.geckolib3.resource.GeckoLibCache;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.modules.ysm.ExpowheelYsm;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.modules.ysm.GhasbigailYsm;
import com.dawnduskterminal.modules.ysm.GhastFruityYsm;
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
                "PASS 11 default packs, ranger variants and arms, shared animation, fluid and borrowed textures");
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
        } else {
            require(pack.roamingOption("hat") == null, "undeclared option");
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
        var animation = new YsmAnimatable<Entity>(null, pack) {
            @Override
            protected String mainClip(AnimationEvent<YsmAnimatable<Entity>> event) {
                return null;
            }

            @Override
            protected void beforeEvaluation() {
                syncUser(sync);
                super.beforeEvaluation();
            }

            float rootScale(int tick) {
                var event = new AnimationEvent<>(this, 0, 0, 0, false, List.of());
                var context = new AnimationContext<>(null, this, event, new EntityModelData());
                require(submitFrame(context, event, tick, false, Vec3.ZERO, 0), "skipped tower frame");
                return getCurrentModel().bones().get("Root").getScaleX();
            }
        };
        float first = animation.rootScale(0);
        require(first == expected, "first Root scale: " + pack.id() + " " + roaming + " got " + first);
        animation.setRoaming("roaming.size", 0.5);
        require(animation.rootScale(1) == 0.5F, "overwrote explicit tower scale after initialization");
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
