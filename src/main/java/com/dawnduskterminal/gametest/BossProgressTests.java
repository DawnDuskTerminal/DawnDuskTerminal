package com.dawnduskterminal.gametest;

import com.dawnduskterminal.progression.BossKind;
import com.dawnduskterminal.progression.BossProgress;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.dawnduskterminal.server.DdtServerEvents;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.chat.Component;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFEntities;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class BossProgressTests {
    private BossProgressTests() {}

    @GameTest(template = "ddt_empty", batch = "boss_progress")
    public static void delayedKillUsesCurrentPlayerProgress(GameTestHelper helper) throws ReflectiveOperationException {
        UUID id = UUID.randomUUID();
        checkDelayedKill(helper, onlineIndex(helper, id), new GameProfile(id, "boss-test"));
    }

    static Map<UUID, ServerPlayer> onlineIndex(GameTestHelper helper, UUID id) throws ReflectiveOperationException {
        var players = helper.getLevel().getServer().getPlayerList();
        // 只模拟在线索引的实例替换，避免向未协商模组通道的测试连接发送登录数据。
        Map<UUID, ServerPlayer> online = playerMap(players, "playersByUUID");
        var stats = playerMap(players, "stats");
        Map<UUID, PlayerAdvancements> advancements = playerMap(players, "advancements");
        helper.assertFalse(
                online.containsKey(id) || stats.containsKey(id) || advancements.containsKey(id), "测试玩家的标识不应已被占用。");
        // 测试跨越多个服务器刻，构造玩家前即登记清理操作，以便在失败或超时时释放缓存。
        helper.testInfo.addListener(new GameTestListener() {
            private void cleanup() {
                online.remove(id);
                stats.remove(id);
                PlayerAdvancements cached = advancements.remove(id);
                if (cached != null) {
                    cached.stopListening();
                }
            }

            @Override
            public void testStructureLoaded(GameTestInfo test) {}

            @Override
            public void testPassed(GameTestInfo test, GameTestRunner runner) {
                cleanup();
            }

            @Override
            public void testFailed(GameTestInfo test, GameTestRunner runner) {
                cleanup();
            }

            @Override
            public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) {}
        });
        return online;
    }

    private static void checkDelayedKill(GameTestHelper helper, Map<UUID, ServerPlayer> online, GameProfile profile) {
        var level = helper.getLevel();
        var server = level.getServer();
        var previous = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        BossProgress original = BossProgress.empty().with(BossKind.HYDRA);
        previous.setData(AttachmentRegistry.BOSS_PROGRESS, original);
        var ghast = TFEntities.UR_GHAST.get().create(level);
        var queen = TFEntities.SNOW_QUEEN.get().create(level);
        ghast.setLastHurtByPlayer(previous);
        queen.setLastHurtByPlayer(previous);
        previous.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER);

        var current = new ServerPlayer(server, level, profile, ClientInformation.createDefault()) {
            private int unlockMessages;

            @Override
            public void displayClientMessage(Component message, boolean actionBar) {
                if (message.equals(Component.translatable("message.dawnduskterminal.gate_unlocked"))) {
                    unlockMessages++;
                }
            }
        };
        var damage = level.damageSources().generic();
        helper.assertTrue(online.putIfAbsent(profile.getId(), current) == null, "测试玩家的在线索引不应发生冲突。");
        var hydra = TFEntities.HYDRA.get().create(level);
        hydra.setLastHurtByPlayer(current);
        var canceled = new LivingDeathEvent(hydra, damage);
        Consumer<LivingDeathEvent> cancel = event -> {
            if (event == canceled) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, LivingDeathEvent.class, cancel);
        try {
            NeoForge.EVENT_BUS.post(canceled);
        } finally {
            NeoForge.EVENT_BUS.unregister(cancel);
        }
        helper.assertTrue(canceled.isCanceled(), "低优先级监听器应取消本次死亡事件。");
        helper.assertTrue(
                current.getData(AttachmentRegistry.BOSS_PROGRESS).equals(BossProgress.empty()), "死亡事件分发期间不应写入进度。");
        helper.assertTrue(current.unlockMessages == 0, "死亡事件分发期间不应发送解锁提示。");

        BossProgress first = BossProgress.empty().with(BossKind.UR_GHAST);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(
                    current.getData(AttachmentRegistry.BOSS_PROGRESS).equals(BossProgress.empty()), "已取消的死亡事件不应计入进度。");
            helper.assertTrue(current.unlockMessages == 0, "已取消的死亡事件不应触发解锁提示。");
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(ghast, damage));
            helper.assertTrue(
                    current.getData(AttachmentRegistry.BOSS_PROGRESS).equals(BossProgress.empty()), "刻末结算前不应写入进度。");
            helper.assertTrue(current.unlockMessages == 0, "刻末结算前不应发送解锁提示。");
        });
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(current.getData(AttachmentRegistry.BOSS_PROGRESS).equals(first), "首次击杀应记入当前在线实例。");
            helper.assertTrue(current.unlockMessages == 1, "当前在线实例应收到首次解锁提示。");

            DdtServerEvents.onLivingDeath(new LivingDeathEvent(queen, damage));
            queen.setLastHurtByPlayer(null);
        });
        var fake = new FakePlayer(level, profile);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(
                    current.getData(AttachmentRegistry.BOSS_PROGRESS).equals(first.with(BossKind.SNOW_QUEEN)),
                    "再次击杀应保留当前在线实例的已有进度。");
            helper.assertTrue(current.unlockMessages == 1, "再次击杀不应重复发送解锁提示。");
            helper.assertTrue(previous.getData(AttachmentRegistry.BOSS_PROGRESS).equals(original), "旧实例的进度不应改变。");

            ghast.setLastHurtByPlayer(fake);
            DdtServerEvents.onLivingDeath(new LivingDeathEvent(ghast, damage));
        });
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(fake.getData(AttachmentRegistry.BOSS_PROGRESS).equals(first), "假玩家的进度不应转交标识相同的在线玩家。");

            DdtServerEvents.onLivingDeath(new LivingDeathEvent(hydra, damage));
            online.remove(profile.getId(), current);
        });
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(
                    current.getData(AttachmentRegistry.BOSS_PROGRESS).equals(first.with(BossKind.SNOW_QUEEN)),
                    "结算前已离线的玩家不应获得进度。");
            helper.succeed();
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> Map<UUID, T> playerMap(PlayerList players, String name) throws ReflectiveOperationException {
        Field field = PlayerList.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<UUID, T>) field.get(players);
    }
}
