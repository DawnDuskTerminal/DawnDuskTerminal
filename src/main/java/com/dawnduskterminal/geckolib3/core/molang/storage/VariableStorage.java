package com.dawnduskterminal.geckolib3.core.molang.storage;

import com.dawnduskterminal.geckolib3.core.molang.util.PooledStringHashMap;
import com.dawnduskterminal.geckolib3.core.molang.util.PooledStringHashSet;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

@SuppressWarnings("MapOrSetKeyShouldOverrideHashCodeEquals")
public class VariableStorage implements ITempVariableStorage, IScopedVariableStorage, IForeignVariableStorage {
    private static final int TEMP_INIT_CAPACITY = 16;
    private static final int SCOPED_INIT_CAPACITY = 16;

    private Object[] stackFrame = new Object[TEMP_INIT_CAPACITY];
    private int frameBase;
    private int frameEnd;
    private final PooledStringHashMap<VariableValueHolder> scopedMap = new PooledStringHashMap<>(SCOPED_INIT_CAPACITY);
    private PooledStringHashMap<VariableValueHolder> publicMap = new PooledStringHashMap<>();

    public VariableStorage() {
    }

    private void ensureStackFrameSize(int size) {
        if (stackFrame.length >= size) {
            return;
        }
        if (size < stackFrame.length * 2) {
            size = stackFrame.length * 2;
        }
        stackFrame = Arrays.copyOf(stackFrame, size);
    }

    @Override
    public int pushTempFrame() {
        int previousBase = frameBase;
        frameBase = frameEnd;
        return previousBase;
    }

    @Override
    public void popTempFrame(int previousBase) {
        Arrays.fill(stackFrame, frameBase, frameEnd, null);
        frameEnd = frameBase;
        frameBase = previousBase;
    }

    @Override
    public Object getTemp(int index) {
        int slot = frameBase + index;
        return slot < frameEnd ? stackFrame[slot] : null;
    }

    @Override
    public void setTemp(int index, Object value) {
        int slot = frameBase + index;
        ensureStackFrameSize(slot + 1);
        stackFrame[slot] = value;
        frameEnd = Math.max(frameEnd, slot + 1);
    }

    @Override
    public Object getScoped(int name) {
        VariableValueHolder valueHolder = scopedMap.computeIfAbsent(name, n -> new VariableValueHolder());
        return valueHolder.value;
    }

    @Override
    public void setScoped(int name, Object value) {
        VariableValueHolder valueHolder = scopedMap.computeIfAbsent(name, n -> new VariableValueHolder());
        valueHolder.value = value;
    }

    @Override
    public Object getPublic(int name) {
        VariableValueHolder valueHolder = publicMap.get(name);
        if (valueHolder != null) {
            return valueHolder.value;
        } else {
            return null;
        }
    }

    // 注意 this.publicMap 线程安全
    public void initialize(@Nullable PooledStringHashSet publicVariableNames) {
        Arrays.fill(stackFrame, null);
        frameBase = frameEnd = 0;
        scopedMap.clear();

        PooledStringHashMap<VariableValueHolder> newPublicMap = new PooledStringHashMap<>();
        if (publicVariableNames != null) {
            for (int publicVariableName : publicVariableNames) {
                VariableValueHolder value = new VariableValueHolder();
                scopedMap.put(publicVariableName, value);
                newPublicMap.put(publicVariableName, value);
            }
        }
        newPublicMap.trim();
        this.publicMap = newPublicMap;
    }

    private static class VariableValueHolder {
        public Object value = null;
    }
}
