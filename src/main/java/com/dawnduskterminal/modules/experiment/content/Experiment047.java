package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCK_ENTITIES;

import com.dawnduskterminal.modules.equipment.registry.ArmorMaterialRegistry;
import com.dawnduskterminal.modules.experiment.block.ArmorBarrierBlock;
import com.dawnduskterminal.modules.experiment.block.entity.ArmorBarrierBlockEntity;
import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.function.Supplier;

/**
 * 试验物品模块的 Experiment047：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment047 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_047";

    /**
     * 试验物品 047~050：一套护甲（047 头、048 胸、049 腿、050 脚）
     *
     * <p>数值在 {@link ArmorMaterialRegistry#EXPERIMENT_ARMOR}：护甲值与铁同级（四件合计 15），每件 2 点韧性，
     * 砷铅铁锭、绯红钼锭、䤧锭 三样都能修，耐久倍率照铁
     *
     * <p>穿戴外观是源文件那一份基岩版几何加一张 64×64 贴图，四件共用：模型在
     * {@code client/model/ExperimentArmorModel}，发光层由 {@code mixin/ExperimentArmorGlowMixin} 叠上去
     */
    public static final DeferredItem<ExperimentArmorItem> ITEM = ExperimentItemSupport.armor(ID, ArmorItem.Type.HELMET);

    /** 四件护甲共用隐身结束时间，旁观客户端也需要据此隐藏穿戴者的装备。 */
    public static final Supplier<AttachmentType<Long>> HIDDEN_UNTIL = AttachmentRegistry.ATTACHMENTS.register(
            ID + "_hidden_until",
            () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG)
                    .sync(ByteBufCodecs.VAR_LONG)
                    .build());

    public static final DeferredBlock<ArmorBarrierBlock> BARRIER = BLOCKS.registerBlock(
            ID + "_barrier",
            ArmorBarrierBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(50, 2000)
                    .noOcclusion()
                    .noLootTable()
                    .dynamicShape()
                    .pushReaction(PushReaction.BLOCK)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArmorBarrierBlockEntity>> BARRIER_ENTITY =
            BLOCK_ENTITIES.register(
                    ID + "_barrier",
                    () -> BlockEntityType.Builder.of(ArmorBarrierBlockEntity::new, BARRIER.get())
                            .build(null));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment047() {}
}
