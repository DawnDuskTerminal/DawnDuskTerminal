package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.command.DdtCommands;
import com.dawnduskterminal.command.RagdollCorpseCommands;
import com.dawnduskterminal.mixin.ragdoll.RagdollServerInputMixin;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.network.DeathMotionPayload;
import com.mojang.brigadier.CommandDispatcher;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

public final class RagdollSettingsTest {
    public static void main(String[] args) throws Exception {
        var settings = new RagdollSettings(false);
        check(settings.mode() == Mode.CLIENT && !settings.isDirty(), "default");
        check(new RagdollSettings(true).mode() == Mode.SERVER, "development default");
        settings.setMode(Mode.CLIENT);
        check(settings.isDirty(), "explicit default must persist");
        for (Mode mode : Mode.values()) {
            settings.setMode(mode);
            var captured =
                    new DeathMotionPayload(42, UUID.randomUUID(), Vec3.ZERO, new Vec3(1, 2, 3), settings.route(true));
            check(settings.route(false) == (mode == Mode.SERVER ? Mode.CLIENT : mode), "fallback " + mode);
            CompoundTag tag = settings.save(new CompoundTag(), null);
            settings.setMode(Mode.OFF);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
            try {
                DeathMotionPayload.CODEC.encode(buffer, captured);
                var received = DeathMotionPayload.CODEC.decode(buffer);
                check(
                        received.equals(captured) && received.mode() == mode && settings.route(true) == Mode.OFF,
                        "switch " + mode);
            } finally {
                buffer.release();
            }
            check(RagdollSettings.load(tag).mode() == mode, "reload " + mode);
        }
        check(RagdollSettings.load(new CompoundTag()).mode() == Mode.CLIENT, "missing mode");
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var event = new RegisterCommandsEvent(dispatcher, Commands.CommandSelection.ALL, null);
        DdtCommands.register(event);
        RagdollCorpseCommands.register(event);
        var root = dispatcher.getRoot().getChild("ddt");
        var ragdoll = root.getChild("ragdoll");
        check(root.getChild("corpse") != null, "corpse command");
        check(ragdoll.getChild("status").getCommand() != null, "status");
        for (Mode mode : Mode.values()) {
            check(ragdoll.getChild("mode").getChild(mode.id()).getCommand() != null, mode.id());
        }
        for (int level : new int[] {1, 2}) {
            var source = new CommandSourceStack(
                    CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null, level, "test", Component.empty(), null, null);
            check((root.canUse(source) && ragdoll.canUse(source)) == (level >= 2), "permission " + level);
        }
        checkBindPoseRate();
        checkServerInputThread();
    }

    private static void checkBindPoseRate() {
        check(
                RangerRagdollPose.localRate(RangerRagdollPose.BIND, Segment.BODY) == 0,
                "bind pose must not query ranger skeleton for the ghast body");
        check(
                RangerRagdollPose.localRate(RangerRagdollPose.BIND, Segment.LEFT_TENTACLE_1) == 0,
                "bind pose must not query ranger skeleton for ghast tentacles");
    }

    private static void checkServerInputThread() throws Exception {
        var method = RagdollServerInputMixin.class.getDeclaredMethod(
                "ddt$recordRagdollInput", ServerboundPlayerInputPacket.class, CallbackInfo.class);
        Inject inject = method.getAnnotation(Inject.class);
        check(
                inject != null && inject.at().length == 1 && "TAIL".equals(inject.at()[0].value()),
                "server input must be recorded after main-thread scheduling");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
