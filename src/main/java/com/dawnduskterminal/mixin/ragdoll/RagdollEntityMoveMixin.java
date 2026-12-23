package com.dawnduskterminal.mixin.ragdoll;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class RagdollEntityMoveMixin {
    @Inject(method = "move", at = @At("HEAD"))
    private void ddt$recordRagdollMovement(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (type == MoverType.SELF || type == MoverType.PLAYER) {
            RagdollPhysicsWorld.recordPlannedMove((Entity) (Object) this, type, movement);
        }
    }

    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 ddt$adjustRagdollMovement(Vec3 movement, MoverType type, Vec3 requested) {
        Entity actor = (Entity) (Object) this;
        if (type != MoverType.SELF || !actor.level().isClientSide) return movement;
        return RagdollCorpseEntity.resist(actor, movement);
    }
}
