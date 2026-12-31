package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.registry.AttachmentRegistry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** 采集游侠和高塔恶魂的活体姿态，供本地布偶接管。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class RangerDeathPose {
    private RangerDeathPose() {}

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) RangerPoseHistory.clear();
    }

    @SubscribeEvent
    public static void capture(RenderLivingEvent.Post<?, ?> event) {
        if (!(event.getEntity() instanceof Mob ranger)) return;
        var skeleton = RangerPoseHistory.rangerRig(ranger);
        if (skeleton == null
                || !ranger.isAlive()
                || ranger.isPassenger()
                || ranger.isSleeping()
                || ranger.isAutoSpinAttack()
                || Minecraft.getInstance().player == null
                || ranger.isInvisibleTo(Minecraft.getInstance().player)) {
            return;
        }
        var state = ranger.getExistingDataOrNull(AttachmentRegistry.CLIENT_ANIMATION.get());
        if (state == null || !(state.animation() instanceof YsmAnimatable<?> animation)) {
            return;
        }
        if (animation.overridden()) {
            RangerPoseHistory.takeLive(ranger.getUUID());
            return;
        }
        AnimatedGeoModel model = animation.getCurrentModel();
        if (model == null) return;
        var history = RangerPoseHistory.live(ranger.getUUID(), model, skeleton);
        float partialTick = event.getPartialTick();
        float yaw = Mth.rotLerp(partialTick, ranger.yBodyRotO, ranger.yBodyRot);
        history.sample(ranger.getPosition(partialTick), yaw, RangerPoseHistory.appearance(ranger), Util.getMillis());
    }
}
