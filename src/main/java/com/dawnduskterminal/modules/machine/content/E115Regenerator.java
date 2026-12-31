package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.MENUS;

import com.dawnduskterminal.modules.machine.block.E115RegeneratorBlock;
import com.dawnduskterminal.modules.machine.block.entity.E115RegeneratorBlockEntity;
import com.dawnduskterminal.modules.machine.inventory.E115RegeneratorMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 机器模块的试验物品 115 再生机：方块、物品形态、方块实体与界面在这里一并注册。
 */
public final class E115Regenerator {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "e_115_regenerator";

    /**
     * 试验物品 115 再生机：顶上摆一块撒过红石粉的完整 115、侧面来红石信号时，照着 115 补片的速度产 115 物品
     *
     * <p>方块属性没有源 mod 可以照抄，按「塔木机器」那一档给：3.5 硬度、石头音效、红这一档地图色，
     * 挖它要镐子（进 {@code #minecraft:mineable/pickaxe}）。方块本身没有状态，产出判定与进度都在
     * 方块实体里，见 {@link E115RegeneratorBlock} 与 {@link E115RegeneratorBlockEntity}
     *
     * <p>掉自身走 {@code data/dawnduskterminal/loot_table/blocks/e_115_regenerator.json}；
     * 格子里攒下的 115 由方块自己的 {@code onRemove} 撒出来
     */
    public static final DeferredBlock<E115RegeneratorBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            E115RegeneratorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .requiresCorrectToolForDrops()
                    .strength(3.5F)
                    .sound(SoundType.STONE));

    /** 115 再生机：照着 115 补片速度产 115 的那台机器，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 115 再生机：一格产物格加一个攒着的进度，见 {@link E115RegeneratorBlockEntity} */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<E115RegeneratorBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    BLOCK.getId().getPath(),
                    () -> BlockEntityType.Builder.of(E115RegeneratorBlockEntity::new, BLOCK.get())
                            .build(null));

    /**
     * 115 再生机的界面：一格产物格加一条进度条，靠坐标找方块实体
     *
     * <p>那套界面在客户端只拿一份空容器，内容与数据槽靠同步下来；坐标是服务端开界面时额外发的一段数据，
     * 原版工厂函数拿不到，所以用 {@link IMenuTypeExtension#create}，工厂为
     * {@link E115RegeneratorMenu#fromNetwork}
     */
    public static final DeferredHolder<MenuType<?>, MenuType<E115RegeneratorMenu>> MENU =
            MENUS.register(BLOCK.getId().getPath(), () -> IMenuTypeExtension.create(E115RegeneratorMenu::fromNetwork));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private E115Regenerator() {}
}
