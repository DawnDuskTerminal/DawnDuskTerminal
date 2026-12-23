package com.dawnduskterminal.geckolib3.core.molang.value;

import com.dawnduskterminal.molang.runtime.AssignableVariable;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;

public class RotationValue implements IValue {
    private final IValue value;
    private final boolean flip;

    public RotationValue(IValue value, boolean flip) {
        this.value = value;
        this.flip = flip;
    }

    @Override
    public boolean reads(AssignableVariable variable) {
        return value.reads(variable);
    }

    public static boolean canSampleFeedback(IValue value) {
        return value instanceof DoubleValue || value instanceof RotationValue rotation
                && rotation.value instanceof MolangValue molang && molang.isScopedRead();
    }

    public static float processValue(double value, boolean flip) {
        float ret = (float) Math.toRadians(value);
        if(flip) {
            ret = -ret;
        }
        return ret;
    }

    @Override
    public double evalAsDouble(ExpressionEvaluator<?> evaluator) {
        return processValue(this.value.evalAsDouble(evaluator), this.flip);
    }

    @Override
    public Object evalUnsafe(ExpressionEvaluator<?> evaluator) {
        return evalAsDouble(evaluator);
    }
}
