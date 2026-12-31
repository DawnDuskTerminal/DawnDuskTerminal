package com.dawnduskterminal.modules.creature.surface.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.BLOCKS;

import com.dawnduskterminal.modules.creature.surface.AnomalySurfaceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * 生物模块的「液面异常」占位方块：把表层液体排开，异常离开后自己塌回去。
 */
public final class AnomalySurface {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "anomaly_surface";

    /**
     * 液面异常下方那一格液体被换成的临时方块：不可见、无碰撞、不发光以外的属性一概不要
     *
     * <p>硬度取 {@code -1} 与抗性 {@code 100} 表示玩家挖不动，且没有战利品表；
     * 方块自身每 20 tick 检查一次宿主是否还在，不在就还原成 {@code unstable_liquid}
     */
    public static final DeferredBlock<AnomalySurfaceBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            AnomalySurfaceBlock::new,
            BlockBehaviour.Properties.of()
                    .noCollission()
                    .noOcclusion()
                    .strength(-1.0F, 100.0F)
                    .lightLevel(state -> 15)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable()
                    .sound(SoundType.EMPTY));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private AnomalySurface() {}
}
