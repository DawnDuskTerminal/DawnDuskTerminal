package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.e076.client.Experiment076Cube;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.PaletteBiomeSource;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 野生空置域中锚定于世界坐标的异常碎面。 */
final class WildVoidArtifacts {
    private static final long MAX_FRAME_NANOS = 50_000_000L;
    private static final long TIME_SEED_TICKS = 2400L;
    private static final int POSITION_STEPS_PER_BLOCK = 64;
    private static final int ANGLE_STEPS_PER_DEGREE = 10;
    private static final int VARIANT_MASK = 31;
    private static final long REGION_SALT = 0x1A15384E7DB6B4FDL;
    private static final long VISIBILITY_SALT = 0xA8D8297C9EB32B49L;
    private static final long GEOMETRY_SALT = 0xC3148178CB372F05L;
    private static final SpriteRegion FULL_ATLAS = new SpriteRegion(0.0F, 0.0F, 1.0F, 1.0F);
    private static final ResourceLocation[] SPRITES = {
        DawnDuskTerminal.id("block/canopy_stone"),
        DawnDuskTerminal.id("block/charnockite"),
        DawnDuskTerminal.id("block/ochre_block"),
        DawnDuskTerminal.id("block/greenschist"),
        DawnDuskTerminal.id("block/eclogite"),
        DawnDuskTerminal.id("block/road_sand")
    };

