package com.dawnduskterminal.film;

import com.dawnduskterminal.registry.ParticleRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 拍摄客户端：自动开存档、接管镜头、生成水花与气泡、触发录屏。 */
public final class FilmClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("DDTFilm");
    private static final Path LOG_PATH = FMLPaths.GAMEDIR.get().resolve("film.log");
    private static FilmConfig config;
    private static boolean initialized;
    private static boolean opened;
    private static int titleTicks;
    private static long lastEpoch = -1;
    private static int settled;
    private static final Set<Integer> previewsDone = new HashSet<>();
    private static Process capture;
    private static boolean captureStarted;
    private static boolean quitting;
    private static int finishedTicks;

    private FilmClient() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        config = FilmConfig.load();
        NeoForge.EVENT_BUS.addListener(FilmClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(FilmClient::onFov);
        log("CLIENT_INIT enabled=" + config.enabled + " scene=" + config.scene + " autoOpen=" + config.autoOpen);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        if (!config.enabled) return;
        Minecraft minecraft = Minecraft.getInstance();
        FilmShared.clientTick++;

        if (config.autoOpen && !opened && minecraft.screen instanceof TitleScreen) {
            if (++titleTicks >= 10) {
                opened = true;
                log("OPEN_WORLD " + config.world);
                minecraft.createWorldOpenFlows().openWorld(config.world, () -> log("OPEN_WORLD_FAILED"));
            }
        }

        if (minecraft.level != null && minecraft.player != null && FilmShared.active) {
            minecraft.options.hideGui = true;
            minecraft.options.pauseOnLostFocus = false;
            if (minecraft.options.bobView().get()) minecraft.options.bobView().set(false);
            logOnce("OPTIONS hideGui applied");

            if (FilmShared.epoch != lastEpoch) {
                lastEpoch = FilmShared.epoch;
                settled = 0;
                previewsDone.clear();
            }
            if (minecraft.screen == null) {
                settled = Math.min(settled + 1, 100000);
            } else {
                settled = 0;
            }
            FilmShared.settledTicks = settled;

            if (FilmShared.takeStartClientTick != Long.MAX_VALUE) {
                long e = FilmShared.clientTick - FilmShared.takeStartClientTick;

                if ("pool".equals(config.scene) && e >= 0) {
                    overridePoolItem(minecraft, e);
                }

                if (config.preview && FilmShared.takeStarted && e >= 0) {
                    for (int tick : config.previewTicks) {
                        if (e >= tick && previewsDone.add(tick)) {
                            String name = "film_" + config.scene + "_" + String.format("%04d", tick) + ".png";
                            Screenshot.grab(minecraft.gameDirectory, name, minecraft.getMainRenderTarget(), c -> {});
                            log("SHOT " + name + " e=" + e);
                        }
                    }
                }

                if (config.record && !captureStarted && FilmShared.clientTick >= FilmShared.armClientTick) {
                    startCapture();
                }

                if ("ocean".equals(config.scene) && FilmShared.takeStarted && e >= 0 && e < FilmShared.takeTicks) {
                    emitOceanParticles(minecraft.level, e);
                }

                if (config.autoQuit
                        && FilmShared.done
                        && !quitting
                        && FilmShared.clientTick >= FilmShared.takeStartClientTick + FilmShared.takeTicks + 80) {
                    if (capture == null || !capture.isAlive()) {
                        quitting = true;
                        log("QUIT");
                        minecraft.stop();
                    }
                }
            }
        } else if (FilmShared.active) {
            settled = 0;
            FilmShared.settledTicks = 0;
        }
    }

    private static final Set<String> loggedOnce = new HashSet<>();

    private static void logOnce(String key) {
        if (loggedOnce.add(key)) log(key);
    }

    private static void onFov(ViewportEvent.ComputeFov event) {
        if (!FilmShared.active || !config.enabled) return;
        double fov;
        if ("ocean".equals(config.scene)) {
            long start = FilmShared.takeStartClientTick;
            double elapsed = start == Long.MAX_VALUE ? 0.0 : (FilmShared.clientTick - start) + event.getPartialTick();
            double f = smooth(Mth.clamp(elapsed / config.oceanFovTicks, 0.0, 1.0));
            fov = config.oceanFovStart + (config.oceanFov - config.oceanFovStart) * f;
        } else {
            fov = config.poolFov;
        }
        event.setFOV(fov);
    }

    public record CameraState(double x, double y, double z, float yaw, float pitch) {}

    /** 由 Camera mixin 在每帧调用。 */
    public static CameraState cameraState(float partialTick) {
        if (!FilmShared.active || config == null) return null;
        long start = FilmShared.takeStartClientTick;
        if ("ocean".equals(config.scene)) {
            double elapsed = start == Long.MAX_VALUE ? 0.0 : (FilmShared.clientTick - start) + partialTick;
            return oceanState(elapsed);
        }
        // 实体渲染使用上一 tick 与当前 tick 的插值。镜头按同样的时间基准取轨迹，物品才不会滞后。
        double elapsed = start == Long.MAX_VALUE ? 0.0 : (FilmShared.clientTick - start - 1) + partialTick;
        return poolState(elapsed, partialTick);
    }

    private static void overridePoolItem(Minecraft minecraft, long e) {
        if (minecraft.level == null || FilmShared.spinEntityId < 0) return;
        var entity = minecraft.level.getEntity(FilmShared.spinEntityId);
        if (!(entity instanceof ItemEntity item)) return;
        double cur = Math.min(e, 80.0);
        double prev = Math.max(0.0, cur - 1.0);
        item.setPos(FilmShared.centerX, poolFeetY(cur), FilmShared.centerZ);
        item.xo = FilmShared.centerX;
        item.yo = poolFeetY(prev);
        item.zo = FilmShared.centerZ;
        item.setDeltaMovement(0.0, 0.0, 0.0);
    }

    private static double poolFeetY(double t) {
        double u = Mth.clamp(t / 80.0, 0.0, 1.0);
        return FilmShared.itemEndY + (FilmShared.itemStartY - FilmShared.itemEndY) * (1.0 - u) * (1.0 - u);
    }

    private static CameraState poolState(double elapsed, float partialTick) {
        double total = 80.0 + config.poolTailTicks;
        double t = Mth.clamp(elapsed, 0.0, total);
        double u = Mth.clamp(t / 80.0, 0.0, 1.0);
        double tail = config.poolTailTicks <= 0 ? 0.0 : Mth.clamp((t - 80.0) / config.poolTailTicks, 0.0, 1.0);
        double pre = smooth(u);
        double post = smooth(tail);

        double radius = t <= 80.0
                ? Mth.lerp(pre, config.poolRadiusStart, config.poolRadiusPre)
                : Mth.lerp(post, config.poolRadiusPre, config.poolRadiusEnd);
        double height;
        if (t <= 80.0) {
            height = Mth.lerp(pre, config.poolHeightStart, config.poolHeightPre);
        } else {
            // 维持机位高度越过池边植物，进入池子上方后再压低贴近传送门。
            double dive = smooth(Mth.clamp((2.2 - radius) / Math.max(0.001, 2.2 - config.poolRadiusEnd), 0.0, 1.0));
            height = Mth.lerp(dive, config.poolHeightPre, config.poolHeightEnd);
        }
        double angle = Math.toRadians(config.poolAngle + config.poolOrbit * (t / total));
        double camX = FilmShared.centerX + Math.cos(angle) * radius;
        double camZ = FilmShared.centerZ + Math.sin(angle) * radius;
        double camY = FilmShared.groundY + height;

        Vec3 target;
        if (t <= 80.0) {
            target = new Vec3(FilmShared.centerX, poolFeetY(t) + 0.36 + poolBobOffset(partialTick), FilmShared.centerZ);
        } else {
            double targetY = Mth.lerp(post, FilmShared.itemEndY + 0.50, FilmShared.waterSurfaceY + 0.10);
            target = new Vec3(FilmShared.centerX, targetY, FilmShared.centerZ);
        }
        Vec3 cam = new Vec3(camX, camY, camZ);
        float[] look = lookAt(cam, target);
        return new CameraState(cam.x, cam.y, cam.z, look[0], look[1]);
    }

    private static double poolBobOffset(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && FilmShared.spinEntityId >= 0) {
            var entity = minecraft.level.getEntity(FilmShared.spinEntityId);
            if (entity instanceof ItemEntity item) {
                return Mth.sin(((float) item.getAge() + partialTick) / 10.0F + item.bobOffs) * 0.1F + 0.1F;
            }
        }
        return 0.15F;
    }

    private static CameraState oceanState(double elapsed) {
        double ticks = Mth.clamp(elapsed, 0.0, config.oceanEndTicks);
        double surface = FilmShared.oceanSurfaceY;
        double breach = config.oceanSinkTicks + config.oceanUnderTicks;
        double y = oceanY(ticks);

        double pitch;
        if (ticks < config.oceanSinkTicks) {
            pitch = Mth.lerp((float) smooth(ticks / config.oceanSinkTicks), (float) config.oceanPitchStart, 0.0F);
        } else if (ticks < breach) {
            pitch = Mth.lerp((float) smooth((ticks - config.oceanSinkTicks) / config.oceanUnderTicks), 0.0F, (float)
                    config.oceanPitchUnder);
        } else {
            pitch = Mth.lerp(
                    (float) smooth(Mth.clamp((ticks - breach) / (config.oceanFloatTicks * 1.5), 0.0, 1.0)),
                    (float) config.oceanPitchUnder,
                    (float) config.oceanPitchFinal);
        }
        double yaw =
                config.oceanYaw + config.oceanYawSpan * smooth(Mth.clamp((ticks - breach - 6.0) / 100.0, 0.0, 1.0));
        return new CameraState(FilmShared.oceanX, y, FilmShared.oceanZ, (float) yaw, (float) pitch);
    }

    private static double oceanY(double ticks) {
        double surface = FilmShared.oceanSurfaceY;
        double sink = config.oceanSinkTicks;
        double breach = sink + config.oceanUnderTicks;
        if (ticks < sink) {
            double u = smooth(ticks / sink);
            return surface + config.oceanStartAbove - (config.oceanStartAbove + config.oceanUnderDepth) * u;
        }
        if (ticks < breach) {
            double u = smooth((ticks - sink) / config.oceanUnderTicks);
            return surface - config.oceanUnderDepth * (1.0 - u);
        }
        double rise = smooth(Mth.clamp((ticks - breach) / config.oceanFloatTicks, 0.0, 1.0));
        return surface + config.oceanFloat * rise + 0.03 * Math.sin((ticks - breach) / 20.0 * 1.4) * rise;
    }

    private static float[] lookAt(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horizontal)));
        return new float[] {yaw, pitch};
    }

    private static double smooth(double u) {
        u = Mth.clamp(u, 0.0, 1.0);
        return u * u * (3.0 - 2.0 * u);
    }

    private static void emitOceanParticles(ClientLevel level, long e) {
        double surface = FilmShared.oceanSurfaceY;
        double x = FilmShared.oceanX;
        double z = FilmShared.oceanZ;
        double cur = oceanY(e);
        var random = level.random;
        long breachTick = config.oceanSinkTicks + config.oceanUnderTicks;
        int entryTick = oceanEntryTick();
        boolean entryFrame = e == entryTick || e == entryTick + 1;
        boolean nearEntry = e >= entryTick - 2 && e <= entryTick + 2;
        boolean breachFrame = e == breachTick || e == breachTick + 1;
        boolean nearBreach = e >= breachTick - 1 && e <= breachTick + 3;

        // 水花只出现在镜头穿过水面的落点附近，而不是前方水面。
        if (nearEntry) {
            int count = entryFrame ? 16 : 4;
            for (int i = 0; i < count; i++) splash(level, random, x, z, surface, 0.7, 1.6);
        }
        if (nearBreach) {
            int count = breachFrame ? 16 : 4;
            for (int i = 0; i < count; i++) splash(level, random, x, z, surface, 0.7, 1.8);
        }
        // 气泡从落水点周围上浮，并跟随镜头在水下的位置；不放置到镜头前方的空水面。
        if (e >= entryTick && e <= breachTick && cur < surface - 0.05 && (e & 1L) == 0L) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 0.8 + random.nextDouble() * 0.8;
            double low = Math.max(cur - 0.2, surface - 1.4);
            double high = Math.min(cur + 0.6, surface - 0.15);
            if (high > low) {
                double py = low + random.nextDouble() * (high - low);
                level.addParticle(
                        ParticleRegistry.PORTAL_BUBBLE.get(),
                        x + Math.cos(angle) * radius,
                        py,
                        z + Math.sin(angle) * radius,
                        0.0,
                        0.02 + random.nextDouble() * 0.02,
                        0.0);
            }
        }
    }

    private static int oceanEntryTick() {
        for (int i = 0; i <= config.oceanSinkTicks; i++) {
            if (oceanY(i) < FilmShared.oceanSurfaceY) return i;
        }
        return config.oceanSinkTicks;
    }

    private static void splash(
            ClientLevel level,
            net.minecraft.util.RandomSource random,
            double x,
            double z,
            double surface,
            double minRadius,
            double maxRadius) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double radius = minRadius + random.nextDouble() * (maxRadius - minRadius);
        level.addParticle(
                ParticleRegistry.PORTAL_RAIN.get(),
                x + Math.cos(angle) * radius,
                surface + 0.02 + random.nextDouble() * 0.05,
                z + Math.sin(angle) * radius,
                0.0,
                0.0,
                0.0);
    }

    private static void startCapture() {
        captureStarted = true;
        FilmShared.captureStarted = true;
        try {
            Path outDir = Path.of(config.outDir);
            if (!outDir.isAbsolute()) outDir = FMLPaths.GAMEDIR.get().resolve(outDir);
            Files.createDirectories(outDir);
            Path video = outDir.resolve(config.outputName);
            Path logFile = outDir.resolve(config.outputName + ".ffmpeg.log");
            List<String> cmd = new ArrayList<>();
            cmd.add(config.ffmpeg);
            cmd.add("-hide_banner");
            cmd.add("-y");
            cmd.add("-f");
            cmd.add("lavfi");
            cmd.add("-i");
            cmd.add("ddagrab=framerate=60:output_idx=0");
            cmd.add("-t");
            cmd.add(Integer.toString(config.captureSeconds));
            cmd.add("-an");
            cmd.add("-vf");
            cmd.add("hwdownload,format=bgra");
            cmd.add("-c:v");
            cmd.add("libx264");
            cmd.add("-preset");
            cmd.add("superfast");
            cmd.add("-crf");
            cmd.add("12");
            cmd.add("-pix_fmt");
            cmd.add("yuv420p");
            cmd.add(video.toString());
            capture = new ProcessBuilder(cmd)
                    .directory(outDir.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(logFile.toFile())
                    .start();
            log("CAPTURE_START wall=" + System.currentTimeMillis() + " file=" + video + " clientTick="
                    + FilmShared.clientTick);
        } catch (Exception ex) {
            log("CAPTURE_ERROR " + ex);
        }
    }

    public static void log(String message) {
        String line = System.currentTimeMillis() + " " + message;
        LOGGER.info(message);
        try {
            Files.writeString(
                    LOG_PATH,
                    line + "\n",
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (Exception ignored) {
            // 忽略日志写入失败。
        }
    }
}
