package com.dawnduskterminal.command;

import com.dawnduskterminal.client.animation.YsmPackUser;
import com.dawnduskterminal.config.DdtConfig;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings;
import com.dawnduskterminal.modules.creature.entity.SurfaceAnomalyEntity;
import com.dawnduskterminal.modules.portal.logic.PortalTeleporter;
import com.dawnduskterminal.registry.ModDimensions;
import com.dawnduskterminal.registry.ModStructures;
import com.dawnduskterminal.structure.MiningHutPlacer;
import com.dawnduskterminal.structure.MiningHutStructure;
import com.dawnduskterminal.world.ChronoLine;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.ChronoSkyLight;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public final class DdtCommands {
    private DdtCommands() {}

    /**
     * `/ddt pieces` 的公共收尾：摆完把消息发回去
     *
     * <p>{@code MiningHutPlacer} 根据消息是否以 {@code catalogue:} 开头区分成功与失败。
     * 失败消息说明结构不存在、结构类型不是 mining_hut 或目录名无效等原因。
     * 网格朝玩家面朝的方向铺：执行者不是实体（控制台、命令方块）时按南算。
     */
    private static int catalogue(
            CommandContext<CommandSourceStack> ctx,
            ServerLevel level,
            BlockPos origin,
            @Nullable ResourceLocation structure,
            @Nullable String dir) {
        Entity entity = ctx.getSource().getEntity();
        Direction facing = entity == null ? Direction.SOUTH : entity.getDirection();
        String result = MiningHutPlacer.placeCatalogue(level, origin, structure, dir, facing);
        if (!result.startsWith("catalogue:")) {
            ctx.getSource().sendFailure(Component.literal(result));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(result), false);
        return 1;
    }

    private static int switchRagdoll(CommandSourceStack source, RagdollBackend engine, RagdollSettings.Mode mode) {
        var settings = RagdollSettings.get(source.getServer());
        try {
            settings.switchTo(source.getServer(), engine, mode);
        } catch (IllegalStateException rejected) {
            source.sendFailure(Component.literal(rejected.getMessage()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Ragdoll mode: " + mode.id() + ", engine: " + engine.id()), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> ragdoll() {
        var engines = Commands.literal("engine");
        var switches = Commands.literal("switch");
        for (var engine : RagdollBackend.values()) {
            var selection = Commands.literal(engine.id())
                    .executes(ctx -> switchRagdoll(ctx.getSource(), engine, engine.defaultMode()));
            for (var mode : RagdollSettings.Mode.values()) {
                if (mode != RagdollSettings.Mode.OFF) {
                    selection.then(
                            Commands.literal(mode.id()).executes(ctx -> switchRagdoll(ctx.getSource(), engine, mode)));
                }
            }
            switches.then(selection);
            engines.then(Commands.literal(engine.id()).executes(ctx -> {
                var source = ctx.getSource();
                try {
                    RagdollSettings.get(source.getServer()).select(source.getServer(), engine);
                } catch (IllegalStateException rejected) {
                    source.sendFailure(Component.literal(rejected.getMessage()));
                    return 0;
                }
                source.sendSuccess(() -> Component.literal("Ragdoll engine: " + engine.id()), true);
                return 1;
            }));
        }
        var ragdoll = Commands.literal("ragdoll").requires(source -> source.hasPermission(2));
        var modes = Commands.literal("mode");
        for (var mode : RagdollSettings.Mode.values()) {
            var choice = Commands.literal(mode.id()).executes(ctx -> {
                var source = ctx.getSource();
                try {
                    RagdollSettings.get(source.getServer()).setMode(source.getServer(), mode);
                } catch (IllegalStateException rejected) {
                    source.sendFailure(Component.literal(rejected.getMessage()));
                    return 0;
                }
                source.sendSuccess(() -> Component.literal("Ragdoll mode: " + mode.id()), true);
                return 1;
            });
            modes.then(choice);
            if (mode == RagdollSettings.Mode.OFF) ragdoll.then(choice);
        }
        return ragdoll.then(modes)
                .then(engines)
                .then(switches)
                .then(Commands.literal("status").executes(ctx -> {
                    var source = ctx.getSource();
                    var settings = RagdollSettings.get(source.getServer());
                    String status = settings.status(source.getServer());
                    source.sendSuccess(() -> Component.literal(status), false);
                    return 1;
                }));
    }

    public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("ddt")
                        .requires(source -> source.hasPermission(2))
                        .then(ragdoll())
                        .then(Commands.literal("anomaly")
                                .then(Commands.literal("spawn").executes(ctx -> {
                                    var source = ctx.getSource();
                                    var pos = source.getPosition();
                                    if (!SurfaceAnomalyEntity.spawnAt(source.getLevel(), pos.x, pos.z, false)) {
                                        source.sendFailure(Component.translatable(
                                                "commands.dawnduskterminal.anomaly.invalid_surface"));
                                        return 0;
                                    }
                                    source.sendSuccess(
                                            () -> Component.translatable("commands.dawnduskterminal.anomaly.spawned"),
                                            false);
                                    return 1;
                                })))
                        .then(Commands.literal("line").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            ChronoLine line = ChronoLineState.serverLine();
                            double distance = line.distance(player.getX(), player.getZ());
                            double param = line.param(player.getX(), player.getZ());
                            int light = ChronoSkyLight.maxSkyLight(
                                    line, (int) Math.floor(player.getX()), (int) Math.floor(player.getZ()));
                            ctx.getSource()
                                    .sendSuccess(
                                            () -> Component.literal(String.format(
                                                    "origin=(%.0f, %.0f) normal=(%.4f, %.4f) distance=%.1f param=%.3f skyLight=%d dimension=%s",
                                                    line.originX(),
                                                    line.originZ(),
                                                    line.normalX(),
                                                    line.normalZ(),
                                                    distance,
                                                    param,
                                                    light,
                                                    player.level().dimension().location())),
                                            false);
                            return 1;
                        }))
                        .then(Commands.literal("action")
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .then(Commands.argument("key", StringArgumentType.word())
                                                .executes(ctx -> {
                                                    String key = StringArgumentType.getString(ctx, "key");
                                                    int count = 0;
                                                    for (Entity entity : EntityArgument.getEntities(ctx, "targets")) {
                                                        if (entity instanceof YsmPackUser user) {
                                                            user.playAction(key);
                                                            count++;
                                                        }
                                                    }
                                                    if (count == 0) {
                                                        ctx.getSource()
                                                                .sendFailure(Component.literal(
                                                                        "no model-pack entity in targets"));
                                                        return 0;
                                                    }
                                                    int played = count;
                                                    ctx.getSource()
                                                            .sendSuccess(
                                                                    () -> Component.literal("action " + key + " -> "
                                                                            + played + " entity(s)"),
                                                                    false);
                                                    return played;
                                                }))))
                        .then(Commands.literal("roaming")
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .then(Commands.argument("key", StringArgumentType.word())
                                                .then(Commands.argument("value", DoubleArgumentType.doubleArg())
                                                        .executes(ctx -> {
                                                            String key = StringArgumentType.getString(ctx, "key");
                                                            double value = DoubleArgumentType.getDouble(ctx, "value");
                                                            int count = 0;
                                                            for (Entity entity :
                                                                    EntityArgument.getEntities(ctx, "targets")) {
                                                                if (entity instanceof YsmPackUser user) {
                                                                    user.setRoaming(key, value);
                                                                    count++;
                                                                }
                                                            }
                                                            if (count == 0) {
                                                                ctx.getSource()
                                                                        .sendFailure(Component.literal(
                                                                                "no model-pack entity in targets"));
                                                                return 0;
                                                            }
                                                            int applied = count;
                                                            ctx.getSource()
                                                                    .sendSuccess(
                                                                            () -> Component.literal(key + "=" + value
                                                                                    + " -> " + applied + " entity(s)"),
                                                                            false);
                                                            return applied;
                                                        })))))
                        .then(Commands.literal("pack")
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .then(Commands.argument("id", StringArgumentType.string())
                                                .executes(ctx -> {
                                                    String id = StringArgumentType.getString(ctx, "id");
                                                    int count = 0;
                                                    for (Entity entity : EntityArgument.getEntities(ctx, "targets")) {
                                                        if (entity instanceof YsmPackUser user) {
                                                            user.setYsmPack(id);
                                                            count++;
                                                        }
                                                    }
                                                    if (count == 0) {
                                                        ctx.getSource()
                                                                .sendFailure(Component.literal(
                                                                        "no model-pack entity in targets"));
                                                        return 0;
                                                    }
                                                    int applied = count;
                                                    ctx.getSource()
                                                            .sendSuccess(
                                                                    () -> Component.literal(
                                                                            "pack " + (id.isEmpty() ? "(default)" : id)
                                                                                    + " -> " + applied + " entity(s)"),
                                                                    false);
                                                    return applied;
                                                }))))
                        .then(Commands.literal("mining_hut_dump").executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel();
                            BlockPos pos = BlockPos.containing(ctx.getSource().getPosition());
                            String dump = MiningHutPlacer.dump(level, pos);
                            for (String line : dump.split("\n")) {
                                ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                            }
                            return 1;
                        }))
                        .then(Commands.literal("pieces")
                                .executes(ctx -> {
                                    ServerLevel level = ctx.getSource().getLevel();
                                    BlockPos origin =
                                            BlockPos.containing(ctx.getSource().getPosition());
                                    return catalogue(ctx, level, origin, null, null);
                                })
                                .then(Commands.argument("structure", ResourceLocationArgument.id())
                                        .suggests((ctx, builder) -> {
                                            Registry<Structure> registry = ctx.getSource()
                                                    .getLevel()
                                                    .registryAccess()
                                                    .registryOrThrow(Registries.STRUCTURE);
                                            registry.entrySet().stream()
                                                    .filter(entry ->
                                                            entry.getValue().type() == ModStructures.MINING_HUT.get())
                                                    .forEach(entry -> builder.suggest(entry.getKey()
                                                            .location()
                                                            .toString()));
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> {
                                            ServerLevel level = ctx.getSource().getLevel();
                                            BlockPos origin = BlockPos.containing(
                                                    ctx.getSource().getPosition());
                                            ResourceLocation structure =
                                                    ResourceLocationArgument.getId(ctx, "structure");
                                            return catalogue(ctx, level, origin, structure, null);
                                        })
                                        .then(Commands.argument("dir", StringArgumentType.word())
                                                .suggests((ctx, builder) -> {
                                                    MiningHutStructure.PIECE_DIRS.forEach(builder::suggest);
                                                    return builder.buildFuture();
                                                })
                                                .executes(ctx -> {
                                                    ServerLevel level =
                                                            ctx.getSource().getLevel();
                                                    BlockPos origin = BlockPos.containing(
                                                            ctx.getSource().getPosition());
                                                    ResourceLocation structure =
                                                            ResourceLocationArgument.getId(ctx, "structure");
                                                    String dir = StringArgumentType.getString(ctx, "dir");
                                                    return catalogue(ctx, level, origin, structure, dir);
                                                }))))
                        .then(Commands.literal("tp")
                                .then(Commands.argument("param", DoubleArgumentType.doubleArg(-1.0D, 1.0D))
                                        .executes(ctx -> {
                                            ServerPlayer player =
                                                    ctx.getSource().getPlayerOrException();
                                            ServerLevel chrono = player.server.getLevel(ModDimensions.CHRONO);
                                            if (chrono == null) {
                                                ctx.getSource()
                                                        .sendFailure(
                                                                Component.literal("chrono dimension is not loaded"));
                                                return 0;
                                            }
                                            double target = DoubleArgumentType.getDouble(ctx, "param");
                                            ChronoLine line = ChronoLineState.serverLine();
                                            double distance = target * DdtConfig.maxDistance();
                                            double x = line.originX() + line.normalX() * distance;
                                            double z = line.originZ() + line.normalZ() * distance;
                                            Vec3 landing = PortalTeleporter.findSafeLanding(chrono, x, z, 160);
                                            player.teleportTo(
                                                    chrono,
                                                    landing.x,
                                                    landing.y,
                                                    landing.z,
                                                    player.getYRot(),
                                                    player.getXRot());
                                            int light = ChronoSkyLight.maxSkyLight(
                                                    line, (int) Math.floor(landing.x), (int) Math.floor(landing.z));
                                            ctx.getSource()
                                                    .sendSuccess(
                                                            () -> Component.literal(String.format(
                                                                    "param=%.2f landed at %.1f %.1f %.1f skyLight=%d",
                                                                    target, landing.x, landing.y, landing.z, light)),
                                                            false);
                                            return 1;
                                        }))));
    }
}
