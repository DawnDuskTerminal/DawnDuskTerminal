package com.dawnduskterminal.film;

import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.portal.block.PortalBlock;
import com.dawnduskterminal.modules.portal.logic.PortalShape;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import twilightforest.init.TFDimension;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** 拍摄服务端：选点、搭景、生成物品与开门。 */
public final class FilmServer {
    private static final Logger LOGGER = LoggerFactory.getLogger("DDTFilm");
    private static final Path LOG_PATH = FMLPaths.GAMEDIR.get().resolve("film.log");
    private static final String RING_PLANT_NAMES[] = {
        "twilightforest:clover_patch",
        "twilightforest:moss_patch",
        "minecraft:pink_petals",
        "twilightforest:mayapple",
        "twilightforest:fiddlehead",
        "minecraft:allium",
        "twilightforest:mayapple",
        "minecraft:dandelion",
        "twilightforest:fiddlehead",
        "minecraft:poppy",
        "twilightforest:clover_patch",
        "minecraft:fern"
    };
    private static final int RING_DX[] = {-2, -2, -2, -1, 0, 1, 2, 2, 2, 1, 0, -1};
    private static final int RING_DZ[] = {-1, 0, 1, 2, 2, 2, 1, 0, -1, -2, -2, -2};
    private static final String EXTRA_PLANT_NAMES[] = {
        "minecraft:oxeye_daisy",
        "twilightforest:moss_patch",
        "minecraft:poppy",
        "minecraft:azure_bluet",
        "twilightforest:fiddlehead",
        "minecraft:pink_petals",
        "minecraft:dandelion",
        "twilightforest:clover_patch",
        "minecraft:cornflower",
        "minecraft:blue_orchid",
        "twilightforest:mayapple",
        "minecraft:white_tulip",
        "minecraft:red_mushroom",
        "minecraft:brown_mushroom",
        "minecraft:allium",
        "minecraft:short_grass"
    };
    private static final int EXTRA_DX[] = {
        -4, -3, -2, -1, 0, 1, 2, 3, 4, -4, 4, -4, 4, -4, -4, 4, 4, -3, 3, -3, 3, -4, 0, 4, 0, -1, 1, -1, 1, -4, -4, 4, 4
    };
    private static final int EXTRA_DZ[] = {
        -4, -4, -4, -4, -4, -4, -4, -4, -4, -3, -3, -2, -2, -1, 1, 1, 2, -2, -2, 2, 2, 0, 4, 0, 4, 4, 4, -4, -4, 3, -3,
        3, -3
    };

    private static boolean loaded;
    private static FilmConfig config;
    private static int state;
    private static ServerPlayer player;
    private static ServerLevel level;
    private static ItemEntity item;
    private static boolean triggered;
    private static final int[][] LANTERN_POS = {{-6, 0}, {6, 0}, {0, -6}, {0, 6}};

