package com.dawnduskterminal.world;

/** 服务端实例保存的晨昏线维度种子，仅在创建晨昏线维度时绑定一次。 */
public interface ChronoSeedAccess {
    long ddt$chronoSeed(long original);
}
