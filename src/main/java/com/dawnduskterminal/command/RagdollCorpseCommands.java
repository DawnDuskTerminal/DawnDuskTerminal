package com.dawnduskterminal.command;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.Strings;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld.SpawnOutcome;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.network.RagdollClients;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import twilightforest.init.TFItems;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 开发原型专用的 {@code /ddt corpse ...} 指令。
 *
 * <p>直接把尸体投进已有的服务端刚体世界，不生成或击杀真实生物，也不产生掉落。
 * 每刻最多处理一具投放，64 具不会在同一刻集中创建；{@code clear} 会同时取消尚未处理的队列。
 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class RagdollCorpseCommands {
    private static final int MAX_PENDING = 256;
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
    private static final double HUMANOID_SPACING = 1.5;
    private static final Map<ServerLevel, Deque<SpawnRequest>> QUEUES = new IdentityHashMap<>();

    private RagdollCorpseCommands() {}

    public static void requireCompatible(MinecraftServer server, RagdollBackend backend, RagdollSettings.Mode mode) {
        for (var queue : QUEUES.values()) {
            for (var request : queue) {
                if (request.level.getServer() == server && !request.decision.matches(backend, mode)) {
                    throw new IllegalStateException("queued server corpses require mutual collision");
                }
            }
        }
    }

    private static final class SpawnRequest {
        final ServerLevel level;
        final RagdollSettings.Decision decision;
        final ResourceLocation entityId;
        final RagdollSkeleton skeleton;
        final Vec3 origin;
        final float bodyRot;
        final int total;
        final CommandSourceStack source;
        int attempted;
        int spawned;
        final Map<String, Integer> failures = new LinkedHashMap<>();

        SpawnRequest(
                ServerLevel level,
                ResourceLocation entityId,
                RagdollSkeleton skeleton,
                Vec3 origin,
                float bodyRot,
                int total,
                CommandSourceStack source) {
            this.level = level;
            decision = RagdollSettings.get(level.getServer()).direct(level.getServer(), skeleton);
            this.entityId = entityId;
            this.skeleton = skeleton;
            this.origin = origin;
            this.bodyRot = bodyRot;
            this.total = total;
            this.source = source;
        }

        int remaining() {
            return total - attempted;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void register(RegisterCommandsEvent event) {
        var ddt = event.getDispatcher().getRoot().getChild("ddt");
        if (ddt == null) {
            DawnDuskTerminal.LOGGER.warn("DDT corpse command skipped: /ddt root is not registered");
            return;
        }
        var corpse = Commands.literal("corpse")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("spawn")
                        .then(Commands.argument("entity", ResourceLocationArgument.id())
                                .suggests(RagdollCorpseCommands::suggestCreatures)
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                        .executes(ctx -> spawn(ctx, null))
                                        .then(Commands.argument("size", StringArgumentType.word())
                                                .suggests((ctx, builder) -> {
                                                    var registry = ctx.getSource()
                                                            .registryAccess()
                                                            .registryOrThrow(Registries.ENTITY_TYPE);
                                                    var id = ResourceLocationArgument.getId(ctx, "entity");
                                                    if (ragdollSkeletonOf(registry, id) == RagdollSkeleton.STRING_SMALL
                                                            && "large".startsWith(builder.getRemaining()))
                                                        builder.suggest("large");
                                                    return builder.buildFuture();
                                                })
                                                .executes(ctx ->
                                                        spawn(ctx, StringArgumentType.getString(ctx, "size")))))))
                .then(Commands.literal("lifetime")
                        .then(Commands.argument(
                                        "seconds",
                                        IntegerArgumentType.integer(
                                                RagdollPhysicsWorld.NO_EXPIRY_SECONDS,
                                                RagdollPhysicsWorld.MAX_LIFETIME_SECONDS))
                                .executes(ctx -> lifetime(ctx, IntegerArgumentType.getInteger(ctx, "seconds")))))
                .then(Commands.literal("drag")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .then(Commands.argument("segment", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            if (EntityArgument.getEntity(ctx, "target")
                                                    instanceof RagdollCorpseEntity target) {
                                                var skeleton = target.skeleton();
                                                for (int i = 0; i < skeleton.size(); i++) {
                                                    String name =
                                                            skeleton.segment(i).name();
                                                    if (name.startsWith(builder.getRemaining())) builder.suggest(name);
                                                }
                                            }
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> drag(
                                                ctx,
                                                EntityArgument.getEntity(ctx, "target"),
                                                StringArgumentType.getString(ctx, "segment"))))))
                .then(Commands.literal("release").executes(ctx -> {
                    requireDragOwner(ctx.getSource());
                    if (!RagdollPhysicsWorld.release(ctx.getSource().getPlayerOrException())) {
                        replyFailure(ctx.getSource(), "no active drag");
                        return 0;
                    }
                    replySuccess(ctx.getSource(), "released corpse");
                    return 1;
                }))
                .then(Commands.literal("persist")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> persist(
                                                ctx,
                                                EntityArgument.getEntity(ctx, "target"),
                                                BoolArgumentType.getBool(ctx, "enabled"))))))
                .then(Commands.literal("clear").executes(RagdollCorpseCommands::clear))
                .then(Commands.literal("count").executes(RagdollCorpseCommands::count))
                .build();
        ddt.addChild(corpse);
    }

    private static CompletableFuture<Suggestions> suggestCreatures(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        Registry<EntityType<?>> registry =
                ctx.getSource().getServer().registryAccess().registryOrThrow(Registries.ENTITY_TYPE);
        registry.keySet().stream()
                .filter(id -> ragdollSkeletonOf(registry, id) != null)
                .map(ResourceLocation::toString)
                .sorted()
                .forEach(builder::suggest);
        return builder.buildFuture();
    }

    private static RagdollSkeleton ragdollSkeletonOf(Registry<EntityType<?>> registry, ResourceLocation id) {
        EntityType<?> type = registry.get(id);
        return type == null ? null : RagdollPhysicsWorld.skeletonOfType(type);
    }

    private static int spawn(CommandContext<CommandSourceStack> ctx, String size) {
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "entity");
        int quantity = IntegerArgumentType.getInteger(ctx, "count");
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        Registry<EntityType<?>> registry = source.getServer().registryAccess().registryOrThrow(Registries.ENTITY_TYPE);
        EntityType<?> type = registry.get(id);
        if (type == null) {
            replyFailure(source, "unknown entity type: " + id);
            return 0;
        }
        RagdollSkeleton skeleton = RagdollPhysicsWorld.skeletonOfType(type);
        if (skeleton == null) {
            replyFailure(
                    source, "unsupported corpse creature: " + id + " (supported: " + supportedNames(registry) + ")");
            return 0;
        }
        if (size != null) {
            if (type != Strings.STRING.get() || !size.equals("large")) {
                replyFailure(source, "only string accepts the optional size large");
                return 0;
            }
            skeleton = RagdollSkeleton.STRING_LARGE;
        }
        int pending = pendingCount(level);
        if (pending + quantity > MAX_PENDING) {
            replyFailure(
                    source,
                    "corpse spawn queue is full: pending=" + pending + ", requested=" + quantity + ", limit="
                            + MAX_PENDING + "; use /ddt corpse clear");
            return 0;
        }
        Vec3 origin = source.getPosition();
        if (!level.isPositionEntityTicking(BlockPos.containing(origin))) {
            replyFailure(source, "spawn position is not in a loaded entity-ticking chunk");
            return 0;
        }
        // 这些体型的绑定姿态延伸至脚底以下，投放时须为整条肢链预留空间。
        double clearance = 0;
        if (skeleton == RagdollSkeleton.GHAST_ELITE)
            clearance = skeleton.spawn().above() + 1.0;
        if (skeleton == RagdollSkeleton.GHAYELLIUPITER) clearance = 23;
        if (skeleton == RagdollSkeleton.GHASBIGAIL) clearance = 3;
        Vec3 base = origin.add(0, clearance, 0);
        float bodyRot = source.getEntity() == null ? 0.0F : source.getEntity().getYRot();
        SpawnRequest request;
        try {
            request = new SpawnRequest(level, id, skeleton, base, bodyRot, quantity, source);
        } catch (IllegalStateException unavailable) {
            replyFailure(source, unavailable.getMessage());
            return 0;
        }
        QUEUES.computeIfAbsent(level, ignored -> new ArrayDeque<>()).addLast(request);
        String message =
                "queued " + quantity + " " + id + " corpse(s); spawning one per tick, use /ddt corpse clear to cancel";
        replySuccess(source, message);
        return 1;
    }

    private static String supportedNames(Registry<EntityType<?>> registry) {
        List<String> names = new ArrayList<>();
        registry.keySet().stream()
                .filter(id -> ragdollSkeletonOf(registry, id) != null)
                .map(ResourceLocation::toString)
                .sorted()
                .forEach(names::add);
        return String.join(", ", names);
    }

    private static int lifetime(CommandContext<CommandSourceStack> ctx, int seconds) {
        CommandSourceStack source = ctx.getSource();
        if (seconds == 0) {
            replyFailure(
                    source,
                    "lifetime seconds must be 1.." + RagdollPhysicsWorld.MAX_LIFETIME_SECONDS
                            + ", or -1 for no natural expiry");
            return 0;
        }
        try {
            RagdollPhysicsWorld.setLifetimeSeconds(seconds);
        } catch (IllegalArgumentException e) {
            replyFailure(source, e.getMessage());
            return 0;
        }
        String description =
                seconds == RagdollPhysicsWorld.NO_EXPIRY_SECONDS ? "never expires naturally" : seconds + "s";
        replySuccess(source, "corpse lifetime set to " + description + " for existing and future session corpses");
        return 1;
    }

    private static void requireDragOwner(CommandSourceStack source) throws CommandSyntaxException {
        // /execute as 会统计正常返回的分支数，越权时必须拒绝该分支，而不能仅返回零。
        if (source.getPlayer() != null && source.source != source.getPlayer()) {
            throw new SimpleCommandExceptionType(Component.literal("cannot drag or release for another player"))
                    .create();
        }
    }

    private static int drag(CommandContext<CommandSourceStack> ctx, Entity target, String segment)
            throws CommandSyntaxException {
        var source = ctx.getSource();
        requireDragOwner(source);
        if (source.getPlayer() == null
                || !(target instanceof RagdollCorpseEntity corpse)
                || !RagdollPhysicsWorld.drag(source.getPlayer(), corpse, segment)) {
            replyFailure(source, "requires a live operator and a valid server corpse segment within 5 blocks");
            return 0;
        }
        replySuccess(source, "dragging " + corpse.getUUID() + " " + segment + "; /ddt corpse release to stop");
        return 1;
    }

    private static int persist(CommandContext<CommandSourceStack> ctx, Entity target, boolean enabled) {
        var source = ctx.getSource();
        if (!(target instanceof RagdollCorpseEntity corpse)) {
            replyFailure(source, "target must be a server corpse");
            return 0;
        }
        try {
            RagdollPhysicsWorld.setPersistent(corpse, enabled);
        } catch (IllegalStateException failure) {
            replyFailure(source, failure.getMessage());
            return 0;
        }
        replySuccess(source, "corpse " + corpse.getUUID() + " persistent=" + enabled);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) {
        int cancelled = 0;
        for (Deque<SpawnRequest> queue : QUEUES.values()) {
            for (SpawnRequest request : queue) {
                int remaining = request.remaining();
                cancelled += remaining;
                if (remaining > 0) {
                    replySuccess(
                            request.source,
                            "corpse spawn " + request.entityId + " cancelled by clear: spawned " + request.spawned + "/"
                                    + request.total + ", cancelled " + remaining);
                }
            }
        }
        QUEUES.clear();
        RagdollClients.clear(ctx.getSource().getServer());
        int saved = RagdollPhysicsWorld.savedCount(ctx.getSource().getServer());
        int removed = RagdollPhysicsWorld.clearAll(ctx.getSource().getServer());
        replySuccess(
                ctx.getSource(),
                "cleared " + removed + " corpse(s) across all dimensions; deleted " + saved
                        + " saved record(s); cancelled " + cancelled + " queued spawn(s)");
        return 1;
    }

    private static int count(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        int total = RagdollPhysicsWorld.countAll();
        int queued = totalPending();
        StringBuilder message = new StringBuilder("corpse count: total=")
                .append(total)
                .append(" queued=")
                .append(queued)
                .append(" lifetime=")
                .append(lifetimeDescription())
                .append(" saved=")
                .append(RagdollPhysicsWorld.savedCount(server));
        List<ServerLevel> levels = new ArrayList<>();
        server.getAllLevels().forEach(levels::add);
        levels.sort(Comparator.comparing(level -> level.dimension().location().toString()));
        for (ServerLevel level : levels) {
            int corpses = RagdollPhysicsWorld.count(level);
            int pending = pendingCount(level);
            if (corpses > 0 || pending > 0) {
                message.append("; ")
                        .append(level.dimension().location())
                        .append(" corpses=")
                        .append(corpses)
                        .append(" queued=")
                        .append(pending);
            }
        }
        replySuccess(ctx.getSource(), message.toString());
        return 1;
    }

    private static String lifetimeDescription() {
        int seconds = RagdollPhysicsWorld.lifetimeSeconds();
        return seconds == RagdollPhysicsWorld.NO_EXPIRY_SECONDS ? "never" : seconds + "s";
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Deque<SpawnRequest> queue = QUEUES.get(level);
        if (queue == null) {
            return;
        }
        SpawnRequest request = queue.peekFirst();
        if (request == null) {
            QUEUES.remove(level);
            return;
        }
        Vec3 candidate = spreadPoint(request.origin, request.skeleton, request.attempted);
        SpawnOutcome outcome = RagdollPhysicsWorld.spawnDirect(
                request.level,
                request.decision,
                request.skeleton,
                candidate,
                request.bodyRot,
                armorFor(request.skeleton));
        request.attempted++;
        if (outcome == SpawnOutcome.SPAWNED) {
            request.spawned++;
        } else {
            request.failures.merge(outcomeReason(outcome), 1, Integer::sum);
        }
        if (request.remaining() == 0) {
            queue.pollFirst();
            if (queue.isEmpty()) {
                QUEUES.remove(level);
            }
            finish(request);
        }
    }

    private static void finish(SpawnRequest request) {
        int failed = request.total - request.spawned;
        StringBuilder message = new StringBuilder("corpse spawn ")
                .append(request.entityId)
                .append(": spawned ")
                .append(request.spawned)
                .append('/')
                .append(request.total);
        if (failed > 0) {
            message.append(", failed ").append(failed).append(" (");
            boolean first = true;
            for (Map.Entry<String, Integer> entry : request.failures.entrySet()) {
                if (!first) message.append("; ");
                first = false;
                message.append(entry.getKey()).append(' ').append(entry.getValue());
            }
            message.append(')');
        }
        if (request.spawned == 0 && failed > 0) {
            replyFailure(request.source, message.toString());
        } else {
            replySuccess(request.source, message.toString());
        }
    }

    private static Vec3 spreadPoint(Vec3 origin, RagdollSkeleton skeleton, int index) {
        if (index == 0) {
            return origin;
        }
        double spacing = skeleton.reach() > 4.0 ? skeleton.reach() * 2.0 : HUMANOID_SPACING;
        double radius = spacing * Math.sqrt(index);
        double angle = index * GOLDEN_ANGLE;
        return origin.add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
    }

    private static List<ItemStack> armorFor(RagdollSkeleton skeleton) {
        if (skeleton != RagdollSkeleton.LIVING_ARMOR) {
            return List.of();
        }
        return List.of(
                new ItemStack(TFItems.IRONWOOD_HELMET.get()),
                new ItemStack(TFItems.IRONWOOD_CHESTPLATE.get()),
                new ItemStack(TFItems.IRONWOOD_LEGGINGS.get()),
                new ItemStack(TFItems.IRONWOOD_BOOTS.get()));
    }

    private static String outcomeReason(SpawnOutcome outcome) {
        return switch (outcome) {
            case SPAWNED -> "spawned";
            case UNLOADED -> "position not in a loaded entity-ticking chunk";
            case PLACEMENT_BLOCKED -> "no safe free placement";
            case CREATE_FAILED -> "entity creation failed";
            case ADD_FAILED -> "world rejected corpse entity";
        };
    }

    private static int pendingCount(ServerLevel level) {
        Deque<SpawnRequest> queue = QUEUES.get(level);
        if (queue == null) {
            return 0;
        }
        int pending = 0;
        for (SpawnRequest request : queue) {
            pending += request.remaining();
        }
        return pending;
    }

    private static int totalPending() {
        int pending = 0;
        for (Deque<SpawnRequest> queue : QUEUES.values()) {
            for (SpawnRequest request : queue) {
                pending += request.remaining();
            }
        }
        return pending;
    }

    private static void replySuccess(CommandSourceStack source, String message) {
        try {
            source.sendSuccess(() -> Component.literal(message), false);
        } catch (RuntimeException e) {
            DawnDuskTerminal.LOGGER.warn("DDT corpse command feedback failed: {}", message, e);
        }
    }

    private static void replyFailure(CommandSourceStack source, String message) {
        try {
            source.sendFailure(Component.literal(message));
        } catch (RuntimeException e) {
            DawnDuskTerminal.LOGGER.warn("DDT corpse command failure feedback failed: {}", message, e);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Deque<SpawnRequest> removed = QUEUES.remove(level);
            if (removed != null && !removed.isEmpty()) {
                DawnDuskTerminal.LOGGER.info(
                        "DDT corpse command cancelled {} queued spawn request(s) on level unload", removed.size());
            }
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        QUEUES.clear();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        QUEUES.clear();
    }
}
