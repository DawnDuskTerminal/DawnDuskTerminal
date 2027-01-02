package com.dawnduskterminal.modules.material.content;

import static com.dawnduskterminal.modules.material.registry.MaterialRegistry.ITEMS;
import static com.dawnduskterminal.modules.material.registry.MaterialRegistry.register;

import com.dawnduskterminal.modules.material.entity.TransformationPowderEntity;
import com.dawnduskterminal.modules.material.item.CarminiteGhastMeatItem;
import com.dawnduskterminal.modules.material.item.OuroborosWormItem;
import com.dawnduskterminal.modules.material.item.TransformationPowderItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 材料模块的物品：粉尘、宝石、锭、转换粉、皮革、肉块与砷铅铁球
 *
 * <p>这些物品只作为合成与炼制的原料或中间产物，行为全部写在物品类与数据包的配方里。
 */
public final class Materials {

    public static final DeferredItem<Item> ENCASED_DUST = ITEMS.registerSimpleItem(
            "encased_dust",
            new Item.Properties().rarity(Rarity.EPIC).fireResistant().stacksTo(1));

    public static final DeferredItem<Item> RAW_SCARLET_MOLYBDENUM =
            ITEMS.registerSimpleItem("rawscarletmolybdenum", new Item.Properties());

    public static final DeferredItem<Item> GARNET = ITEMS.registerSimpleItem("garnet", new Item.Properties());

    /**
     * 血鲁珀特：红得发亮的那颗滴状物，钼与炽热之泪两条支线的引子
     *
     * <p>四条配方在 {@code data/dawnduskterminal/recipe/} 下，分别是
     * {@code experiment_030.json}（配粗钼铅矿与炼药锅压出试验物品030）、
     * {@code blood_rupert.json}（配石榴石、光辉粉与三颗恶魂之泪自行增殖到四颗）、
     * 以及 {@code fiery_tears_from_blood_rupert.json}（配玻璃瓶、恶魂之泪与炽热的方块烧成炽热之泪）
     *
     * <p>贴图是 {@code textures/item/blood_rupert.png}，模型走 {@code item/generated}
     */
    public static final DeferredItem<Item> BLOOD_RUPERT =
            ITEMS.registerSimpleItem("blood_rupert", new Item.Properties());

    public static final DeferredItem<Item> SKY_SLICES = ITEMS.registerSimpleItem("sky_slices", new Item.Properties());

    public static final DeferredItem<Item> OCHRE = ITEMS.registerSimpleItem("ochre", new Item.Properties());

    public static final DeferredItem<Item> CANOPY_FROST_BALL =
            ITEMS.registerSimpleItem("canopy_frost_ball", new Item.Properties());

    public static final DeferredItem<Item> ILLUSTRIOUS_POWDER =
            ITEMS.registerSimpleItem("illustrious_powder", new Item.Properties());

    /**
     * 易矿：{@link com.dawnduskterminal.modules.terrain.ore.content.OwnOres#TRANSFORE_ORE} 挖下来的那一块，烧成暮色森林的转换粉
     *
     * <p>配方是 {@code recipe/transfore_smelting.json}（200 tick、0.7 经验）；
     * 再往上还有两条无序配方，见 {@link #POTENT_TRANSFORMATION_POWDER} 与
     * {@link #REVERSED_TRANSFORMATION_POWDER}
     */
    public static final DeferredItem<Item> TRANSFORE = ITEMS.registerSimpleItem("transfore", new Item.Properties());

    /** 转换粉的堆叠上限：投掷物这一档，雪球与鸡蛋都是 16 */
    private static final int POWDER_STACK = 16;

    /**
     * 强效转换粉：易矿 + 弦 + 光辉粉 + 稳定药水 无序合成，见 {@code recipe/potent_transformation_powder.json}
     *
     * <p>它是一件投掷物：右键扔出去，落点半径 5 格内的方块、群系、活物换成主世界那一侧，
     * 物理照喷溅药水，见 {@link TransformationPowderItem} 与
     * {@link com.dawnduskterminal.modules.material.entity.TransformationPowderEntity}
     *
     * <p>稳定药水整瓶吃掉，不退还玻璃瓶：原版药水物品没有 {@code craftRemainder}，
     * 在无序配方里它就是普通原料。可堆叠到 16——投掷物这一档（雪球、鸡蛋都是 16），
     * 喷溅药水那样一瓶一格扔起来太费手
     */
    public static final DeferredItem<TransformationPowderItem> POTENT_TRANSFORMATION_POWDER = ITEMS.register(
            "potent_transformation_powder",
            () -> new TransformationPowderItem(false, new Item.Properties().stacksTo(POWDER_STACK)));

    /**
     * 逆转转换粉：强效转换粉 + 狄拉克 无序合成，见 {@code recipe/reversed_transformation_powder.json}
     *
     * <p>方向反过来：落点半径 5 格内的方块、群系换成晨昏线那一侧，活物换成暮色森林那一侧的对应物
     */
    public static final DeferredItem<TransformationPowderItem> REVERSED_TRANSFORMATION_POWDER = ITEMS.register(
            "reversed_transformation_powder",
            () -> new TransformationPowderItem(true, new Item.Properties().stacksTo(POWDER_STACK)));

    public static final DeferredItem<Item> CARID = ITEMS.registerSimpleItem("carid", new Item.Properties());

    public static final DeferredItem<Item> AOI = ITEMS.registerSimpleItem("aoi", new Item.Properties());

    public static final DeferredItem<Item> CANOPY_INGOT =
            ITEMS.registerSimpleItem("canopy_ingot", new Item.Properties());

