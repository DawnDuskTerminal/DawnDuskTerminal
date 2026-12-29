package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.network.SwordSwingPayload;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** 穿墙挥剑替代挖掘。常规实体攻击仍由原版封包处理。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class TowerSwingInput {
    private static boolean pending;
    private static boolean held;

    private TowerSwingInput() {}

    @SubscribeEvent
    public static void onAttack(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (!event.isAttack() || mc.player == null || mc.player.isSpectator() || mc.hitResult == null) return;
        var stack = mc.player.getMainHandItem();
        TowerRune rune = UpgradeSlot.get(stack);
        var hit = mc.hitResult.getType();
        boolean sword = stack.is(Experiment036.ITEM);
        boolean pierce = sword && rune == TowerRune.REAPPEARING_BLOCK && hit == HitResult.Type.BLOCK;
        if (pierce) {
            event.setCanceled(true);
            event.setSwingHand(!held);
        }
        // 持续挖掘也会逐刻触发本事件。一次按键只发送一次，命中实体后移向方块也不追加攻击。
        if (held) return;
        held = true;
        boolean trap =
                rune == TowerRune.GHAST_TRAP && (hit == HitResult.Type.MISS || sword && hit == HitResult.Type.BLOCK);
        if (!pierce && !trap) return;
        if (hit == HitResult.Type.BLOCK) mc.player.resetAttackStrengthTicker();
        pending = true;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        // 视角同步晚于按键事件，应在本刻移动封包之后提交挥击。
        if (pending && mc.player != null && mc.getConnection() != null && mc.screen == null) {
            PacketDistributor.sendToServer(SwordSwingPayload.INSTANCE);
        }
        pending = false;
        if (!mc.options.keyAttack.isDown() || mc.player == null) held = false;
    }
}
