package com.dawnduskterminal.common;

/**
 * 跨模块复用的颜色。
 *
 * <p>只收在多个类里重复出现、并且有确定语义的颜色。单一处使用的颜色留在原处。
 * hash 乘数、位掩码与游戏测试里的原版基准值都不是颜色，不进本类。
 */
public final class ModColors {
    /** 传送门紫：{@code unstable_liquid} 的浸没雾色，也是河海类群系的植物着色与两瓶效果的颜色 */
    public static final int PORTAL_PURPLE = 0x7F159E;

    /** 界面标题与玩家物品栏标题的灰，与 {@code AbstractContainerScreen#renderLabels} 写死的是同一个值 */
    public static final int GUI_LABEL = 0x404040;

    private ModColors() {}
}
