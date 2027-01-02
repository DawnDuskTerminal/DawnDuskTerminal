package com.dawnduskterminal.command;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.config.DdtConfig;
import com.dawnduskterminal.modules.creature.surface.SurfaceAnomalyEntity;
import com.dawnduskterminal.modules.portal.logic.PortalTeleporter;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.registry.StructureRegistry;
import com.dawnduskterminal.world.ChronoLine;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.ChronoSeed;
import com.dawnduskterminal.world.ChronoSkyLight;
import com.dawnduskterminal.world.structure.MiningHutPlacer;
import com.dawnduskterminal.world.structure.MiningHutStructure;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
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
import java.io.IOException;
import java.util.OptionalLong;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

public final class DdtCommands {
    private DdtCommands() {}

    /**
     * {@code /ddt pieces} 仅在实际放置至少一个构件时报告成功。
     * 网格沿执行者的朝向展开，非实体执行者默认朝南。
     */
    private static int catalogue(
            CommandContext<CommandSourceStack> ctx,
            ServerLevel level,
            BlockPos origin,
            @Nullable ResourceLocation structure,
            @Nullable String dir) {
        Entity entity = ctx.getSource().getEntity();
        Direction facing = entity == null ? Direction.SOUTH : entity.getDirection();
        MiningHutPlacer.CatalogueResult result = MiningHutPlacer.placeCatalogue(level, origin, structure, dir, facing);
        if (!result.succeeded()) {
            ctx.getSource().sendFailure(Component.literal(result.message()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(result.message()), false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> chronoSeed() {
        return Commands.literal("seed")
                .executes(DdtCommands::seedShow)
                .then(Commands.literal("set")
                        .then(Commands.argument("value", LongArgumentType.longArg())
                                .executes(ctx ->
                                        seedWrite(ctx, OptionalLong.of(LongArgumentType.getLong(ctx, "value"))))))
                .then(Commands.literal("random")
                        .executes(ctx -> seedWrite(
                                ctx, OptionalLong.of(ThreadLocalRandom.current().nextLong()))))
                .then(Commands.literal("reset").executes(ctx -> seedWrite(ctx, OptionalLong.empty())));
    }

    private static int seedShow(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel chrono = source.getServer().getLevel(DimensionRegistry.CHRONO);
        if (chrono == null) {
            source.sendFailure(Component.literal("晨昏线维度不存在或尚未加载，无法读取晨昏线种子。"));
            return 0;
        }
        try {
            String preset = seedPresetText(ChronoSeed.requested(source.getServer()));
            source.sendSuccess(
                    () -> Component.literal("当前晨昏线种子：" + chrono.getSeed() + "。下次重建预设：" + preset + "。"), false);
            return 1;
        } catch (IOException error) {
            return seedError(source, error);
        }
    }

    private static int seedWrite(CommandContext<CommandSourceStack> ctx, OptionalLong preset) {
        CommandSourceStack source = ctx.getSource();
        if (source.getServer().getLevel(DimensionRegistry.CHRONO) == null) {
            source.sendFailure(Component.literal("晨昏线维度不存在或尚未加载，无法修改晨昏线种子预设。"));
            return 0;
        }
        try {
            ChronoSeed.configure(source.getServer(), preset);
        } catch (IOException error) {
            return seedError(source, error);
        }
        source.sendSuccess(() -> Component.literal("晨昏线种子预设已更新为：" + seedPresetText(preset) + "。若尚未生成区块，重启后生效。"), false);
        source.sendSuccess(
                () -> Component.literal("若已生成区块，请在停服并备份存档后移走整个 dimensions/dawnduskterminal/chrono/ 目录，再重启以重建维度。"),
                false);
        return 1;
    }

    private static String seedPresetText(OptionalLong preset) {
        return preset.isPresent() ? Long.toString(preset.getAsLong()) : "跟随主世界";
    }

    private static int seedError(CommandSourceStack source, IOException error) {
        DawnDuskTerminal.LOGGER.warn("无法读写晨昏线种子预设。", error);
        source.sendFailure(Component.literal("无法读写晨昏线种子预设，请检查存档中的 serverconfig/dawnduskterminal-chrono-seed.txt。"));
        return 0;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> ysm() {
        return Commands.literal("ysm")
                .then(Commands.literal("pack")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("id", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            String raw = StringArgumentType.getString(ctx, "id");
                                            StringReader reader = new StringReader(raw);
                                            String id =
                                                    reader.canRead() && StringReader.isQuotedStringStart(reader.peek())
                                                            ? reader.readQuotedString()
                                                            : raw;
                                            if (reader.getCursor() > 0 && reader.canRead()
                                                    || !YsmPackUser.validPackId(id)) {
                                                ctx.getSource().sendFailure(Component.literal("模型包标识无效。"));
                                                return 0;
                                            }
                                            return request(ctx, "pack", user -> user.setYsmPack(id));
                                        }))))
                .then(Commands.literal("action")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("key", StringArgumentType.string())
                                        .executes(ctx -> {
                                            String key = StringArgumentType.getString(ctx, "key");
                                            return request(ctx, "action", user -> user.playAction(key));
                                        }))))
                .then(Commands.literal("stop")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> request(ctx, "stop", YsmPackUser::stopAction))))
                .then(Commands.literal("roaming")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("key", StringArgumentType.word())
                                        .then(Commands.argument("value", DoubleArgumentType.doubleArg())
                                                .executes(ctx -> {
                                                    String key = StringArgumentType.getString(ctx, "key");
                                                    double value = DoubleArgumentType.getDouble(ctx, "value");
                                                    return request(ctx, "roaming", user -> user.setRoaming(key, value));
                                                })))))
                .then(Commands.literal("reset")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> request(ctx, "reset", user -> user.setYsmPack("")))));
    }

    private static int request(CommandContext<CommandSourceStack> ctx, String operation, Predicate<YsmPackUser> apply)
            throws CommandSyntaxException {
        int count = 0;
        for (Entity entity : EntityArgument.getEntities(ctx, "targets")) {
            if (entity instanceof YsmPackUser user && apply.test(user)) count++;
        }
        if (count == 0) {
            ctx.getSource().sendFailure(Component.literal("没有可接受该请求的 YSM 实体，请检查目标和参数。"));
            return 0;
        }
        int requests = count;
        ctx.getSource()
                .sendSuccess(
                        () -> Component.literal("YSM " + operation + " 请求数：" + requests + "。实际效果取决于客户端模型包。"), false);
        return count;
    }

    public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("ddt")
                        .requires(source -> source.hasPermission(2))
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
                        .then(chronoSeed())
                        .then(ysm())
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
                                                            entry.getValue().type()
                                                                    == StructureRegistry.MINING_HUT.get())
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
                                            ServerLevel chrono = player.server.getLevel(DimensionRegistry.CHRONO);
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
                                            Vec3 landing = PortalTeleporter.findSafeLanding(
                                                    chrono, player, new Vec3(x, 160, z), true);
                                            if (landing == null) {
                                                ctx.getSource()
                                                        .sendFailure(Component.translatable(
                                                                "message.dawnduskterminal.portal.no_safe_exit"));
                                                return 0;
                                            }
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
