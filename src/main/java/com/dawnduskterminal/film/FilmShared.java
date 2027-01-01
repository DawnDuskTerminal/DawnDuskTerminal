package com.dawnduskterminal.film;

/**
 * 拍摄用临时状态。单人物集成服务器与客户端在同一 JVM 内，静态字段可直接共享。
 */
public final class FilmShared {
    private FilmShared() {}

    public static volatile boolean active;
    public static volatile boolean done;
    public static volatile String scene = "";

    /** 客户端每 tick 自增，服务端以它来安排开机、开始与结束时刻。 */
    public static volatile long clientTick;

    /** 客户端进入世界且没有加载界面后的稳定 tick 数，由客户端维护。 */
    public static volatile int settledTicks;

    /** 服务端每次传送或重建场景时自增，客户端据此清空稳定计数。 */
    public static volatile long epoch;

    public static volatile long armClientTick = Long.MAX_VALUE;
    public static volatile long takeStartClientTick = Long.MAX_VALUE;
    public static volatile int takeTicks = 100;

    public static volatile double centerX;
    public static volatile double centerZ;
    public static volatile double groundY;
    public static volatile double waterSurfaceY;
    public static volatile double itemStartY;
    public static volatile double itemEndY;

    public static volatile double oceanX;
    public static volatile double oceanZ;
    public static volatile double oceanSurfaceY;

    public static volatile int spinEntityId = -1;
    public static volatile boolean takeStarted;
    public static volatile boolean captureStarted;
}
