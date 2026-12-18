package com.dawnduskterminal.modules.creature.entity;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.CompressionEncoder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** 此类只编入隔离副本。每条连接的计数与分界均在该连接的事件循环中执行。 */
final class SyncMeter {
    static final Map<Integer, UUID> ids = new ConcurrentHashMap<>();
    static final List<SyncMeter> meters = new ArrayList<>();
    static boolean started;
    static int expected = 1, warm;
    static PrintWriter tracking, received;
    final ServerPlayer player;
    final Channel channel;
    final PrintWriter poses;
    final List<Window> windows = new ArrayList<>();
    Window current = new Window();
    int watched;

    static final class Window {
        long begin, end, bytes, net;
        int writes, ok, failed, pending, other, chunks, frames;
    }
    static PrintWriter open(String name, String header) throws IOException {
        var out = new PrintWriter(Files.newBufferedWriter(Path.of(name), StandardOpenOption.CREATE_NEW), true);
        out.println(header);
        return out;
    }
    static void decoded(int id, long time, CompoundTag value) {
        try {
            if (received == null) received = open("received.csv", "gameTime,id,source,hash");
            received.println(time+","+id+","+value.getUUID("source")+","+value.hashCode());
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    SyncMeter(ServerPlayer p) throws Exception {
        player = p;
        channel = p.connection.getConnection().channel();
        if (!((InetSocketAddress)channel.remoteAddress()).getAddress().isLoopbackAddress()
                || !((InetSocketAddress)channel.localAddress()).getAddress().isLoopbackAddress()
                || ((InetSocketAddress)channel.localAddress()).getPort()!=25586) throw new IOException("连接并非本轮回环连接。");
        poses = open(p.getScoreboardName()+"-poses.csv", "window,id,source,hash,bytes");
        channel.eventLoop().submit(() -> {
            var pipe = channel.pipeline();
            pipe.addFirst("framed", new ChannelOutboundHandlerAdapter() {
                @Override public void write(ChannelHandlerContext c, Object msg, ChannelPromise promise) {
                    Window w = current;
                    if (msg instanceof ByteBuf b) {
                        int size = b.readableBytes();
                        w.writes++; w.pending++;
                        promise = promise.unvoid();
                        promise.addListener(f -> {
                            w.pending--;
                            if (f.isSuccess()) { w.bytes += size; w.ok++; }
                            else w.failed++;
                        });
                    } else w.other++;
                    c.write(msg,promise);
                }
            });
            pipe.addAfter("encoder", "metadata", new ChannelOutboundHandlerAdapter() {
                @Override public void write(ChannelHandlerContext c, Object msg, ChannelPromise promise) {
                    if (msg instanceof ClientboundLevelChunkWithLightPacket) current.chunks++;
                    if (msg instanceof ClientboundSetEntityDataPacket packet && ids.containsKey(packet.id())) {
                        for (var item : packet.packedItems()) if (item.id()==RagdollCorpseEntity.POSE.id()) {
                            var tag = (CompoundTag)item.value();
                            UUID source = tag.getUUID("source");
                            if (!source.equals(ids.get(packet.id()))) throw new IllegalStateException("姿态来源不符。");
                            var buf = Unpooled.buffer();
                            try {
                                ByteBufCodecs.TRUSTED_COMPOUND_TAG.encode(buf,tag);
                                current.net += buf.readableBytes(); current.frames++;
                                poses.println(windows.size()+","+packet.id()+","+source+","+tag.hashCode()+","+buf.readableBytes());
                            } finally { buf.release(); }
                        }
                    }
                    c.write(msg,promise);
                }
            });
            int last = -1;
            for (String key : List.of("framed","prepender","compress","encoder","metadata","unbundler")) {
                int index = pipe.names().indexOf(key);
                if (index<=last) throw new IllegalStateException(pipe.toString());
                last = index;
            }
            int threshold = ((CompressionEncoder)pipe.get("compress")).getThreshold();
            Files.writeString(Path.of("pipeline.txt"),player.getScoreboardName()+" "+channel+" threshold="+threshold+" "+pipe+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            return true;
        }).get();
    }
    static boolean ready(ServerLevel level) throws Exception {
        if (tracking==null) tracking = open("tracking.csv","scene,age,player,x,y,z,spectator,mask");
        var list = level.players().stream().sorted(Comparator.comparing(ServerPlayer::getScoreboardName)).toList();
        if (list.size()>expected || list.size()<meters.size()) throw new IOException("实际人数异常。");
        if (list.size()<expected) return false;
        if (meters.size()<expected) {
            var p = list.get(expected-1);
            if (!p.getScoreboardName().equals("RagdollTester"+expected)) throw new IOException("玩家名称不符。");
            p.setGameMode(GameType.SPECTATOR);
            p.connection.teleport(0.5,112,0.5,180,90);
            meters.add(new SyncMeter(p));
        }
        for (int i=1;i<=expected;i++) {
            var file = Path.of("../client"+i+"/ready");
            if (!Files.exists(file) || !Files.readString(file).equals(list.get(i-1).getScoreboardName())) return false;
        }
        started = ++warm >= 60;
        return started;
    }
    static void watch(ServerLevel level, RagdollCorpseEntity entity, UUID source) {
        var watchers = level.getChunkSource().chunkMap.getPlayersWatching(entity);
        for (var meter : meters) if (watchers.contains(meter.player)) meter.watched |= 1 << ServerLoad.sources.indexOf(source);
    }
    static void mark(ServerLevel level, int tick) throws Exception {
        if (level.getServer().getPlayerCount()!=expected || meters.size()!=expected) throw new IOException("采样期间人数变更。");
        String label = ServerLoad.name+","+ServerLoad.age;
        for (var m : meters) {
            var p = m.player;
            if (!p.isSpectator() || !m.channel.isActive() || !level.players().contains(p) || p.distanceToSqr(.5,112,.5)>1e-6)
                throw new IOException("旁观状态、连接或位置变更。"+p.position());
            tracking.println(label+","+p.getScoreboardName()+","+p.getX()+","+p.getY()+","+p.getZ()+","+p.isSpectator()+","+m.watched);
            m.watched = 0;
            m.channel.eventLoop().execute(() -> {
                currentEnd(m,label,tick);
            });
        }
    }
    final List<String> labels = new ArrayList<>();
    static void currentEnd(SyncMeter m, String label, int tick) {
        long now = System.nanoTime();
        m.current.end = now;
        m.windows.add(m.current);
        m.labels.add(label+","+tick);
        m.current = new Window();
        m.current.begin = now;
    }
    static void finish() throws Exception {
        if (tracking.checkError()) throw new IOException("跟踪记录不完整。");
        for (var m : meters) m.channel.eventLoop().submit(() -> {
            if (m.poses.checkError()) throw new IOException("姿态记录不完整。");
            try (var out = open(m.player.getScoreboardName()+"-wire.csv", "window,scene,age,tick,beginNs,endNs,bytes,writes,ok,failed,pending,other,chunks,frames,poseBytes")) {
                for (int i=0;i<m.windows.size();i++) {
                    var w = m.windows.get(i);
                    out.println(i+","+m.labels.get(i)+","+w.begin+","+w.end+","+w.bytes+","+w.writes+","+w.ok+","+w.failed+","+w.pending+","+w.other+","+w.chunks+","+w.frames+","+w.net);
                }
                if (out.checkError()) throw new IOException("连接记录不完整。");
            }
            return true;
        }).get();
    }
}