    private static final RenderType RENDER_TYPE = RenderType.create(
            "dawnduskterminal_wild_void_artifacts",
            DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.TRIANGLES,
            1536,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionTexColorShader))
                    .setTextureState(new RenderStateShard.TextureStateShard(FrozenBlockAtlas.ID, false, false))
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                    .createCompositeState(false));

    private final RandomSource random = RandomSource.create();
    private final RandomSource meshRandom = RandomSource.create();
    private LocalPlayer activePlayer;
    private long phaseNanos;
    private long lastFrameNanos;
    // 两帧之间任一输入事件均可置位，后续事件不得覆盖已经记录的输入。
    private boolean inputSinceFrame;
    private LoadedArea area;
    private SpriteRegion[] spriteRegions;
    private SpriteRegion[] experiment076Regions;
    private long baseGeometrySeed;
    private long geometrySeed;
    private long visibleFaces;
    private long lastTimeSeed;
    private long playbackTick;
    private Pose lastPose;
    // 姿态触发临时变体时仍保留基础网格，以便恢复原有碎面而无须重新生成。
    private List<Face> baseMesh = List.of();
    private List<Face> mesh = List.of();

    void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        ChunkPos chunk = player == null ? null : player.chunkPosition();
        if (player == null
                || client.level == null
                || !client.level.dimension().equals(DimensionRegistry.CHRONO)
                || !client.level.getChunkSource().hasChunk(chunk.x, chunk.z)
                || !client.level.getBiome(player.blockPosition()).is(PaletteBiomeSource.WILD_VOID)) {
            if (activePlayer != null) {
                activePlayer = null;
                endAppearance();
                lastFrameNanos = 0L;
            }
            inputSinceFrame = false;
            return;
        }
        if (player != activePlayer) {
            activePlayer = player;
            endAppearance();
            phaseNanos = randomMillis(150, 650);
            lastFrameNanos = 0L;
        }
    }

    void turn(CalculatePlayerTurnEvent event) {
        // 此事件发生在鼠标位移清零前，可排除平滑相机的残余转动。
        var mouse = Minecraft.getInstance().mouseHandler;
        inputSinceFrame |= activePlayer != null && (mouse.getXVelocity() != 0.0 || mouse.getYVelocity() != 0.0);
    }

    void key(InputEvent.Key event) {
        inputSinceFrame |= activePlayer != null && event.getAction() != GLFW.GLFW_RELEASE;
    }

    void mouseButton(InputEvent.MouseButton.Post event) {
        inputSinceFrame |= activePlayer != null && event.getAction() == GLFW.GLFW_PRESS;
    }

    void scroll(InputEvent.MouseScrollingEvent event) {
        inputSinceFrame |= activePlayer != null;
    }

    private boolean consumeInput(Minecraft client) {
        boolean event = inputSinceFrame;
        inputSinceFrame = false;
        if (client.isPaused() || !client.isWindowActive() || client.screen != null || client.getOverlay() != null) {
            return false;
        }
        Options options = client.options;
        return event
                || options.keyUp.isDown()
                || options.keyDown.isDown()
                || options.keyLeft.isDown()
                || options.keyRight.isDown()
                || options.keyJump.isDown()
                || options.keyAttack.isDown()
                || options.keyUse.isDown()
                || (!options.toggleCrouch().get() && options.keyShift.isDown())
                || (!options.toggleSprint().get() && options.keySprint.isDown());
    }

    void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || activePlayer == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player != activePlayer || client.level == null || activePlayer.level() != client.level) {
            return;
        }

        long now = Util.getNanos();
        long frameNanos = Math.clamp(now - lastFrameNanos, 0L, MAX_FRAME_NANOS);
        lastFrameNanos = now;
        if (consumeInput(client)) {
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            updateAppearance(client, Pose.sample(activePlayer, partialTick), frameNanos);
        }
        draw(client, event.getCamera().getPosition());
    }

    private void draw(Minecraft client, Vec3 cameraPosition) {
        if (visibleFaces == 0L) {
            return;
        }
        ClientChunkCache cache = client.level.getChunkSource();
        BufferBuilder buffer = null;
        for (int i = 0; i < mesh.size(); i++) {
            Face face = mesh.get(i);
            if ((visibleFaces & (1L << i)) == 0 || !face.isLoaded(cache)) {
                continue;
            }
            if (buffer == null) {
                buffer = Tesselator.getInstance().begin(RENDER_TYPE.mode(), RENDER_TYPE.format());
            }
            SpriteRegion region = face.playback076
                    ? experiment076Regions[
                            Experiment076Cube.textureIndex(
                                    Experiment076Cube.playbackSeed(playbackTick, face.playbackPosition), i)]
                    : null;
            face.a.emit(buffer, cameraPosition, region, face.shade);
            face.b.emit(buffer, cameraPosition, region, face.shade);
            face.c.emit(buffer, cameraPosition, region, face.shade);
        }
        if (buffer != null) {
            RENDER_TYPE.draw(buffer.buildOrThrow());
        }
    }

    private void updateAppearance(Minecraft client, Pose pose, long frameNanos) {
        long region = pose.region();
        long gameTime = client.level.getGameTime();
        long timeSeed = HashCommon.murmurHash3(Math.floorDiv(gameTime, TIME_SEED_TICKS));
        boolean eligible = (HashCommon.murmurHash3(region ^ timeSeed ^ REGION_SALT) & 7L) != 7L;
        if (area == null && !eligible) {
            return;
        }
        phaseNanos -= frameNanos;
        if (phaseNanos <= 0L) {
            if (area != null) {
                endAppearance();
                phaseNanos = randomMillis(1250, 3500);
                return;
            }
            beginAppearance(client);
        }
        if (area == null) {
            return;
        }
        // 播放取样与显隐判定共用输入时机，静止时保留上一刻的贴图。
        playbackTick = gameTime;
        if (pose.equals(lastPose) && timeSeed == lastTimeSeed) {
            return;
        }
        lastPose = pose;
        lastTimeSeed = timeSeed;
        if (!eligible) {
            visibleFaces = 0L;
            return;
        }
        visibleFaces =
                HashCommon.murmurHash3(region ^ HashCommon.murmurHash3(timeSeed ^ VISIBILITY_SALT ^ pose.octant));
        long nextBase = HashCommon.murmurHash3(timeSeed ^ GEOMETRY_SALT);
        if (baseMesh.isEmpty() || baseGeometrySeed != nextBase) {
            baseGeometrySeed = nextBase;
            baseMesh = buildMesh(area, baseGeometrySeed);
            mesh = baseMesh;
            geometrySeed = baseGeometrySeed;
        }
        long fineSeed = pose.seed(nextBase);
        long nextGeometry = (fineSeed & VARIANT_MASK) == 0 ? fineSeed : baseGeometrySeed;
        if (nextGeometry != geometrySeed) {
            geometrySeed = nextGeometry;
            mesh = geometrySeed == baseGeometrySeed ? baseMesh : buildMesh(area, geometrySeed);
        }
    }

    private void beginAppearance(Minecraft client) {
        LoadedArea loaded = LoadedArea.capture(client.level);
        if (loaded.chunks.length == 0) {
            return;
        }
        TextureAtlas atlas = client.getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS);
        FrozenBlockAtlas snapshot = FrozenBlockAtlas.capture(atlas);
        if (snapshot == null) {
            phaseNanos = randomMillis(6500, 18000);
            return;
        }
        client.getTextureManager().register(FrozenBlockAtlas.ID, snapshot);
        spriteRegions = new SpriteRegion[SPRITES.length];
        for (int i = 0; i < SPRITES.length; i++) {
            spriteRegions[i] = SpriteRegion.of(atlas.getSprite(SPRITES[i]));
        }
        experiment076Regions = new SpriteRegion[Experiment076Cube.TEXTURES.size()];
        for (int i = 0; i < experiment076Regions.length; i++) {
            experiment076Regions[i] = SpriteRegion.of(atlas.getSprite(Experiment076Cube.TEXTURES.get(i)));
        }
        area = loaded;
        phaseNanos = randomMillis(3500, 7000);
    }

    private List<Face> buildMesh(LoadedArea area, long seed) {
        meshRandom.setSeed(seed);
        int groups = 6 + meshRandom.nextInt(5);
        int spanningGroups = 3 + meshRandom.nextInt(2);
        List<Face> faces = new ArrayList<>(groups * 2);
        for (int i = 0; i < groups; i++) {
            long chunk = area.sampleChunk(meshRandom);
            // 局部碎面在同一区块段内取点，跨区块碎面的各个顶点分别取自整个加载区。
            boolean spansChunks = i < spanningGroups;
            int localY = area.minY + meshRandom.nextInt(area.height / 16) * 16;
            Vec3 a = point(chunk, spansChunks ? area.minY : localY, spansChunks ? area.height : 16);
            Vec3 b = spansChunks
                    ? point(area.sampleChunk(meshRandom), area.minY, area.height)
                    : point(chunk, localY, 16);
            Vec3 c = spansChunks
                    ? point(area.sampleChunk(meshRandom), area.minY, area.height)
                    : point(chunk, localY, 16);
            faces.add(face(a, b, c));
            if (!spansChunks && meshRandom.nextBoolean()) {
                faces.add(face(a, c, point(chunk, localY, 16)));
            }
        }
        return faces;
    }

    private Vec3 point(long chunk, int minY, int height) {
        return new Vec3(
                SectionPos.sectionToBlockCoord(ChunkPos.getX(chunk)) + meshRandom.nextDouble() * 16.0,
                minY + meshRandom.nextDouble() * height,
                SectionPos.sectionToBlockCoord(ChunkPos.getZ(chunk)) + meshRandom.nextDouble() * 16.0);
    }

    private Face face(Vec3 a, Vec3 b, Vec3 c) {
        int textureMode = meshRandom.nextInt(8);
        if (textureMode < 2) {
            boolean playback = textureMode == 1;
            SpriteRegion region =
                    playback ? FULL_ATLAS : experiment076Regions[meshRandom.nextInt(experiment076Regions.length)];
            long position = playback ? BlockPos.containing(a).asLong() : 0L;
            return new Face(
                    new Vertex(a, sample(region)),
                    new Vertex(b, sample(region)),
                    new Vertex(c, sample(region)),
                    98 + meshRandom.nextInt(75),
                    playback,
                    position);
        }
        int index = meshRandom.nextInt(spriteRegions.length);
        SpriteRegion region = spriteRegions[index];
        int mode = meshRandom.nextInt(32);
        Uv uvA;
        Uv uvB;
        Uv uvC;
        if (mode == 0) {
            SpriteRegion other =
                    spriteRegions[(index + 1 + meshRandom.nextInt(spriteRegions.length - 1)) % spriteRegions.length];
            uvA = sample(region);
            uvB = sample(other);
            uvC = new Uv(meshRandom.nextFloat(), meshRandom.nextFloat());
        } else {
            if (mode < 10) {
                region = region.strip(meshRandom);
            }
            uvA = sample(region);
            uvB = sample(region);
            uvC = sample(region);
        }
        return new Face(
                new Vertex(a, uvA), new Vertex(b, uvB), new Vertex(c, uvC), 98 + meshRandom.nextInt(75), false, 0L);
    }

    private Uv sample(SpriteRegion region) {
        return new Uv(
                Mth.lerp(0.08F + meshRandom.nextFloat() * 0.84F, region.u0, region.u1),
                Mth.lerp(0.08F + meshRandom.nextFloat() * 0.84F, region.v0, region.v1));
    }

    private long randomMillis(int minimum, int maximum) {
        return (minimum + random.nextInt(maximum - minimum + 1)) * 1_000_000L;
    }

    private void endAppearance() {
        if (area != null) {
            Minecraft.getInstance().getTextureManager().release(FrozenBlockAtlas.ID);
        }
        area = null;
        spriteRegions = null;
        experiment076Regions = null;
        lastPose = null;
        baseMesh = List.of();
        mesh = List.of();
        visibleFaces = 0L;
    }

    private record LoadedArea(long[] chunks, int minY, int height) {
        static LoadedArea capture(ClientLevel level) {
            ClientChunkCache cache = level.getChunkSource();
            var slots = cache.storage.chunks;
            LongArrayList positions = new LongArrayList(cache.getLoadedChunksCount());
            for (int i = 0; i < slots.length(); i++) {
                LevelChunk chunk = slots.get(i);
                if (chunk != null && cache.hasChunk(chunk.getPos().x, chunk.getPos().z)) {
                    positions.add(chunk.getPos().toLong());
                }
            }
            long[] chunks = positions.toLongArray();
            Arrays.sort(chunks);
            return new LoadedArea(chunks, level.getMinBuildHeight(), level.getHeight());
        }

        long sampleChunk(RandomSource random) {
            return chunks[random.nextInt(chunks.length)];
        }
    }

    private record SpriteRegion(float u0, float v0, float u1, float v1) {
        static SpriteRegion of(TextureAtlasSprite sprite) {
            return new SpriteRegion(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
        }

        SpriteRegion strip(RandomSource random) {
            float start = random.nextFloat() * 0.92F;
            float end = start + 0.025F + random.nextFloat() * 0.05F;
            return random.nextBoolean()
                    ? new SpriteRegion(Mth.lerp(start, u0, u1), v0, Mth.lerp(end, u0, u1), v1)
                    : new SpriteRegion(u0, Mth.lerp(start, v0, v1), u1, Mth.lerp(end, v0, v1));
        }
    }

    private record Uv(float u, float v) {}

    private record Face(Vertex a, Vertex b, Vertex c, int shade, boolean playback076, long playbackPosition) {
        boolean isLoaded(ClientChunkCache cache) {
            return a.isLoaded(cache) && b.isLoaded(cache) && c.isLoaded(cache);
        }
    }

    private record Vertex(Vec3 position, Uv uv) {
        boolean isLoaded(ClientChunkCache cache) {
            return cache.hasChunk(
                    SectionPos.blockToSectionCoord(position.x), SectionPos.blockToSectionCoord(position.z));
        }

        void emit(BufferBuilder buffer, Vec3 cameraPosition, @Nullable SpriteRegion region, int shade) {
            float u = region == null ? uv.u : Mth.lerp(uv.u, region.u0, region.u1);
            float v = region == null ? uv.v : Mth.lerp(uv.v, region.v0, region.v1);
            // 此阶段已应用视图旋转，顶点只需减去相机的世界坐标。
            buffer.addVertex((float) (position.x - cameraPosition.x), (float) (position.y - cameraPosition.y), (float)
                            (position.z - cameraPosition.z))
                    .setUv(u, v)
                    .setColor(shade, shade, shade, 255);
        }
    }

    private record Pose(int x, int y, int z, int yaw, int pitch, int octant) {
        static Pose sample(LocalPlayer player, float partialTick) {
            Vec3 position = player.getPosition(partialTick);
            float yaw = Mth.wrapDegrees(player.getViewYRot(partialTick));
            float pitch = player.getViewXRot(partialTick);
            Vec3 direction = Vec3.directionFromRotation(pitch, yaw);
            // 轴面归入正侧，并消除三角函数在轴面附近的舍入误差。
            int octant =
                    (direction.x < -1.0E-6 ? 1 : 0) | (direction.y < -1.0E-6 ? 2 : 0) | (direction.z < -1.0E-6 ? 4 : 0);
            return new Pose(
                    Mth.floor(position.x * POSITION_STEPS_PER_BLOCK),
                    Mth.floor(position.y * POSITION_STEPS_PER_BLOCK),
                    Mth.floor(position.z * POSITION_STEPS_PER_BLOCK),
                    Math.floorMod(Mth.floor(yaw * ANGLE_STEPS_PER_DEGREE), 360 * ANGLE_STEPS_PER_DEGREE),
                    Mth.floor(pitch * ANGLE_STEPS_PER_DEGREE),
                    octant);
        }

        long region() {
            int stepsPerSection = 16 * POSITION_STEPS_PER_BLOCK;
            return SectionPos.asLong(
                    Math.floorDiv(x, stepsPerSection),
                    Math.floorDiv(y, stepsPerSection),
                    Math.floorDiv(z, stepsPerSection));
        }

        long seed(long baseSeed) {
            long seed = HashCommon.murmurHash3(baseSeed ^ x);
            seed = HashCommon.murmurHash3(seed ^ y);
            seed = HashCommon.murmurHash3(seed ^ z);
            return HashCommon.murmurHash3(seed ^ ((long) yaw << 32) ^ pitch);
        }
    }
}
