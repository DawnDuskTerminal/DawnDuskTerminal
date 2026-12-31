package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.block.entity.PottedFlowerBlockEntity;
import com.dawnduskterminal.modules.terrain.block.entity.SunflowerBlockEntity;
import com.dawnduskterminal.modules.terrain.content.Sunflowers;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 向日葵、月葵与鬼花及其相关盆栽的方块实体类型。
 *
 * <p>机器模块的方块实体随各自的注册类归入 {@code modules/machine}，不在本表。
 */
public final class BlockEntityRegistry {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DawnDuskTerminal.MOD_ID);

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
                                    Sunflowers.SUNFLOWER.get(),
                                    Sunflowers.SUNFLOWER_STEM.get(),
                                    Sunflowers.MOONFLOWER.get(),
                                    Sunflowers.MOONFLOWER_STEM.get(),
                                    Sunflowers.GHOFLOWER.get(),
                                    Sunflowers.LUNAR_GHOFLOWER.get())
                            .build(null));

    /**
     * 盆栽向日葵与月葵共用的方块实体类型。
     * {@link PottedFlowerBlockEntity} 保存种植朝向，并缓存客户端渲染所需的几何。
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PottedFlowerBlockEntity>> POTTED_FLOWER =
            BLOCK_ENTITIES.register(
                    "potted_flower",
                    () -> BlockEntityType.Builder.of(
                                    PottedFlowerBlockEntity::new,
                                    Sunflowers.POTTED_SUNFLOWER.get(),
                                    Sunflowers.POTTED_MOONFLOWER.get())
                            .build(null));

    private BlockEntityRegistry() {}

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }
}
