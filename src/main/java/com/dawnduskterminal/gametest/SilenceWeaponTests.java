package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.e057.Experiment057BladeEntity;
import com.dawnduskterminal.modules.experiment.e057.content.Experiment057;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import com.dawnduskterminal.modules.experiment.item.ExpowheelRingItem;
import com.dawnduskterminal.registry.EffectRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SilenceWeaponTests {
    @GameTest(template = "ddt_empty")
    public static void silenceStopsTheNextOrbitAfterTheCurrentHit(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 4, 7))));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ExpowheelFleshbook.RING.get()));
        player.setXRot(-90);
        var target = helper.spawn(EntityType.COW, 7, 7, 7);
        target.setPos(player.position().add(0, 3.6, 0));
        float health = target.getHealth();
        ExpowheelRingItem.attack(player, true);
        var ring = ExpowheelRingEntity.active(player);
        helper.assertTrue(ring != null && ring.continuous(), "博览之环应当开始连续环绕。");
        player.addEffect(new MobEffectInstance(EffectRegistry.SILENCE, 180));
        for (int tick = 1; tick <= ExpowheelRingEntity.DURATION; tick++) {
            ExpowheelRingItem.attack(player, true);
            ring.tick();
            helper.assertTrue(ring.isRemoved() == (tick == ExpowheelRingEntity.DURATION), "沉默应当使飞环在本圈结束时回收。");
        }
        helper.assertTrue(target.getHealth() < health, "已经投出的飞环应当继续造成伤害。");
        ExpowheelRingItem.attack(player, true);
        helper.assertTrue(ExpowheelRingEntity.active(player) == null, "沉默期间不得再次投出飞环。");
        target.discard();
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void silencePreservesBladeCriticalDamageAndAttribution(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 6, 3))));
        player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(4);
        var target = helper.spawn(EntityType.COW, 7, 6, 8);
        float health = target.getHealth();
        var blade = Experiment057BladeEntity.launch(helper.getLevel(), player, new ItemStack(Experiment057.ITEM.get()));
        player.addEffect(new MobEffectInstance(EffectRegistry.SILENCE, 180));
        blade.setPos(target.getX(), target.getY() + 1, target.getZ() - 1.2);
        blade.setDeltaMovement(0, 0, 1.5);
        blade.tick();
        helper.assertTrue(target.getHealth() == health - 6, "已发射的飞刃应当保留完整的暴击伤害。");
        var source = target.getLastDamageSource();
        helper.assertTrue(
                source != null && source.getDirectEntity() == blade && source.getEntity() == player,
                "飞刃应当是直接伤害来源，伤害应当归属发射者。");
        blade.discard();
        target.discard();
        helper.succeed();
    }
}
