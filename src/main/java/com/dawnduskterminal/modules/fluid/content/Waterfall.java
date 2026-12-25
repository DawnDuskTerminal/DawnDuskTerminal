package com.dawnduskterminal.modules.fluid.content;

import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.BLOCKS;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.BLOCK_ENTITIES;

import com.dawnduskterminal.modules.fluid.block.WaterfallBlock;
import com.dawnduskterminal.modules.fluid.block.entity.WaterfallBlockEntity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 从池面往下拉的装饰性瀑布
 */
public final class Waterfall {

    /**
     * 本内容类的注册名，全部条目都由它拼出来
     */
    public static final String ID = "waterfall";

    /**
     * 一列瀑布里的一格，长度与流体种类存在方块状态里
     * <p>
     * 渲染由方块实体交给客户端网格，见 {@link WaterfallBlock}。
     */
    public static final DeferredBlock<WaterfallBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            WaterfallBlock::new,
            BlockBehaviour.Properties.of()
                    .replaceable()
                    .noCollission()
                    .noLootTable()
                    .pushReaction(PushReaction.DESTROY)
                    .sound(SoundType.EMPTY));

    /**
     * 只用来挂客户端渲染器与跨格的粒子计时，见 {@link WaterfallBlockEntity}
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterfallBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    BLOCK.getId().getPath(),
                    () -> BlockEntityType.Builder.of(WaterfallBlockEntity::new, BLOCK.get())
                            .build(null));

    /**
     * 触发本类静态初始化：注册字段只有在这一刻才会进入注册表
     */
    public static void touch() {}

    private Waterfall() {}
}
