package com.dawnduskterminal.client.animation.functions.physics;

public class FirstOrder implements IPhysics {
    private float input;
    private float response;
    private float lastSimulation = 0;

    public FirstOrder(float input, float response) {
        this.input = input;
        this.response = response;
        this.lastSimulation = input;
    }

    @Override
    public void update(float timeStep) {
        // 对一阶响应作精确积分，避免长帧或恢复渲染时越过目标并反向发散。
        float weight = response > 0 ? (float) -Math.expm1(-timeStep / response) : 1;
        lastSimulation += (input - lastSimulation) * weight;
    }

    @Override
    public void setArgs(float arg0, float arg1, float arg2, float arg3) {
        this.input = arg0;
        this.response = arg1;
    }

    @Override
    public float getValue() {
        return lastSimulation;
    }
}
