package com.dawnduskterminal.mixin.ragdoll;

import com.dawnduskterminal.modules.creature.entity.RagdollCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(EntityGetter.class)
public interface RagdollEntityGetterMixin {
    @Inject(method = "getEntityCollisions", at = @At("RETURN"), cancellable = true)
    private void ddt$addRagdollCollisions(Entity source, AABB query, CallbackInfoReturnable<List<VoxelShape>> cir) {
        List<VoxelShape> extra = RagdollCollision.add((EntityGetter) (Object) this, source, query);
        if (extra.isEmpty()) return;
        List<VoxelShape> base = cir.getReturnValue();
        List<VoxelShape> merged = new ArrayList<>(base.size() + extra.size());
        merged.addAll(base);
        merged.addAll(extra);
        cir.setReturnValue(merged);
    }
}
