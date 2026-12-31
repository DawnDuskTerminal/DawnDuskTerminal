package com.dawnduskterminal.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class GameTestResources {
    private GameTestResources() {}

    static JsonObject readJson(GameTestHelper helper, String resource) {
        byte[] bytes = readBytes(helper, resource);
        try {
            return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (RuntimeException problem) {
            throw new IllegalStateException("Failed to parse " + resource, problem);
        }
    }

    static byte[] readBytes(GameTestHelper helper, String resource) {
        try (InputStream stream = GameTestResources.class.getResourceAsStream(resource)) {
            helper.assertTrue(stream != null, resource + " must ship inside the mod resources");
            return stream.readAllBytes();
        } catch (IOException problem) {
            throw new IllegalStateException("Failed to read " + resource, problem);
        }
    }

    /** 服务端不加载客户端模型，因此直接核对类路径中的单纹理方块资源及其掉落物。 */
    static void assertCubeAllBlockAssets(GameTestHelper helper, ResourceLocation subject) {
        String assets = "/assets/" + subject.getNamespace() + "/";
        String json = subject.getPath() + ".json";
        String blockModel = subject.withPrefix("block/").toString();
        JsonObject states = readJson(helper, assets + "blockstates/" + json);
        JsonObject variants = states.getAsJsonObject("variants");
        helper.assertTrue(
                variants.size() == 1,
                subject + " has no state, its blockstates file must carry exactly one variant, got " + variants.size());
        helper.assertTrue(
                variants.has("")
                        && variants.getAsJsonObject("")
                                .get("model")
                                .getAsString()
                                .equals(blockModel),
                "the only variant must point at " + blockModel + ", got " + variants);

        JsonObject model = readJson(helper, assets + "models/block/" + json);
        helper.assertTrue(
                model.get("parent").getAsString().equals("minecraft:block/cube_all"),
                blockModel + " must stay a plain cube_all model, got " + model.get("parent"));
        JsonObject textures = model.getAsJsonObject("textures");
        helper.assertTrue(
                textures.size() == 1
                        && textures.has("all")
                        && textures.get("all").getAsString().equals(blockModel),
                "the block is a light source, one texture is enough, got " + textures);
        helper.assertFalse(
                model.has("elements"),
                "one texture needs no hand written elements, the cube comes from cube_all, got "
                        + model.get("elements"));

        JsonObject item = readJson(helper, assets + "models/item/" + json);
        helper.assertTrue(
                item.get("parent").getAsString().equals(blockModel),
                "the item model must point at the block model, got " + item.get("parent"));

        JsonObject loot = readJson(helper, "/data/" + subject.getNamespace() + "/loot_table/blocks/" + json);
        JsonObject pool = loot.getAsJsonArray("pools").get(0).getAsJsonObject();
        JsonObject entry = pool.getAsJsonArray("entries").get(0).getAsJsonObject();
        helper.assertTrue(
                entry.get("name").getAsString().equals(subject.toString()), "the block must drop itself, got " + pool);

        readBytes(helper, assets + "textures/block/" + subject.getPath() + ".png");
    }
}
