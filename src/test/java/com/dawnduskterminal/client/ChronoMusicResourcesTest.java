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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 展开各环境的选曲列表，并使用原版解码器检查音频。 */
final class ChronoMusicResourcesTest {
    private static final String PREFIX = "dawnduskterminal:music/";

    private ChronoMusicResourcesTest() {}

    static void check() throws IOException {
        JsonObject sounds;
        try (var reader = new InputStreamReader(resource("sounds.json"), StandardCharsets.UTF_8)) {
            sounds = JsonParser.parseReader(reader).getAsJsonObject();
        }
        var general =
                checkPool(sounds, "music.general", Set.of(), "06_demo", "encounter", "field", "onefish", "theforest");
        checkPool(sounds, "music.polar_dawn", general, "sun");
        checkPool(sounds, "music.polar_dusk", general, "ash", "smoke", "pluto");
        checkPool(sounds, "music.sky", general, "skygate", "voyage", "journey");
        checkPool(sounds, "music.underground", general, "under1", "under2");
        checkPool(sounds, "music.deep", general, "lift", "parafox");
        checkPool(sounds, "music.first_sun", Set.of(), "sun");
    }

    private static Set<String> checkPool(JsonObject sounds, String id, Set<String> general, String... tracks)
            throws IOException {
        var expected = new HashSet<>(general);
        expected.addAll(List.of(tracks));
        List<String> actual = new ArrayList<>();
        for (var entry : sounds.getAsJsonObject(id).getAsJsonArray("sounds")) {
            JsonObject sound = entry.getAsJsonObject();
            String name = sound.get("name").getAsString();
            String type = sound.has("type") ? sound.get("type").getAsString() : "file";
            if (sound.has("weight")) {
                throw new AssertionError(id + " 不应为 " + name + " 设置权重。");
            }
            if (type.equals("event") && name.equals("dawnduskterminal:music.general") && !general.isEmpty()) {
                actual.addAll(general);
                continue;
            }
            if (!type.equals("file")
                    || !name.startsWith(PREFIX)
                    || !new JsonPrimitive(true).equals(sound.get("stream"))) {
                throw new AssertionError(id + " 中的流式音乐条目 " + sound + " 无效。");
            }
            String track = name.substring(PREFIX.length());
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
        return expected;
    }

    private static InputStream resource(String path) throws IOException {
        InputStream in = ChronoMusicResourcesTest.class.getResourceAsStream("/assets/dawnduskterminal/" + path);
        if (in == null) {
            throw new IOException("未找到音乐资源 " + path + "。");
        }
        return in;
    }
}
