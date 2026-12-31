package com.dawnduskterminal.modules.creature.virtualimage;

import com.dawnduskterminal.modules.creature.virtualimage.content.VirtualImage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class VirtualImageRecording {
    // 追踪同一玩家的虚像共用一份录制，最后一个追踪者离开时才结束该会话。
    private static final Map<ServerPlayer, Session> ACTIVE = new HashMap<>();
    // 死亡时先截取轨迹并保留事件引用，结算时再检查事件是否已被其他监听器取消。
    private static final Map<ServerPlayer, PendingDeath> DEATHS = new HashMap<>();

    private VirtualImageRecording() {}

    public static void registerPlayerEvents(IEventBus bus) {
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, VirtualImageRecording::onPlayerLeave);
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, VirtualImageRecording::onPlayerLeave);
        bus.addListener(EventPriority.LOWEST, AttackEntityEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                recordSwing(player, InteractionHand.MAIN_HAND);
            }
        });
        bus.addListener(
                EventPriority.LOWEST, PlayerInteractEvent.RightClickBlock.class, VirtualImageRecording::onInteract);
        bus.addListener(
                EventPriority.LOWEST, PlayerInteractEvent.EntityInteract.class, VirtualImageRecording::onInteract);
    }

    private static void onPlayerLeave(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            leave(player);
        }
    }

    private static void onInteract(PlayerInteractEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            recordSwing(player, event.getHand());
        }
    }

    static void targetChanged(
            VirtualImageEntity image, @Nullable LivingEntity previous, @Nullable LivingEntity current) {
        if (previous == current || image.level().isClientSide) {
            return;
        }
        stopTracking(image, previous);
        if (current instanceof ServerPlayer player
                && player.isAlive()
                && player.level() == image.level()
                && image.isAlive()) {
            Session session = ACTIVE.computeIfAbsent(player, ignored -> new Session());
            if (session.hunters.isEmpty()) {
                session.sample(player);
            }
            session.hunters.add(image);
        }
    }

    static void stopTracking(VirtualImageEntity image, @Nullable LivingEntity target) {
        if (target instanceof ServerPlayer player) {
            Session session = ACTIVE.get(player);
            if (session != null && session.hunters.remove(image) && session.hunters.isEmpty()) {
                ACTIVE.remove(player);
            }
        }
    }

    public static void sample(ServerPlayer player) {
        Session session = ACTIVE.get(player);
        if (session != null && player.isAlive()) {
            session.sample(player);
        }
    }

    public static void recordSwing(ServerPlayer player, InteractionHand hand) {
        Session session = ACTIVE.get(player);
        if (session != null) {
            session.actions |= VirtualImageTrace.swing(hand);
        }
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Session session = ACTIVE.get(player);
        PendingDeath pending = DEATHS.get(player);
        if (session == null
                || (pending != null && !pending.event.isCanceled())
                || session.hunters.stream().noneMatch(image -> {
                    double range = image.getAttributeValue(Attributes.FOLLOW_RANGE);
                    return image.isAlive()
                            && image.getTarget() == player
                            && image.level() == player.level()
                            && image.distanceToSqr(player) <= range * range;
                })) {
            return;
        }
        session.sample(player);
        DEATHS.put(player, new PendingDeath(event, player.serverLevel(), session.trace.snapshot()));
    }

    public static void finishDeaths() {
        if (DEATHS.isEmpty()) {
            return;
        }
        for (Map.Entry<ServerPlayer, PendingDeath> entry : DEATHS.entrySet()) {
            PendingDeath death = entry.getValue();
            if (death.event.isCanceled()) {
                continue;
            }
            ACTIVE.remove(entry.getKey());
            VirtualImageEntity replay = VirtualImage.VIRTUAL_IMAGE.get().create(death.level);
            if (replay != null) {
                replay.spawnReplay(death.level, death.trace);
            }
        }
        DEATHS.clear();
    }

    public static void leave(ServerPlayer player) {
        // 先移除会话，避免清除目标时的回调修改正在遍历的集合。
        Session session = ACTIVE.remove(player);
        if (session != null) {
            for (VirtualImageEntity hunter : session.hunters) {
                if (hunter.getTarget() == player) {
                    hunter.setTarget(null);
                }
            }
        }
    }

    public static void clear() {
        ACTIVE.clear();
        DEATHS.clear();
    }

    private record PendingDeath(LivingDeathEvent event, ServerLevel level, VirtualImageTrace trace) {}

    private static final class Session {
        private final Set<VirtualImageEntity> hunters = new HashSet<>();
        private final VirtualImageTrace.Buffer trace = new VirtualImageTrace.Buffer();
        private int lastTick = -1;
        private long actions;

        private void sample(ServerPlayer player) {
            int tick = player.serverLevel().getServer().getTickCount();
            long frameActions = this.actions;
            if (player.swinging && player.swingTime <= 0) {
                frameActions |= VirtualImageTrace.swing(player.swingingArm);
            }
            this.trace.sample(player, System.nanoTime(), tick == this.lastTick, frameActions);
            this.actions = 0L;
            this.lastTick = tick;
        }
    }
}
