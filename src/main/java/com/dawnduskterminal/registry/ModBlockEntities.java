package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.block.entity.AntibuilderType2BlockEntity;
import com.dawnduskterminal.block.entity.CampCarminiteFireBlockEntity;
import com.dawnduskterminal.block.entity.E115RegeneratorBlockEntity;
import com.dawnduskterminal.block.entity.Experiment004BlockEntity;
import com.dawnduskterminal.block.entity.Experiment051BlockEntity;
import com.dawnduskterminal.block.entity.Experiment056BlockEntity;
import com.dawnduskterminal.block.entity.Experiment065BlockEntity;
import com.dawnduskterminal.block.entity.Experiment069BlockEntity;
import com.dawnduskterminal.block.entity.Experiment076BlockEntity;
import com.dawnduskterminal.block.entity.PortalWaterfallBlockEntity;
import com.dawnduskterminal.block.entity.PottedFlowerBlockEntity;
import com.dawnduskterminal.block.entity.SunflowerBlockEntity;
import com.dawnduskterminal.block.entity.TowerdevBuilderType2BlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 方块实体类型。目前有试验物品 004 那台熔炉、051 那台机器、065 那台不让人打伤害的机器、069 那台让更新不处理的机器、
 * 076 那个没有数据、只为挂客户端渲染器的异常方块、115 再生机那一格产物格加一个进度、红篝火那四格食材，
 * 以及反建器二型那个只为登记场心的方块实体、砷铅铁建造器二型那个攒建造进度的方块实体、
 * 花盆里的花那个只为挂客户端渲染器的方块实体
 */
