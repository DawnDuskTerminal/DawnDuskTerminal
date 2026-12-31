package com.dawnduskterminal.common;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** 群系定义与每种语言中的名称键应当一一对应。 */
public final class BiomeLangTest {
    private static final String PREFIX = "biome.dawnduskterminal.";

    public static void main(String[] args) throws IOException {
        Path resources = Path.of(args[0]);
        Path biomes = resources.resolve("data/dawnduskterminal/worldgen/biome");
        Set<String> expected = new TreeSet<>();
        try (var paths = Files.walk(biomes)) {
            paths.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".json"))
                    .map(path -> biomes.relativize(path).toString().replace(java.io.File.separatorChar, '.'))
                    .forEach(name -> expected.add(PREFIX + name.substring(0, name.length() - 5)));
        }
        List<String> errors = new ArrayList<>();
        for (String locale : List.of("zh_cn", "en_us")) {
            Path file = resources.resolve("assets/dawnduskterminal/lang/" + locale + ".json");
            Set<String> seen = new HashSet<>();
            try (var reader = new JsonReader(Files.newBufferedReader(file))) {
                reader.beginObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    if (!key.startsWith(PREFIX)) {
                        reader.skipValue();
                        continue;
                    }
                    if (!seen.add(key)) errors.add(locale + " 重复的群系键 " + key);
                    if (!expected.contains(key)) errors.add(locale + " 无对应群系的键 " + key);
                    if (reader.peek() != JsonToken.STRING) {
                        reader.skipValue();
                        errors.add(locale + " 群系名称必须是字符串 " + key);
                    } else if (reader.nextString().isBlank()) {
                        errors.add(locale + " 群系名称为空 " + key);
                    }
                }
                reader.endObject();
            }
            for (String key : expected) {
                if (!seen.contains(key)) errors.add(locale + " 缺少群系键 " + key);
            }
        }
        if (!errors.isEmpty()) throw new AssertionError(String.join(System.lineSeparator(), errors));
        System.out.println("已核对 " + expected.size() + " 个群系的中英文名称。");
    }
}
