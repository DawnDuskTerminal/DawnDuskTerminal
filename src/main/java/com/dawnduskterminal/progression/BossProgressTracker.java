package com.dawnduskterminal.progression;

import com.dawnduskterminal.registry.AttachmentRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.ArrayDeque;

public final class BossProgressTracker {
    private static final ArrayDeque<PendingDeath> DEATHS = new ArrayDeque<>();

    private BossProgressTracker() {}

    public static boolean unlocked(Player player) {
        return player.getData(AttachmentRegistry.BOSS_PROGRESS).anyDefeated();
    }

    public static void onBossKilled(LivingDeathEvent event, Player killer) {
        ResourceLocation id =
                BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        BossKind kind = BossKind.of(id);
        if (kind != null) {
            DEATHS.addLast(new PendingDeath(event, kind, killer));
        }
    }

    public static void finishDeaths() {
        // 后续监听器仍可取消死亡事件。结算期间新增的事件留待下一刻处理。
        for (int remaining = DEATHS.size(); remaining > 0; remaining--) {
            PendingDeath death = DEATHS.removeFirst();
            if (!death.event().isCanceled()) {
                award(death.kind(), death.killer());
            }
        }
    }

    public static void clear() {
        DEATHS.clear();
    }

    private static void award(BossKind kind, Player killer) {
        // 重生或重新登录后，击杀归属可能仍指向旧实例。假玩家不按 UUID 转移进度。
        if (killer instanceof ServerPlayer player && !player.isFakePlayer()) {
            ServerPlayer online = player.server.getPlayerList().getPlayer(player.getUUID());
            if (online == null) {
                return;
            }
            killer = online;
        }
        if (killer.isRemoved()) {
            return;
        }
        BossProgress current = killer.getData(AttachmentRegistry.BOSS_PROGRESS);
        boolean first = !current.anyDefeated();
        // 三个 boss 各记一格。只在第一次击败时提示，三个标记本身都要留下
        killer.setData(AttachmentRegistry.BOSS_PROGRESS, current.with(kind));
        if (first && killer instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable("message.dawnduskterminal.gate_unlocked"), false);
        }
    }

    private record PendingDeath(LivingDeathEvent event, BossKind kind, Player killer) {}
}
