package com.dawnduskterminal.geckolib3.core.molang.value;

import com.dawnduskterminal.geckolib3.core.molang.binding.variable.ScopedVariableBinding;
import com.dawnduskterminal.geckolib3.core.molang.builtin.MathBinding;
import com.dawnduskterminal.geckolib3.core.molang.context.IContext;
import com.dawnduskterminal.geckolib3.core.molang.storage.ITempVariableStorage;
import com.dawnduskterminal.molang.parser.ast.*;
import com.dawnduskterminal.molang.runtime.AssignableVariable;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class MolangValue implements IValue {
    private final Expression[] expressions;

    public MolangValue(List<Expression> expressions) {
        this.expressions = expressions.toArray(new Expression[0]);
    }

    // 仅提前执行单条作用域赋值。复合程序、嵌套赋值与可能产生事件的函数仍按时间轴调度。
    @Nullable
    public AssignableVariable transitionVariable() {
        if (expressions.length == 1 && expressions[0] instanceof BinaryExpression assignment
                && assignment.op() == BinaryExpression.Op.ASSIGN
                && assignment.left() instanceof AssignableVariableExpression variable
                && ScopedVariableBinding.isScoped(variable.target()) && isInitializer(assignment.right())) {
            return variable.target();
        }
        return null;
    }

    // 链内反馈只允许读取作用域变量或其分量，不重复求值函数、赋值或复合程序。
    boolean isScopedRead() {
        if (expressions.length != 1) return false;
        Expression expression = expressions[0];
        if (expression instanceof UnaryExpression u && u.op() == UnaryExpression.Op.ARITHMETICAL_NEGATION) {
            expression = u.expression();
        }
        if (expression instanceof StructAccessExpression field) expression = field.left();
        return expression instanceof AssignableVariableExpression variable && ScopedVariableBinding.isScoped(variable.target());
    }

    private static boolean isInitializer(Expression expression) {
        return switch (expression) {
            case DoubleExpression ignored -> true;
            case VariableExpression ignored -> true;
            case AssignableVariableExpression v -> ScopedVariableBinding.isScoped(v.target());
            case UnaryExpression u -> u.op() != UnaryExpression.Op.RETURN && isInitializer(u.expression());
            case BinaryExpression b -> b.op() != BinaryExpression.Op.ASSIGN && b.op() != BinaryExpression.Op.ARROW
                    && isInitializer(b.left()) && isInitializer(b.right());
            case TernaryConditionalExpression t -> isInitializer(t.condition())
                    && isInitializer(t.trueExpression()) && isInitializer(t.falseExpression());
            case CallExpression c -> {
                if (c.function() != MathBinding.INSTANCE.getProperty("random")
                        && c.function() != MathBinding.INSTANCE.getProperty("max")) yield false;
                for (int i = 0; i < c.arguments().size(); i++) {
                    if (!isInitializer(c.arguments().getExpression(i))) yield false;
                }
                yield true;
            }
            default -> false;
        };
    }

    @Override
    public boolean reads(AssignableVariable variable) {
        for (Expression expression : expressions) {
            if (reads(expression, variable)) return true;
        }
        return false;
    }

    private static boolean reads(Expression expression, AssignableVariable variable) {
        return switch (expression) {
            case AssignableVariableExpression v -> v.target().equals(variable);
            case UnaryExpression u -> reads(u.expression(), variable);
            case BinaryExpression b -> (b.op() != BinaryExpression.Op.ASSIGN && reads(b.left(), variable))
                    || reads(b.right(), variable);
            case TernaryConditionalExpression t -> reads(t.condition(), variable)
                    || reads(t.trueExpression(), variable) || reads(t.falseExpression(), variable);
            case CallExpression c -> {
                for (int i = 0; i < c.arguments().size(); i++) {
                    if (reads(c.arguments().getExpression(i), variable)) yield true;
                }
                yield false;
            }
            default -> false;
        };
    }

    @Override
    public Object evalUnsafe(ExpressionEvaluator<?> evaluator) throws Exception {
        ITempVariableStorage storage = evaluator.entity() instanceof IContext<?> context ? context.tempStorage() : null;
        if (storage == null) return evaluateProgram(evaluator);
        int previousBase = storage.pushTempFrame();
        try {
            return evaluateProgram(evaluator);
        } finally {
            storage.popTempFrame(previousBase);
        }
    }

    private Object evaluateProgram(ExpressionEvaluator<?> evaluator) {
        Object lastResult = 0d;

        for (Expression expression : expressions) {
            lastResult = evaluator.eval(expression);
            Object returnValue = evaluator.popReturnValue();
            if (returnValue != null) {
                lastResult = returnValue;
                break;
            }
        }

        return lastResult;
    }
}
