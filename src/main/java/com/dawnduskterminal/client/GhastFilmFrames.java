package com.dawnduskterminal.client;

import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** 加载短片的关键帧及变化区域。所有解码操作在同一个后台任务序列中执行。 */
final class GhastFilmFrames implements AutoCloseable {
    private static final int TILE = 32;
    private static final int ATLAS_COLUMNS = 16;
    private static final int MAX_BYTES = 24 * 1024 * 1024;

    final int width;
    final int height;
    final int fps;
    private final Frame[] frames;
    private final int largestPacket;
    private ByteBuffer input;
    private ByteBuffer canvas;
    private ByteBuffer poster;
    private int current = -1;

    private GhastFilmFrames(int width, int height, int fps, Frame[] frames, int largestPacket) {
        this.width = width;
        this.height = height;
        this.fps = fps;
        this.frames = frames;
        this.largestPacket = largestPacket;
    }

    static GhastFilmFrames read(InputStream source) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(source));
        if (in.readInt() != 0x47464C31) throw new IOException("Invalid GFL1 header");
        int width = in.readUnsignedShort();
        int height = in.readUnsignedShort();
        int fps = in.readUnsignedShort();
        int count = in.readUnsignedShort();
        int cue = in.readUnsignedShort();
        if (width < 1
                || width > 1920
                || height < 1
                || height > 1080
                || fps < 1
                || fps > 60
                || count < 1
                || count > 600
                || cue >= count) throw new IOException("Invalid film dimensions or timing");
        int blockCount = Math.ceilDiv(width, TILE) * Math.ceilDiv(height, TILE);
        Frame[] frames = new Frame[count];
        int largest = 0;
        int total = 0;
        for (int i = 0; i < count; i++) {
            int reference = in.readShort();
            int offset = in.readShort();
            int blockFlags = in.readUnsignedShort();
            int blocks = blockFlags & 0x7fff;
            boolean residual = (blockFlags & 0x8000) != 0;
            int length = in.readInt();
            if (reference < -1
                    || (reference >= i && reference != count - 1)
                    || (i == count - 1 && reference != -1)
                    || offset < -height
                    || offset > 0
                    || (offset != 0 && reference != count - 1)
                    || blocks > blockCount
                    || (reference < 0 && blocks != 0)
                    || length < 0
                    || length > 8 * 1024 * 1024
                    || (length == 0) != (reference >= 0 && blocks == 0)) {
                throw new IOException("Invalid film packet " + i);
            }
            total += length + 2 * blocks;
            if (total > MAX_BYTES) throw new IOException("Film exceeds size limit");
            int[] tiles = new int[blocks];
            for (int j = 0; j < blocks; j++) {
                tiles[j] = in.readUnsignedShort();
                if (tiles[j] >= blockCount || (j > 0 && tiles[j] <= tiles[j - 1])) {
                    throw new IOException("Invalid film tile");
                }
            }
            byte[] jpeg = new byte[length];
            in.readFully(jpeg);
            int chain = reference < 0 ? 0 : reference == count - 1 ? 1 : frames[reference].chain + 1;
            if (chain > 16) throw new IOException("Film keyframes are too far apart");
            frames[i] = new Frame(reference, offset, tiles, jpeg, chain, residual);
            largest = Math.max(largest, length);
        }
        if (in.read() != -1) throw new IOException("Trailing film data");
        return new GhastFilmFrames(width, height, fps, frames, largest);
    }

    int length() {
        return frames.length;
    }

    int content(int index) {
        Frame packet = frames[index];
        while (packet.reference >= 0 && packet.offset == 0 && packet.tiles.length == 0) {
            index = packet.reference;
            packet = frames[index];
        }
        return index;
    }

    ByteBuffer decode(int frame) throws IOException {
        if (canvas == null) {
            canvas = MemoryUtil.memAlloc(width * height * 4);
            input = MemoryUtil.memAlloc(largestPacket);
        }
        if (current == frame) return canvas;
        Frame packet = frames[frame];
        if (packet.reference < 0) {
            ByteBuffer decoded = decodeJpeg(packet.jpeg, width, height);
            try {
                MemoryUtil.memCopy(decoded, canvas);
            } finally {
                STBImage.stbi_image_free(decoded);
            }
        } else {
            if (packet.reference == frames.length - 1) {
                if (poster == null) poster = decodeJpeg(frames[packet.reference].jpeg, width, height);
                int hidden = -packet.offset * width * 4;
                int visible = canvas.capacity() - hidden;
                MemoryUtil.memCopy(MemoryUtil.memAddress(poster) + hidden, MemoryUtil.memAddress(canvas), visible);
                MemoryUtil.memSet(MemoryUtil.memAddress(canvas) + visible, 0, hidden);
            } else {
                decode(content(packet.reference));
            }
            if (packet.tiles.length > 0) applyTiles(packet);
        }
        current = frame;
        return canvas;
    }

    private void applyTiles(Frame packet) throws IOException {
        int columns = Math.min(ATLAS_COLUMNS, packet.tiles.length);
        int atlasWidth = columns * TILE;
        int atlasHeight = Math.ceilDiv(packet.tiles.length, columns) * TILE;
        ByteBuffer atlas = decodeJpeg(packet.jpeg, atlasWidth, atlasHeight);
        try {
            int across = Math.ceilDiv(width, TILE);
            for (int i = 0; i < packet.tiles.length; i++) {
                int x = packet.tiles[i] % across * TILE;
                int y = packet.tiles[i] / across * TILE;
                int from = ((i / columns * TILE) * atlasWidth + i % columns * TILE) * 4;
                int to = (y * width + x) * 4;
                int bytes = Math.min(TILE, width - x) * 4;
                for (int row = 0; row < Math.min(TILE, height - y); row++) {
                    if (packet.residual) {
                        for (int at = 0; at < bytes; at += 4) {
                            for (int channel = 0; channel < 3; channel++) {
                                int delta = (atlas.get(from + at + channel) & 255) - 128;
                                int value = (canvas.get(to + at + channel) & 255) + 2 * delta;
                                canvas.put(to + at + channel, (byte) Math.clamp(value, 0, 255));
                            }
                            canvas.put(to + at + 3, (byte) 255);
                        }
                    } else {
                        MemoryUtil.memCopy(
                                MemoryUtil.memAddress(atlas) + from, MemoryUtil.memAddress(canvas) + to, bytes);
                    }
                    from += atlasWidth * 4;
                    to += width * 4;
                }
            }
        } finally {
            STBImage.stbi_image_free(atlas);
        }
    }

    private ByteBuffer decodeJpeg(byte[] jpeg, int w, int h) throws IOException {
        input.clear().put(jpeg).flip();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var x = stack.mallocInt(1);
            var y = stack.mallocInt(1);
            var channels = stack.mallocInt(1);
            if (!STBImage.stbi_info_from_memory(input, x, y, channels) || x.get(0) != w || y.get(0) != h) {
                throw new IOException("Unexpected JPEG dimensions");
            }
            ByteBuffer decoded = STBImage.stbi_load_from_memory(input, x, y, channels, 4);
            if (decoded == null) throw new IOException("JPEG decode failed: " + STBImage.stbi_failure_reason());
            return decoded;
        }
    }

    @Override
    public void close() {
        if (poster != null) STBImage.stbi_image_free(poster);
        MemoryUtil.memFree(canvas);
        MemoryUtil.memFree(input);
        poster = canvas = input = null;
        current = -1;
    }

    private record Frame(int reference, int offset, int[] tiles, byte[] jpeg, int chain, boolean residual) {}
}
