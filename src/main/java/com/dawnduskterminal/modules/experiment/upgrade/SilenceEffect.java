package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.item.FireworkMachineBowItem;
import com.dawnduskterminal.modules.equipment.item.FruitGunItem;
import com.dawnduskterminal.modules.equipment.item.NightMothItem;
import com.dawnduskterminal.modules.equipment.item.PrismStaffItem;
import com.dawnduskterminal.modules.equipment.item.TearsOfBloodItem;
import com.dawnduskterminal.modules.equipment.item.ThrustSpearItem;
import com.dawnduskterminal.modules.experiment.e055.Experiment055Item;
import com.dawnduskterminal.modules.experiment.e057.Experiment057Item;
import com.dawnduskterminal.modules.experiment.e095.Experiment095Item;
import com.dawnduskterminal.modules.experiment.item.CarminiteStaffItem;
import com.dawnduskterminal.modules.experiment.item.Experiment043Item;
import com.dawnduskterminal.modules.experiment.item.Experiment066Item;
import com.dawnduskterminal.modules.experiment.item.ExpowheelFleshbookItem;
import com.dawnduskterminal.registry.EffectRegistry;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.WindChargeItem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** 沉默阻止主动攻击，已经发射的射弹保留其伤害。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class SilenceEffect extends MobEffect {
    public SilenceEffect() {
        super(MobEffectCategory.HARMFUL, 0x9D649C);
    }

    public static boolean blocksLaunch(LivingEntity shooter) {
        return shooter.hasEffect(EffectRegistry.SILENCE);
    }

    private static boolean isAttackItem(ItemStack stack) {
        var item = stack.getItem();
        return item instanceof ProjectileWeaponItem
                || item instanceof TridentItem
                || item instanceof EggItem
                || item instanceof SnowballItem
                || item instanceof WindChargeItem
                || item instanceof CarminiteStaffItem
                || item instanceof FireworkMachineBowItem
                || item instanceof FruitGunItem
                || item instanceof NightMothItem
                || item instanceof PrismStaffItem
                || item instanceof TearsOfBloodItem
                || item instanceof ThrustSpearItem
                || item instanceof Experiment043Item
                || item instanceof Experiment055Item
                || item instanceof Experiment057Item
                || item instanceof Experiment066Item
                || item instanceof Experiment095Item
                || item instanceof ExpowheelFleshbookItem
                || (item instanceof ThrowablePotionItem && UpgradeCombat.isOffensivePotion(stack));
    }

    /** 直接停止蓄力。调用 releaseUsingItem 会触发投掷或射击。 */
    @Override
    public void onEffectStarted(LivingEntity entity, int amplifier) {
        if (entity.isUsingItem() && isAttackItem(entity.getUseItem())) entity.stopUsingItem();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventUse(PlayerInteractEvent.RightClickItem event) {
        if (blocksLaunch(event.getEntity()) && isAttackItem(event.getItemStack())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventCharge(LivingEntityUseItemEvent.Start event) {
        if (blocksLaunch(event.getEntity()) && isAttackItem(event.getItem())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventRelease(LivingEntityUseItemEvent.Stop event) {
        if (blocksLaunch(event.getEntity()) && isAttackItem(event.getItem())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventShot(ArrowLooseEvent event) {
        if (blocksLaunch(event.getEntity())) event.setCanceled(true);
    }

    /** 兼容直接创建射弹的生物和武器。加载旧射弹时不重新检查发射者。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventLaunch(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide
                && !event.loadedFromDisk()
                && event.getEntity() instanceof Projectile shot
                && shot.getOwner() instanceof LivingEntity shooter
                && blocksLaunch(shooter)
                && UpgradeCombat.isNewAttack(shot)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventAttack(AttackEntityEvent event) {
        if (blocksLaunch(event.getEntity())) event.setCanceled(true);
    }

    /** 间接伤害保留发射者归属，命中时只检查直接出手的活体。 */
    @SubscribeEvent
    public static void preventDamage(EntityInvulnerabilityCheckEvent event) {
        if (event.getSource().getDirectEntity() instanceof LivingEntity attacker
                && attacker != event.getEntity()
                && blocksLaunch(attacker)) {
            event.setInvulnerable(true);
        }
    }
}