public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DawnDuskTerminal.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PortalWaterfallBlockEntity>>
            PORTAL_WATERFALL = BLOCK_ENTITIES.register(
                    "portal_waterfall",
                    () -> BlockEntityType.Builder.of(PortalWaterfallBlockEntity::new, ModBlocks.PORTAL_WATERFALL.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment004BlockEntity>> EXPERIMENT_004 =
            BLOCK_ENTITIES.register(
                    "experiment_004",
                    () -> BlockEntityType.Builder.of(Experiment004BlockEntity::new, ModBlocks.EXPERIMENT_004.get())
                            .build(null));

    /** 115 再生机：一格产物格加一个攒着的进度，见 {@link E115RegeneratorBlockEntity} */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<E115RegeneratorBlockEntity>>
            E_115_REGENERATOR = BLOCK_ENTITIES.register(
                    "e_115_regenerator",
                    () -> BlockEntityType.Builder.of(E115RegeneratorBlockEntity::new, ModBlocks.E_115_REGENERATOR.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment051BlockEntity>> EXPERIMENT_051 =
            BLOCK_ENTITIES.register(
                    "experiment_051",
                    () -> BlockEntityType.Builder.of(Experiment051BlockEntity::new, ModBlocks.EXPERIMENT_051.get())
                            .build(null));

    /**
     * 试验物品 065 的方块实体：没有数据，只为在区块载入/卸载时登记与撤掉那张场的场心，
     * 见 {@link Experiment065BlockEntity}
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment065BlockEntity>> EXPERIMENT_065 =
            BLOCK_ENTITIES.register(
                    "experiment_065",
                    () -> BlockEntityType.Builder.of(Experiment065BlockEntity::new, ModBlocks.EXPERIMENT_065.get())
                            .build(null));

    /** 试验物品 069 的方块实体：同样只为登记「更新不处理」那张场的场心，见 {@link Experiment069BlockEntity} */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment069BlockEntity>> EXPERIMENT_069 =
            BLOCK_ENTITIES.register(
                    "experiment_069",
                    () -> BlockEntityType.Builder.of(Experiment069BlockEntity::new, ModBlocks.EXPERIMENT_069.get())
                            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment056BlockEntity>> EXPERIMENT_056 =
            BLOCK_ENTITIES.register(
                    "experiment_056",
                    () -> BlockEntityType.Builder.of(Experiment056BlockEntity::new, ModBlocks.EXPERIMENT_056.get())
                            .build(null));

    /**
     * 试验物品 076 的方块实体：没有任何数据，只为让客户端的 {@code Experiment076Renderer} 有个落点。
     * 那个方块的外观每 tick 现算，见 {@link Experiment076BlockEntity}
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment076BlockEntity>> EXPERIMENT_076 =
            BLOCK_ENTITIES.register(
                    "experiment_076",
                    () -> BlockEntityType.Builder.of(Experiment076BlockEntity::new, ModBlocks.EXPERIMENT_076.get())
                            .build(null));

    /**
     * 红篝火的方块实体：四格食材与烧烤进度，行为照抄原版 {@code CampfireBlockEntity}，见
     * {@link CampCarminiteFireBlockEntity}
     *
     * <p>不能直接用原版那个类型：它的构造器把类型写死成 {@code BlockEntityType.CAMPFIRE}，
     * 一构造就会因为「这个类型不认本方块」抛 {@code Invalid block entity minecraft:campfire}，
     * 所以自带一份同样的数据，客户端那侧的渲染也跟着自带一份
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CampCarminiteFireBlockEntity>>
            CAMP_CARMINITE_FIRE = BLOCK_ENTITIES.register(
                    "campcarminitefire",
                    () -> BlockEntityType.Builder.of(
                                    CampCarminiteFireBlockEntity::new, ModBlocks.CAMP_CARMINITE_FIRE.get())
                            .build(null));

    /**
     * 反建器二型的方块实体：没有数据，只为在区块载入/卸载时登记与撤掉那张场的场心，
     * 见 {@link com.dawnduskterminal.block.entity.AntibuilderType2BlockEntity}
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AntibuilderType2BlockEntity>>
            ANTIBUILDER_TYPE2 = BLOCK_ENTITIES.register(
                    "antibuilder_type2",
                    () -> BlockEntityType.Builder.of(
                                    AntibuilderType2BlockEntity::new, ModBlocks.ANTIBUILDER_TYPE2.get())
                            .build(null));

    /**
     * 砷铅铁建造器二型的方块实体：建造进度（数到第几 tick、造到哪一格）都在它身上，
     * 见 {@link TowerdevBuilderType2BlockEntity}
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TowerdevBuilderType2BlockEntity>>
            TOWERDEV_BUILDER_TYPE2 = BLOCK_ENTITIES.register(
                    "towerdev_builder_type2",
                    () -> BlockEntityType.Builder.of(
                                    TowerdevBuilderType2BlockEntity::new, ModBlocks.TOWERDEV_BUILDER_TYPE2.get())
                            .build(null));

    /**
     * 向日葵、月葵与鬼花的方块实体：每格一个，客户端的 {@code SunflowerRenderer} 靠它挂上来，
     * 鬼花的状态机也跑在顶段的方块实体里，见 {@link SunflowerBlockEntity}
     *
     * <p>四类花盘与两类茎共用一个类型：外观与几何完全相同，分类型只会在换方块时白丢一次缓存。
     * 柱身与叶片的顶点缓存不持久化；鬼花的阶段、倒计时与朝向写入 NBT。
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SunflowerBlockEntity>> SUNFLOWER =
            BLOCK_ENTITIES.register(
                    "sunflower",
                    () -> BlockEntityType.Builder.of(
                                    SunflowerBlockEntity::new,
                                    ModTerrainBlocks.SUNFLOWER.get(),
                                    ModTerrainBlocks.SUNFLOWER_STEM.get(),
                                    ModTerrainBlocks.MOONFLOWER.get(),
                                    ModTerrainBlocks.MOONFLOWER_STEM.get(),
                                    ModTerrainBlocks.GHOFLOWER.get(),
                                    ModTerrainBlocks.LUNAR_GHOFLOWER.get())
                            .build(null));

    /**
     * 花盆里的向日葵与月葵的方块实体：没有数据，只为让客户端的 {@code PottedFlowerRenderer} 有个落点，
     * 见 {@link PottedFlowerBlockEntity}
     *
     * <p>两个花盆共用一个类型：几何只由株底坐标决定，与栽的是哪朵花无关，贴图由方块的种类在渲染时选
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PottedFlowerBlockEntity>> POTTED_FLOWER =
            BLOCK_ENTITIES.register(
                    "potted_flower",
                    () -> BlockEntityType.Builder.of(
                                    PottedFlowerBlockEntity::new,
                                    ModTerrainBlocks.POTTED_SUNFLOWER.get(),
                                    ModTerrainBlocks.POTTED_MOONFLOWER.get())
                            .build(null));

    private ModBlockEntities() {}

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }
}
