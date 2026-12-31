package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.experiment.content.Experiment032;
import com.dawnduskterminal.modules.experiment.content.Experiment033;
import com.dawnduskterminal.modules.experiment.e052.content.Experiment052;
import com.dawnduskterminal.modules.experiment.entity.CarminiteBallEntity;
import com.dawnduskterminal.modules.experiment.entity.CarminiteFieldEntity;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ExperimentPvpTests {
    @GameTest(template = "ddt_empty")
    public static void spearAndCarminiteRespectPlayerProtection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        boolean previous = server.isPvpAllowed();
        PlayerTeam team = new Scoreboard().addPlayerTeam("experiment");
        Vec3 origin = helper.absolutePos(new BlockPos(7, 3, 7)).getCenter();
        List<ServerPlayer> players = new ArrayList<>();
        try {
            ServerPlayer target = player(level, team, origin.add(0, 0, 2));
            join(level, players, target);
            ServerPlayer caster = player(level, team, origin);
            // 三组断言在同一服务端刻内完成，退出时恢复原有设置。
            team.setAllowFriendlyFire(true);
            server.setPvpAllowed(false);
            // 施法者尚未加入世界，因此重载后的射弹只能取得其 UUID。
            var original = new CarminiteBallEntity(level, caster, null);
            var reflected = new CarminiteBallEntity(Experiment052.CARMINITE_BALL.get(), level);
            reflected.load(original.saveWithoutId(new CompoundTag()));
            helper.assertTrue(reflected.getOwner() == null, "Caster must be offline");
            reflected.setDeltaMovement(0, 0, -3);
            boolean deflected = reflected.deflect(ProjectileDeflection.REVERSE, target, reflected.getOwner(), false);
            helper.assertTrue(deflected, "Expected offline projectile deflection");
            checkBall(helper, caster, target, reflected, false);
            join(level, players, caster);
            checkWeapons(helper, caster, target, false);
            helper.assertTrue(caster.getHealth() == 12, "Disabling PvP must not prevent field self-damage");
            server.setPvpAllowed(true);
            team.setAllowFriendlyFire(false);
            checkWeapons(helper, caster, target, false);
            team.setAllowFriendlyFire(true);
            checkWeapons(helper, caster, target, true);
        } finally {
            server.setPvpAllowed(previous);
            players.forEach(player -> level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED));
        }
        helper.succeed();
    }

    private static ServerPlayer player(ServerLevel level, PlayerTeam team, Vec3 position) {
        UUID id = UUID.randomUUID();
        var profile = new GameProfile(id, id.toString().substring(0, 12));
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation()) {
            @Override
            public PlayerTeam getTeam() {
                return team;
            }
        };
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player, cookie) {
            @Override
            public void send(Packet<?> packet) {}
        };
        player.moveTo(position.x, position.y, position.z, 0, 0);
        return player;
    }

    private static void join(ServerLevel level, List<ServerPlayer> players, ServerPlayer player) {
        players.add(player);
        level.addNewPlayer(player);
        player.setGameMode(GameType.SURVIVAL);
        // 新玩家的出生保护独立于受伤后的无敌时间。
        for (int i = 0; i < 60; i++) {
            player.tick();
        }
    }

    private static void checkWeapons(GameTestHelper helper, ServerPlayer caster, ServerPlayer target, boolean allowed) {
        ServerLevel level = helper.getLevel();
        for (var spear : List.of(Experiment032.ITEM.get(), Experiment033.ITEM.get())) {
            ItemStack stack = new ItemStack(spear);
            caster.setItemInHand(InteractionHand.MAIN_HAND, stack);
            spear.use(level, caster, InteractionHand.MAIN_HAND);
            spear.onUseTick(level, caster, stack, spear.getUseDuration(stack, caster) - 10);
            caster.stopUsingItem();
            helper.assertTrue(target.getHealth() == (allowed ? 19 : 20), "Unexpected spear damage");
            helper.assertTrue(stack.getDamageValue() == (allowed ? 1 : 0), "Unexpected spear wear");
            if (allowed) {
                helper.assertTrue(target.getLastDamageSource().is(DamageTypes.SWEET_BERRY_BUSH), "Wrong spear damage");
            }
            target.setHealth(20);
            target.invulnerableTime = 0;
        }

        var ball = new CarminiteBallEntity(level, caster, null);
        ball.setDeltaMovement(0, 0, 1.5);
        checkBall(helper, caster, target, ball, allowed);
        target.setHealth(20);
        target.invulnerableTime = 0;
        var saved = spawnField(helper, caster, target);
        var restored = new CarminiteFieldEntity(Experiment052.CARMINITE_FIELD.get(), level);
        restored.load(saved);
        restored.tick();
        helper.assertTrue((target.getHealth() < 20) == allowed, "Unexpected field damage");
        helper.assertTrue(target.isOnFire() == allowed, "Unexpected field ignition");
        helper.assertTrue(target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) == allowed, "Unexpected field slowdown");
        if (allowed) {
            checkSource(helper, target, restored, caster);
        }
    }

    private static void checkBall(
            GameTestHelper helper,
            ServerPlayer caster,
            ServerPlayer target,
            CarminiteBallEntity ball,
            boolean allowed) {
        ServerLevel level = helper.getLevel();
        var bounds = target.getBoundingBox().inflate(3);
        var existing = level.getEntitiesOfClass(CarminiteFieldEntity.class, bounds);
        try {
            ball.setPos(caster.position().add(0, 1, 0.5));
            helper.assertTrue(level.addFreshEntity(ball), "Failed to spawn ball");
            ball.tick();
            var fields = level.getEntitiesOfClass(CarminiteFieldEntity.class, bounds, f -> !existing.contains(f));
            helper.assertTrue((target.getHealth() < 20) == allowed, "Unexpected direct hit");
            helper.assertTrue(ball.isRemoved() == allowed, "Unexpected ball removal");
            helper.assertTrue(fields.size() == (allowed ? 1 : 0), "Unexpected detonation");
            if (allowed) {
                checkSource(helper, target, ball, caster);
                var saved = fields.getFirst().saveWithoutId(new CompoundTag());
                helper.assertTrue(saved.getUUID("Owner").equals(caster.getUUID()), "Wrong impact field owner");
                helper.assertTrue(saved.getBoolean("PlayerOwned"), "Impact field lost player ownership");
            }
        } finally {
            ball.discard();
            level.getEntitiesOfClass(CarminiteFieldEntity.class, bounds, field -> !existing.contains(field))
                    .forEach(Entity::discard);
        }
    }

    private static CompoundTag spawnField(GameTestHelper helper, ServerPlayer caster, ServerPlayer target) {
        ServerLevel level = helper.getLevel();
        var bounds = target.getBoundingBox().inflate(3);
        var existing = level.getEntitiesOfClass(CarminiteFieldEntity.class, bounds);
        try {
            CarminiteFieldEntity.spawn(level, target.getX(), target.getY(), target.getZ(), caster, 0, 1, 1);
            var fields = level.getEntitiesOfClass(CarminiteFieldEntity.class, bounds, f -> !existing.contains(f));
            helper.assertTrue(fields.size() == 1, "Expected one test field");
            return fields.getFirst().saveWithoutId(new CompoundTag());
        } finally {
            level.getEntitiesOfClass(CarminiteFieldEntity.class, bounds, field -> !existing.contains(field))
                    .forEach(Entity::discard);
        }
    }

    private static void checkSource(GameTestHelper helper, ServerPlayer target, Entity direct, ServerPlayer caster) {
        var source = target.getLastDamageSource();
        helper.assertTrue(source.getDirectEntity() == direct, "Wrong direct damage entity");
        helper.assertTrue(source.getEntity() == caster, "Wrong caster");
    }
}
