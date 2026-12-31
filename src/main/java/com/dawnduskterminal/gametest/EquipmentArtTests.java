package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.client.DiracFlow;
import com.dawnduskterminal.modules.equipment.content.ScarletMolybdArmor;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.content.WhiteLandHolySword;
import com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry;
import com.dawnduskterminal.modules.material.content.CarminitedLeather;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.TieredItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 直接读取模组打包的资源，使专用测试服务端也能检查模型和贴图。 */
@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EquipmentArtTests {
    @GameTest(template = "ddt_empty")
    public static void equipmentRetainsNativeResolution(GameTestHelper helper) throws IOException {
        for (var group : EquipmentRegistry.sets().values()) {
            Set<Integer> palette = Set.of();
            if (group.material().equals("dirac") || group.material().equals("hui")) {
                String ingot = "item/" + group.material() + "_ingot";
                // 狄拉克锭原有的彩色像素分散在多帧中，须读取完整动画条。
                int frames = group.material().equals("dirac") ? DiracFlow.FRAMES : 1;
                palette = colors(texture(helper, ingot, 16, 16 * frames), 255);
                helper.assertFalse(palette.isEmpty(), ingot + " 必须包含不透明像素。");
            }
            // 绯色钼护甲的独立模型与穿戴贴图由 EquipmentTests 检查。
            boolean customArmor = group.material().equals(ScarletMolybdArmor.ID);
            for (var entry : group.items()) {
                if (customArmor && entry.get() instanceof ArmorItem) continue;
                String icon = "item/" + entry.getId().getPath();
                // 工具的木柄与护手各有用色，原锭调色板只约束护甲。
                if (entry.get() instanceof ArmorItem) {
                    equipmentTexture(helper, icon, 16, 16, palette);
                } else if (entry.get() instanceof TieredItem) {
                    var model = json("models/" + icon);
                    var parent = ResourceLocation.parse(model.get("parent").getAsString());
                    helper.assertTrue(
                            parent.equals(ResourceLocation.withDefaultNamespace("item/handheld"))
                                    && !model.has("loader")
                                    && !model.has("children"),
                            icon + " 应使用原版手持工具模型。");
                    var textures = model.getAsJsonObject("textures");
                    helper.assertTrue(
                            textures.size() == 1
                                    && textures.has("layer0")
                                    && localPath(helper, textures.get("layer0").getAsString())
                                            .equals(icon),
                            icon + " 应只引用一张同名贴图。");
                    checkToolSilhouette(helper, icon, texture(helper, icon, 16, 16));
                }
            }
            if (!customArmor) armorLayers(helper, group.material(), palette);
        }
        for (var item : EquipmentRegistry.CARMINITED_LEATHER_ARMOR) {
            texture(helper, "item/" + item.getId().getPath(), 16, 16);
        }
        armorLayers(helper, CarminitedLeather.ID, Set.of());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void plantedHolySwordUsesItsItemModel(GameTestHelper helper) throws IOException {
        String item = "item/" + WhiteLandHolySword.ID;
        var state = json("blockstates/" + WhiteLandHolySword.ID)
                .getAsJsonObject("variants")
                .getAsJsonObject("");
        helper.assertTrue(localPath(helper, state.get("model").getAsString()).equals(item), "插地的圣剑必须直接引用物品模型。");
        var textures = json("models/" + item).getAsJsonObject("textures");
        texture(helper, localPath(helper, textures.get("layer0").getAsString()), 16, 16);
        helper.succeed();
    }

    private static boolean visible(BufferedImage image, int x, int y) {
        return (image.getRGB(x, y) >>> 24) != 0;
    }

    @GameTest(template = "ddt_empty")
    public static void mothFanAndHornUseTransparentIcons(GameTestHelper helper) throws IOException {
        texture(helper, "entity/night_moth", 16, 16);
        for (var item : List.of(Weapons.NIGHT_MOTH, Weapons.DEAD_MANS_FEATHER_FAN, Weapons.GREAT_HORN)) {
            String path = "item/" + item.getId().getPath();
            var model = json("models/" + path);
            String layer = model.getAsJsonObject("textures").get("layer0").getAsString();
            helper.assertTrue(localPath(helper, layer).equals(path), path + " 应使用同名贴图。");
            var image = texture(helper, path, 16, 16);
            int visiblePixels = 0;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (visible(image, x, y)) visiblePixels++;
                }
            }
            helper.assertTrue(visiblePixels > 0 && visiblePixels < 256, path + " 应同时包含可见像素和透明像素。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void phantomShieldUsesKnightmetalModelAndUv(GameTestHelper helper) throws IOException {
        var model = json("models/item/phantom_shield");
        String parent = "twilightforest:item/knightmetal_shield";
        helper.assertTrue(
                parent.equals(model.get("parent").getAsString()) && !model.has("elements") && !model.has("display"),
                "幻影盾必须沿用骑士盾牌的模型和显示变换。");
        var blocking = model.getAsJsonArray("overrides").get(0).getAsJsonObject();
        helper.assertTrue(
                (parent + "_blocking").equals(blocking.get("model").getAsString())
                        && blocking.getAsJsonObject("predicate").get("blocking").getAsInt() == 1,
                "举盾时必须沿用骑士盾牌的格挡模型。");
        try (var input = EquipmentArtTests.class
                .getModule()
                .getResourceAsStream("assets/minecraft/atlases/shield_patterns.json")) {
            helper.assertTrue(input != null, "幻影盾必须在盾牌图集中注册。");
            var atlas = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            boolean found = false;
            for (var entry : atlas.getAsJsonArray("sources")) {
                var source = entry.getAsJsonObject();
                if ("minecraft:single".equals(source.get("type").getAsString())
                        && "dawnduskterminal:item/phantom_shield"
                                .equals(source.get("resource").getAsString())) {
                    found = true;
                }
            }
            helper.assertTrue(found, "幻影盾须与骑士盾牌共用盾牌图集，以保持附魔光效的比例。");
        }
        var image = texture(helper, "item/phantom_shield", 64, 32);
        try (var input = twilightforest.init.TFItems.class.getResourceAsStream(
                "/assets/twilightforest/textures/entity/knightmetal_shield.png")) {
            var original = ImageIO.read(input);
            helper.assertTrue(
                    original.getWidth() == image.getWidth() && original.getHeight() == image.getHeight(),
                    "幻影盾的贴图分辨率必须与骑士盾牌相同。");
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    helper.assertTrue(
                            (image.getRGB(x, y) >>> 24) == (original.getRGB(x, y) >>> 24), "幻影盾的着色区域必须与骑士盾牌一致。");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void nightMothChargeModelsFollowUseStages(GameTestHelper helper) throws IOException {
        String path = "item/" + Weapons.NIGHT_MOTH.getId().getPath();
        var model = json("models/" + path);
        var overrides = model.getAsJsonArray("overrides");
        helper.assertTrue(overrides.size() == 3, "夜蛾应有三段蓄力贴图。");
        var frames = new java.util.ArrayList<int[]>();
        for (int stage = 0; stage <= 3; stage++) {
            var frame = model;
            if (stage > 0) {
                var override = overrides.get(stage - 1).getAsJsonObject();
                var predicate = override.getAsJsonObject("predicate");
                helper.assertTrue(
                        predicate
                                        .get(DawnDuskTerminal.id("charge_stage").toString())
                                        .getAsFloat()
                                == stage,
                        "蓄力模型应按阶段升序声明，以便后续阶段覆盖前一阶段。");
                frame = json("models/" + localPath(helper, override.get("model").getAsString()));
                helper.assertTrue(frame.get("parent").equals(model.get("parent")), "蓄力时应沿用普通物品的显示变换。");
            }
            var layer = localPath(
                    helper, frame.getAsJsonObject("textures").get("layer0").getAsString());
            var pixels = texture(helper, layer, 16, 16).getRGB(0, 0, 16, 16, null, 0, 16);
            for (var previous : frames) {
                helper.assertFalse(java.util.Arrays.equals(previous, pixels), "夜蛾各阶段应使用不同的贴图。");
            }
            frames.add(pixels);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void diracSparksChangeEveryFrame(GameTestHelper helper) throws IOException {
        helper.assertTrue(DiracFlow.FRAMES == 16, "狄拉克动画应为 16 帧。");
        var ingot = texture(helper, "item/dirac_ingot", 16, 16 * DiracFlow.FRAMES);
        var animation = readJson("textures/item/dirac_ingot.png.mcmeta").getAsJsonObject("animation");
        helper.assertTrue(
                animation.get("frametime").getAsInt() == 2
                        && animation.get("width").getAsInt() == 16
                        && animation.get("height").getAsInt() == 16
                        && !animation.get("interpolate").getAsBoolean(),
                "锭的动画应每两刻切换一帧，保持单帧 16×16。");
        var palette = colors(ingot, 255);
        checkSparks(helper, "狄拉克锭", ingot, palette, true);
        for (int layer : List.of(1, 2)) {
            String path = "models/armor/dirac_layer_" + layer;
            var image = texture(helper, path, 64, 32);
            var metadata = readJson("textures/" + path + ".png.mcmeta");
            var section = metadata.getAsJsonObject(DawnDuskTerminal.MOD_ID + ":dirac");
            helper.assertTrue(section != null && section.get("frametime").getAsInt() == 2, "狄拉克内外甲层应同步播放。");
            helper.assertTrue(colors(image.getSubimage(32, 0, 32, 16), 1).isEmpty(), "原版帽层不得残留附加部件的图案。");
            checkSparks(helper, path, image, palette, false);
        }
        helper.succeed();
    }

    private static void checkSparks(
            GameTestHelper helper, String name, BufferedImage image, Set<Integer> palette, boolean ingot) {
        int height = ingot ? 16 : 32;
        var layouts = new HashSet<Set<Integer>>();
        Set<Integer> previous = Set.of();
        Set<Integer> previousColors = Set.of();
        var background = new HashMap<Integer, Integer>();
        boolean flowing = false;
        // 再检查一次首帧，覆盖最后一帧回到第一帧的切换。
        for (int frame = 0; frame <= DiracFlow.FRAMES; frame++) {
            var points = new HashSet<Integer>();
            var hues = new HashSet<Integer>();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int base = image.getRGB(x, y);
                    int color = ingot
                            ? image.getRGB(x, y + height * (frame % DiracFlow.FRAMES))
                            : DiracFlow.pixel(x, y, base, frame);
                    if ((color >>> 24) != (base >>> 24)) helper.fail(name + " 的动画改变了轮廓。");
                    if ((color >>> 24) == 0) continue;
                    int rgb = color & 0xFFFFFF;
                    int r = rgb >> 16;
                    int g = rgb >> 8 & 255;
                    int b = rgb & 255;
                    // 光点的通道差明显高于暗紫底色和灰绿色反光带。
                    if (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 30) {
                        points.add(y * image.getWidth() + x);
                        hues.add(rgb);
                    } else if (ingot) {
                        Integer prior = background.putIfAbsent(y * 16 + x, rgb);
                        if (prior != null && prior != rgb) helper.fail("锭的底色和反光带应保持不变。");
                    } else {
                        if (!palette.contains(rgb)) helper.fail(name + " 的底纹或反光使用了原锭以外的颜色。");
                        if (Math.max(r, Math.max(g, b)) > 102) helper.fail(name + " 的反光带过亮。");
                        flowing |= rgb == 0x566566 && color != DiracFlow.pixel(x, y, base, 0);
                    }
                }
            }
            if (ingot) helper.assertTrue(points.size() >= 3 && points.size() <= 4, "狄拉克锭每帧应仅显示三至四个光点。");
            helper.assertTrue(!points.isEmpty() && Collections.disjoint(points, previous), name + " 的光点应逐帧换位。");
            helper.assertTrue(hues.size() > 1 && Collections.disjoint(hues, previousColors), name + " 的光点应逐帧变色。");
            layouts.add(points);
            previous = points;
            previousColors = hues;
        }
        helper.assertTrue(layouts.size() == DiracFlow.FRAMES, name + " 的 16 帧光点分布应各不相同。");
        if (!ingot) helper.assertTrue(flowing, name + " 的高光应沿甲面流动。");
    }

    /** 从任意可见像素沿共边方向遍历，检查刃部、护手与木柄是否连成一体。 */
    private static void checkToolSilhouette(GameTestHelper helper, String icon, BufferedImage body) {
        var remaining = new HashSet<Integer>();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (visible(body, x, y)) remaining.add(y * 16 + x);
            }
        }
        helper.assertFalse(remaining.isEmpty(), icon + " 缺少主体。");
        var queue = new ArrayDeque<Integer>();
        queue.add(remaining.iterator().next());
        while (!queue.isEmpty()) {
            int p = queue.remove();
            if (!remaining.remove(p)) continue;
            if (p % 16 > 0) queue.add(p - 1);
            if (p % 16 < 15) queue.add(p + 1);
            queue.add(p - 16);
            queue.add(p + 16);
        }
        helper.assertTrue(remaining.isEmpty(), icon + " 的主体轮廓存在断点。");
    }

    private static void armorLayers(GameTestHelper helper, String material, Set<Integer> palette) throws IOException {
        for (int layer : List.of(1, 2)) {
            var image = equipmentTexture(helper, "models/armor/" + material + "_layer_" + layer, 64, 32, palette);
            if (layer == 1 && (material.equals("canopy") || material.equals("dirac"))) {
                // 双臂共用外层贴图，手底位于侧面展开图上方。
                helper.assertTrue(colors(image.getSubimage(40, 24, 16, 8), 1).isEmpty(), material + " 护甲应露出前臂。");
                helper.assertTrue(colors(image.getSubimage(48, 16, 4, 4), 1).isEmpty(), material + " 护甲应露出手底。");
            }
        }
    }

    private static BufferedImage equipmentTexture(
            GameTestHelper helper, String path, int width, int height, Set<Integer> palette) throws IOException {
        var image = texture(helper, path, width, height);
        if (palette.isEmpty()) return image;
        var visible = colors(image, 1);
        helper.assertFalse(visible.isEmpty(), path + " 必须包含可见像素。");
        for (int rgb : visible) {
            if (!palette.contains(rgb)) helper.fail("%s 使用了原锭调色板以外的颜色 #%06X。".formatted(path, rgb));
        }
        return image;
    }

    /** 原锭仅以不透明像素取色，装备的半透明像素也须使用同一调色板。 */
    private static Set<Integer> colors(BufferedImage image, int minAlpha) {
        var colors = new HashSet<Integer>();
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                if ((argb >>> 24) >= minAlpha) colors.add(argb & 0xFFFFFF);
            }
        }
        return colors;
    }

    @GameTest(template = "ddt_empty")
    public static void leatherFurnitureRetainsNativeResolution(GameTestHelper helper) throws IOException {
        for (String item : List.of("bed", "door")) {
            texture(helper, "item/" + CarminitedLeather.ID + "_" + item, 16, 16);
        }
        for (String suffix : List.of(
                "bed_head", "bed_foot", "table", "wall_post", "wall_side", "wall_side_tall", "wall_inventory")) {
            var model = json("models/block/" + CarminitedLeather.ID + "_" + suffix);
            checkTextures(helper, model);
            checkSurfaces(helper, model, suffix);
        }
        checkPanels(helper, CarminitedLeather.DOOR.getId().getPath(), false);
        checkPanels(helper, CarminitedLeather.TRAPDOOR.getId().getPath(), true);
        helper.succeed();
    }

    /** 桌脚底座露出的上表面属于红色内层。 */
    private static void checkSurfaces(GameTestHelper helper, JsonObject model, String name) {
        var textures = model.getAsJsonObject("textures");
        for (var element : model.getAsJsonArray("elements")) {
            var part = element.getAsJsonObject();
            var faces = part.getAsJsonObject("faces");
            if (name.startsWith("bed_")) {
                helper.assertTrue(part.getAsJsonArray("to").get(1).getAsFloat() <= 9, "枕头须绘制在床面上。");
            }
            for (String side : List.of("up", "down")) {
                if (!faces.has(side)) continue;
                boolean base =
                        name.equals("table") && part.getAsJsonArray("to").get(1).getAsInt() == 2;
                boolean white = side.equals("up") && !base;
                String skin = switch (name) {
                    case "bed_head" -> "_bed_head";
                    case "bed_foot" -> "_cover";
                    default -> "_surface";
                };
                String expected = CarminitedLeather.ID + (white ? skin : "_lining");
                String key =
                        faces.getAsJsonObject(side).get("texture").getAsString().substring(1);
                String id = textures.get(key).getAsString();
                helper.assertTrue(
                        localPath(helper, id).equals("block/" + expected),
                        name + " 的 " + side + " 面应使用 " + expected + "。");
            }
        }
    }

    private static void checkPanels(GameTestHelper helper, String name, boolean trapdoor) throws IOException {
        var variants = json("blockstates/" + name).getAsJsonObject("variants");
        helper.assertTrue(variants.size() == (trapdoor ? 16 : 32), name + " 必须覆盖所有朝向与开合状态。");
        var checked = new HashSet<String>();
        for (var variant : variants.entrySet()) {
            String id = variant.getValue().getAsJsonObject().get("model").getAsString();
            if (!checked.add(id)) continue;
            var model = json("models/" + localPath(helper, id));
            boolean horizontal = trapdoor && variant.getKey().contains("open=false");
            checkPanelGeometry(helper, id, model, trapdoor, horizontal);
            var textures = checkTextures(helper, model);
            var faces =
                    model.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
            var front = faceTexture(faces, textures, horizontal ? "up" : "south");
            var back = faceTexture(faces, textures, horizontal ? "down" : "north");
            boolean opening = false;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    boolean opaque = visible(front, x, y);
                    opening |= !opaque;
                    // 水平板的下表面沿南北方向翻转，竖直门板则已在模型中对北面作镜像处理。
                    helper.assertTrue(opaque == visible(back, x, horizontal ? 15 - y : y), id + " 正反两面的镂空须对齐。");
                }
            }
            helper.assertTrue(opening, id + " 须通过贴图的透明像素表现镂空。");
        }
    }

    private static void checkPanelGeometry(
            GameTestHelper helper, String id, JsonObject model, boolean trapdoor, boolean horizontal) {
        var elements = model.getAsJsonArray("elements");
        helper.assertTrue(elements.size() == (horizontal ? 5 : 1), id + " 仅允许一块门板，平放时四边各有一张垂条贴面。");
        var panel = elements.get(0).getAsJsonObject();
        if (!trapdoor) return;
        var faces = panel.getAsJsonObject("faces");
        helper.assertTrue(faces.size() == 6, id + " 须绘制全部六个面。");
        for (var face : faces.entrySet()) {
            String texture = face.getValue().getAsJsonObject().get("texture").getAsString();
            helper.assertTrue(!texture.equals("#fringe"), id + " 的板面不能使用垂条贴图。");
        }
        for (int i = 1; i < elements.size(); i++) {
            var fringe = elements.get(i).getAsJsonObject();
            var from = fringe.getAsJsonArray("from");
            var to = fringe.getAsJsonArray("to");
            helper.assertTrue(
                    (from.get(0).equals(to.get(0)) || from.get(2).equals(to.get(2)))
                            && to.get(1).equals(panel.getAsJsonArray("from").get(1)),
                    id + " 的垂条须为板沿下方的零厚度贴面。");
        }
    }

    private static String localPath(GameTestHelper helper, String id) {
        var location = ResourceLocation.parse(id);
        helper.assertTrue(DawnDuskTerminal.MOD_ID.equals(location.getNamespace()), id + " 应指向本模组的资源。");
        return location.getPath();
    }

    private static BufferedImage faceTexture(JsonObject faces, Map<String, BufferedImage> textures, String side) {
        return textures.get(faces.getAsJsonObject(side).get("texture").getAsString());
    }

    private static Map<String, BufferedImage> checkTextures(GameTestHelper helper, JsonObject model)
            throws IOException {
        var textures = new HashMap<String, BufferedImage>();
        for (var entry : model.getAsJsonObject("textures").entrySet()) {
            String id = entry.getValue().getAsString();
            if (id.startsWith("#")) continue;
            textures.put("#" + entry.getKey(), texture(helper, localPath(helper, id), 16, 16));
        }
        return textures;
    }

    private static BufferedImage texture(GameTestHelper helper, String path, int width, int height) throws IOException {
        try (var input = open("textures/" + path + ".png")) {
            var image = ImageIO.read(input);
            helper.assertTrue(
                    image != null && image.getWidth() == width && image.getHeight() == height,
                    path + " 的贴图尺寸必须为 " + width + "×" + height + "。");
            return image;
        }
    }

    private static JsonObject json(String path) throws IOException {
        return readJson(path + ".json");
    }

    private static JsonObject readJson(String path) throws IOException {
        try (var input = open(path)) {
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    private static InputStream open(String path) throws IOException {
        var stream = EquipmentArtTests.class.getResourceAsStream("/assets/" + DawnDuskTerminal.MOD_ID + "/" + path);
        if (stream == null) throw new IOException("找不到资源 " + path + "。");
        return stream;
    }

    private EquipmentArtTests() {}
}
