package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Bone;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Cube;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.RawGeoModel;
import com.dawnduskterminal.modules.ysm.GhastFruityYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class YsmPacksTest {
    private static final ResourceLocation HELD = GhastFruityYsm.HELD_BLOCK;

    public static void checkPackCaches() {
        ResourceLocation main = ResourceLocation.fromNamespaceAndPath("test", "main.json");
        for (String value : List.of("{}", "[]", "null", "1", "false", "\"text\"")) {
            String json = value.equals("{}") ? value : "{\"animations\":" + value + "}";
            int[] reads = {0};
            var file = YsmPacks.animations(main, id -> {
                reads[0]++;
                return JsonParser.parseString(json).getAsJsonObject();
            });
            if (reads[0] != 1 || !file.animations().isEmpty() || YsmPacks.animations(main) != file)
                throw new AssertionError("动画字段缺失或结构错误时应读取一次并缓存为空动画：" + json);
            YsmPacks.invalidate();
        }
        var reloaded = YsmPacks.animations(
                main,
                id -> JsonParser.parseString("{\"animations\":{\"restored\":{}}}")
                        .getAsJsonObject());
        if (reloaded.getAnimation("restored") == null) throw new AssertionError("资源重载后应读取修复的动画片段。");
        YsmPacks.invalidate();
        YsmPacks.animations(
                main, id -> JsonParser.parseString("{\"animations\":[]}").getAsJsonObject());
        ResourceLocation arm = main.withPath("arm.json");
        YsmPacks.animations(
                arm,
                id -> JsonParser.parseString("{\"animations\":{\"bad\":[],\"good\":{}}}")
                        .getAsJsonObject());
        var base = GhastFruityYsm.MAIN;
        var binding = new YsmModel(
                base.id(), base.geometry(), base.texture(), List.of(main, arm), 1, base.lighting(), List.of());
        YsmPacks.builtIn(binding, null);
        if (YsmPacks.animations(main).getAnimation("good") == null
                || YsmPacks.animations(main).getAnimation("bad") != null) throw new AssertionError("合并时应保留其他文件中的有效片段。");

        ResourceLocation valid = main.withPath("valid");
        ResourceLocation missing = main.withPath("missing");
        var pack = YsmPacks.external(valid, YsmPacksTest::loadPack);
        var first = YsmPacks.external(missing, YsmPacksTest::loadPack);
        if (YsmPacks.get(missing) != first) throw new AssertionError("缺失的模型包不应重复扫描。");
        ResourceLocation next = main.withPath("missing_1");
        var second = YsmPacks.external(next, YsmPacksTest::loadPack);
        for (int i = 2; i < YsmPacks.MISSING_PACK_LIMIT; i++) {
            YsmPacks.external(main.withPath("missing_" + i), YsmPacksTest::loadPack);
        }
        if (YsmPacks.external(missing, YsmPacksTest::loadPack) != first) throw new AssertionError("缺包缓存未超限时不应淘汰首项。");
        YsmPacks.external(main.withPath("overflow"), YsmPacksTest::loadPack);
        if (YsmPacks.external(missing, YsmPacksTest::loadPack) != first
                || YsmPacks.external(next, YsmPacksTest::loadPack) == second
                || YsmPacks.get(valid) != pack) throw new AssertionError("缺包缓存达到上限后应仅淘汰旧的缺包索引。");
        var recent = YsmPacks.get(missing);
        YsmPacks.invalidate();
        if (YsmPacks.external(missing, YsmPacksTest::loadPack) == recent
                || YsmPacks.external(valid, YsmPacksTest::loadPack) == pack)
            throw new AssertionError("资源重载应清空所有模型包索引。");
        YsmPacks.invalidate();
    }

    private static YsmPack loadPack(ResourceLocation id) {
        Map<String, ResourceLocation> files = id.getPath().equals("valid") ? Map.of("main", id) : Map.of();
        return new YsmPack(id, files, Map.of(), files, "main", 1, 1, Map.of(), List.of());
    }

    public static void checkHeldBlockGeometry() throws Exception {
        Path assets = Path.of("src/main/resources/assets/dawnduskterminal");
        String json = Files.readString(assets.resolve(HELD.getPath()));
        var raw = Converter.fromJsonString(json);
        Bone body = body(raw);
        Cube[] original = body.getCubes();
        if (original.length != 3) throw new AssertionError("持块原件应当包含两个身体立方体和一个占位立方体。");
        checkMesh(GhastFruityYsm.MAIN.geometry(), raw, original);
        checkMesh(ResourceLocation.fromNamespaceAndPath("other", HELD.getPath()), raw, original);
        checkMesh(HELD.withPath("ysm/other/models/held_block.json"), raw, original);
        Bone root = raw.getMinecraftGeometry()[0].getBones()[0];
        root.setCubes(new Cube[] {original[2]});
        checkMesh(HELD, raw, original[0], original[1]);
        checkMesh(HELD, raw, original[0], original[1]);
        if (root.getCubes()[0] != original[2]) throw new AssertionError("其他骨骼的同形立方体应予保留。");

        raw = Converter.fromJsonString(json);
        body = body(raw);
        Cube[] reloaded = body.getCubes();
        checkMesh(HELD, raw, reloaded[0], reloaded[1]);
        Cube placeholder = reloaded[2];
        body.setCubes(new Cube[] {placeholder, reloaded[0], reloaded[1], original[2]});
        checkMesh(HELD, raw, body.getCubes());
        original[2].getOrigin()[0]++;
        body.setCubes(new Cube[] {placeholder, original[2], reloaded[1], reloaded[0]});
        checkMesh(HELD, raw, original[2], reloaded[1], reloaded[0]);
        placeholder.getSize()[2]++;
        body.setCubes(reloaded);
        checkMesh(HELD, raw, reloaded);
    }

    private static Bone body(RawGeoModel raw) {
        return Arrays.stream(raw.getMinecraftGeometry()[0].getBones())
                .filter(bone -> "Root_spin_M".equals(bone.getName()))
                .findFirst()
                .orElseThrow();
    }

    private static void checkMesh(ResourceLocation file, RawGeoModel raw, Cube... expected) {
        Bone[] bones = raw.getMinecraftGeometry()[0].getBones().clone();
        var model = new AnimatedGeoModel(YsmPacks.buildGeometry(file, raw));
        if (!Arrays.equals(bones, raw.getMinecraftGeometry()[0].getBones())
                || model.bones().size() != bones.length) throw new AssertionError("骨骼或顺序发生变化：" + file);
        if (!Arrays.equals(expected, body(raw).getCubes())) throw new AssertionError("身体立方体或顺序错误：" + file);
        var mesh = model.bones().get("Root_spin_M").geoBone().cubes();
        if (mesh.getCubeCount() != expected.length) throw new AssertionError("身体网格的立方体数量错误：" + file);
    }
}
