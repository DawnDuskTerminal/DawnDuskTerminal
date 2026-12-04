package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.block.SusCakeBlock;
import com.dawnduskterminal.entity.CanopyBoatEntity;
import com.dawnduskterminal.entity.FruitKind;
import com.dawnduskterminal.entity.GhastPaintingEntity;
import com.dawnduskterminal.item.CanocanBucketItem;
import com.dawnduskterminal.item.CanocanItem;
import com.dawnduskterminal.item.CanopyBoatItem;
import com.dawnduskterminal.item.CarminiteGhastMeatItem;
import com.dawnduskterminal.item.CarminiteStaffItem;
import com.dawnduskterminal.item.Experiment012Item;
import com.dawnduskterminal.item.Experiment107Item;
import com.dawnduskterminal.item.Experiment114Item;
import com.dawnduskterminal.item.FireworkMachineBowItem;
import com.dawnduskterminal.item.FruitGunItem;
import com.dawnduskterminal.item.GhastPaintingItem;
import com.dawnduskterminal.item.PrismStaffItem;
import com.dawnduskterminal.item.ScarletMolybdArmorItem;
import com.dawnduskterminal.item.StringSpawnEggItem;
import com.dawnduskterminal.item.SusCakeItem;
import com.dawnduskterminal.item.TearsOfBloodItem;
import com.dawnduskterminal.item.TransformationPowderItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.LingeringPotionItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SplashPotionItem;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);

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
            painting("painting_ghast_1", () -> ModEntities.GHAST_PAINTING_1, () -> ModPaintingVariants.GHAST_1);

    /** 恶魂画 #2（2x3）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_2 =
            painting("painting_ghast_2", () -> ModEntities.GHAST_PAINTING_2, () -> ModPaintingVariants.GHAST_2);

    /** 恶魂画 #2 的副幅（1x2）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_2_SUB = painting(
            "painting_ghast_2_sub", () -> ModEntities.GHAST_PAINTING_2_SUB, () -> ModPaintingVariants.GHAST_2_SUB);

    /** 恶魂画 #3（3x2，名字 Drop）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_3 =
            painting("painting_ghast_3", () -> ModEntities.GHAST_PAINTING_3, () -> ModPaintingVariants.GHAST_3);

    /** 恶魂画 #4（2x3，名字 Ragdoll）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_4 =
            painting("painting_ghast_4", () -> ModEntities.GHAST_PAINTING_4, () -> ModPaintingVariants.GHAST_4);

    /** 恶魂画 #5（2x3，名字 Bakery）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_5 =
            painting("painting_ghast_5", () -> ModEntities.GHAST_PAINTING_5, () -> ModPaintingVariants.GHAST_5);

    /** 恶魂画 #6（2x3，名字 Butchess）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_6 =
            painting("painting_ghast_6", () -> ModEntities.GHAST_PAINTING_6, () -> ModPaintingVariants.GHAST_6);

    /** 恶魂画 #7（2x3，名字 Maze）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_7 =
            painting("painting_ghast_7", () -> ModEntities.GHAST_PAINTING_7, () -> ModPaintingVariants.GHAST_7);

    /** 恶魂画 #8（2x3，名字 Onesama）的物品形态 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_8 =
            painting("painting_ghast_8", () -> ModEntities.GHAST_PAINTING_8, () -> ModPaintingVariants.GHAST_8);

    /** 恶魂画 #9（6x4，名字 Feuer）的物品形态，十幅里最大的一幅 */
    public static final DeferredItem<GhastPaintingItem> PAINTING_GHAST_9 =
            painting("painting_ghast_9", () -> ModEntities.GHAST_PAINTING_9, () -> ModPaintingVariants.GHAST_9);

    public static final DeferredItem<CanocanItem> CANOCAN =
            ITEMS.register("canocan", () -> new CanocanItem(new Item.Properties()));

    /**
     * 罐装的不稳定液体：苍穹罐舀起 {@code portal_fluid} 得到的这一罐
     *
     * <p>容器是苍穹罐而不是铁桶：{@link CanocanBucketItem} 覆写了物品栈敏感的剩余物钩子，
     * 酿完、合完退回来的是 {@code canocan}
     */
    public static final DeferredItem<BucketItem> PORTAL_BUCKET = ITEMS.register(
            "portal_bucket",
            () -> new CanocanBucketItem(ModFluids.PORTAL_FLUID.get(), new Item.Properties().stacksTo(1)));

    /**
     * 稳定药水：通用药水瓶外观（模型直接继承 {@code minecraft:item/potion} 的两层，贴图用原版那张），
     * 紫色不来自贴图，而是客户端的物品染色按 {@code potion_contents} 算出来的，与传送门流体同色，
     * 见 {@link com.dawnduskterminal.client.DdtClient} 里的物品取色器
     *
     * <p>默认药水内容（3 分钟稳定，本型）由 {@link ModPotions#modifyDefaultComponents} 补，不在这里写：
     * 物品注册早于药水注册。四条炼药配方见 {@link ModPotions#registerBrewingRecipes}
     */
    public static final DeferredItem<PotionItem> STABILITY_POTION =
            ITEMS.register("stability_potion", () -> new PotionItem(new Item.Properties().stacksTo(1)));

    /**
     * 喷溅型稳定药水：火药在酿造台里换出来的瓶型
     *
     * <p>不是原版的 {@code minecraft:splash_potion}：本模组的药水各自占一个物品，
     * 这样创造栏、配方与 {@code /give} 都只指向这一瓶，不必另外拼药水内容。
     * 父类 {@link SplashPotionItem} 已经带上了「扔出去」那套物理
     */
    public static final DeferredItem<SplashPotionItem> STABILITY_SPLASH_POTION =
            ITEMS.register("stability_splash_potion", () -> new SplashPotionItem(new Item.Properties().stacksTo(1)));

    /** 滞留型稳定药水：喷溅瓶再放龙息换出来的瓶型，落地留一片药水云 */
    public static final DeferredItem<LingeringPotionItem> STABILITY_LINGERING_POTION = ITEMS.register(
            "stability_lingering_potion", () -> new LingeringPotionItem(new Item.Properties().stacksTo(1)));

    /**
     * 复方侵蚀药水：稳定药水在酿造台上倒进一罐不稳定液体酿出来的那一瓶
     *
     * <p>空罐不是配方自己退的：两桶流体都是 {@link CanocanBucketItem}，剩余物是苍穹罐，
     * NeoForge 补过的 {@code BrewingStandBlockEntity#doBrew} 会把原料的剩余物写回原料槽，
     * 所以那一格酿完就变回一个苍穹罐
     *
     * <p>本型 45 秒，延长与两种瓶型也在酿造台上（红石、火药、龙息），见
     * {@link ModPotions#registerBrewingRecipes}
     */
    public static final DeferredItem<PotionItem> COMPOUND_EROSION_POTION =
            ITEMS.register("compound_erosion_potion", () -> new PotionItem(new Item.Properties().stacksTo(1)));

    /** 喷溅型复方侵蚀药水：火药换出来的瓶型 */
    public static final DeferredItem<SplashPotionItem> COMPOUND_EROSION_SPLASH_POTION = ITEMS.register(
            "compound_erosion_splash_potion", () -> new SplashPotionItem(new Item.Properties().stacksTo(1)));

    /** 滞留型复方侵蚀药水：喷溅瓶再放龙息换出来的瓶型，落地留一片药水云 */
    public static final DeferredItem<LingeringPotionItem> COMPOUND_EROSION_LINGERING_POTION = ITEMS.register(
            "compound_erosion_lingering_potion", () -> new LingeringPotionItem(new Item.Properties().stacksTo(1)));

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
     * 易矿：{@link ModChronoOres#TRANSFORE_ORE} 挖下来的那一块，烧成暮色森林的转换粉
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
     * {@link com.dawnduskterminal.entity.TransformationPowderEntity}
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

    /**
     * 苍穹船：放到水、岩浆或不稳定液体上就能划走的那条船，实体见 {@link CanopyBoatEntity}
     *
     * <p>物品本身只负责摆船（{@link CanopyBoatItem}），漂浮与划水的判定全在实体与
     * {@code mixin/CanopyBoatFluidMixin} 里。形状照原版船取 4 格宽 2 格高（1.375 x 0.5625），
     * 所以身上最多坐两个人
     */
    public static final DeferredItem<CanopyBoatItem> CANOPY_BOAT =
            ITEMS.register("canopy_boat", () -> new CanopyBoatItem(new Item.Properties()));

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

    public static final DeferredItem<Item> HUI_INGOT = ITEMS.registerSimpleItem("hui_ingot", new Item.Properties());

    public static final DeferredItem<Item> DIRAC_INGOT = ITEMS.registerSimpleItem("dirac_ingot", new Item.Properties());

    // 生肉照腐肉那一套：吃下大概率给饥饿，已经饥饿时还会加重并附带中毒。熟肉是普通食物
    private static final FoodProperties RAW_GHAST_MEAT =
            new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).build();

    private static final FoodProperties COOKED_GHAST_MEAT =
            new FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build();

    /**
     * 高塔恶魂皮：恶魂类生物掉的那张皮，拿在手上是皮革，摆下去是 {@link ModBlocks#CARMINITE_GHAST_LEATHER}
     *
     * <p>图标照样走 {@code item/generated}（{@code models/item/carminite_ghast_leather.json} 没改），
     * 方块那一侧有自己的模型与六种随机朝向
     */
    public static final DeferredItem<BlockItem> CARMINITE_GHAST_LEATHER =
            ITEMS.registerSimpleBlockItem(ModBlocks.CARMINITE_GHAST_LEATHER);

    /** 活性恶魂皮：同上，摆下去是那条连纹的 {@link ModBlocks#CARMINITED_LEATHER} */
    public static final DeferredItem<BlockItem> CARMINITED_LEATHER =
            ITEMS.registerSimpleBlockItem(ModBlocks.CARMINITED_LEATHER);

    public static final DeferredItem<CarminiteGhastMeatItem> CARMINITE_GHAST_MEAT = ITEMS.register(
            "carminite_ghast_meat", () -> new CarminiteGhastMeatItem(new Item.Properties().food(RAW_GHAST_MEAT)));

    public static final DeferredItem<Item> COOKED_CARMIN_GHAST_MEAT =
            ITEMS.register("cooked_carmin_ghast_meat", () -> new Item(new Item.Properties().food(COOKED_GHAST_MEAT)));

    /** 权杖的弹药，也是合成材料 */
    public static final DeferredItem<Item> CARMINITE_BALL =
            ITEMS.registerSimpleItem("carminite_ball", new Item.Properties().rarity(Rarity.UNCOMMON));

    /** 「弦」的掉落物，贴图来自模型包里的 string.png */
    public static final DeferredItem<Item> STRING = ITEMS.registerSimpleItem("string", new Item.Properties());

    /**
     * 高塔恶魂的刷怪蛋
     *
     * <p>走 NeoForge 的 {@link DeferredSpawnEggItem}：原版 {@code SpawnEggItem} 的构造器要一个现成的
     * {@code EntityType}，而物品注册跑在实体类型之前；这个子类收的是 {@code Supplier}，
     * 第一次真正取值（放生、刷怪箱、创造栏取色）时注册表已经就绪，同时它自己把发射器行为与
     * 两层染色的注册也接上了，不用另写客户端代码
     *
     * <p>两个颜色就是 {@code template_spawn_egg} 的两层染色：底与斑点。取的是高塔恶魂贴图上的
     * 暮紫与骨白，弦取的是它脚下传送门流体的紫（{@code 0x7F159E}，见 {@code PortalFluidExtensions}）
     * 与流体上那层浅色高光
     */
    public static final DeferredItem<DeferredSpawnEggItem> FOREST_RANGER_SPAWN_EGG = ITEMS.register(
            "forest_ranger_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FOREST_RANGER, 0x36462E, 0xB7A483, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> TOWER_GHAST_SPAWN_EGG = ITEMS.register(
            "tower_ghast_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.TOWER_GHAST, 0x4A3B5C, 0xD8C6A0, new Item.Properties()));

    /** 只肯放在传送门流体边上，见 {@link StringSpawnEggItem} */
    public static final DeferredItem<StringSpawnEggItem> STRING_SPAWN_EGG = ITEMS.register(
            "string_spawn_egg",
            () -> new StringSpawnEggItem(ModEntities.STRING, 0x7F159E, 0xE6D5F5, new Item.Properties()));

    /**
     * 「恶果」的刷怪蛋
     *
     * <p>两层染色取它那张 64x64 贴图上的暗红果肉（{@code 0x5B1420}）与米白果皮（{@code 0xF0DCD2}）
     */
    public static final DeferredItem<DeferredSpawnEggItem> GHASTFRUITY_SPAWN_EGG = ITEMS.register(
            "ghastfruity_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GHASTFRUITY, 0x5B1420, 0xF0DCD2, new Item.Properties()));

    /** 「大恶魂」的刷怪蛋：两层染色取它那张 128x128 贴图上的暗红（{@code 0x4A0F18}）与灰白（{@code 0xC9C2BD}） */
    public static final DeferredItem<DeferredSpawnEggItem> GHAST_ELITE_SPAWN_EGG = ITEMS.register(
            "ghast_elite_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GHAST_ELITE, 0x4A0F18, 0xC9C2BD, new Item.Properties()));

    /**
     * 「活盔甲」的刷怪蛋
     *
     * <p>这只生物暂时不自然生成，刷怪蛋是唯一能随手放出它的东西。两层染色取暮色森林骑士金属那身甲
     * 的甲片灰（{@code 0x6E7377}）与月光白（{@code 0xE8E4D8}）—— 它的默认外观就是一副空着的盔甲
     */
    public static final DeferredItem<DeferredSpawnEggItem> LIVING_ARMOR_SPAWN_EGG = ITEMS.register(
            "living_armor_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.LIVING_ARMOR, 0x6E7377, 0xE8E4D8, new Item.Properties()));

    /**
     * 「虚像」的刷怪蛋
     *
     * <p>两层染色取传送门流体的紫（{@code 0x7F159E}）与泪滴的蓝白（{@code 0xC7E8F5}）。
     * 它可以自然生成，刷怪蛋只是另一条随手放出它的路
     */
    public static final DeferredItem<DeferredSpawnEggItem> VIRTUAL_IMAGE_SPAWN_EGG = ITEMS.register(
            "virtual_image_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.VIRTUAL_IMAGE, 0x7F159E, 0xC7E8F5, new Item.Properties()));

    public static final DeferredItem<CarminiteStaffItem> CARMINITE_MOLYBDENUM_REACTOR_STAFF = ITEMS.register(
            "carminite_molybdenum_reactor_staff",
            () -> new CarminiteStaffItem(
                    new Item.Properties().durability(128).attributes(CarminiteStaffItem.createAttributes())));

    /**
     * 棱镜权杖：右键一条瞬时射线，打中之后再分叉，见 {@link PrismStaffItem}
     *
     * <p>没有近战属性：它的 8 点伤害是射线打的，不是挥出去的那一下
     */
    public static final DeferredItem<PrismStaffItem> PRISM_STAFF = ITEMS.register(
            "prism_staff", () -> new PrismStaffItem(new Item.Properties().durability(PrismStaffItem.DURABILITY)));

    public static final DeferredItem<TearsOfBloodItem> TEARS_OF_BLOOD =
            ITEMS.register("tears_of_blood", () -> new TearsOfBloodItem(new Item.Properties().durability(200)));

    /**
     * 火箭机弩：按住右键每 0.5 秒消耗一枚烟花火箭、打出一发随机烟花火箭，见 {@link FireworkMachineBowItem}
     *
     * <p>耐久 465，与原版弩相同；每发扣 3 点，也就是原版弩打烟花火箭的 {@code getDurabilityUse}。
     * 有耐久就同时满足原版 {@code Item#isEnchantable} 的两条（不可堆叠、带最大耐久），不用再另开判据
     */
    public static final DeferredItem<FireworkMachineBowItem> FIREWORK_MACHINEBOW = ITEMS.register(
            "firework_machinebow",
            () -> new FireworkMachineBowItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(FireworkMachineBowItem.DURABILITY)
                    .rarity(Rarity.UNCOMMON)));

    /**
     * 西瓜炮：右键消耗一个西瓜，射出一格大的西瓜炮弹，见 {@link FruitGunItem}
     *
     * <p>耐久 256，每发扣 1 点；2 秒冷却由物品自己的 {@code use} 上。{@code durability} 同时把
     * 堆叠上限设成 1，所以不必再写 {@code stacksTo}
     */
    public static final DeferredItem<FruitGunItem> MELONGUN = ITEMS.register(
            "melongun",
            () -> new FruitGunItem(FruitKind.MELON, new Item.Properties().durability(FruitGunItem.DURABILITY)));

    /** 南瓜炮：与西瓜炮同一套发射逻辑，弹药换成南瓜，见 {@link FruitGunItem} */
    public static final DeferredItem<FruitGunItem> PUMPKINGUN = ITEMS.register(
            "pumpkingun",
            () -> new FruitGunItem(FruitKind.PUMPKIN, new Item.Properties().durability(FruitGunItem.DURABILITY)));

    // T2 护甲，数值在 ModArmorMaterials 里，四件穿齐时每件自己续生命恢复
    public static final DeferredItem<ScarletMolybdArmorItem> SCARLET_MOLYBD_HELMET =
            armor("scarlet_molybd_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<ScarletMolybdArmorItem> SCARLET_MOLYBD_CHESTPLATE =
            armor("scarlet_molybd_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ScarletMolybdArmorItem> SCARLET_MOLYBD_LEGGINGS =
            armor("scarlet_molybd_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ScarletMolybdArmorItem> SCARLET_MOLYBD_BOOTS =
            armor("scarlet_molybd_boots", ArmorItem.Type.BOOTS);

    public static final DeferredItem<BlockItem> CHRONO_CRUST = ITEMS.registerSimpleBlockItem(ModBlocks.CHRONO_CRUST);

    public static final DeferredItem<BlockItem> EXPERIMENT_001 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_001);

    /** 试验物品 004：那台熔炉的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_004} */
    public static final DeferredItem<BlockItem> EXPERIMENT_004 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_004);

    /** 试验物品 019：那丛植物的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_019} */
    public static final DeferredItem<BlockItem> EXPERIMENT_019 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_019);

    /**
     * 试验物品 012：那只杯子的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_012}
     *
     * <p>拿着它点已经摆下的杯子就是再叠一只，这条在 {@link com.dawnduskterminal.block.Experiment012Block}
     * 的 {@code canBeReplaced} 与 {@code getStateForPlacement} 上，物品这边不用另写
     */
    public static final DeferredItem<BlockItem> EXPERIMENT_012 = ITEMS.register(
            "experiment_012", () -> new Experiment012Item(ModBlocks.EXPERIMENT_012.get(), new Item.Properties()));

    /** 试验物品 051：拆解台那台机器的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_051} */
    public static final DeferredItem<BlockItem> EXPERIMENT_051 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_051);

    /** 115 再生机：照着 115 补片速度产 115 的那台机器，放下来就是 {@link ModBlocks#E_115_REGENERATOR} */
    public static final DeferredItem<BlockItem> E_115_REGENERATOR =
            ITEMS.registerSimpleBlockItem(ModBlocks.E_115_REGENERATOR);

    /** 试验物品 052：那颗方雷的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_052} */
    public static final DeferredItem<BlockItem> EXPERIMENT_052 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_052);

    public static final DeferredItem<BlockItem> EXPERIMENT_056 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_056);

    /**
     * 试验物品 059：铂催化网格的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_059}
     *
     * <p>描述行「铂催化网格」走 {@code item.dawnduskterminal.experiment_059.desc}：名字仍旧是
     * 「试验物品059」，与其它带描述的那几件一致（057 是回转之书、061 是失败的肉块、
     * 066 是恶魂陷阱）。方块自己那一份 {@code block.dawnduskterminal.experiment_059} 只管名字
     */
    public static final DeferredItem<BlockItem> EXPERIMENT_059 = ITEMS.register(
            "experiment_059", () -> new BlockItem(ModBlocks.EXPERIMENT_059.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(
                        ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.dawnduskterminal.experiment_059.desc")
                            .withStyle(ChatFormatting.GRAY));
                }
            });

    /** 试验物品 065：那台让人打不出伤害的机器的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_065} */
    public static final DeferredItem<BlockItem> EXPERIMENT_065 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_065);

    /** 试验物品 069：那台让方块更新不处理的机器的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_069} */
    public static final DeferredItem<BlockItem> EXPERIMENT_069 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_069);

    /** 试验物品 076：那个每个面每一刻都在换贴图的异常方块的物品形态，放下来就是 {@link ModBlocks#EXPERIMENT_076} */
    public static final DeferredItem<BlockItem> EXPERIMENT_076 =
            ITEMS.registerSimpleBlockItem(ModBlocks.EXPERIMENT_076);

    /** 红篝火：那堆压着砷铅铁火焰的红木头，放下来就是 {@link ModBlocks#CAMP_CARMINITE_FIRE} */
    public static final DeferredItem<BlockItem> CAMP_CARMINITE_FIRE =
            ITEMS.registerSimpleBlockItem(ModBlocks.CAMP_CARMINITE_FIRE);

    /**
     * 反建器二型：照暮色森林反建器做的那台机器的物品形态，放下来就是 {@link ModBlocks#ANTIBUILDER_TYPE2}
     */
    public static final DeferredItem<BlockItem> ANTIBUILDER_TYPE2 =
            ITEMS.registerSimpleBlockItem(ModBlocks.ANTIBUILDER_TYPE2);

    /**
     * 反建方块二型：反建器二型的场里生出来的那一块的物品形态，放下来就是
     * {@link ModBlocks#ANTIBUILD_BLOCK_TYPE2}
     *
     * <p>暮色森林的 {@code antibuilt_block} 没有物品形态，这一块有：主栏目里直接拿得到，
     * 不必为了摆一块去场里炸出来。挖掉仍然什么都不掉
     */
    public static final DeferredItem<BlockItem> ANTIBUILD_BLOCK_TYPE2 =
            ITEMS.registerSimpleBlockItem(ModBlocks.ANTIBUILD_BLOCK_TYPE2);

    /**
     * 砷铅铁建造器二型：照暮色森林砷铅铁建造器做的那台机器的物品形态，放下来就是
     * {@link ModBlocks#TOWERDEV_BUILDER_TYPE2}
     *
     * <p>暮色森林那一台本来就有物品形态（{@code twilightforest:carminite_builder}），这一台照办
     */
    public static final DeferredItem<BlockItem> TOWERDEV_BUILDER_TYPE2 =
            ITEMS.registerSimpleBlockItem(ModBlocks.TOWERDEV_BUILDER_TYPE2);

    /**
     * 砷铅铁构建方块二型：建造器二型建出来的那一格的物品形态，放下来就是
     * {@link ModBlocks#TOWERDEV_BUILT_TYPE2}，摆下的那一档是暗的（{@code on=false}）
     *
     * <p>暮色森林的 {@code built_block} 没有物品形态、也挖不出东西；这一块两样都有，
     * 主栏目里直接拿得到，挖掉掉自己
     */
    public static final DeferredItem<BlockItem> TOWERDEV_BUILT_TYPE2 =
            ITEMS.registerSimpleBlockItem(ModBlocks.TOWERDEV_BUILT_TYPE2);

    /**
     * 试验物品 104 一口的数值：10 与 0.6，也就是 10 点饥饿、饱食度 12.0，等于两块烤马铃薯
     * （一块烤马铃薯是 5 与 0.6，即 5 点饥饿、饱食度 6.0）
     *
     * <p>一个 104 能吃两口，两口合起来 20 点饥饿、饱食度 24.0，等于四块烤马铃薯
     */
    private static final FoodProperties EXPERIMENT_104_BITE =
            new FoodProperties.Builder().nutrition(10).saturationModifier(0.6F).build();

    /**
     * 试验物品 104 的半块：第二口，嚼完东西就没了
     *
     * <p>必须写在 {@link #EXPERIMENT_104} 前面：104 的食物属性在注册回调里现取半块的物品栈
     * （{@code usingConvertsTo}），那时半块得已经在注册表里，而 {@code DeferredRegister} 是照插入顺序注册的
     */
    public static final DeferredItem<Item> EXPERIMENT_104_HALF = ITEMS.register(
            "experiment_104_half",
            () -> new Item(new Item.Properties().stacksTo(1).food(EXPERIMENT_104_BITE)));

    /**
     * 试验物品 104：一个能吃两口，不可堆叠
     *
     * <p>第一口把剩下那半换成 {@link #EXPERIMENT_104_HALF}：{@code usingConvertsTo} 与原版蜂蜜瓶换玻璃瓶
     * 走同一条路（{@code Player#eat} 里换栈），第二口连半块一起嚼掉
     */
    public static final DeferredItem<Item> EXPERIMENT_104 = ITEMS.register(
            "experiment_104",
            () -> new Item(new Item.Properties()
                    .stacksTo(1)
                    .food(new FoodProperties.Builder()
                            .nutrition(10)
                            .saturationModifier(0.6F)
                            .usingConvertsTo(EXPERIMENT_104_HALF)
                            .build())));

    /**
     * 试验物品 114：能吃能摆
     *
     * <p>食物数值 32 与 0.3 就是 8 份暮色森林试验物品 115（一份 4 与 0.3），摆下来的那一块每片也是 4 与 0.3，
     * 所以吃一个 114、吃光一块摆着的 114、吃 8 个 115 是同一件事
     */
    public static final DeferredItem<Experiment114Item> EXPERIMENT_114 = ITEMS.register(
            "experiment_114",
            () -> new Experiment114Item(
                    ModBlocks.EXPERIMENT_114.get(),
                    new Item.Properties()
                            .food(new FoodProperties.Builder()
                                    .nutrition(Experiment114Item.NUTRITION)
                                    .saturationModifier(Experiment114Item.SATURATION_MODIFIER)
                                    .build())));

    /**
     * 七种可疑蛋糕（{@code sus_<口味>_cake}）：暮色森林试验物品 115 的衍生物，能吃能摆
     *
     * <p>一个物品就是一片，一片的食物数值由方块那边的 {@link SusCakeBlock#serving()} 给：默认 6 点饥饿、
     * 4 点饱和度，血橙与红丝绒是 8 点饥饿、8 点饱和度；115 是一片 4 与 0.3（2.4 点）。摆下来是只剩 1 片的方块，
     * 一块满的蛋糕就是 8 片
     *
     * <p>方块与物品两边都按 {@link ModBlocks#SUS_CAKE_FLAVORS} 生成，ID 一一对应
     */
    private static final Map<String, DeferredItem<SusCakeItem>> SUS_CAKES = registerSusCakes();

    /** 七种可疑蛋糕的物品，键是完整注册 ID（{@code sus_<口味>_cake}），顺序同 {@link ModBlocks#SUS_CAKE_FLAVORS} */
    public static Map<String, DeferredItem<SusCakeItem>> susCakes() {
        return SUS_CAKES;
    }

    private static Map<String, DeferredItem<SusCakeItem>> registerSusCakes() {
        Map<String, DeferredItem<SusCakeItem>> map = new LinkedHashMap<>();
        ModBlocks.susCakes()
                .forEach((id, block) -> map.put(id, ITEMS.register(id, () -> {
                    SusCakeBlock cake = block.get();
                    SusCakeBlock.Serving serving = cake.serving();
                    return new SusCakeItem(
                            cake,
                            new Item.Properties()
                                    .food(new FoodProperties.Builder()
                                            .nutrition(serving.nutrition())
                                            .saturationModifier(serving.saturationModifier())
                                            .build()));
                })));
        return Collections.unmodifiableMap(map);
    }

    /** 红丝绒那一块在 {@link ModBlocks#susCakes()} 里的键，试验物品 107 用它 */
    private static final String RED_VELVET_CAKE = "sus_redvelvet_cake";

    /**
     * 试验物品 107：整块的可疑的红丝绒蛋糕
     *
     * <p>一件方块物品，不带食物组件：右键摆下来的就是满的 8 片（{@code omnomnom=0}，一片那件摆下来只剩 1 片），
     * 要吃就照方块那一套一片一片吃。行为在 {@link Experiment107Item}，方块仍是 {@code sus_redvelvet_cake}
     */
    public static final DeferredItem<Experiment107Item> EXPERIMENT_107 = ITEMS.register(
            "experiment_107",
            () -> new Experiment107Item(
                    ModBlocks.susCakes().get(RED_VELVET_CAKE).get(), new Item.Properties()));

    /**
     * 一幅画的物品形态：注册名、实体类型与变体三处一路传下去，免得三张表各写一份而走岔
     *
     * <p>后两个参数用 {@link Supplier} 而不是直接传值：物品注册跑在实体类型之前，
     * 这一句若是当场取 {@code ModEntities} 与 {@code ModPaintingVariants} 的字段，
     * 就会把这两个类在 {@code ModItems} 的静态初始化中途拉起来，
     * 而它们反过来读 {@code ModItems.PAINTING_*}，那时还都是 null
     */
    private static DeferredItem<GhastPaintingItem> painting(
            String name,
            Supplier<DeferredHolder<EntityType<?>, EntityType<GhastPaintingEntity>>> type,
            Supplier<ModPaintingVariants.Kind> kind) {
        return ITEMS.register(name, () -> new GhastPaintingItem(new Item.Properties(), type.get(), kind.get()));
    }

    private static DeferredItem<ScarletMolybdArmorItem> armor(String name, ArmorItem.Type type) {
        return ITEMS.register(
                name,
                () -> new ScarletMolybdArmorItem(
                        ModArmorMaterials.SCARLET_MOLYBDENUM,
                        type,
                        new Item.Properties().durability(type.getDurability(37))));
    }

    private ModItems() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
