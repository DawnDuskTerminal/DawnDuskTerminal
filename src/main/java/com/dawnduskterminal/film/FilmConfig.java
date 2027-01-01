package com.dawnduskterminal.film;

import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** 拍摄配置，只在 config/ddtfilm.properties 存在时生效。 */
public final class FilmConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("DDTFilm");

    public final boolean enabled;
    public final String scene;
    public final String world;
    public final boolean autoOpen;
    public final boolean record;
    public final boolean preview;
    public final boolean autoQuit;
    public final boolean shuffle;
    public final int warmupTicks;
    public final int captureSeconds;
    public final String ffmpeg;
    public final String outDir;
    public final String outputName;
    public final List<Integer> previewTicks;
    public final int poolX;
    public final int poolZ;
    public final int poolY;
    public final int poolSearchRadius;
    public final double poolFall;
    public final double poolAngle;
    public final double poolOrbit;
    public final double poolRadiusStart;
    public final double poolRadiusPre;
    public final double poolRadiusEnd;
    public final double poolHeightStart;
    public final double poolHeightPre;
    public final double poolHeightEnd;
    public final int poolTailTicks;
    public final double poolFov;
    public final int takeTicks;
    public final int oceanX;
    public final int oceanZ;
    public final double oceanYaw;
    public final double oceanFovStart;
    public final double oceanFov;
    public final int oceanFovTicks;
    public final int oceanEndTicks;
    public final double oceanStartAbove;
    public final double oceanUnderDepth;
    public final double oceanFloat;
    public final double oceanYawSpan;
    public final double oceanPitchStart;
    public final double oceanPitchUnder;
    public final double oceanPitchFinal;
    public final int oceanSinkTicks;
    public final int oceanUnderTicks;
    public final int oceanFloatTicks;
    public final long dayTime;

    private FilmConfig(Properties p) {
        this.enabled = bool(p, "enabled", false);
        this.scene = p.getProperty("scene", "pool");
        this.world = p.getProperty("world", "film");
        this.autoOpen = bool(p, "autoOpen", true);
        this.record = bool(p, "record", false);
        this.preview = bool(p, "preview", true);
        this.autoQuit = bool(p, "autoQuit", false);
        this.shuffle = bool(p, "shuffle", false);
        this.warmupTicks = integer(p, "warmupTicks", 400);
        this.captureSeconds = integer(p, "captureSeconds", 20);
        this.ffmpeg = p.getProperty("ffmpeg", "D:/FormatFactory/ffmpeg.exe");
        this.outDir = p.getProperty("outDir", "outputs/film");
        this.outputName = p.getProperty("outputName", this.scene + "_raw.mkv");
        this.previewTicks = parseTicks(p.getProperty("previewTicks", "0,20,40,60,78,80,84,100"));
        this.poolX = integer(p, "poolX", 0);
        this.poolZ = integer(p, "poolZ", 0);
        this.poolY = integer(p, "poolY", Integer.MIN_VALUE);
        this.poolSearchRadius = integer(p, "poolSearchRadius", 64);
        this.poolFall = number(p, "poolFall", 1.5);
        this.poolAngle = number(p, "poolAngle", 220.0);
        this.poolOrbit = number(p, "poolOrbit", 18.0);
        this.poolRadiusStart = number(p, "poolRadiusStart", 5.8);
        this.poolRadiusPre = number(p, "poolRadiusPre", 4.8);
        this.poolRadiusEnd = number(p, "poolRadiusEnd", 1.0);
        this.poolHeightStart = number(p, "poolHeightStart", 3.2);
        this.poolHeightPre = number(p, "poolHeightPre", 2.8);
        this.poolHeightEnd = number(p, "poolHeightEnd", 1.55);
        this.poolTailTicks = integer(p, "poolTailTicks", 20);
        this.poolFov = number(p, "poolFov", 19.0);
        this.takeTicks = integer(p, "takeTicks", 100);
        this.oceanX = integer(p, "oceanX", 240);
        this.oceanZ = integer(p, "oceanZ", 280);
        this.oceanYaw = number(p, "oceanYaw", -90.0);
        this.oceanFovStart = number(p, "oceanFovStart", 30.0);
        this.oceanFov = number(p, "oceanFov", 80.0);
        this.oceanFovTicks = integer(p, "oceanFovTicks", 24);
        this.oceanEndTicks = integer(p, "oceanEndTicks", 210);
        this.oceanStartAbove = number(p, "oceanStartAbove", 0.8);
        this.oceanUnderDepth = number(p, "oceanUnderDepth", 1.0);
        this.oceanFloat = number(p, "oceanFloat", 6.0);
        this.oceanYawSpan = number(p, "oceanYawSpan", 55.0);
        this.oceanPitchStart = number(p, "oceanPitchStart", 65.0);
        this.oceanPitchUnder = number(p, "oceanPitchUnder", -10.0);
        this.oceanPitchFinal = number(p, "oceanPitchFinal", -10.0);
        this.oceanSinkTicks = integer(p, "oceanSinkTicks", 20);
        this.oceanUnderTicks = integer(p, "oceanUnderTicks", 60);
        this.oceanFloatTicks = integer(p, "oceanFloatTicks", 40);
        this.dayTime = (long) number(p, "dayTime", -1.0);
    }

    public static FilmConfig load() {
        Properties p = new Properties();
        Path path = FMLPaths.GAMEDIR.get().resolve("config").resolve("ddtfilm.properties");
        if (Files.isRegularFile(path)) {
            try (var reader = Files.newBufferedReader(path)) {
                p.load(reader);
            } catch (Exception e) {
                LOGGER.error("无法读取 {}", path, e);
            }
        }
        return new FilmConfig(p);
    }

    private static boolean bool(Properties p, String key, boolean fallback) {
        return Boolean.parseBoolean(p.getProperty(key, Boolean.toString(fallback)));
    }

    private static int integer(Properties p, String key, int fallback) {
        try {
            return Integer.parseInt(
                    p.getProperty(key, Integer.toString(fallback)).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static double number(Properties p, String key, double fallback) {
        try {
            return Double.parseDouble(
                    p.getProperty(key, Double.toString(fallback)).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static List<Integer> parseTicks(String text) {
        List<Integer> out = new ArrayList<>();
        for (String part : text.split(",")) {
            try {
                out.add(Integer.parseInt(part.trim()));
            } catch (Exception ignored) {
                // 空项与非法项忽略。
            }
        }
        return List.copyOf(out);
    }
}
