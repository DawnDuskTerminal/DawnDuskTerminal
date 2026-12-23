package com.dawnduskterminal.geckolib3.core.molang.builtin.query;

import com.dawnduskterminal.geckolib3.core.molang.context.IContext;
import com.dawnduskterminal.geckolib3.core.molang.function.entity.EntityFunction;
import com.dawnduskterminal.molang.runtime.ExecutionContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;

public class PositionDelta extends EntityFunction {
    @Override
    protected Object eval(ExecutionContext<IContext<Entity>> context, ArgumentCollection arguments) {
        int axis = arguments.getAsInt(context, 0);
        var controller = context.entity().animationControllerContext();
        Vec3 delta = controller != null && controller.eventMotion() != null
                ? controller.eventMotion().delta() : context.entity().geoInstance().frameMotion().delta();
        return switch (axis) {
            case 0 -> delta.x;
            case 1 -> delta.y;
            case 2 -> delta.z;
            default -> null;
        };
    }

    @Override
    public boolean validateArgumentSize(int size) {
        return size == 1;
    }
}
