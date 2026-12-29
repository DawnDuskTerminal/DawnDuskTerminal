package com.dawnduskterminal.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.sounds.JOrbisAudioStream;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 检查各组只包含本组曲目，并使用原版解码器检查音频。 */
final class ChronoMusicResourcesTest {
    private final String namespace;
    private final JsonObject sounds;

    private ChronoMusicResourcesTest(String namespace) throws IOException {
        this.namespace = namespace;
        try (var reader = new InputStreamReader(resource("sounds.json"), StandardCharsets.UTF_8)) {
            sounds = JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    static void check() throws IOException {
        var chrono = new ChronoMusicResourcesTest("dawnduskterminal");
        chrono.checkPool("music.general", "06_demo", "encounter", "field", "onefish", "theforest");
        chrono.checkPool("music.polar_dawn", "sun", "sun2");
        chrono.checkPool("music.polar_dusk", "ash", "smoke", "pluto");
        chrono.checkPool("music.snowy_surface", "winter", "santa");
        chrono.checkPool("music.calm_surface", "lunalunar");
        chrono.checkPool("music.sky", "skygate", "voyage", "journey");
        chrono.checkPool("music.underground", "under1", "under2");
        chrono.checkPool("music.deep", "lift", "parafox");
        chrono.checkReference("music.first_sun", "dawnduskterminal:music.polar_dawn");

        String event = "music.twilightforest.twilight_forest";
        chrono.checkReference("music.twilight", "twilightforest:" + event);
        new ChronoMusicResourcesTest("twilightforest")
                .checkPool(
                        event,
                        "superstitious",
                        "steps",
                        "radiance",
                        "home",
                        "wayfarer",
                        "findings",
                        "maker",
                        "thread",
                        "motion");
    }

    private void checkReference(String id, String target) {
        var entries = sounds.getAsJsonObject(id).getAsJsonArray("sounds");
        if (entries.size() != 1) throw new AssertionError(id + " 应仅引用一个背景音乐事件。");
        var reference = entries.get(0).getAsJsonObject();
        if (!reference.get("type").getAsString().equals("event")
                || !reference.get("name").getAsString().equals(target)
                || reference.has("volume")
                || reference.has("weight")) {
            throw new AssertionError(id + " 应直接沿用 " + target + " 的曲目及其音量。");
        }
    }

    private void checkPool(String id, String... tracks) throws IOException {
        String prefix = namespace + ":music/";
        var expected = Set.of(tracks);
        List<String> actual = new ArrayList<>();
        for (var entry : sounds.getAsJsonObject(id).getAsJsonArray("sounds")) {
            JsonObject sound = entry.getAsJsonObject();
            String name = sound.get("name").getAsString();
            String type = sound.has("type") ? sound.get("type").getAsString() : "file";
            if (sound.has("weight")) {
                throw new AssertionError(id + " 不应为 " + name + " 设置权重。");
            }
            if (!type.equals("file")
                    || !name.startsWith(prefix)
                    || !new JsonPrimitive(true).equals(sound.get("stream"))) {
                throw new AssertionError(id + " 中的流式音乐条目 " + sound + " 无效。");
            }
            String track = name.substring(prefix.length());
            actual.add(track);
            try (var in = resource("sounds/music/" + track + ".ogg");
                    var stream = new JOrbisAudioStream(in)) {
                if (stream.read(4096).remaining() < 4096) {
                    throw new AssertionError(name + " 未能解码出足够的音频样本。");
                }
            } catch (IOException e) {
                throw new IOException(name + " 无法解码为 Vorbis 音频。", e);
            }
        }
        if (actual.size() != expected.size() || !expected.equals(Set.copyOf(actual))) {
            throw new AssertionError(id + " 的曲目与预期不符。预期为 " + expected + "，实际为 " + actual + "。");
        }
    }

    private InputStream resource(String path) throws IOException {
        InputStream in = ChronoMusicResourcesTest.class.getResourceAsStream("/assets/" + namespace + "/" + path);
        if (in == null) {
            throw new IOException("未找到音乐资源 " + path + "。");
        }
        return in;
    }
}
