package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** 普通回归须显式选择服务端引擎；专用套件与卸载检查仍由 JoltRangerTests 各自初始化。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class RagdollTestEngine {
    private static final String REQUESTED = System.getProperty("ddt.ragdoll.testEngine");
    private static final boolean JOLT_SUITE = Boolean.getBoolean("ddt.ragdoll.joltSuite");

    private RagdollTestEngine() {}

    public static RagdollBackend expected() {
        if (JOLT_SUITE) return RagdollBackend.JOLT;
        for (var backend : RagdollBackend.values()) {
            if (backend.id().equals(REQUESTED)) return backend;
        }
        throw new IllegalArgumentException("未指定有效的回归引擎：" + REQUESTED);
    }

    @SubscribeEvent
    public static void select(ServerStartedEvent event) {
        if (REQUESTED == null || JOLT_SUITE) return;
        var server = event.getServer();
        var settings = RagdollSettings.get(server);
        var backend = expected();
        settings.switchTo(server, backend, RagdollSettings.Mode.SERVER);
        var decision = settings.decide(server, RagdollBackend.Kind.FOREST_RANGER);
        if (!decision.matches(backend, RagdollSettings.Mode.SERVER)) throw new AssertionError("服务端引擎选择错误：" + decision);
        DawnDuskTerminal.LOGGER.info(
                "RAGDOLL_SUITE engine={} mode={}",
                backend.id(),
                decision.route().id());
    }

    public static RagdollBackend requireBound(GameTestHelper helper, RagdollCorpseEntity corpse) {
        return requireBound(helper, corpse, expected());
    }

    public static RagdollBackend requireBound(
            GameTestHelper helper, RagdollCorpseEntity corpse, RagdollBackend expected) {
        var actual = RagdollPhysicsWorld.boundEngine(corpse);
        helper.assertTrue(actual == expected, "遗体应绑定至 " + expected + "，实际为 " + actual);
        return actual;
    }
}
