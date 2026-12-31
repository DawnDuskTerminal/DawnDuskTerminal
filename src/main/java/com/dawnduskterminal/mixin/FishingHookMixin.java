package com.dawnduskterminal.mixin;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.StringFishingRod;
import com.dawnduskterminal.modules.equipment.entity.StringFishingHook;
import com.dawnduskterminal.registry.ParticleRegistry;
import com.dawnduskterminal.world.HazardousFluid;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/** 只有弦制钓鱼竿抛出的鱼钩可以在不稳定液体中垂钓。 */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin implements StringFishingHook {
    @Unique
    private static final EntityDataAccessor<Byte> DDT_STRING_HAND =
            SynchedEntityData.defineId(FishingHook.class, EntityDataSerializers.BYTE);

    @Unique
    private static final ResourceKey<LootTable> DDT_PORTAL_FISHING =
            ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("gameplay/fishing/portal"));

    @Unique
    private static final String DDT_FLUID_CHECK =
            "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z";

    /** 浮漂起伏时可能离开液面，因此收竿时依据最近一次有效的垂钓环境选择战利品表。 */
    @Unique
    private boolean ddt$portalFishing;

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void ddt$defineStringHand(SynchedEntityData.Builder builder, CallbackInfo info) {
        builder.define(DDT_STRING_HAND, (byte) 0);
    }

    @Override
    public void ddt$bindString(InteractionHand hand) {
        byte value = (byte) (hand == InteractionHand.MAIN_HAND ? 1 : 2);
        ((FishingHook) (Object) this).getEntityData().set(DDT_STRING_HAND, value);
    }

    @Override
    @Nullable
    public InteractionHand ddt$stringHand() {
        return switch (((FishingHook) (Object) this).getEntityData().get(DDT_STRING_HAND)) {
            case 1 -> InteractionHand.MAIN_HAND;
            case 2 -> InteractionHand.OFF_HAND;
            default -> null;
        };
    }

    /** 原版在计算液面高度和重力时分别检查水标签。 */
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = DDT_FLUID_CHECK), require = 2)
    private boolean ddt$fishingFluid(FluidState fluid, TagKey<Fluid> tag, Operation<Boolean> original) {
        if (original.call(fluid, tag)) {
            ddt$portalFishing = false;
            return true;
        }
        if (tag == FluidTags.WATER
                && HazardousFluid.isUnstableLiquid(fluid)
                && StringFishingHook.activeHand((FishingHook) (Object) this) != null) {
            ddt$portalFishing = true;
            return true;
        }
        return false;
    }

    /** 开阔水域仍须满足原版的源方块、碰撞形状及空间要求。 */
    @WrapOperation(method = "getOpenWaterTypeForBlock", at = @At(value = "INVOKE", target = DDT_FLUID_CHECK))
    private boolean ddt$openWater(FluidState fluid, TagKey<Fluid> tag, Operation<Boolean> original) {
        return original.call(fluid, tag)
                || (ddt$portalFishing && tag == FluidTags.WATER && HazardousFluid.isUnstableLiquid(fluid));
    }

    /** 原版另行检查水方块以决定是否生成鱼群接近浮漂时的粒子。 */
    @WrapOperation(
            method = "catchingFish",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"),
            require = 2)
    private boolean ddt$fishTrail(BlockState state, Block block, Operation<Boolean> original) {
        return original.call(state, block)
                || (ddt$portalFishing
                        && block == Blocks.WATER
                        && HazardousFluid.isUnstableLiquid(state.getFluidState()));
    }

    /** 等待、鱼群接近及咬钩时仅替换粒子类型，保留两侧尾流的方向和咬钩时的扩散速度。 */
    @ModifyArg(
            method = "catchingFish",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"),
            index = 0,
            require = 6)
    private ParticleOptions ddt$fishingParticle(ParticleOptions original) {
        if (!ddt$portalFishing) return original;
        if (original == ParticleTypes.SPLASH) return ParticleRegistry.PORTAL_RAIN.get();
        if (original == ParticleTypes.FISHING) return ParticleRegistry.PORTAL_FISHING.get();
        if (original == ParticleTypes.BUBBLE) return ParticleRegistry.PORTAL_BUBBLE.get();
        return original;
    }

    /** 仅替换不稳定液体中的咬钩音效，保留原有的音量和随机音高。 */
    @ModifyExpressionValue(
            method = "catchingFish",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/sounds/SoundEvents;FISHING_BOBBER_SPLASH:Lnet/minecraft/sounds/SoundEvent;"))
    private SoundEvent ddt$biteSound(SoundEvent original) {
        return ddt$portalFishing ? SoundEvents.ENDERMAN_TELEPORT : original;
    }

    /** 咬钩后换用普通钓鱼竿收线时，不得取得不稳定液体中的渔获。 */
    @ModifyExpressionValue(
            method = "retrieve",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/projectile/FishingHook;nibble:I"))
    private int ddt$checkRod(int nibble, @Local(argsOnly = true) ItemStack stack) {
        return ddt$portalFishing && !stack.is(StringFishingRod.ITEM) ? 0 : nibble;
    }

    /** 仅替换战利品表，保留附魔、钓鱼事件、经验及耐久消耗的处理流程。 */
    @ModifyExpressionValue(
            method = "retrieve",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/level/storage/loot/BuiltInLootTables;FISHING:Lnet/minecraft/resources/ResourceKey;"))
    private ResourceKey<LootTable> ddt$fishingTable(ResourceKey<LootTable> original) {
        return ddt$portalFishing ? DDT_PORTAL_FISHING : original;
    }
}
