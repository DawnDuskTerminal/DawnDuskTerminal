package com.dawnduskterminal.modules.portal.content;

import static com.dawnduskterminal.modules.portal.registry.PortalRegistry.BLOCKS;

import com.dawnduskterminal.modules.portal.block.TwilightPoolPortalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * 传送门模块的 twilight_portal：灌在池面上的暮色森林门
 */
public final class TwilightPoolPortal {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "twilight_portal";

    /**
     * 池面上那一层，靠随机刻与相邻更新校验四周是否仍是合法的池
     *
     * <p>属性与 {@code nether_gate} 同源，只多一个随机刻：池边被挖掉一格时门要自己消失。
     * 校验规则见 {@link TwilightPoolPortalBlock}。
     */
    public static final DeferredBlock<TwilightPoolPortalBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            TwilightPoolPortalBlock::new,
            BlockBehaviour.Properties.of()
                    .noCollission()
                    .noOcclusion()
                    .strength(-1)
                    .noLootTable()
                    .lightLevel(state -> 12)
                    .pushReaction(PushReaction.DESTROY)
                    .randomTicks());

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private TwilightPoolPortal() {}
}
