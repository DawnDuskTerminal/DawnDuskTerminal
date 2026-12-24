package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** 普通回归固定使用 frostfleee 的服务端求解；共享夹具统一核对实际绑定。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class RagdollTestEngine {
    private RagdollTestEngine() {}

    @SubscribeEvent
    public static void select(ServerStartedEvent event) {
        if (!Boolean.getBoolean("ddt.ragdoll.testMode")) return;
        var server = event.getServer();
        var settings = RagdollSettings.get(server);
        settings.setMode(server, RagdollSettings.Mode.SERVER);
        var decision = settings.decide(server, RagdollBackend.Kind.FOREST_RANGER);
        if (!decision.matches(RagdollBackend.FROSTFLEEE, RagdollSettings.Mode.SERVER)) {
            throw new AssertionError("服务端引擎选择错误：" + decision);
        }
        DawnDuskTerminal.LOGGER.info(
                "RAGDOLL_SUITE engine={} mode={}",
                decision.backend().id(),
                decision.route().id());
    }

    public static RagdollBackend requireBound(GameTestHelper helper, RagdollCorpseEntity corpse) {
        return requireBound(helper, corpse, RagdollBackend.FROSTFLEEE);
    }

    public static RagdollBackend requireBound(
            GameTestHelper helper, RagdollCorpseEntity corpse, RagdollBackend expected) {
        var actual = RagdollPhysicsWorld.boundEngine(corpse);
        helper.assertTrue(actual == expected, "遗体应绑定至 " + expected + "，实际为 " + actual);
        return actual;
    }
}
