package com.dawnduskterminal.modules.portal.content;

import static com.dawnduskterminal.modules.portal.registry.PortalRegistry.BLOCKS;

import com.dawnduskterminal.modules.portal.block.NetherGateBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * 传送门模块的 nether_gate：通往下界的黑曜石门
 */
public final class NetherGate {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "nether_gate";

    /**
     * 门内那一格，框架由黑曜石或晨昏线的混沌石搭成
     *
     * <p>无碰撞、不可破坏、无掉落表、亮度 12。方块的成形与熄灭规则在 {@link NetherGateBlock}。
     */
    public static final DeferredBlock<NetherGateBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            NetherGateBlock::new,
            BlockBehaviour.Properties.of()
                    .noCollission()
                    .noOcclusion()
                    .strength(-1)
                    .noLootTable()
                    .lightLevel(state -> 12)
                    .pushReaction(PushReaction.DESTROY));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private NetherGate() {}
}
