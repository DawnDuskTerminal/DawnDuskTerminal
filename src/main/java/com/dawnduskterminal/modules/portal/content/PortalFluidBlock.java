package com.dawnduskterminal.modules.portal.content;

import static com.dawnduskterminal.modules.portal.registry.PortalRegistry.BLOCKS;

import com.dawnduskterminal.modules.portal.block.PortalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * 传送门模块的 portal_fluid：流体的方块形态
 *
 * <p>注册名与流体同名，但 {@code portal_fluid} 指方块，流体源与流动形态见 {@link PortalFluid}。
 * 本方块没有方块物品，玩家只能通过苍穹罐取得流体。
 */
public final class PortalFluidBlock {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "portal_fluid";

    /**
     * 晨昏线维度的 {@code default_fluid}，也是各维度水池灌门时的门内方块
     *
     * <p>属性与液体方块一致：可替换、无碰撞、随机刻、摧毁式推动、无掉落表，亮度 15。
     */
    public static final DeferredBlock<PortalBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            props -> new PortalBlock(PortalFluid.FLUID.get(), props),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .replaceable()
                    .noCollission()
                    .randomTicks()
                    .strength(100.0F)
                    .lightLevel(state -> 15)
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable()
                    .liquid()
                    .sound(SoundType.EMPTY));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private PortalFluidBlock() {}
}
