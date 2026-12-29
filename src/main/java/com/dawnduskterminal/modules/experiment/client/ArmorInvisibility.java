package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.upgrade.ArmorUpgrades;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** 重现符文同时隐藏装备层与手持物，普通隐身药水仍按原版方式渲染。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class ArmorInvisibility {
    private ArmorInvisibility() {}

    @SubscribeEvent
    public static void beforeRender(RenderPlayerEvent.Pre event) {
        if (ArmorUpgrades.isHidden(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
