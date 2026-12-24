package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;

import com.dawnduskterminal.modules.machine.block.CampCarminiteFireBlock;
import com.dawnduskterminal.modules.machine.block.entity.CampCarminiteFireBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 机器模块的红篝火：方块、物品形态与方块实体在这里一并注册。
 */
public final class CampCarminiteFire {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "campcarminitefire";

    /**
     * 红篝火：一团砷铅铁火焰压在一堆红木头上，行为在 {@link CampCarminiteFireBlock}
     *
     * <p>属性照原版篝火：两份木头（{@code strength 2.0}）、木头音效、{@code noOcclusion}、{@code ignitedByLava}，
     * 点着时 15 级光。只加了一条改动：地图色取绯红木那档暗红，与它那堆红木头的贴图对得上
     *
     * <p>挖掉掉自己，走 {@code data/dawnduskterminal/loot_table/blocks/campcarminitefire.json}；
     * 点燃与熄灭靠 {@code #minecraft:campfires} 标签与 {@code SHOVEL_DOUSE}，见那两条标签与方块类
     */
    public static final DeferredBlock<CampCarminiteFireBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            CampCarminiteFireBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.CRIMSON_STEM)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .lightLevel(state -> state.getValue(CampCarminiteFireBlock.LIT) ? 15 : 0)
                    .noOcclusion()
                    .ignitedByLava());

    /** 红篝火：那堆压着砷铅铁火焰的红木头，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /**
     * 红篝火的方块实体：四格食材与烧烤进度，行为照抄原版 {@code CampfireBlockEntity}，见
     * {@link CampCarminiteFireBlockEntity}
     *
     * <p>不能直接用原版那个类型：它的构造器把类型写死成 {@code BlockEntityType.CAMPFIRE}，
     * 一构造就会因为「这个类型不认本方块」抛 {@code Invalid block entity minecraft:campfire}，
     * 所以自带一份同样的数据，客户端那侧的渲染也跟着自带一份
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CampCarminiteFireBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    BLOCK.getId().getPath(),
                    () -> BlockEntityType.Builder.of(CampCarminiteFireBlockEntity::new, BLOCK.get())
                            .build(null));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private CampCarminiteFire() {}
}
