package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;

import com.dawnduskterminal.modules.machine.block.CarminiteFireBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * 机器模块的砷铅铁火焰：试验物品 052 炸出来、碎片落地补上的那种火，没有物品形态。
 */
public final class CarminiteFire {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "carminite_fire";

    /**
     * 砷铅铁火焰：试验物品 052 炸出来、碎片落地补上的那种火，行为在 {@link CarminiteFireBlock}
     *
     * <p>属性照原版火焰那一套（{@code replaceable}、{@code noCollission}、{@code instabreak}、
     * {@code WOOL} 音效、{@code DESTROY} 推挤反应），只有两条不同：光是 10 级不是 15 级，
     * 以及没有战利品表（敲掉什么都不掉，也没有对应的物品）
     */
    public static final DeferredBlock<CarminiteFireBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            CarminiteFireBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.FIRE)
                    .replaceable()
                    .noCollission()
                    .instabreak()
                    .lightLevel(state -> 10)
                    .sound(SoundType.WOOL)
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable());

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private CarminiteFire() {}
}
