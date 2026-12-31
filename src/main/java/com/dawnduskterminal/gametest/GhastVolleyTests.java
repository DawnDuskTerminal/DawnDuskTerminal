package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.content.GhastElite;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class GhastVolleyTests {
    @GameTest(template = "ddt_empty", batch = "ghast_kin")
    public static void twoReturnsRequireTheSameBallAndPair(GameTestHelper h) {
        PortalTeleporterTests.withChronoLevel(h, level -> exerciseVolleys(h, level));
        h.succeed();
    }

    private static void exerciseVolleys(GameTestHelper h, ServerLevel level) {
        var first = player(level);
        var second = player(level);
        var ghast = GhastElite.GHAST_ELITE.get().create(level);
        var other = GhastElite.GHAST_ELITE.get().create(level);
        var ball = new LargeFireball(level, ghast, new Vec3(1, 0, 0), 1);
        var spare = new LargeFireball(level, ghast, new Vec3(1, 0, 0), 1);
        var entry = level.getServer().getAdvancements().get(DawnDuskTerminal.id("ping_pong"));
        h.assertTrue(entry != null, "应当登记乒乓球进度。");
        var firstProgress = first.getAdvancements().getOrStartProgress(entry);
        var secondProgress = second.getAdvancements().getOrStartProgress(entry);

        volley(h, first, ball, ghast);
        volley(h, first, spare, ghast);
        h.assertFalse(firstProgress.isDone(), "两颗各往返一次的火球不应合并计数。");
        volley(h, first, ball, other);
        volley(h, first, ball, other);
        h.assertFalse(firstProgress.isDone(), "改向另一只恶魂后应当重新计数。");
        volley(h, second, ball, other);
        volley(h, first, ball, other);
        h.assertFalse(firstProgress.isDone() || secondProgress.isDone(), "更换反击玩家后应当重新计数。");
        volley(h, first, ball, other);
        h.assertTrue(firstProgress.isDone() && !secondProgress.isDone(), "同一颗火球的连续两次往返只计入当前玩家。");
    }

    private static void volley(GameTestHelper h, ServerPlayer player, LargeFireball shot, Mob ghast) {
        player.attack(shot);
        h.assertTrue(shot.getOwner() == player, "攻击火球的玩家应当成为这次反击的发射者。");
        var hit = new ProjectileImpactEvent(shot, new EntityHitResult(ghast));
        NeoForge.EVENT_BUS.post(hit);
        h.assertTrue(hit.isCanceled() && shot.getOwner() == ghast, "该火球应当被目标恶魂实际反射。");
    }

    private static ServerPlayer player(ServerLevel level) {
        var profile = new GameProfile(UUID.randomUUID(), "volley");
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player, cookie) {
            @Override
            public void send(Packet<?> packet) {}
        };
        return player;
    }

    private GhastVolleyTests() {}
}
