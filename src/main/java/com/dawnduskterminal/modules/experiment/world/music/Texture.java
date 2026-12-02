package com.dawnduskterminal.modules.experiment.world.music;

/**
 * 发声方式。玩家的音色选择决定它；风格只在模组自带音源上提供默认倾向。
 */
public enum Texture {
    /** 旋律：强拍取和弦音，弱拍级进。 */
    MELODY,
    /** 琶音：逐音上行或下行取和弦音。 */
    ARPEGGIO,
    /** 长音：稀疏长时值，靠样本自然衰减。 */
    SUSTAIN,
    /** 节奏型：音高在窄带内波动，没有旋律轮廓。 */
    PERCUSSION,
    /** 无音高模仿：音高固定，交给客户端按原版头骨规则播放。 */
    IMITATE
}
