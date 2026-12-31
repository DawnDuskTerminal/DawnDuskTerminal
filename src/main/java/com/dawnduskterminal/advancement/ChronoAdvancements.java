package com.dawnduskterminal.advancement;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.registry.EffectRegistry;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

public final class ChronoAdvancements {
    private ChronoAdvancements() {}

    public static void award(ServerPlayer player, String path) {
        award(player, path, "done");
    }

    public static void award(ServerPlayer player, String path, String criterion) {
        AdvancementHolder holder = player.server.getAdvancements().get(DawnDuskTerminal.id(path));
        if (holder != null) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    /** 登录时只根据现存记录和所在维度补发可确认的进度。 */
    public static void restoreProgress(ServerPlayer player) {
        boolean visitedDawn = Boolean.TRUE.equals(player.getExistingDataOrNull(AttachmentRegistry.VISITED_POLAR_DAWN));
        if (visitedDawn || player.level().dimension() == DimensionRegistry.CHRONO) {
            award(player, "enter_chrono", "entered");
        }
        if (visitedDawn) award(player, "polar_dawn");
    }

    public static void onEffectAdded(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !event.getEffectInstance().getEffect().is(EffectRegistry.STABILITY.getKey())) {
            return;
        }
        Entity source = event.getEffectSource();
        if (source == player || (source instanceof AreaEffectCloud cloud && cloud.getOwner() == player)) {
            award(player, "stability");
        }
    }

    /** 饮用药水时原版不传递效果来源，在完成饮用后检查药水内容与实际效果。 */
    public static void onDrinkFinished(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getItem().getItem() instanceof PotionItem)
                || !player.hasEffect(EffectRegistry.STABILITY)) {
            return;
        }
        for (var effect : event.getItem()
                .getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                .getAllEffects()) {
            if (effect.getEffect().is(EffectRegistry.STABILITY.getKey())) {
                award(player, "stability");
                return;
            }
        }
    }
}
