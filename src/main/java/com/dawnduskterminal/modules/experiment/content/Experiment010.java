package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment010Block;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/** 试验物品 010 是具有完整碰撞箱的铁笼方块。相邻铁笼剔除内部面。 */
public final class Experiment010 {
    public static final String ID = "experiment_010";

    public static final DeferredBlock<Experiment010Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment010Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .dynamicShape()
                    .isValidSpawn(Blocks::never)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    public static final DeferredItem<BlockItem> ITEM =
            ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(
                        ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.dawnduskterminal.experiment_010.shell")
                            .withStyle(ChatFormatting.GRAY));
                    tooltip.add(Component.translatable("item.dawnduskterminal.experiment_010.size")
                            .withStyle(ChatFormatting.GRAY));
                }
            });

    public static void touch() {}

    private Experiment010() {}
}
