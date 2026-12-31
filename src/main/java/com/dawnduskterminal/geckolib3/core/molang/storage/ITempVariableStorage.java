package com.dawnduskterminal.geckolib3.core.molang.storage;

public interface ITempVariableStorage {
    int pushTempFrame();

    void popTempFrame(int previousBase);

    Object getTemp(int address);

    void setTemp(int address, Object value);
}
