package com.dawnduskterminal.network;

import com.dawnduskterminal.modules.creature.network.DeathMotionPayload;
import com.dawnduskterminal.modules.creature.network.GhastEliteTearPayload;
import com.dawnduskterminal.modules.creature.network.RagdollClients;
import com.dawnduskterminal.modules.creature.network.RagdollDragPayload;
import com.dawnduskterminal.modules.creature.network.RagdollPushPayload;
import com.dawnduskterminal.modules.equipment.network.GreatHornSmashPayload;
import com.dawnduskterminal.modules.equipment.network.PrismBeamPayload;
import com.dawnduskterminal.modules.equipment.network.WhiteLandHolySwordPayload;
import com.dawnduskterminal.modules.experiment.network.Experiment055RayPayload;
import com.dawnduskterminal.modules.experiment.network.Experiment055SoundPayload;
import com.dawnduskterminal.modules.experiment.network.Experiment056NotePayload;
import com.dawnduskterminal.modules.experiment.network.ExpowheelBurstPayload;
import com.dawnduskterminal.modules.experiment.network.ExpowheelInputPayload;
import com.dawnduskterminal.modules.experiment.network.RequiemStartPayload;
import com.dawnduskterminal.modules.experiment.network.RequiemStopPayload;
import com.dawnduskterminal.modules.experiment.network.SwordSwingPayload;
import com.dawnduskterminal.modules.experiment.network.TowerToolPulsePayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    public static final String VERSION = "1";

    private ModNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToServer(SwordSwingPayload.TYPE, SwordSwingPayload.CODEC, SwordSwingPayload::handle);
        registrar.playToClient(
                TowerToolPulsePayload.TYPE, TowerToolPulsePayload.STREAM_CODEC, TowerToolPulsePayload::handle);
        registrar.playToServer(ExpowheelInputPayload.TYPE, ExpowheelInputPayload.CODEC, ExpowheelInputPayload::handle);
        registrar
                .versioned("6")
                .playToClient(DeathMotionPayload.TYPE, DeathMotionPayload.CODEC, DeathMotionPayload::handle)
                .playToClient(RagdollPushPayload.TYPE, RagdollPushPayload.CODEC, RagdollPushPayload::handle)
                .playToClient(RagdollClients.Probe.TYPE, RagdollClients.Probe.CODEC, RagdollClients.Probe::handle)
                .playToServer(RagdollClients.Report.TYPE, RagdollClients.Report.CODEC, RagdollClients.Report::handle)
                .playToServer(RagdollDragPayload.TYPE, RagdollDragPayload.CODEC, RagdollDragPayload::handle)
                .playToServer(
                        RagdollClients.Finished.TYPE, RagdollClients.Finished.CODEC, RagdollClients.Finished::handle);
        registrar
                .versioned("1")
                .optional()
                .playToServer(
                        RagdollDragPayload.Release.TYPE,
                        RagdollDragPayload.Release.CODEC,
                        RagdollDragPayload.Release::handle);
        registrar.playToClient(ChronoLinePayload.TYPE, ChronoLinePayload.STREAM_CODEC, ChronoLinePayload::handle);
        registrar.playToClient(FirstSunPayload.TYPE, FirstSunPayload.CODEC, FirstSunPayload::handle);
        registrar.playToClient(
                GhastEliteTearPayload.TYPE, GhastEliteTearPayload.STREAM_CODEC, GhastEliteTearPayload::handle);
        // 试验物品 095 那支循环曲的起停：服务端只发包，循环音由客户端自己的 SoundInstance 维持
        registrar.playToClient(RequiemStartPayload.TYPE, RequiemStartPayload.STREAM_CODEC, RequiemStartPayload::handle);
        registrar.playToClient(RequiemStopPayload.TYPE, RequiemStopPayload.STREAM_CODEC, RequiemStopPayload::handle);
        // 试验物品 055 的「这一刻该响哪一支」：charge / full / geiger / 收声四档，同样由客户端维持循环
        registrar.playToClient(
                Experiment055SoundPayload.TYPE,
                Experiment055SoundPayload.STREAM_CODEC,
                Experiment055SoundPayload::handle);
        registrar
                .versioned("4")
                .playToClient(
                        Experiment056NotePayload.TYPE,
                        Experiment056NotePayload.STREAM_CODEC,
                        Experiment056NotePayload::handle);
        // 055 每 tick 那一条 enchant 射线：只发方向与长度，粒子由客户端自己铺
        registrar.playToClient(
                Experiment055RayPayload.TYPE, Experiment055RayPayload.STREAM_CODEC, Experiment055RayPayload::handle);
        // 博览轮舞那片飞轮寿命到点：发位置与当时的速度，客户端照着铺一圈反应场粒子
        registrar.playToClient(
                ExpowheelBurstPayload.TYPE, ExpowheelBurstPayload.STREAM_CODEC, ExpowheelBurstPayload::handle);
        // 棱镜权杖那一发：只发起点、主射线终点与各分射线终点，线段上的光点由客户端自己铺
        registrar.playToClient(PrismBeamPayload.TYPE, PrismBeamPayload.STREAM_CODEC, PrismBeamPayload::handle);
        registrar.playToClient(
                GreatHornSmashPayload.TYPE, GreatHornSmashPayload.STREAM_CODEC, GreatHornSmashPayload::handle);
        registrar
                .versioned("2")
                .playToClient(
                        WhiteLandHolySwordPayload.TYPE,
                        WhiteLandHolySwordPayload.STREAM_CODEC,
                        WhiteLandHolySwordPayload::handle);
    }
}
