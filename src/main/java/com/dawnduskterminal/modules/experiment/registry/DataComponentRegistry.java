package com.dawnduskterminal.modules.experiment.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.e095.RequiemProcess;
import com.dawnduskterminal.modules.experiment.item.ExperimentBookItem.Origin;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.UUID;

/**
 * 本模组自己的数据组件
 *
 * <p>只放「必须跟着物品走」的那些状态。记在方块实体上的状态会随方块实体一起死，
 * 一旦物品被取出、掉在地上、被漏斗吸走再塞回另一台机器就全丢了
 */
public final class DataComponentRegistry {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, DawnDuskTerminal.MOD_ID);

    /** 单独保存槽内的物品，以保留符文的自定义名称等组件。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> UPGRADE =
            COMPONENTS.registerComponentType(
                    "tower_upgrade",
                    builder -> builder.persistent(ItemContainerContents.CODEC)
                            .networkSynchronized(ItemContainerContents.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Origin>> BOOK_ORIGIN =
            COMPONENTS.registerComponentType(
                    "book_origin", builder -> builder.persistent(StringRepresentable.fromEnum(Origin::values)));

    /**
     * 095 的投入者，跟着物品本身走
     *
     * <p>不记在方块实体上是有原因的：唱片机里的 095 可以被取出、掉在地上、被漏斗吸走再塞回另一台唱片机，
     * 漏斗投料更是根本没有「这一次是谁塞的」。记成物品组件，掉落物本身就能认出主人，
     * 场也就一直对那位玩家免疫
     *
     * <p>只在玩家亲手投入的那一刻写一次（{@code mixin/JukeboxPlayableMixin}）；
     * 玩家再亲手投入一次就覆盖成新的 UUID，漏斗与发射器不动它
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> REQUIEM_OWNER =
            COMPONENTS.registerComponentType(
                    "requiem_owner",
                    builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    /** 唱片机累计播放的未结算刻数随物品保存。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> REQUIEM_PLAYED_TICKS =
            COMPONENTS.registerComponentType(
                    "requiem_played_ticks",
                    builder -> builder.persistent(Codec.intRange(1, RequiemProcess.CHARGE_INTERVAL)));

    private DataComponentRegistry() {}

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
    }
}
