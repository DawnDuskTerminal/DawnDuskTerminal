package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 一次维度切换共用一个播放实例。窗口改变大小及加载屏幕重建均沿用同一播放时钟。 */
final class GhastLoadingFilm implements AutoCloseable {
    private static final long AUDIO_DRAIN_GRACE_MS = 250L;
    private static final ResourceLocation FILM = DawnDuskTerminal.id("loading/ghast.gfl");
    private static final SoundEvent SHUTTER =
            SoundEvent.createVariableRangeEvent(DawnDuskTerminal.id("loading.ghast_shutter"));
    private static long nextTexture;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("DDT loading film").factory());
    private CompletableFuture<GhastFilmFrames> loading;
    private GhastFilmFrames clip;
    private CompletableFuture<ByteBuffer> decoding;
    private FilmTexture texture;
    private ResourceLocation textureId;
    private SoundInstance sound;
    private long startedAt = -1;
    private int scheduledFrame;
    private int displayedContent = -1;
    private int displayedFrame = -1;
    private boolean failed;
    private boolean closed;

    boolean finished() {
        if (failed) return true;
        if (startedAt < 0 || displayedContent != clip.content(clip.length() - 1)) return false;
        long duration = Math.ceilDiv(1000L * clip.length(), clip.fps);
        long pastEnd = Util.getMillis() - startedAt - duration;
        Minecraft client = Minecraft.getInstance();
        // 声道通常在片尾附近的下一个音频刻释放。失效的音频设备可能仍将其报告为活动状态。
        return pastEnd >= 0
                && (pastEnd >= AUDIO_DRAIN_GRACE_MS
                        || client.options.getSoundSourceVolume(sound.getSource()) == 0
                        || !client.getSoundManager().isActive(sound));
    }

    boolean failed() {
        return failed;
    }

    boolean showSkipHint() {
        // 开场黑帧与作为加载图的卷帘末帧均保留原画面。
        return displayedFrame >= 0
                && displayedContent != clip.content(0)
                && displayedContent != clip.content(clip.length() - 1);
    }

    void render(GuiGraphics graphics, int width, int height) {
        graphics.fill(0, 0, width, height, 0xff000000);
        if (closed || failed) return;
        Minecraft client = Minecraft.getInstance();
        try {
            if (loading == null) {
                ResourceManager resources = client.getResourceManager();
                loading = CompletableFuture.supplyAsync(
                        () -> {
                            try (var input = resources.open(FILM)) {
                                return GhastFilmFrames.read(input);
                            } catch (IOException e) {
                                throw new CompletionException(e);
                            }
                        },
                        worker);
            }
            if (!loading.isDone()) return;
            if (clip == null) {
                clip = loading.join();
                startedAt = Util.getMillis();
                // 音轨保留从第零帧起的静音，使卷帘声音不依赖主线程在哪个渲染帧跨过音效起点。
                sound = SimpleSoundInstance.forUI(SHUTTER, 1.0F, 1.0F);
                client.getSoundManager().play(sound);
            }
            int frame = (int) Math.min(elapsedFrames(), clip.length() - 1);
            if (decoding != null && scheduledFrame <= frame && decoding.isDone()) {
                ByteBuffer pixels = decoding.join();
                if (texture == null) {
                    texture = new FilmTexture(clip.width, clip.height);
                    textureId = DawnDuskTerminal.id("dynamic/ghast_loading_" + nextTexture++);
                    client.getTextureManager().register(textureId, texture);
                }
                texture.upload(pixels, clip.width, clip.height);
                displayedFrame = scheduledFrame;
                displayedContent = clip.content(scheduledFrame);
                decoding = null;
            }
            if (decoding == null) {
                int next = displayedContent == clip.content(frame) ? Math.min(frame + 1, clip.length() - 1) : frame;
                if (clip.content(next) != displayedContent) {
                    int content = clip.content(next);
                    scheduledFrame = next;
                    decoding = CompletableFuture.supplyAsync(
                            () -> {
                                try {
                                    return clip.decode(content);
                                } catch (IOException e) {
                                    throw new CompletionException(e);
                                }
                            },
                            worker);
                }
            }
            if (texture != null) {
                if (displayedContent == clip.content(frame)) displayedFrame = frame;
                draw(graphics, width, height);
            }
        } catch (CompletionException | IllegalStateException error) {
            failed = true;
            DawnDuskTerminal.LOGGER.warn("Could not play dimension loading film", error);
            close();
        }
    }

    private void draw(GuiGraphics graphics, int width, int height) {
        int naturalWidth = Math.round((float) height * clip.width / clip.height);
        if (naturalWidth >= width) {
            drawStrip(graphics, (width - naturalWidth) / 2, naturalWidth, height, 0, clip.width);
            return;
        }
        // 超宽窗口只横向延展两端的墙面。上下横梁完整，中央角色和回纹保持原有比例。
        int left = clip.width / 4;
        int right = clip.width - left;
        int middleWidth = Math.round((float) height * (right - left) / clip.height);
        int middleX = (width - middleWidth) / 2;
        drawStrip(graphics, 0, middleX, height, 0, left);
        drawStrip(graphics, middleX, middleWidth, height, left, right - left);
        drawStrip(graphics, middleX + middleWidth, width - middleX - middleWidth, height, right, left);
    }

    private void drawStrip(GuiGraphics graphics, int x, int width, int height, int sourceX, int sourceWidth) {
        graphics.blit(textureId, x, 0, width, height, sourceX, 0, sourceWidth, clip.height, clip.width, clip.height);
    }

    private long elapsedFrames() {
        return (Util.getMillis() - startedAt) * clip.fps / 1000L;
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        worker.shutdown();
        Minecraft client = Minecraft.getInstance();
        if (sound != null) client.getSoundManager().stop(sound);
        if (textureId != null) client.getTextureManager().release(textureId);
        // 解码期间不得释放原生缓冲。最后一个任务退出后即释放，不等待主线程。
        if (decoding != null) decoding.whenComplete((ignored, error) -> clip.close());
        else if (clip != null) clip.close();
    }

    private static final class FilmTexture extends AbstractTexture {
        FilmTexture(int w, int h) {
            TextureUtil.prepareImage(getId(), w, h);
            setFilter(true, false);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        }

        @Override
        public void load(ResourceManager resources) {}

        void upload(ByteBuffer pixels, int w, int h) {
            bind();
            GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        }
    }
}
