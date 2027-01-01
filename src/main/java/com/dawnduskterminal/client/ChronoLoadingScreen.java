package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import twilightforest.TwilightForestMod;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

/** 进出晨昏线时选取加载画面。目标区块就绪后，玩家可以跳过正在播放的短片。 */
final class ChronoLoadingScreen extends ReceivingLevelScreen {
    /** 复活短片的播放概率为 5% */
    private static final int FILM_CHANCE_DENOMINATOR = 20;

    private static final Component SKIP_HINT = Component.translatable("gui.dawnduskterminal.loading_film.skip");
    private static final int TILE = 32;
    private static final int WALL = 0xFF737373;
    private static final ResourceLocation MAZE_TRIM = block("decorative_mazestone");
    private static final ResourceLocation BEAM = block("encased_towerwood");
    private static final ResourceLocation[] RUNES =
            IntStream.range(0, 8).mapToObj(i -> block("castleblock_magic_" + i)).toArray(ResourceLocation[]::new);
    private static final int[] RUNE_COLORS = {0xFFE600E6, 0xFF00E6E6, 0xFFE6E600, 0xFF440075};

    @Nullable
    private static Transfer pending;

    private final Background background;
    private final BooleanSupplier worldReady;

    static void register(RegisterDimensionTransitionScreenEvent event) {
        event.registerIncomingEffect(
                DimensionRegistry.CHRONO, (ready, reason) -> new ChronoLoadingScreen(ready, reason, select(true)));
        event.registerOutgoingEffect(
                DimensionRegistry.CHRONO, (ready, reason) -> new ChronoLoadingScreen(ready, reason, select(false)));
    }

    private ChronoLoadingScreen(BooleanSupplier levelReceived, Reason reason, Background background) {
        super(
                background.film == null
                        ? levelReceived
                        : () -> levelReceived.getAsBoolean() && background.film.finished(),
                reason);
        this.background = background;
        this.worldReady = levelReceived;
    }

    static void onSkipKey(InputEvent.Key event) {
        if (event.getKey() != GLFW.GLFW_KEY_SPACE || event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft client = Minecraft.getInstance();
        if (client.screen instanceof ChronoLoadingScreen screen
                && screen.background.film != null
                && screen.worldReady.getAsBoolean()) {
            screen.onClose();
            // 原版重新捕获鼠标时会读取物理按键，避免这次跳过操作同时触发跳跃。
            if (client.screen == null && client.options.keyJump.matches(event.getKey(), event.getScanCode())) {
                client.options.keyJump.setDown(false);
            }
        }
    }

    private static Background select(boolean entering) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer source = client.player;
        boolean crossing = source != null
                && client.level != null
                && (source.level().dimension() == DimensionRegistry.CHRONO) != entering;
        if (crossing
                && source.level() != client.level
                && pending != null
                && pending.source == source
                && pending.entering == entering) {
            return pending.background;
        }
        RandomSource random = RandomSource.create();
        Theme theme = Util.getRandom(Theme.values(), random);
        Background choice = new Background(
                theme,
                random.nextLong(),
                crossing ? selectFilm(entering, source.isDeadOrDying(), random, theme) : null);
        if (crossing && source.level() == client.level) {
            // 同一换维数据包先切换世界，再等待区块。其间关闭容器也可能暂时撤下首个界面。
            Transfer transfer = new Transfer(source, entering, choice);
            pending = transfer;
            client.tell(() -> {
                if (pending == transfer) {
                    pending = null;
                }
                if (!(client.screen instanceof ChronoLoadingScreen next) || next.background != choice) {
                    choice.close();
                }
            });
        }
        return choice;
    }

