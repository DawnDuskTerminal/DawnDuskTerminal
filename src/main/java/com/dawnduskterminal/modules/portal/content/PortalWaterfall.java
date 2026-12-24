package com.dawnduskterminal.modules.portal.content;

import static com.dawnduskterminal.modules.portal.registry.PortalRegistry.BLOCKS;
import static com.dawnduskterminal.modules.portal.registry.PortalRegistry.BLOCK_ENTITIES;

import com.dawnduskterminal.modules.portal.block.PortalWaterfallBlock;
import com.dawnduskterminal.modules.portal.block.entity.PortalWaterfallBlockEntity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 传送门模块的 portal_waterfall：从池面往下拉的装饰瀑布
 */
public final class PortalWaterfall {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "portal_waterfall";

    /**
     * 一列瀑布里的一格，长度与流体种类存在方块状态里
     *
     * <p>可替换、无碰撞、无掉落表，渲染由方块实体交给客户端网格，见 {@link PortalWaterfallBlock}。
     */
    public static final DeferredBlock<PortalWaterfallBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            PortalWaterfallBlock::new,
            BlockBehaviour.Properties.of()
                    .replaceable()
                    .noCollission()
                    .noLootTable()
                    .pushReaction(PushReaction.DESTROY)
                    .sound(SoundType.EMPTY));

    /** 只用来挂客户端渲染器与跨格的粒子计时，见 {@link PortalWaterfallBlockEntity} */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PortalWaterfallBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    BLOCK.getId().getPath(),
                    () -> BlockEntityType.Builder.of(PortalWaterfallBlockEntity::new, BLOCK.get())
                            .build(null));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private PortalWaterfall() {}
}
