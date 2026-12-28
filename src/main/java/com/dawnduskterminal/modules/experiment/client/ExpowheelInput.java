package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.item.ExpowheelRingItem;
import com.dawnduskterminal.modules.experiment.network.ExpowheelInputPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** 攻击键按下时立即出手，保持四刻后转为连续投掷。 */
public final class ExpowheelInput {
    private static InteractionHand hand;
    private static int heldTicks;

    private ExpowheelInput() {}

    public static void onAttack(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (!event.isAttack() || mc.player == null || mc.player.isSpectator()) return;
        var current = ExpowheelRingItem.attackHand(mc.player);
        if (current == null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (hand != null || mc.player.isUsingItem()) return;
        hand = current;
        heldTicks = 0;
    }

    public static void tick(ClientTickEvent.Post event) {
        if (hand == null) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            clear();
            return;
        }
        if (mc.screen != null
                || !mc.isWindowActive()
                || mc.player.isUsingItem()
                || !mc.player.isAlive()
                || mc.player.isSpectator()
                || ExpowheelRingItem.attackHand(mc.player) != hand) {
            if (heldTicks > 0) PacketDistributor.sendToServer(ExpowheelInputPayload.RELEASE);
            clear();
            return;
        }
        // 按键事件先于本刻的视角同步。待玩家发出移动包后再出手，以便采用当前准星方向。
        if (heldTicks == 0) PacketDistributor.sendToServer(ExpowheelInputPayload.PRESS);
        if (!mc.options.keyAttack.isDown()) {
            PacketDistributor.sendToServer(ExpowheelInputPayload.RELEASE);
            clear();
        } else if (++heldTicks % 4 == 0) {
            PacketDistributor.sendToServer(ExpowheelInputPayload.HOLD);
        }
    }

    public static void clear() {
        hand = null;
        heldTicks = 0;
    }
}