    @Nullable
    private static GhastLoadingFilm selectFilm(boolean entering, boolean dead, RandomSource random, Theme theme) {
        String direction = entering ? "进入" : "离开";
        boolean requested = ChronoFilmCommand.consume();
        if (requested || (!entering && dead && random.nextInt(FILM_CHANCE_DENOMINATOR) == 0)) {
            DawnDuskTerminal.LOGGER.info("晨昏线加载画面 | {} | {}", direction, requested ? "指定播放短片" : "随机抽中短片");
            return new GhastLoadingFilm();
        }
        DawnDuskTerminal.LOGGER.info("晨昏线加载画面 | {} | 静态画面 {}", direction, theme);
        return null;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GhastLoadingFilm film = background.film;
        if (film != null && !film.failed()) {
            film.render(graphics, width, height);
            if (!film.failed()) {
                if (film.showSkipHint() && worldReady.getAsBoolean()) {
                    graphics.drawString(
                            font,
                            SKIP_HINT,
                            width - font.width(SKIP_HINT) - 6,
                            height - font.lineHeight - 5,
                            0xFFA0A0A0);
                }
                return;
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void removed() {
        super.removed();
        if (pending == null || pending.background != background) {
            background.close();
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var atlas = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        Tiles tiles = new Tiles(buffer, graphics.pose().last().pose());
        Theme theme = background.theme;
        RandomSource random = RandomSource.create(background.seed);
        int inset = theme == Theme.DARK_TOWER ? TILE + 5 : 0;
        for (int x = 0; x < width; x += TILE) {
            for (int y = inset; y < height - inset; y += TILE) {
                tiles.square(atlas.apply(Util.getRandom(theme.materials, random)), x, y, WALL);
            }
        }
        switch (theme) {
            case LABYRINTH -> {
                TextureAtlasSprite trim = atlas.apply(MAZE_TRIM);
                int bottom = height - height % 16;
                for (int x = 0; x < width; x += TILE) {
                    tiles.quad(trim, x, 8, x, 24, 0.25F, WALL);
                    tiles.quad(trim, x, bottom - 16, x, bottom, 0.25F, WALL);
                }
            }
            case STRONGHOLD -> {}
            case DARK_TOWER -> {
                TextureAtlasSprite beam = atlas.apply(BEAM);
                // 横梁正面向左错开约五分之二格，内侧的斜面与墙面网格对齐。
                for (int x = 0; x < width + TILE; x += TILE) {
                    int front = x - 13;
                    tiles.square(beam, front, 0, WALL);
                    tiles.quad(beam, front, TILE, x, inset, 0, 0xFF393939);
                    tiles.quad(beam, x, height - inset, front, height - TILE, 0, 0xFFACACAC);
                    tiles.square(beam, front, height - TILE, WALL);
                }
            }
            case FINAL_CASTLE -> {
                int color = RUNE_COLORS[random.nextInt(RUNE_COLORS.length)];
                for (int x = 0; x < width; x += TILE) {
                    tiles.square(atlas.apply(Util.getRandom(RUNES, random)), x, 16, color);
                    tiles.square(atlas.apply(Util.getRandom(RUNES, random)), x, height - 48, color);
                }
            }
        }

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
        RenderSystem.enableBlend();
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.disableBlend();
    }

    private static ResourceLocation block(String name) {
        return TwilightForestMod.prefix("block/" + name);
    }

    private record Transfer(LocalPlayer source, boolean entering, Background background) {}

    private record Background(
            Theme theme, long seed, @Nullable GhastLoadingFilm film) {
        private void close() {
            if (film != null) {
                film.close();
            }
        }
    }

    /** 重复项保留暮色森林各类墙砖的抽取权重。 */
    private enum Theme {
        LABYRINTH("mazestone_brick", "mazestone_brick", "cracked_mazestone"),
        STRONGHOLD("underbrick", "mossy_underbrick", "cracked_underbrick"),
        DARK_TOWER("towerwood", "towerwood", "mossy_towerwood", "cracked_towerwood", "cracked_towerwood_alt"),
        FINAL_CASTLE(
                "castle_brick",
                "castle_brick",
                "castle_brick",
                "castle_brick",
                "castle_brick",
                "cracked_castle_brick",
                "worn_castle_brick");

        final ResourceLocation[] materials;

        Theme(String... names) {
            materials = Arrays.stream(names).map(ChronoLoadingScreen::block).toArray(ResourceLocation[]::new);
        }
    }

    /** 所有贴图均取自方块图集，整幅背景只需一次绘制。 */
    private record Tiles(VertexConsumer buffer, Matrix4f pose) {
        void square(TextureAtlasSprite sprite, int x, int y, int color) {
            quad(sprite, x, y, x, y + TILE, 0, color);
        }

        void quad(TextureAtlasSprite sprite, int topX, int topY, int bottomX, int bottomY, float crop, int color) {
            float v0 = sprite.getV(crop);
            float v1 = sprite.getV(1 - crop);
            buffer.addVertex(pose, topX, topY, -90).setUv(sprite.getU0(), v0).setColor(color);
            buffer.addVertex(pose, bottomX, bottomY, -90)
                    .setUv(sprite.getU0(), v1)
                    .setColor(color);
            buffer.addVertex(pose, bottomX + TILE, bottomY, -90)
                    .setUv(sprite.getU1(), v1)
                    .setColor(color);
            buffer.addVertex(pose, topX + TILE, topY, -90)
                    .setUv(sprite.getU1(), v0)
                    .setColor(color);
        }
    }
}