    private FilmServer() {}

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!loaded) {
            config = FilmConfig.load();
            loaded = true;
            log("CONFIG enabled=" + config.enabled + " scene=" + config.scene + " record=" + config.record + " preview="
                    + config.preview);
        }
        if (!config.enabled) return;
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        if (state == 0) {
            initialize(server);
            return;
        }
        if (state == 1) {
            if (FilmShared.settledTicks >= config.warmupTicks) {
                long now = FilmShared.clientTick;
                FilmShared.armClientTick = now + 20;
                FilmShared.takeStartClientTick = now + 20 + 100;
                FilmShared.takeTicks = "ocean".equals(config.scene) ? config.oceanEndTicks : config.takeTicks;
                FilmShared.takeStarted = false;
                FilmShared.done = false;
                FilmShared.captureStarted = false;
                if ("pool".equals(config.scene)) spawnItem();
                state = 2;
                log("SCHEDULED clientTick=" + now + " arm=" + FilmShared.armClientTick + " start="
                        + FilmShared.takeStartClientTick + " ticks=" + FilmShared.takeTicks);
            }
            return;
        }
        if (state == 2) {
            if (FilmShared.clientTick >= FilmShared.takeStartClientTick) {
                beginTake(server);
            }
            return;
        }
        if (state == 3) {
            tickTake(server);
        }
    }

    private static void initialize(MinecraftServer server) {
        player = server.getPlayerList().getPlayers().get(0);
        boolean pool = !"ocean".equals(config.scene);
        if (pool) {
            level = server.getLevel(TFDimension.DIMENSION_KEY);
            if (level == null) {
                log("ERROR TF dimension missing");
                state = -1;
                return;
            }
        } else {
            level = server.getLevel(DimensionRegistry.CHRONO);
            if (level == null) {
                log("ERROR DDT dimension missing");
                state = -1;
                return;
            }
        }
        log("INIT scene=" + config.scene + " level=" + level.dimension().location());
        // 天气是全服共享的，必须写主世界，否则目标维度仍会在下雨。
        server.overworld().setWeatherParameters(6000000, 0, false, false);
        if (config.dayTime >= 0) server.overworld().setDayTime(config.dayTime);
        player.setGameMode(GameType.SPECTATOR);

        if (pool) {
            Site site = locatePoolSite(level, config.poolX, config.poolZ, config.poolSearchRadius);
            if (site == null) {
                log("ERROR no pool site");
                state = -1;
                return;
            }
            int g = config.poolY != Integer.MIN_VALUE ? config.poolY : site.groundY;
            log("SITE x=" + site.x + " z=" + site.z + " groundY=" + g + " range=" + site.range);
            buildPool(level, new Site(site.x, site.z, g, site.range), config);
            int cx = site.x, cz = site.z;
            FilmShared.centerX = cx + 0.5;
            FilmShared.centerZ = cz + 0.5;
            FilmShared.groundY = g;
            FilmShared.waterSurfaceY = g + 0.889;
            FilmShared.itemEndY = g + 0.89;
            FilmShared.itemStartY = FilmShared.itemEndY + config.poolFall;
            FilmShared.oceanX = 0;
            FilmShared.oceanZ = 0;
            FilmShared.oceanSurfaceY = 0;
            FilmShared.scene = "pool";
            log("POOL center=" + FilmShared.centerX + "," + FilmShared.centerZ + " groundY=" + g + " itemStartY="
                    + FilmShared.itemStartY + " itemEndY=" + FilmShared.itemEndY);
            FilmShared.epoch++;
            // 玩家只负责加载区块；放得足够远，避免原版的 12 格扫描提前检测到水格并开门。
            player.teleportTo(level, FilmShared.centerX, g + 64.0, FilmShared.centerZ, 0.0F, 0.0F);
        } else {
            int x = config.oceanX;
            int z = config.oceanZ;
            level.getChunk(x >> 4, z >> 4);
            int top = findFluidTop(level, x, z);
            if (top == Integer.MIN_VALUE) {
                log("ERROR no portal fluid at " + x + "," + z);
                state = -1;
                return;
            }
            BlockPos fluidPos = new BlockPos(x, top, z);
            FluidState fs = level.getFluidState(fluidPos);
            float h = fs.getHeight(level, fluidPos);
            FilmShared.oceanX = x + 0.5;
            FilmShared.oceanZ = z + 0.5;
            FilmShared.oceanSurfaceY = top + h;
            FilmShared.centerX = 0;
            FilmShared.centerZ = 0;
            FilmShared.groundY = top;
            FilmShared.scene = "ocean";
            log("OCEAN x=" + FilmShared.oceanX + " z=" + FilmShared.oceanZ + " topBlock=" + top + " surface="
                    + FilmShared.oceanSurfaceY + " fluid="
                    + level.getBlockState(fluidPos).getBlock());
            FilmShared.epoch++;
            player.teleportTo(level, FilmShared.oceanX, FilmShared.oceanSurfaceY + 2.0, FilmShared.oceanZ, 0.0F, 0.0F);
        }
        FilmShared.settledTicks = 0;
        FilmShared.active = true;
        state = 1;
        log("PLAYER teleported dimension=" + player.level().dimension().location() + " pos=" + player.position());
    }

    private static void beginTake(MinecraftServer server) {
        FilmShared.takeStarted = true;
        FilmShared.done = false;
        log("TAKE_START clientTick=" + FilmShared.clientTick + " nanos=" + System.nanoTime());
        if ("pool".equals(config.scene) && item == null) spawnItem();
        state = 3;
    }

    private static void spawnItem() {
        ItemStack stack = new ItemStack(Materials.ENCASED_DUST.get());
        item = new ItemEntity(level, FilmShared.centerX, FilmShared.itemStartY, FilmShared.centerZ, stack);
        item.setNoGravity(true);
        item.setDeltaMovement(0.0, 0.0, 0.0);
        item.setPickUpDelay(32767);
        item.addTag("ddtfilm_item");
        level.addFreshEntity(item);
        FilmShared.spinEntityId = item.getId();
        triggered = false;
        log("ITEM spawned id=" + item.getId() + " pos=" + item.position());
    }

    private static void tickTake(MinecraftServer server) {
        long e = FilmShared.clientTick - FilmShared.takeStartClientTick;
        if ("pool".equals(config.scene) && item != null) {
            // 物品的可视位移由客户端按解析轨迹逐 tick 控制并插值，服务端只保留触发用的实体。
            if (e >= 81 && !triggered) {
                triggered = true;
                item.setPos(FilmShared.centerX, FilmShared.itemEndY, FilmShared.centerZ);
                BlockPos pos = item.blockPosition();
                log("CONTACT e=" + e + " itemPos=" + item.position() + " block=" + pos + " state="
                        + level.getBlockState(pos).getBlock());
                PortalBlock.tryIgnite(level, pos, item);
                log("IGNITE done portalState=" + level.getBlockState(pos).getBlock()
                        + " itemRemoved=" + item.isRemoved() + " hasLily="
                        + PortalShape.find(level, pos)
                                .map(PortalShape::hasOnlyLiliesOfTheValley)
                                .orElse(false));
            }
        }
        if (e >= FilmShared.takeTicks) {
            FilmShared.done = true;
            state = 4;
            log("TAKE_DONE e=" + e + " nanos=" + System.nanoTime());
        }
    }

    /** 以起点为中心，在若干半径环上寻找近似平坦、顶面为实心方块的区域。 */
    private static Site locatePoolSite(ServerLevel level, int startX, int startZ, int radius) {
        Site best = null;
        search:
        for (int r = 0; r <= radius; r += 16) {
            for (int dx = -r; dx <= r; dx += 16) {
                for (int dz = -r; dz <= r; dz += 16) {
                    if (r > 0 && Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = startX + dx;
                    int z = startZ + dz;
                    // 先真正载入并生成这个候选点周围的区块，否则高度图读到的只是空区块的下界。
                    for (int ox = -1; ox <= 1; ox++) {
                        for (int oz = -1; oz <= 1; oz++) {
                            level.getChunk((x >> 4) + ox, (z >> 4) + oz);
                        }
                    }
                    int min = Integer.MAX_VALUE;
                    int max = Integer.MIN_VALUE;
                    boolean ok = true;
                    for (int ox = -6; ox <= 6 && ok; ox += 3) {
                        for (int oz = -6; oz <= 6; oz += 3) {
                            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + ox, z + oz);
                            BlockPos top = new BlockPos(x + ox, h - 1, z + oz);
                            BlockState state = level.getBlockState(top);
                            if (!state.getFluidState().isEmpty()
                                    || state.is(BlockTags.LEAVES)
                                    || state.is(BlockTags.LOGS)
                                    || !state.isFaceSturdy(level, top, Direction.UP)) {
                                ok = false;
                                break;
                            }
                            min = Math.min(min, h);
                            max = Math.max(max, h);
                        }
                    }
                    if (!ok) continue;
                    int range = max - min;
                    int centerH = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    Site site = new Site(x, z, centerH - 1, range);
                    if (best == null || range < best.range) best = site;
                    if (best.range <= 1) break search;
                }
            }
        }
        if (best == null) {
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, startX, startZ);
            best = new Site(startX, startZ, h - 1, 999);
        }
        return best;
    }

    private static void buildPool(ServerLevel level, Site site, FilmConfig cfg) {
        int cx = site.x, cz = site.z, g = site.groundY;
        int maxClear = Math.min(level.getMaxBuildHeight() - 1, g + 28);
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                for (int y = g + 1; y <= maxClear; y++) {
                    level.setBlock(new BlockPos(cx + dx, y, cz + dz), air, Block.UPDATE_CLIENTS);
                }
                level.setBlock(new BlockPos(cx + dx, g, cz + dz), grass, Block.UPDATE_ALL);
                for (int y = g - 1; y >= g - 6; y--) {
                    level.setBlock(new BlockPos(cx + dx, y, cz + dz), dirt, Block.UPDATE_ALL);
                }
            }
        }
        BlockState water = Blocks.WATER.defaultBlockState();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(new BlockPos(cx + dx, g, cz + dz), water, Block.UPDATE_ALL);
            }
        }
        int planted = 0;
        for (int i = 0; i < RING_DX.length; i++) {
            if (plant(level, cx + RING_DX[i], g + 1, cz + RING_DZ[i], RING_PLANT_NAMES[i])) planted++;
        }
        for (int i = 0; i < EXTRA_DX.length; i++) {
            int x = cx + EXTRA_DX[i];
            int z = cz + EXTRA_DZ[i];
            if (Math.abs(EXTRA_DX[i]) <= 2 && Math.abs(EXTRA_DZ[i]) <= 2) {
                // 2×2 角落与池边内圈留给环上植物，避免覆盖。
                if (!(Math.abs(EXTRA_DX[i]) == 2 && Math.abs(EXTRA_DZ[i]) == 2)) continue;
            }
            plant(level, x, g + 1, z, EXTRA_PLANT_NAMES[i % EXTRA_PLANT_NAMES.length]);
        }
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        for (int[] p : LANTERN_POS) {
            level.setBlock(new BlockPos(cx + p[0], g + 1, cz + p[1]), lantern, Block.UPDATE_ALL);
        }
        BlockPos seed = new BlockPos(cx, g, cz);
        log("BUILD ringPlanted=" + planted + " shape="
                + PortalShape.find(level, seed)
                        .map(s -> "water=" + s.waterBlocks().size() + " ring="
                                + s.ringBlocks().size())
                        .orElse("NONE"));
    }

    private static boolean plant(ServerLevel level, int x, int y, int z, String name) {
        var rl = net.minecraft.resources.ResourceLocation.parse(name);
        Block block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(rl);
        if (block == Blocks.AIR) {
            log("MISSING plant " + name);
            return false;
        }
        BlockState state = block.defaultBlockState();
        level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_ALL);
        return true;
    }

    private static int findFluidTop(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        int from = Math.min(level.getMaxBuildHeight() - 1, top + 8);
        for (int y = from; y >= level.getMinBuildHeight(); y--) {
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).is(UnstableLiquid.BLOCK.get())) return y;
        }
        return Integer.MIN_VALUE;
    }

    private static void log(String message) {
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
            // 输出到日志失败不影响拍摄。
        }
    }

    private record Site(int x, int z, int groundY, int range) {}
}
