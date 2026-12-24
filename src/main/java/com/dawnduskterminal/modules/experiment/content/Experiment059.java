package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment059Block;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * 试验物品模块的 Experiment059：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment059 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_059";

    /**
     * 试验物品 059：铂催化网格，一块能摆在场地里的金属网，行为与格子选取在 {@link Experiment059Block}
     *
     * <p>属性是两边的拼合。渲染那一半照原版玻璃（{@link TransparentBlock} 那三个方法由方块类继承下来）：
     * {@code noOcclusion} 让邻面照画，四条 {@code false} 的判定让这张网不当红石导体、不闷死实体、
     * 不挡视线，也不在它顶上刷怪——原版玻璃那八行里除音效与硬度之外的就是这四条。
     * 挖掘与音效那一半照原版铁栅栏：{@code requiresCorrectToolForDrops}、5.0 硬度、6.0 爆炸抗性、
     * {@code METAL} 音效，进 {@code #minecraft:mineable/pickaxe}，但<b>不</b>进
     * {@code #minecraft:needs_iron_tool}，木镐也挖得动
     *
     * <p>地图色取 {@code METAL}：贴图是那张蓝灰的钢色网，与石类那一档的灰分得开。
     * 挖掉掉自己，走 {@code data/dawnduskterminal/loot_table/blocks/experiment_059.json}
     */
    public static final DeferredBlock<Experiment059Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment059Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    /**
     * 试验物品 059：铂催化网格的物品形态，放下来就是 {@link #BLOCK}
     *
     * <p>描述行「铂催化网格」走 {@code item.dawnduskterminal.experiment_059.desc}：名字仍旧是
     * 「试验物品059」，与其它带描述的那几件一致（057 是回转之书、061 是失败的肉块、
     * 066 是恶魂陷阱）。方块自己那一份 {@code block.dawnduskterminal.experiment_059} 只管名字
     */
    public static final DeferredItem<BlockItem> ITEM =
            ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(
                        ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.dawnduskterminal.experiment_059.desc")
                            .withStyle(ChatFormatting.GRAY));
                }
            });

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment059() {}
}
