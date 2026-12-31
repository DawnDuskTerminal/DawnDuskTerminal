package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CraftingTableBlock;

/**
 * 跨模块的方块标签
 *
 * <p>目前只有一个：能当合成台用的方块。
 */
public final class BlockTagRegistry {

    /**
     * 能当合成台用的方块
     *
     * <p>原版 {@code CraftingMenu#stillValid} 把「玩家开着的这台还在不在」硬编码成
     * {@code level.getBlockState(pos).is(Blocks.CRAFTING_TABLE)}，所以光让方块继承
     * {@link CraftingTableBlock} 是不够的：界面会打开，下一秒就被服务端以「方块不是工作台」关掉。
     * 这里用方块标签接管那条判定，{@code mixin/CraftingMenuMixin} 读的就是它。
     * 标签文件在 {@code data/dawnduskterminal/tags/block/crafting_tables.json}，原版工作台也在里面
     */
    public static final TagKey<Block> CRAFTING_TABLES =
            TagKey.create(Registries.BLOCK, DawnDuskTerminal.id("crafting_tables"));

    private BlockTagRegistry() {}
}
