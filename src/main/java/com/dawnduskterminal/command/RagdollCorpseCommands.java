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
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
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
 * 开发原型专用的 {@code /ddt ragdoll ...} 指令中的投放、寿命、持久化、清空与计数子命令。
 *
 * <p>直接把遗体投进已有的服务端刚体世界，不生成或击杀真实生物，也不产生掉落。
 * 每刻最多处理一具投放，64 具不会在同一刻集中创建；{@code clear} 会同时取消尚未处理的队列。
 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class RagdollCorpseCommands {
    private static final int MAX_PENDING = 256;
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
    private static final double HUMANOID_SPACING = 1.5;
    private static final double SPAWN_AHEAD = 3.0;
    private static final int SPAWN_SURFACE_DROP = 8;
    private static final List<String> HELP_LINES = List.of(
            "/ddt ragdoll 指令需要权限等级 2。",
            "/ddt ragdoll switch <jolt|rapier|frostfleee> [client|server]：选择求解引擎与求解端。",
            "/ddt ragdoll engine <jolt|rapier|frostfleee>：只切换求解引擎，沿用当前求解端。",
            "/ddt ragdoll mode <client|server|off>：设置求解端，off 关闭模拟。",
            "/ddt ragdoll status：显示当前模式、已选引擎、可用性与各引擎支持范围。",
            "/ddt ragdoll spawn <entity> <count> [large]：把指定生物的遗体排入队列，每刻投放一具，队列上限 256；只有弦支持可选参数 large。",
            "/ddt ragdoll lifetime <seconds>：设置现有与后续遗体的自然寿命，-1 表示永不自然到期。",
            "/ddt ragdoll persist <target> <true|false>：设置单具遗体是否保存并在重载后恢复。",
            "/ddt ragdoll clear：清除所有维度的全部遗体，删除全部保存记录并取消尚待投放的队列。",
            "/ddt ragdoll count：显示总数、队列数量、寿命、保存记录数以及各维度的明细。",
            "/ddt ragdoll help：显示本帮助。",
            "默认求解端：jolt 默认 server，rapier 与 frostfleee 默认 client。",
            "警告：clear 会清除所有维度的尸体与保存记录，且无法撤销。",
            "玩法：主手空手时右键遗体，按准星选择 5 格内最近的分段开始拖拽，再次右键松开。",
            "玩法：左键遗体沿视线方向推动命中分段，同一具遗体冷却 5 刻。");
    private static final Map<ServerLevel, Deque<SpawnRequest>> QUEUES = new IdentityHashMap<>();

    private RagdollCorpseCommands() {}

    public static void requireCompatible(MinecraftServer server, RagdollBackend backend, RagdollSettings.Mode mode) {
        for (var queue : QUEUES.values()) {
            for (var request : queue) {
                if (request.level.getServer() == server && !request.decision.matches(backend, mode)) {
                    throw new IllegalStateException("队列中的服务端遗体要求互碰撞");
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
        var ragdoll = ddt == null ? null : ddt.getChild("ragdoll");
        if (ragdoll == null) {
            DawnDuskTerminal.LOGGER.warn("跳过遗体调试指令注册：未找到 /ddt ragdoll 指令根");
            return;
        }
        ragdoll.addChild(Commands.literal("spawn")
                .requires(source -> source.hasPermission(2))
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
                                        .executes(ctx -> spawn(ctx, StringArgumentType.getString(ctx, "size"))))))
                .build());
        ragdoll.addChild(Commands.literal("lifetime")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument(
                                "seconds",
                                IntegerArgumentType.integer(
                                        RagdollPhysicsWorld.NO_EXPIRY_SECONDS,
                                        RagdollPhysicsWorld.MAX_LIFETIME_SECONDS))
                        .executes(ctx -> lifetime(ctx, IntegerArgumentType.getInteger(ctx, "seconds"))))
                .build());
        ragdoll.addChild(Commands.literal("persist")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("target", EntityArgument.entity())
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(ctx -> persist(
                                        ctx,
                                        EntityArgument.getEntity(ctx, "target"),
                                        BoolArgumentType.getBool(ctx, "enabled")))))
                .build());
        ragdoll.addChild(Commands.literal("clear")
                .requires(source -> source.hasPermission(2))
                .executes(RagdollCorpseCommands::clear)
                .build());
        ragdoll.addChild(Commands.literal("count")
                .requires(source -> source.hasPermission(2))
                .executes(RagdollCorpseCommands::count)
                .build());
        ragdoll.addChild(Commands.literal("help")
                .requires(source -> source.hasPermission(2))
                .executes(RagdollCorpseCommands::help)
                .build());
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        for (String line : HELP_LINES) {
            replySuccess(ctx.getSource(), line);
        }
        return 1;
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
            replyFailure(source, "未知的实体类型：" + id);
            return 0;
        }
        RagdollSkeleton skeleton = RagdollPhysicsWorld.skeletonOfType(type);
        if (skeleton == null) {
            replyFailure(source, "不支持的遗体生物：" + id + "（支持：" + supportedNames(registry) + "）");
            return 0;
        }
        if (size != null) {
            if (type != Strings.STRING.get() || !size.equals("large")) {
                replyFailure(source, "只有弦支持可选参数 large");
                return 0;
            }
            skeleton = RagdollSkeleton.STRING_LARGE;
        }
        int pending = pendingCount(level);
        if (pending + quantity > MAX_PENDING) {
            replyFailure(
                    source,
                    "遗体投放队列已满：待投放=" + pending + "，本次请求=" + quantity + "，上限=" + MAX_PENDING
                            + "；请使用 /ddt ragdoll clear 清空");
            return 0;
        }
        // 这些体型的绑定姿态延伸至脚底以下，投放时须为整条肢链预留空间。
        double clearance = 0;
        if (skeleton == RagdollSkeleton.GHAST_ELITE)
            clearance = skeleton.spawn().above() + 1.0;
        if (skeleton == RagdollSkeleton.GHAST_FRUITY)
            clearance = skeleton.spawn().below();
        if (skeleton == RagdollSkeleton.GHAYELLIUPITER) clearance = 23;
        if (skeleton == RagdollSkeleton.GHASBIGAIL) clearance = 3;
        Vec3 origin = spawnOrigin(level, source, clearance);
        if (!level.isPositionEntityTicking(BlockPos.containing(origin))) {
            replyFailure(source, "投放位置不在已加载且实体刻运行的区块内");
            return 0;
        }
        float bodyRot = source.getEntity() == null ? 0.0F : source.getEntity().getYRot();
        SpawnRequest request;
        try {
            request = new SpawnRequest(level, id, skeleton, origin, bodyRot, quantity, source);
        } catch (IllegalStateException unavailable) {
            replyFailure(source, unavailable.getMessage());
            return 0;
        }
        QUEUES.computeIfAbsent(level, ignored -> new ArrayDeque<>()).addLast(request);
        String message = "已将 " + quantity + " 具 " + id + " 遗体排入队列；每刻投放一具，使用 /ddt ragdoll clear 可取消";
        replySuccess(source, message);
        return 1;
    }

    /** 以执行者水平朝向正前方 3 格的表面为基点，找不到可站立表面时退回该基点上方并计入预留高度。 */
    private static Vec3 spawnOrigin(ServerLevel level, CommandSourceStack source, double clearance) {
        Vec3 base = source.getPosition();
        Entity executor = source.getEntity();
        if (executor != null) {
            double yaw = executor.getYRot() * Mth.DEG_TO_RAD;
            base = executor.position().add(-Math.sin(yaw) * SPAWN_AHEAD, 0.0, Math.cos(yaw) * SPAWN_AHEAD);
        }
        Vec3 surface = surfaceAbove(level, base);
        return (surface == null ? base : surface).add(0.0, clearance, 0.0);
    }

    /** 自基点向下最多 8 格寻找顶面可站立的方块，返回该表面上方位置；找不到返回 {@code null}。 */
    private static Vec3 surfaceAbove(ServerLevel level, Vec3 base) {
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        int startY = Mth.floor(base.y);
        int x = Mth.floor(base.x);
        int z = Mth.floor(base.z);
        for (int drop = 0; drop <= SPAWN_SURFACE_DROP; drop++) {
            int y = startY - drop;
            if (level.isOutsideBuildHeight(y)) continue;
            probe.set(x, y, z);
            BlockState state = level.getBlockState(probe);
            VoxelShape shape = state.getCollisionShape(level, probe);
            if (shape.isEmpty() || !state.isFaceSturdy(level, probe, Direction.UP)) continue;
            return new Vec3(base.x, probe.getY() + shape.max(Direction.Axis.Y), base.z);
        }
        return null;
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
            replyFailure(source, "寿命秒数须为 1.." + RagdollPhysicsWorld.MAX_LIFETIME_SECONDS + "，或 -1 表示不自然到期");
            return 0;
        }
        try {
            RagdollPhysicsWorld.setLifetimeSeconds(seconds);
        } catch (IllegalArgumentException e) {
            replyFailure(source, e.getMessage());
            return 0;
        }
        String description = seconds == RagdollPhysicsWorld.NO_EXPIRY_SECONDS ? "永不自然到期" : seconds + " 秒";
        replySuccess(source, "遗体寿命已设为 " + description + "，对现有与后续会话遗体生效");
        return 1;
    }

    private static int persist(CommandContext<CommandSourceStack> ctx, Entity target, boolean enabled) {
        var source = ctx.getSource();
        if (!(target instanceof RagdollCorpseEntity corpse)) {
            replyFailure(source, "目标必须是服务端遗体");
            return 0;
        }
        try {
            RagdollPhysicsWorld.setPersistent(corpse, enabled);
        } catch (IllegalStateException failure) {
            replyFailure(source, failure.getMessage());
            return 0;
        }
        replySuccess(source, "遗体 " + corpse.getUUID() + " 持久化=" + enabled);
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
                            "遗体投放 " + request.entityId + " 已被 clear 取消：已投放 " + request.spawned + "/" + request.total
                                    + "，取消 " + remaining);
                }
            }
        }
        QUEUES.clear();
        RagdollClients.clear(ctx.getSource().getServer());
        int saved = RagdollPhysicsWorld.savedCount(ctx.getSource().getServer());
        int removed = RagdollPhysicsWorld.clearAll(ctx.getSource().getServer());
        replySuccess(
                ctx.getSource(), "已清除所有维度的 " + removed + " 具遗体，删除 " + saved + " 条保存记录，取消 " + cancelled + " 具待投放遗体");
        return 1;
    }

    private static int count(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        int total = RagdollPhysicsWorld.countAll();
        int queued = totalPending();
        StringBuilder message = new StringBuilder("遗体统计：总数=")
                .append(total)
                .append(" 待投放=")
                .append(queued)
                .append(" 寿命=")
                .append(lifetimeDescription())
                .append(" 保存记录=")
                .append(RagdollPhysicsWorld.savedCount(server));
        List<ServerLevel> levels = new ArrayList<>();
        server.getAllLevels().forEach(levels::add);
        levels.sort(Comparator.comparing(level -> level.dimension().location().toString()));
        for (ServerLevel level : levels) {
            int corpses = RagdollPhysicsWorld.count(level);
            int pending = pendingCount(level);
            if (corpses > 0 || pending > 0) {
                message.append("；")
                        .append(level.dimension().location())
                        .append(" 遗体=")
                        .append(corpses)
                        .append(" 待投放=")
                        .append(pending);
            }
        }
        replySuccess(ctx.getSource(), message.toString());
        return 1;
    }

    private static String lifetimeDescription() {
        int seconds = RagdollPhysicsWorld.lifetimeSeconds();
        return seconds == RagdollPhysicsWorld.NO_EXPIRY_SECONDS ? "永不" : seconds + " 秒";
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
        StringBuilder message = new StringBuilder("遗体投放 ")
                .append(request.entityId)
                .append("：已投放 ")
                .append(request.spawned)
                .append('/')
                .append(request.total);
        if (failed > 0) {
            message.append("，失败 ").append(failed).append("（");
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
            case SPAWNED -> "已投放";
            case UNLOADED -> "位置不在已加载且实体刻运行的区块内";
            case PLACEMENT_BLOCKED -> "没有安全的空闲放置位置";
            case CREATE_FAILED -> "实体创建失败";
            case ADD_FAILED -> "世界拒绝加入遗体实体";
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
            DawnDuskTerminal.LOGGER.warn("遗体指令反馈发送失败：{}", message, e);
        }
    }

    private static void replyFailure(CommandSourceStack source, String message) {
        try {
            source.sendFailure(Component.literal(message));
        } catch (RuntimeException e) {
            DawnDuskTerminal.LOGGER.warn("遗体指令失败反馈发送失败：{}", message, e);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Deque<SpawnRequest> removed = QUEUES.remove(level);
            if (removed != null && !removed.isEmpty()) {
                DawnDuskTerminal.LOGGER.info("世界卸载时取消了 {} 个待投放遗体请求", removed.size());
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
