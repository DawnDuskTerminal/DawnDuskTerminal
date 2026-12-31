package com.dawnduskterminal.modules.trophy.content;

import static com.dawnduskterminal.modules.trophy.registry.TrophyRegistry.ITEMS;

import com.dawnduskterminal.modules.trophy.entity.GhastPaintingEntity;
import com.dawnduskterminal.modules.trophy.item.GhastPaintingItem;
import com.dawnduskterminal.modules.trophy.registry.PaintingVariantRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.function.Supplier;

/**
 * 奖杯模块的物品：三尊首领奖杯与十幅装饰画
 *
 * <p>画的物品形态一件只放自己那一幅，见 {@link GhastPaintingItem}；变体键与物品的对应关系在
 * {@link PaintingVariantRegistry}。
 */
public final class Trophies {

    public static final DeferredItem<Item> HYDRA_TROPHY = ITEMS.registerSimpleItem(
            "hydra_trophy",
            new Item.Properties().rarity(Rarity.RARE).fireResistant().stacksTo(1));

    public static final DeferredItem<Item> UR_GHAST_TROPHY = ITEMS.registerSimpleItem(
            "ur_ghast_trophy",
            new Item.Properties().rarity(Rarity.RARE).fireResistant().stacksTo(1));

    public static final DeferredItem<Item> SNOW_QUEEN_TROPHY = ITEMS.registerSimpleItem(
            "snow_queen_trophy",
            new Item.Properties().rarity(Rarity.RARE).fireResistant().stacksTo(1));

    /**
     * 十幅装饰画的物品形态，一幅一件，各自只会放出自己那一幅，见 {@link GhastPaintingItem}
     *
     * <p>没有配方，也不会跟原版画物品互通：原版物品只从 {@code #minecraft:painting_variant/placeable}
     * 里挑变体，这里的变体都不进那个标签
     */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_1 =
            painting("painting_ghast_1", () -> Paintings.PAINTING_GHAST_1, () -> PaintingVariantRegistry.GHAST_1);

    /** 恶魂画 #2（2x3）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_2 =
            painting("painting_ghast_2", () -> Paintings.PAINTING_GHAST_2, () -> PaintingVariantRegistry.GHAST_2);

    /** 恶魂画 #2 的副幅（1x2）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_2_SUB = painting(
            "painting_ghast_2_sub", () -> Paintings.PAINTING_GHAST_2_SUB, () -> PaintingVariantRegistry.GHAST_2_SUB);

    /** 恶魂画 #3（3x2，名字 Drop）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_3 =
            painting("painting_ghast_3", () -> Paintings.PAINTING_GHAST_3, () -> PaintingVariantRegistry.GHAST_3);

    /** 恶魂画 #4（2x3，名字 Ragdoll）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_4 =
            painting("painting_ghast_4", () -> Paintings.PAINTING_GHAST_4, () -> PaintingVariantRegistry.GHAST_4);

    /** 恶魂画 #5（2x3，名字 Bakery）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_5 =
            painting("painting_ghast_5", () -> Paintings.PAINTING_GHAST_5, () -> PaintingVariantRegistry.GHAST_5);

    /** 恶魂画 #6（2x3，名字 Butchess）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_6 =
            painting("painting_ghast_6", () -> Paintings.PAINTING_GHAST_6, () -> PaintingVariantRegistry.GHAST_6);

    /** 恶魂画 #7（2x3，名字 Maze）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_7 =
            painting("painting_ghast_7", () -> Paintings.PAINTING_GHAST_7, () -> PaintingVariantRegistry.GHAST_7);

    /** 恶魂画 #8（2x3，名字 Onesama）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_8 =
            painting("painting_ghast_8", () -> Paintings.PAINTING_GHAST_8, () -> PaintingVariantRegistry.GHAST_8);

    /** 恶魂画 #9（6x4，名字 Feuer）的物品形态，十幅里最大的一幅 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_9 =
            painting("painting_ghast_9", () -> Paintings.PAINTING_GHAST_9, () -> PaintingVariantRegistry.GHAST_9);

    /**
     * 一幅画的物品形态：注册名、实体类型与变体三处一路传下去，免得三张表各写一份而走岔
     *
     * <p>后两个参数用 {@link Supplier} 而不是直接传值：物品注册跑在实体类型之前，
     * 这一句若是当场取 {@code Paintings} 与 {@code PaintingVariantRegistry} 的字段，
     * 就会把这两个类在本类的静态初始化中途拉起来，
     * 而它们反过来读本类的 {@code PAINTING_*}，那时还都是 null
     */
    private static DeferredItem<GhastPaintingItem> painting(
            String name,
            Supplier<DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>>> type,
            Supplier<PaintingVariantRegistry.Kind> kind) {
        return ITEMS.register(name, () -> new GhastPaintingItem(new Item.Properties(), type.get(), kind.get()));
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Trophies() {}
}
