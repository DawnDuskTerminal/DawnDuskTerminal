package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import com.dawnduskterminal.modules.terrain.block.FairyDianthusBlock;
import com.dawnduskterminal.modules.terrain.block.FairyDianthusSmallBlock;
import com.dawnduskterminal.modules.terrain.item.FairyDianthusItem;
import com.dawnduskterminal.modules.terrain.item.FairyHaniwaItem;
import com.dawnduskterminal.modules.terrain.item.StellariaVegesItem;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的仙灵石竹：两种多方块植物、它们的产物与仙灵埴轮
 *
 * <p>两种植物长在蓝色沙漠的路之沙上，不会生长（没有 {@code randomTicks}，也不可骨粉），自带光照。
 */
public final class FairyDianthus {

    // 两种多方块植物，自带光照，所以属性里带 lightLevel；方块本身不遮挡，渲染层在模型里写成 cutout
    public static final DeferredBlock<FairyDianthusSmallBlock> FAIRY_DIANTHUS_SMALL =
            BLOCKS.registerBlock("fairy_dianthus_small", FairyDianthusSmallBlock::new, fairyDianthus(10, false));

    public static final DeferredBlock<FairyDianthusBlock> FAIRY_DIANTHUS =
            BLOCKS.registerBlock("fairy_dianthus", FairyDianthusBlock::new, fairyDianthus(10, true));

    /**
     * 小仙灵石竹栽进花盆里的样子
     *
     * <p>{@code FlowerPotBlock} 构造时把自己连同被栽的方块一起登记进原版那张私有静态表，
     * 因此这里注册原版的 {@link FlowerPotBlock}，被栽的方块是 {@link #FAIRY_DIANTHUS_SMALL}。
     * 模型是静态的，不挂方块实体；敲下来掉「空花盆 + 小仙灵石竹」，没有物品形态
     */
    public static final DeferredBlock<FlowerPotBlock> POTTED_SMALL = BLOCKS.registerBlock(
            "potted_fairy_dianthus_small",
            properties -> new FlowerPotBlock(FAIRY_DIANTHUS_SMALL.get(), properties),
            TerrainProperties.pottedFlower());

    public static final DeferredItem<BlockItem> FAIRY_DIANTHUS_SMALL_ITEM =
            ITEMS.registerSimpleBlockItem(FAIRY_DIANTHUS_SMALL);

    // 这个物品会接管「点在侧面就接一根分支」的放置，所以不是普通的 BlockItem
    public static final DeferredItem<FairyDianthusItem> FAIRY_DIANTHUS_ITEM = ITEMS.registerItem(
            FAIRY_DIANTHUS.getId().getPath(),
            props -> new FairyDianthusItem(FAIRY_DIANTHUS.get(), props),
            new Item.Properties());

    /**
     * 繁缕菜的食用属性：饥饿 2、饱和度 2
     *
     * <p>{@code saturationModifier} 存的不是饱和度点数，实际点数按
     * {@code 饥饿 × 系数 × 2} 算（{@code FoodData#eat}），所以 0.5 配 2 点饥饿正好给 2 点饱和度
     */
    public static final FoodProperties STELLARIA_VEGES_FOOD =
            new FoodProperties.Builder().nutrition(2).saturationModifier(0.5F).build();

    /** 繁缕菜：仙灵石竹的产物，能吃（2 饥饿 / 2 饱和），也能当燃料（{@link StellariaVegesItem#BURN_TICKS}） */
    public static final DeferredItem<StellariaVegesItem> STELLARIA_VEGES_ITEM = ITEMS.register(
            "stellaria_veges", () -> new StellariaVegesItem(new Item.Properties().food(STELLARIA_VEGES_FOOD)));

    /**
     * 仙灵埴轮：挖断仙灵石竹向下的那一整列分支时掉的那一件；创造模式手持对着侧面右键可以挂一根向下的分支
     *
     * <p>掉落不走战利品表（一整列只产出一件），见 {@link FairyDianthusBlock#playerDestroy}
     */
    public static final DeferredItem<FairyHaniwaItem> FAIRY_HANIWA_ITEM =
            ITEMS.register("fairy_haniwa", () -> new FairyHaniwaItem(new Item.Properties()));

    // 公共属性：一碰即碎、仙人掌的音效（原版仙人掌用 WOOL）、可被活塞推到就毁、自带光照、不遮挡。
    // 只有高的那一种有碰撞箱（见 FairyDianthusBlock#getCollisionShape），矮的那一种没有
    private static BlockBehaviour.Properties fairyDianthus(int light, boolean collide) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                // 满亮度渲染：NeoForge 的 emissiveRendering 让区块网格把这两块方块的顶点光照钉在 15，
                // 贴图不再随环境光变暗
                .emissiveRendering((state, level, pos) -> true)
                .mapColor(MapColor.PLANT)
                .instabreak()
                .lightLevel(state -> light)
                .sound(SoundType.WOOL)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY);
        return collide ? properties : properties.noCollission();
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private FairyDianthus() {}
}