    public static final DeferredItem<Item> DIRAC = ITEMS.registerSimpleItem("dirac", new Item.Properties());

    /**
     * 狄拉克精炼粉：苍穹锭 + 混乱石 + 狄拉克 + 弦 无序合成，烧炼成 {@link #DIRAC_INGOT}
     *
     * <p>两条配方见 {@code data/dawnduskterminal/recipe/dirac_mix.json} 与
     * {@code dirac_mix_smelting.json}
     */
    public static final DeferredItem<Item> DIRAC_MIX = ITEMS.registerSimpleItem("dirac_mix", new Item.Properties());

    public static final DeferredItem<Item> MIXED_CARMINITE =
            ITEMS.registerSimpleItem("mixed_carminite", new Item.Properties());

    public static final DeferredItem<Item> CARMINITE_INGOT =
            ITEMS.registerSimpleItem("carminite_ingot", new Item.Properties());

    public static final DeferredItem<Item> SCARLET_MOLYBDENUM_INGOT =
            ITEMS.registerSimpleItem("scarlet_molybdenum_ingot", new Item.Properties());

    public static final DeferredItem<Item> SCARLET_MOLYBDENUM_NUGGET =
            ITEMS.registerSimpleItem("scarlet_molybdenum_nugget", new Item.Properties());

    public static final DeferredItem<Item> HUI_INGOT = ITEMS.registerSimpleItem("hui_ingot", new Item.Properties());

    public static final DeferredItem<Item> DIRAC_INGOT = ITEMS.registerSimpleItem("dirac_ingot", new Item.Properties());

    // 生肉照腐肉那一套：吃下大概率给饥饿，已经饥饿时还会加重并附带中毒。熟肉是普通食物
    private static final FoodProperties RAW_GHAST_MEAT =
            new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).build();

    private static final FoodProperties COOKED_GHAST_MEAT =
            new FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build();

    public static final DeferredItem<CarminiteGhastMeatItem> CARMINITE_GHAST_MEAT = ITEMS.register(
            "carminite_ghast_meat", () -> new CarminiteGhastMeatItem(new Item.Properties().food(RAW_GHAST_MEAT)));

    public static final DeferredItem<Item> COOKED_CARMIN_GHAST_MEAT =
            ITEMS.register("cooked_carmin_ghast_meat", () -> new Item(new Item.Properties().food(COOKED_GHAST_MEAT)));

    /** 砷铅铁球可用作合成材料。 */
    public static final DeferredItem<Item> CARMINITE_BALL =
            ITEMS.registerSimpleItem("carminite_ball", new Item.Properties().rarity(Rarity.UNCOMMON));

    /** 「弦」的掉落物，贴图来自模型包里的 string.png */
    public static final DeferredItem<Item> STRING = ITEMS.registerSimpleItem("string", new Item.Properties());

    private static final FoodProperties CATCH_FOOD =
            new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).build();

    // 这些材料仅由不稳定液体的专用渔获表产出。
    public static final DeferredItem<Item> CHEELA =
            ITEMS.registerSimpleItem("cheela", new Item.Properties().food(CATCH_FOOD));
    public static final DeferredItem<Item> PURPLE_FISH =
            ITEMS.registerSimpleItem("purple_fish", new Item.Properties().food(CATCH_FOOD));
    public static final DeferredItem<Item> RAINBOW_FISH =
            ITEMS.registerSimpleItem("rainbow_fish", new Item.Properties().food(CATCH_FOOD));
    public static final DeferredItem<Item> SPOTTED_JELLYFISH =
            ITEMS.registerSimpleItem("spotted_jellyfish", new Item.Properties().food(CATCH_FOOD));
    public static final DeferredItem<Item> OUROBOROS_WORM =
            ITEMS.register("ouroboros_worm", () -> new OuroborosWormItem(new Item.Properties().food(CATCH_FOOD)));

    // 备用物品不加入渔获表。
    public static final DeferredItem<Item> RESERVED_01 = ITEMS.registerSimpleItem("reserved_01", new Item.Properties());
    public static final DeferredItem<Item> RESERVED_02 = ITEMS.registerSimpleItem("reserved_02", new Item.Properties());
    public static final DeferredItem<Item> RESERVED_03 = ITEMS.registerSimpleItem("reserved_03", new Item.Properties());
    public static final DeferredItem<Item> RESERVED_04 = ITEMS.registerSimpleItem("reserved_04", new Item.Properties());

    /**
     * 强效转换粉的投掷物：两瓶粉共用一个类，方向靠实体类型分，见
     * {@link TransformationPowderEntity}
     *
     * <p>尺寸与跟踪参数照原版喷溅药水那一颗：0.25 见方的箱子、跟踪范围 4、每 10 tick 同步一次，
     * 它也是一颗很快就落地的东西
     */
    public static final DeferredHolder<EntityType<?>, EntityType<TransformationPowderEntity>> POTENT_POWDER_PROJECTILE =
            register(
                    "potent_transformation_powder",
                    EntityType.Builder.<TransformationPowderEntity>of(TransformationPowderEntity::new, MobCategory.MISC)
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(4)
                            .updateInterval(10));

    /** 反转转换粉的投掷物：物理与强效那瓶同一份，只有转换方向相反 */
    public static final DeferredHolder<EntityType<?>, EntityType<TransformationPowderEntity>>
            REVERSED_POWDER_PROJECTILE = register(
                    "reversed_transformation_powder",
                    EntityType.Builder.<TransformationPowderEntity>of(TransformationPowderEntity::new, MobCategory.MISC)
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(4)
                            .updateInterval(10));
    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Materials() {}
}
