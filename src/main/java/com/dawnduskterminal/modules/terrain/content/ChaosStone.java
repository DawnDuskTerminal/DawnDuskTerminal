package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * 地形模块的混沌石：全部维度最硬的一块，物品带一行说明文字。
 */
public final class ChaosStone {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "chaos_stone";

    public static final DeferredBlock<Block> CHAOS_STONE = BLOCKS.registerSimpleBlock(
            ID,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()
                    .strength(25.0F, 1200.0F)
                    .sound(SoundType.STONE));

    /** 唯一带说明文字的地形方块物品，因此不用 {@code registerSimpleBlockItem} */
    public static final DeferredItem<BlockItem> CHAOS_STONE_ITEM = ITEMS.register(
            CHAOS_STONE.getId().getPath(), () -> new BlockItem(CHAOS_STONE.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(
                        ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.dawnduskterminal.chaos_stone.lore")
                            .withStyle(ChatFormatting.GRAY));
                }
            });

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private ChaosStone() {}
}
