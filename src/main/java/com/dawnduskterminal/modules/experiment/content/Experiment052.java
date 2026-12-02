package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.ITEMS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.register;

import com.dawnduskterminal.modules.experiment.block.Experiment052Block;
import com.dawnduskterminal.modules.experiment.entity.CarminiteBallEntity;
import com.dawnduskterminal.modules.experiment.entity.CarminiteFieldEntity;
import com.dawnduskterminal.modules.experiment.entity.CarminiteShrapnelEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment052：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment052 {

    /**
     * 试验物品 052：照砷铅铁反应堆做的那颗方雷，行为在 {@link Experiment052Block}
     *
     * <p>方块属性的取值没有源 mod 可以照抄（这一件是本模组自己的设计），按「塔木机器」那一档给：
     * 3.5 硬度、石头音效、红这一档地图色，挖它要镐子（进 {@code #minecraft:mineable/pickaxe}）。
     * 光只跟着 {@code active} 走：通着电、还没炸的那 3 秒是 15 级
     *
     * <p>掉自身走 {@code data/dawnduskterminal/loot_table/blocks/experiment_052.json}
     */
    public static final DeferredBlock<Experiment052Block> BLOCK = BLOCKS.registerBlock(
            "experiment_052",
            Experiment052Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .requiresCorrectToolForDrops()
                    .strength(3.5F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(Experiment052Block.ACTIVE) ? 15 : 0));

    /** 试验物品 052：那颗方雷的物品形态，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 权杖的弹体。updateInterval 1，跟踪范围小：它是一个很快就消失的飞行物 */
    public static final DeferredHolder<EntityType<?>, EntityType<CarminiteBallEntity>> CARMINITE_BALL = register(
            "carminite_ball",
            EntityType.Builder.<CarminiteBallEntity>of(CarminiteBallEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(4)
                    .updateInterval(1));

    /** 命中后留在原地的反应场。不可见 不参与碰撞，客户端靠它每 tick 生成边缘粒子 */
    public static final DeferredHolder<EntityType<?>, EntityType<CarminiteFieldEntity>> CARMINITE_FIELD = register(
            "carminite_field",
            EntityType.Builder.<CarminiteFieldEntity>of(CarminiteFieldEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F)
                    .fireImmune()
                    .clientTrackingRange(4)
                    .updateInterval(1));

    /**
     * 试验物品 052 炸出来的碎片。碰撞箱比一颗球还小，跟踪范围与更新间隔按原版权杖弹体那一档：
     * 它也是一闪就没的飞行物
     */
    public static final DeferredHolder<EntityType<?>, EntityType<CarminiteShrapnelEntity>> CARMINITE_SHRAPNEL =
            register(
                    "carminite_shrapnel",
                    EntityType.Builder.<CarminiteShrapnelEntity>of(CarminiteShrapnelEntity::new, MobCategory.MISC)
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(4)
                            .updateInterval(1));
    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment052() {}
}
