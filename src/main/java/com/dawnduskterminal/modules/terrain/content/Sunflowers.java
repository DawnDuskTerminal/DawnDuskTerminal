package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.register;

import com.dawnduskterminal.modules.terrain.block.GhoflowerBlock;
import com.dawnduskterminal.modules.terrain.block.LunarGhoflowerBlock;
import com.dawnduskterminal.modules.terrain.block.MoonflowerBlock;
import com.dawnduskterminal.modules.terrain.block.MoonflowerStemBlock;
import com.dawnduskterminal.modules.terrain.block.PottedFlowerBlock;
import com.dawnduskterminal.modules.terrain.block.SunflowerBlock;
import com.dawnduskterminal.modules.terrain.block.SunflowerStemBlock;
import com.dawnduskterminal.modules.terrain.entity.GhoflowerProjectile;
import com.dawnduskterminal.modules.terrain.item.GhoflowerItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的花盘：向日葵、月葵与鬼花各两种，加上两侧的茎
 *
 * <p>四类花盘共用同一个方块实体类型，见 {@code BlockEntityRegistry.SUNFLOWER}；
 * 几何由 {@code client/SunflowerRenderer} 按株底坐标现算。
 */
public final class Sunflowers {

    // 向日葵：1~3 格，底段与中段是茎、顶段是花盘，只向下依附。花盘按所在侧朝太阳或月亮
    public static final DeferredBlock<SunflowerBlock> SUNFLOWER =
            BLOCKS.registerBlock("sunflower", SunflowerBlock::new, sunflower());

    public static final DeferredItem<BlockItem> SUNFLOWER_ITEM = ITEMS.registerSimpleBlockItem(SUNFLOWER);

    /**
     * 向日葵的茎：与花盘是<b>两种方块</b>，没有独立物品
     *
     * <p>玩家破坏茎时按整株结算，掉的是顶段的物品。
     */
    public static final DeferredBlock<SunflowerStemBlock> SUNFLOWER_STEM =
            BLOCKS.registerBlock("sunflower_stem", SunflowerStemBlock::new, sunflower());

    /**
     * 月葵：夜侧的向日葵
     *
     * <p>与向日葵同构、同几何，只是固定用夜版贴图，并且有自己的一份掉落与物品。
     * 世界生成按晨昏线参数决定这一株长成向日葵还是月葵。
     */
    public static final DeferredBlock<MoonflowerBlock> MOONFLOWER =
            BLOCKS.registerBlock("moonflower", MoonflowerBlock::new, sunflower());

    public static final DeferredItem<BlockItem> MOONFLOWER_ITEM = ITEMS.registerSimpleBlockItem(MOONFLOWER);

    /** 月葵的茎：与月葵花盘是两种方块，没有独立物品，破坏时掉顶段的物品 */
    public static final DeferredBlock<MoonflowerStemBlock> MOONFLOWER_STEM =
            BLOCKS.registerBlock("moonflower_stem", MoonflowerStemBlock::new, sunflower());

    /** 盆栽向日葵与月葵登记到原版花盆映射，不具有独立的物品形态。 */
    public static final DeferredBlock<PottedFlowerBlock> POTTED_SUNFLOWER = BLOCKS.registerBlock(
            "potted_sunflower", properties -> new PottedFlowerBlock(SUNFLOWER.get(), properties), pottedFlower());

    public static final DeferredBlock<PottedFlowerBlock> POTTED_MOONFLOWER = BLOCKS.registerBlock(
            "potted_moonflower", properties -> new PottedFlowerBlock(MOONFLOWER.get(), properties), pottedFlower());

    /**
     * 鬼花：外观与所在侧的花相同，行为不同
     *
     * <p>与普通花分开注册，掉落、名字与行为都不必牵动普通花。
     * 四类花盘共用同一个方块实体类型，方块属性也一致。
     * 两侧各有一个武器物品（{@link #GHOFLOWER_ITEM} 与 {@link #LUNAR_GHOFLOWER_ITEM}），
     * 拿在手里右键打一发，不放置方块。
     */
    public static final DeferredBlock<GhoflowerBlock> GHOFLOWER =
            BLOCKS.registerBlock("ghoflower", GhoflowerBlock::new, sunflower());

    /** 鬼花武器（昼侧）：拿在手里右键打一发，不放置方块 */
    public static final DeferredItem<GhoflowerItem> GHOFLOWER_ITEM = ITEMS.registerItem(
            GHOFLOWER.getId().getPath(),
            props -> new GhoflowerItem(GHOFLOWER.get(), false, props),
            new Item.Properties());

    /** 月鬼花：夜侧的鬼花，与月葵同一套拆法 */
    public static final DeferredBlock<LunarGhoflowerBlock> LUNAR_GHOFLOWER =
            BLOCKS.registerBlock("lunarghoflower", LunarGhoflowerBlock::new, sunflower());

    /** 鬼花武器（夜侧） */
    public static final DeferredItem<GhoflowerItem> LUNAR_GHOFLOWER_ITEM = ITEMS.registerItem(
            LUNAR_GHOFLOWER.getId().getPath(),
            props -> new GhoflowerItem(LUNAR_GHOFLOWER.get(), true, props),
            new Item.Properties());

    private static BlockBehaviour.Properties pottedFlower() {
        return BlockBehaviour.Properties.of().instabreak().noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    // 向日葵与鬼花的公共属性：一碰即碎、草的音效、可穿过、活塞一推就毁。
    // 掉落由 AbstractSunflowerBlock#onDestroyedByPlayer 与 #onExplosionHit 发出；getDrops 返回空，倒塌不会再掉第二件
    private static BlockBehaviour.Properties sunflower() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .instabreak()
                .sound(SoundType.GRASS)
                .noCollission()
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY);
    }

    /**
     * 鬼花射弹：无重力直线飞行，外观由客户端渲染器画成面向镜头的四边形
     *
     * <p>昼、夜是<b>两个实体类型</b>，不是一个实体按位置换贴图：
     * 按位置换的话，射弹飞过晨昏线（{@code param} 变号）会在半路改颜色。
     * 发射时按发射方确定类型，颜色从出膛到命中都不变。
     */
    public static final DeferredHolder<EntityType<?>, EntityType<GhoflowerProjectile>> GHOFLOWER_PROJECTILE = register(
            "ghoflower_projectile",
            EntityType.Builder.<GhoflowerProjectile>of(GhoflowerProjectile::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F)
                    .clientTrackingRange(8)
                    .updateInterval(1));

    /** 夜侧的鬼花射弹：夜版贴图，沿途粒子换成 {@code enchanted_hit} */
    public static final DeferredHolder<EntityType<?>, EntityType<GhoflowerProjectile>> GHOFLOWER_PROJECTILE_NIGHT =
            register(
                    "ghoflower_projectile_night",
                    EntityType.Builder.<GhoflowerProjectile>of(GhoflowerProjectile::new, MobCategory.MISC)
                            .sized(0.35F, 0.35F)
                            .clientTrackingRange(8)
                            .updateInterval(1));
    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Sunflowers() {}
}
