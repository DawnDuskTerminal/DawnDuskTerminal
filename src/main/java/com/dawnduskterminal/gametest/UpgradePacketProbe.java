package com.dawnduskterminal.gametest;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 在一次同步操作期间记录服务端向模拟玩家发出的封包。 */
final class UpgradePacketProbe {
    private UpgradePacketProbe() {}

    static List<Packet<?>> capture(ServerPlayer player, Runnable action) {
        var level = player.serverLevel();
        var original = player.connection;
        var packets = new ArrayList<Packet<?>>();
        player.connection =
                new ServerGamePacketListenerImpl(
                        level.getServer(),
                        new Connection(PacketFlow.SERVERBOUND),
                        player,
                        CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
                    @Override
                    public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
                        packets.add(packet);
                    }
                };
        // FakePlayer 默认不在 ServerLevel 发送粒子时遍历的观察者列表中。
        boolean added = !level.players().contains(player);
        if (added) level.players().add(player);
        try {
            action.run();
            return packets;
        } finally {
            if (added) level.players().remove(player);
            player.connection = original;
        }
    }
}
