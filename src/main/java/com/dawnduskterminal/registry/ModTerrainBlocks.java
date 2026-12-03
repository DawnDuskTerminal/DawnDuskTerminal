package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.block.CharnockiteLichenBlock;
import com.dawnduskterminal.block.ClimbableHollowLogBlock;
import com.dawnduskterminal.block.CountertopBlock;
import com.dawnduskterminal.block.FairyDianthusBlock;
import com.dawnduskterminal.block.FairyDianthusSmallBlock;
import com.dawnduskterminal.block.GhoflowerBlock;
import com.dawnduskterminal.block.HorizontalHollowLogBlock;
import com.dawnduskterminal.block.LichenSheetBlock;
import com.dawnduskterminal.block.LunarGhoflowerBlock;
import com.dawnduskterminal.block.MimicBlock;
import com.dawnduskterminal.block.MoonflowerBlock;
import com.dawnduskterminal.block.MoonflowerStemBlock;
import com.dawnduskterminal.block.NightGlowBushBlock;
import com.dawnduskterminal.block.PottedFlowerBlock;
import com.dawnduskterminal.block.SunflowerBlock;
import com.dawnduskterminal.block.SunflowerStemBlock;
import com.dawnduskterminal.block.VerticalHollowLogBlock;
import com.dawnduskterminal.block.WroughtIronGlassBlock;
import com.dawnduskterminal.block.WroughtIronGlassTrapdoorBlock;
import com.dawnduskterminal.item.FairyDianthusItem;
import com.dawnduskterminal.item.FairyHaniwaItem;
import com.dawnduskterminal.item.GhoflowerItem;
import com.dawnduskterminal.item.HollowLogItem;
import com.dawnduskterminal.item.StellariaVegesItem;
import com.dawnduskterminal.world.CanopyFrostLayerBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GlowLichenBlock;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Optional;

public final class ModTerrainBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);

    public static final DeferredBlock<SnowyDirtBlock> ROSY_GRASS =
            BLOCKS.registerBlock("rosy_grass", SnowyDirtBlock::new, grassBlock());

    public static final DeferredBlock<Block> ROSY_DIRT = BLOCKS.registerSimpleBlock("rosy_dirt", dirt());

    public static final DeferredBlock<Block> CANOPY_STONE =
            BLOCKS.registerSimpleBlock("canopy_stone", stone(MapColor.STONE, 2.5F));

    public static final DeferredBlock<Block> OCHRE =
            BLOCKS.registerSimpleBlock("ochre_block", stone(MapColor.DIRT, 2.5F));

    public static final DeferredBlock<Block> GREENSCHIST =
            BLOCKS.registerSimpleBlock("greenschist", stone(MapColor.QUARTZ, 2.5F));

    // 切制绿片岩：绿片岩在石切机上切出来的装饰方块。属性与绿片岩同档，贴图是切面那一张；
    // 与绿片岩本体不同，它不做四条随机旋转——那四条是给自然石头铺出来的地形做变化的，
    // 玩家摆下来的方块转起来只会看起来歪
    public static final DeferredBlock<Block> CUT_GREENSCHIST =
            BLOCKS.registerSimpleBlock("cut_greenschist", stone(MapColor.QUARTZ, 2.5F));

    public static final DeferredBlock<Block> ECLOGITE =
            BLOCKS.registerSimpleBlock("eclogite", stone(MapColor.STONE, 5.0F));

    public static final DeferredBlock<Block> CHARNOCKITE =
            BLOCKS.registerSimpleBlock("charnockite", stone(MapColor.DEEPSLATE, 5.0F, SoundType.DEEPSLATE));

    public static final DeferredBlock<CharnockiteLichenBlock> CHARNOCKITE_LICHEN = BLOCKS.registerBlock(
            "charnockite_lichen",
            CharnockiteLichenBlock::new,
            stone(MapColor.DEEPSLATE, 5.0F, SoundType.DEEPSLATE).lightLevel(state -> 4));

    public static final DeferredBlock<LichenSheetBlock> LICHEN_SHEET = BLOCKS.registerBlock(
            "lichen_sheet", LichenSheetBlock::new, copied(Blocks.GLOW_LICHEN).lightLevel(GlowLichenBlock.emission(4)));

    // 天衣：地衣片的天空版本。除贴图以外与地衣片完全相同——同一个方块类、同一套多面附着与蔓延、
    // 同样自带光照 4，所以它沿用原版发光地衣的配置特征类型，只挂在天门群系（floatrees）
    public static final DeferredBlock<LichenSheetBlock> SKY_LICHEN = BLOCKS.registerBlock(
            "sky_lichen", LichenSheetBlock::new, copied(Blocks.GLOW_LICHEN).lightLevel(GlowLichenBlock.emission(4)));

    public static final DeferredBlock<MimicBlock> MIMIC = BLOCKS.registerBlock(
            "mimic",
            MimicBlock::new,
            copied(Blocks.GLOW_LICHEN)
                    .lightLevel(state -> 0)
                    .strength(2.5F)
                    .sound(SoundType.STONE)
                    .noLootTable());

    public static final DeferredBlock<Block> TWILIGHT_STONE =
            BLOCKS.registerSimpleBlock("twilight_stone", stone(MapColor.TERRACOTTA_GRAY, 2.5F));

    public static final DeferredBlock<Block> ROAD_SAND = BLOCKS.registerSimpleBlock("road_sand", copied(Blocks.SAND));

    public static final DeferredBlock<Block> UNCONSCIOUS_SAND =
            BLOCKS.registerSimpleBlock("unconscious_sand", copied(Blocks.RED_SAND));

    public static final DeferredBlock<Block> SILTSTONE =
            BLOCKS.registerSimpleBlock("siltstone", stone(MapColor.TERRACOTTA_WHITE, 1.5F));

    // 橙大理石：石岸群系的整层地表。属性与粉砂岩同档——硬度 1.5、爆炸抗性 9、石头音效，
    // 地图色取陶瓦那一档的橙，与贴图的暖色基调一致
    public static final DeferredBlock<Block> ORANGE_MARBLE =
            BLOCKS.registerSimpleBlock("orange_marble", stone(MapColor.TERRACOTTA_ORANGE, 1.5F));

    // 用 HalfTransparentBlock，也就是原版冰和原版玻璃共同继承的那个类
    // （IceBlock 继承 HalfTransparentBlock，TransparentBlock 继承 HalfTransparentBlock，玻璃是
    // TransparentBlock）。它存在只为一个原因：Block.shouldRenderFace 先问
    // `state.skipRendering(neighbourState, side)`，而 HalfTransparentBlock 在邻居就是同一种方块时回答
    // 「跳过」，正好剔掉两个相邻半透明立方体之间的内部面
    //
    // 普通 Block 没别的地方能拿到这个剔除：Block.shouldRenderFace 再往下的体素形状分支只有邻居
    // `canOcclude()` 时才会走到，而半透明整方块必须是 noOcclusion（见下面 FRAGILE_CANOPY 的说明），
    // 所以两个相邻苍穹方块之间的每个面都会被画出来，一整块苍穹的内部会像幽灵网格
    public static final DeferredBlock<HalfTransparentBlock> FROZEN_CANOPY =
            BLOCKS.registerBlock("frozen_canopy", HalfTransparentBlock::new, copied(Blocks.ICE));

    // 它的贴图（fragile_canopy.png，alpha 统一 204/255）和方块模型
    // （models/block/fragile_canopy.json，"render_type": "minecraft:translucent"）把它放进了半透明区块
    // 层，所以它必须像原版其它半透明整方块（玻璃 冰 蜂蜜 史莱姆）一样 noOcclusion：会遮挡的方块会剔除
    // 邻居的面，而没画出来的面就是一个洞，能直接看穿半透明方块
    public static final DeferredBlock<HalfTransparentBlock> FRAGILE_CANOPY = BLOCKS.registerBlock(
            "fragile_canopy",
            HalfTransparentBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(0.4F)
                    .sound(SoundType.GLASS)
                    .noOcclusion());

    // 不用 SnowLayerBlock 本身：原版雪层只要本格方块光照高于 11 就会自己融化掉，而本维度的海洋 含水层
    // 泉都是光照 15 的 portal_fluid，水边的雪层会全部蒸发。CanopyFrostLayerBlock 只砍掉这个融化
    public static final DeferredBlock<CanopyFrostLayerBlock> CANOPY_FROST =
            BLOCKS.registerBlock("canopy_frost", CanopyFrostLayerBlock::new, snowLayer());

    public static final DeferredBlock<Block> CANOPY_FROST_BLOCK = BLOCKS.registerSimpleBlock(
            "canopy_frost_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.5F, 3.0F)
                    .sound(SoundType.SNOW));

    public static final DeferredBlock<Block> CHAOS_STONE = BLOCKS.registerSimpleBlock(
            "chaos_stone",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()
                    .strength(25.0F, 1200.0F)
                    .sound(SoundType.STONE));

    public static final DeferredBlock<Block> BLAZING_BLOCK = BLOCKS.registerSimpleBlock(
            "blazing_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .requiresCorrectToolForDrops()
                    .strength(3.0F, 9.0F)
                    .lightLevel(state -> 15)
                    .sound(SoundType.BASALT));

    public static final DeferredItem<BlockItem> ROSY_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ROSY_GRASS);
    public static final DeferredItem<BlockItem> ROSY_DIRT_ITEM = ITEMS.registerSimpleBlockItem(ROSY_DIRT);
    public static final DeferredItem<BlockItem> CANOPY_STONE_ITEM = ITEMS.registerSimpleBlockItem(CANOPY_STONE);
    public static final DeferredItem<BlockItem> OCHRE_ITEM = ITEMS.registerSimpleBlockItem(OCHRE);
    public static final DeferredItem<BlockItem> GREENSCHIST_ITEM = ITEMS.registerSimpleBlockItem(GREENSCHIST);
    public static final DeferredItem<BlockItem> CUT_GREENSCHIST_ITEM = ITEMS.registerSimpleBlockItem(CUT_GREENSCHIST);
    public static final DeferredItem<BlockItem> ECLOGITE_ITEM = ITEMS.registerSimpleBlockItem(ECLOGITE);
    public static final DeferredItem<BlockItem> CHARNOCKITE_ITEM = ITEMS.registerSimpleBlockItem(CHARNOCKITE);
    public static final DeferredItem<BlockItem> CHARNOCKITE_LICHEN_ITEM =
            ITEMS.registerSimpleBlockItem(CHARNOCKITE_LICHEN);
    public static final DeferredItem<BlockItem> LICHEN_SHEET_ITEM = ITEMS.registerSimpleBlockItem(LICHEN_SHEET);
    public static final DeferredItem<BlockItem> SKY_LICHEN_ITEM = ITEMS.registerSimpleBlockItem(SKY_LICHEN);
    public static final DeferredItem<BlockItem> MIMIC_ITEM = ITEMS.registerSimpleBlockItem(MIMIC);
    public static final DeferredItem<BlockItem> TWILIGHT_STONE_ITEM = ITEMS.registerSimpleBlockItem(TWILIGHT_STONE);
    public static final DeferredItem<BlockItem> ROAD_SAND_ITEM = ITEMS.registerSimpleBlockItem(ROAD_SAND);
    public static final DeferredItem<BlockItem> UNCONSCIOUS_SAND_ITEM = ITEMS.registerSimpleBlockItem(UNCONSCIOUS_SAND);
    public static final DeferredItem<BlockItem> SILTSTONE_ITEM = ITEMS.registerSimpleBlockItem(SILTSTONE);
    public static final DeferredItem<BlockItem> ORANGE_MARBLE_ITEM = ITEMS.registerSimpleBlockItem(ORANGE_MARBLE);
    public static final DeferredItem<BlockItem> FROZEN_CANOPY_ITEM = ITEMS.registerSimpleBlockItem(FROZEN_CANOPY);
    public static final DeferredItem<BlockItem> FRAGILE_CANOPY_ITEM = ITEMS.registerSimpleBlockItem(FRAGILE_CANOPY);
    public static final DeferredItem<BlockItem> CANOPY_FROST_ITEM = ITEMS.registerSimpleBlockItem(CANOPY_FROST);
    public static final DeferredItem<BlockItem> CANOPY_FROST_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem(CANOPY_FROST_BLOCK);
    public static final DeferredItem<BlockItem> CHAOS_STONE_ITEM = ITEMS.register(
            CHAOS_STONE.getId().getPath(), () -> new BlockItem(CHAOS_STONE.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(
                        ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.dawnduskterminal.chaos_stone.lore")
                            .withStyle(ChatFormatting.GRAY));
                }
            });
    public static final DeferredItem<BlockItem> BLAZING_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(BLAZING_BLOCK);

    // 暮色森林塔木镶边。实心整方块，连接纹理边框由 MountedTowerWoodModel 在客户端绘制，方块本身是普通
    // Block。硬度 3，爆炸抗性 9，徒手可挖（掉落自身），挂进 mineable/axe 标签以便用斧更快
    public static final DeferredBlock<Block> MOUNTED_TOWERWOOD = BLOCKS.registerSimpleBlock(
            "mounted_towerwood",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(3.0F, 9.0F)
                    .sound(SoundType.WOOD));

    public static final DeferredItem<BlockItem> MOUNTED_TOWERWOOD_ITEM =
            ITEMS.registerSimpleBlockItem(MOUNTED_TOWERWOOD);

    // 暮色森林塔木梁。连接纹理与 mounted_towerwood 一样用 47 格图集
    public static final DeferredBlock<Block> ENCASED_TOWERBEAM = BLOCKS.registerSimpleBlock(
            "encased_towerbeam",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(3.0F, 9.0F)
                    .sound(SoundType.WOOD));

    public static final DeferredItem<BlockItem> ENCASED_TOWERBEAM_ITEM =
            ITEMS.registerSimpleBlockItem(ENCASED_TOWERBEAM);

    // 錾制塔木梁与警示塔木。跟封装塔木梁一个路子：整方块、六个面全走 47 格图集，只是各换一张图集，所以依旧套
    // MountedTowerWoodModel；图集互不相干，故两者都只跟同种方块接
    public static final DeferredBlock<Block> CHISELED_TOWERBEAM = BLOCKS.registerSimpleBlock(
            "chiseled_towerbeam",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(3.0F, 9.0F)
                    .sound(SoundType.WOOD));

    public static final DeferredItem<BlockItem> CHISELED_TOWERBEAM_ITEM =
            ITEMS.registerSimpleBlockItem(CHISELED_TOWERBEAM);

    public static final DeferredBlock<Block> WARNING_TOWERWOOD = BLOCKS.registerSimpleBlock(
            "warning_towerwood",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(3.0F, 9.0F)
                    .sound(SoundType.WOOD));

    public static final DeferredItem<BlockItem> WARNING_TOWERWOOD_ITEM =
            ITEMS.registerSimpleBlockItem(WARNING_TOWERWOOD);

    // 黑木台面与去皮黑木台面。两块共用同一张顶面：顶面贴的是封装塔木梁那张 8x8 图集，连接纹理由
    // CountertopModel 在客户端按「邻居是不是台面」裁格，方块本身不存连接状态；侧面与底面各是两张
    // 16x16 单图。属性同原木一档：硬度 2、木头音效、徒手可挖（掉落自身），挂进 mineable/axe 以便用斧更快
    public static final DeferredBlock<CountertopBlock> DARK_LOG_COUNTERTOP =
            BLOCKS.registerBlock("dark_log_countertop", CountertopBlock::new, countertop());

    public static final DeferredBlock<CountertopBlock> STRIPPED_DARK_LOG_COUNTERTOP =
            BLOCKS.registerBlock("stripped_dark_log_countertop", CountertopBlock::new, countertop());

    public static final DeferredItem<BlockItem> DARK_LOG_COUNTERTOP_ITEM =
            ITEMS.registerSimpleBlockItem(DARK_LOG_COUNTERTOP);
    public static final DeferredItem<BlockItem> STRIPPED_DARK_LOG_COUNTERTOP_ITEM =
            ITEMS.registerSimpleBlockItem(STRIPPED_DARK_LOG_COUNTERTOP);

    // 锻铁玻璃。是一种玻璃，所以方块类直接用原版玻璃那一支（TransparentBlock：视觉形状为空、天光直穿、
    // 亮度按满亮给），属性逐条照抄原版 Blocks.GLASS 的注册参数——0.3 硬度、GLASS 音效、HAT 乐器，
    // 四条 never 分别关掉刷怪 红石导通 窒息 遮挡视线，noOcclusion 则是半透明整方块的硬要求
    // （会遮挡的方块会剔除邻居的面，没画出来的面就是一个洞）
    //
    // 竖直方向的连接纹理由 WroughtIronGlassModel 在客户端画，方块本身不存连接状态；
    // 同种方块之间的内部面由 HalfTransparentBlock 的 skipRendering 剔掉，柱子只留最外一圈
    public static final DeferredBlock<TransparentBlock> WROUGHT_IRON_GLASS = BLOCKS.registerBlock(
            "wrought_iron_glass",
            WroughtIronGlassBlock::new,
            BlockBehaviour.Properties.of()
                    .instrument(NoteBlockInstrument.HAT)
                    .strength(0.3F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn(Blocks::never)
                    // 原版玻璃这三条写的是 Blocks::never，但 3 参的那个 never 在 Blocks 里是 private，
                    // 只有 4 参的刷怪版本是 public，所以红石导通 窒息 遮挡视线三条只能自己写 lambda
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    public static final DeferredItem<BlockItem> WROUGHT_IRON_GLASS_ITEM =
            ITEMS.registerSimpleBlockItem(WROUGHT_IRON_GLASS);

    // 锻铁玻璃的活板门。状态与开合逻辑全走原版 TrapDoorBlock（facing/half/open/powered/waterlogged），
    // 方块组是 BlockSetType.IRON，所以空手点不开、只吃红石，开合声是铁那一档；
    // 方块属性照上一件玻璃给：0.3 硬度、GLASS 音效、HAT 乐器、三条 never 与 noOcclusion。
    // 纹理分两套：两块 16x16 的大面用整张九宫图（由 WroughtIronGlassModel 按竖直连接裁格），
    // 四条薄边用拆出来的单面图 block/wrought_iron_glass_single 最前几行像素，见
    // WroughtIronGlassTrapdoorBlock 的类注释
    public static final DeferredBlock<WroughtIronGlassTrapdoorBlock> WROUGHT_IRON_GLASS_TRAPDOOR = BLOCKS.registerBlock(
            "wrought_iron_glass_trapdoor",
            WroughtIronGlassTrapdoorBlock::new,
            BlockBehaviour.Properties.of()
                    .instrument(NoteBlockInstrument.HAT)
                    .strength(0.3F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn(Blocks::never)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    public static final DeferredItem<BlockItem> WROUGHT_IRON_GLASS_TRAPDOOR_ITEM =
            ITEMS.registerSimpleBlockItem(WROUGHT_IRON_GLASS_TRAPDOOR);

    public static final DeferredBlock<Block> SCARLET_MOLYBDENUM_ORE =
            BLOCKS.registerSimpleBlock("scarlet_molybdenum_ore", stone(MapColor.COLOR_RED, 2.5F));

    public static final DeferredItem<BlockItem> SCARLET_MOLYBDENUM_ORE_ITEM =
            ITEMS.registerSimpleBlockItem(SCARLET_MOLYBDENUM_ORE);

    public static final DeferredBlock<RotatedPillarBlock> SKYGATE_PINE_LOG =
            BLOCKS.registerBlock("skygate_pine_log", RotatedPillarBlock::new, log(MapColor.COLOR_GREEN));

    // 去皮原木。方块本身只换了贴图，原木到去皮原木的映射不写在代码里：NeoForge 用数据包
    // data/neoforge/data_maps/block/strippables.json 顶掉了原版 AxeItem 的静态表
    // （NeoForgeDataMaps.STRIPPABLES），所以这里既不用 mixin 也不用反射去改 AxeItem。
    // 注意路径的命名空间必须是 neoforge 而不是 dawnduskterminal：加载器按「命名空间:文件名」找数据图类型，
    // 写成 dawnduskterminal 会去找一个叫 dawnduskterminal:strippables 的不存在类型然后静默跳过
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_SKYGATE_PINE_LOG =
            BLOCKS.registerBlock("stripped_skygate_pine_log", RotatedPillarBlock::new, log(MapColor.COLOR_GREEN));

    public static final DeferredBlock<LeavesBlock> SKYGATE_PINE_LEAVES =
            BLOCKS.registerBlock("skygate_pine_leaves", LeavesBlock::new, leaves());

    // 天门松木家族照苍穹木配齐：原木 / 去皮原木 / 木 / 去皮木 / 空心原木（横、竖、攀爬三块共用一个物品）。
    // 木的六面都用原木侧面贴图（原版 oak_wood 也是这么做的，不单独出一张贴图），
    // 树枝用木而不是原木，正是因为原木两端的横截面贴图会露在斜枝上。
    public static final DeferredBlock<RotatedPillarBlock> SKYGATE_PINE_WOOD =
            BLOCKS.registerBlock("skygate_pine_wood", RotatedPillarBlock::new, log(MapColor.COLOR_GREEN));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_SKYGATE_PINE_WOOD =
            BLOCKS.registerBlock("stripped_skygate_pine_wood", RotatedPillarBlock::new, log(MapColor.COLOR_GREEN));

    public static final DeferredBlock<HorizontalHollowLogBlock> HOLLOW_SKYGATE_PINE_LOG_HORIZONTAL =
            BLOCKS.registerBlock(
                    "hollow_skygate_pine_log_horizontal", HorizontalHollowLogBlock::new, log(MapColor.COLOR_GREEN));
    public static final DeferredBlock<VerticalHollowLogBlock> HOLLOW_SKYGATE_PINE_LOG_VERTICAL = BLOCKS.registerBlock(
            "hollow_skygate_pine_log_vertical", VerticalHollowLogBlock::new, log(MapColor.COLOR_GREEN));
    public static final DeferredBlock<ClimbableHollowLogBlock> HOLLOW_SKYGATE_PINE_LOG_CLIMBABLE = BLOCKS.registerBlock(
            "hollow_skygate_pine_log_climbable", ClimbableHollowLogBlock::new, log(MapColor.COLOR_GREEN));

    public static final DeferredBlock<SaplingBlock> SKYGATE_PINE_SAPLING = BLOCKS.registerBlock(
            "skygate_pine_sapling",
            properties -> new SaplingBlock(
                    new TreeGrower(
                            "dawnduskterminal:skygate_pine",
                            Optional.empty(),
                            Optional.of(ResourceKey.create(
                                    Registries.CONFIGURED_FEATURE, DawnDuskTerminal.id("tree/skygate_pine"))),
                            Optional.empty()),
                    properties),
            sapling());

    public static final DeferredItem<BlockItem> SKYGATE_PINE_LOG_ITEM = ITEMS.registerSimpleBlockItem(SKYGATE_PINE_LOG);
    public static final DeferredItem<BlockItem> STRIPPED_SKYGATE_PINE_LOG_ITEM =
            ITEMS.registerSimpleBlockItem(STRIPPED_SKYGATE_PINE_LOG);
    public static final DeferredItem<BlockItem> SKYGATE_PINE_WOOD_ITEM =
            ITEMS.registerSimpleBlockItem(SKYGATE_PINE_WOOD);
    public static final DeferredItem<BlockItem> STRIPPED_SKYGATE_PINE_WOOD_ITEM =
            ITEMS.registerSimpleBlockItem(STRIPPED_SKYGATE_PINE_WOOD);

    // 三块空心原木共用一个物品，放置方向由 {@link HollowLogItem} 按点击面决定
    public static final DeferredItem<HollowLogItem> HOLLOW_SKYGATE_PINE_LOG_ITEM = ITEMS.register(
            "hollow_skygate_pine_log",
            () -> new HollowLogItem(
                    HOLLOW_SKYGATE_PINE_LOG_HORIZONTAL.get(),
                    HOLLOW_SKYGATE_PINE_LOG_VERTICAL.get(),
                    HOLLOW_SKYGATE_PINE_LOG_CLIMBABLE.get(),
                    new Item.Properties()));
    public static final DeferredItem<BlockItem> SKYGATE_PINE_LEAVES_ITEM =
            ITEMS.registerSimpleBlockItem(SKYGATE_PINE_LEAVES);
    public static final DeferredItem<BlockItem> SKYGATE_PINE_SAPLING_ITEM =
            ITEMS.registerSimpleBlockItem(SKYGATE_PINE_SAPLING);

    // 仙灵石竹：两种多方块植物，长在蓝色沙漠的路之沙上。不会生长（没有 randomTicks，也不可骨粉），
    // 自带光照，所以属性里带 lightLevel；方块本身不遮挡，渲染层在模型里写成 cutout
    public static final DeferredBlock<FairyDianthusSmallBlock> FAIRY_DIANTHUS_SMALL =
            BLOCKS.registerBlock("fairy_dianthus_small", FairyDianthusSmallBlock::new, fairyDianthus(10, false));

    public static final DeferredBlock<FairyDianthusBlock> FAIRY_DIANTHUS =
            BLOCKS.registerBlock("fairy_dianthus", FairyDianthusBlock::new, fairyDianthus(10, true));

    public static final DeferredItem<BlockItem> FAIRY_DIANTHUS_SMALL_ITEM =
            ITEMS.registerSimpleBlockItem(FAIRY_DIANTHUS_SMALL);

    // 这个物品会接管「点在侧面就接一根分支」的放置，所以不是普通的 BlockItem
    public static final DeferredItem<FairyDianthusItem> FAIRY_DIANTHUS_ITEM = ITEMS.registerItem(
            FAIRY_DIANTHUS.getId().getPath(),
            props -> new FairyDianthusItem(FAIRY_DIANTHUS.get(), props),
            new Item.Properties());

    // 向日葵：1~3 格，底段与中段是茎、顶段是花盘，只向下依附。花盘按所在侧朝太阳或月亮，
    // 几何由 client/SunflowerRenderer 按株底坐标现算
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

    /**
     * 花盆里的向日葵：允许向日葵种进花盆的那一个方块
     *
     * <p>「能不能塞进花盆」在原版只有一条路：{@link net.minecraft.world.level.block.FlowerPotBlock}
     * 构造时把自己连同被栽的方块一起登记进那张私有静态表 {@code POTTED_BY_CONTENT}，
     * {@code useItemOn} 拿着手上的方块去查表，查不到就当空气。所以这里注册的内容方块是
     * {@link #SUNFLOWER}，玩家对花盆右键手里的向日葵即可种下
     *
     * <p>方块属性照原版 {@code Blocks#flowerPot}：{@code instabreak}（空手一下就掉）、{@code noOcclusion}、
     * {@code DESTROY} 推挤反应。方块模型只画花盆本身，盆里那株由
     * {@code client/PottedFlowerRenderer} 按一格高的向日葵重画，见 {@link PottedFlowerBlock}
     *
     * <p>没有物品形态：原版七个 {@code potted_*} 也都没有，取回走 {@code useWithoutItem} 或敲掉，
     * 敲掉掉「空花盆 + 向日葵」，见 {@code data/dawnduskterminal/loot_table/blocks/potted_sunflower.json}
     */
    public static final DeferredBlock<PottedFlowerBlock> POTTED_SUNFLOWER = BLOCKS.registerBlock(
            "potted_sunflower", properties -> new PottedFlowerBlock(SUNFLOWER.get(), properties), pottedFlower());

    /** 花盆里的月葵：与 {@link #POTTED_SUNFLOWER} 同构，栽的是 {@link #MOONFLOWER}，盆里的贴图换成夜版 */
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
     * <p>掉落不走战利品表（一整列只产出一件），见 {@code FairyDianthusBlock#playerDestroy}
     */
    public static final DeferredItem<FairyHaniwaItem> FAIRY_HANIWA_ITEM =
            ITEMS.register("fairy_haniwa", () -> new FairyHaniwaItem(new Item.Properties()));

    // 夜光灌木：贴图是枯死的灌木调成仙灵石竹的配色，光照 7、满亮度渲染，摆放条件与原版枯死的灌木同一套
    public static final DeferredBlock<NightGlowBushBlock> NIGHT_GLOW_BUSH =
            BLOCKS.registerBlock("night_glow_bush", NightGlowBushBlock::new, nightGlowBush());

    public static final DeferredItem<BlockItem> NIGHT_GLOW_BUSH_ITEM = ITEMS.registerSimpleBlockItem(NIGHT_GLOW_BUSH);

    private ModTerrainBlocks() {}

    /**
     * 原样复用某个原版方块的 {@link BlockBehaviour.Properties}，让晨昏线方块在维度里替换谁就像谁
     *
     * <p>注意 {@code ofFullCopy} 会连源方块的战利品表引用一起带过来。如果源方块构建时没调过
     * {@code noLootTable()} 或 {@code dropsLike(...)}，那个引用就是 {@code null}，副本会回退到本方块
     * 自己的 {@code data/dawnduskterminal/loot_table/blocks/<id>.json}，这个文件本模组随包提供
     */
    private static BlockBehaviour.Properties copied(BlockBehaviour source) {
        return BlockBehaviour.Properties.ofFullCopy(source);
    }

    /** 石头类方块的共同属性：全部用锡、爆炸抗性 9、石头音效，只有硬度与地图色不同 */
    private static BlockBehaviour.Properties stone(MapColor color, float hardness) {
        return stone(color, hardness, SoundType.STONE);
    }

    /** 同上，音效另给。深板岩那一套（紫苏岩）用 {@link SoundType#DEEPSLATE} */
    private static BlockBehaviour.Properties stone(MapColor color, float hardness, SoundType sound) {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .requiresCorrectToolForDrops()
                .strength(hardness, 9.0F)
                .sound(sound);
    }

    private static BlockBehaviour.Properties log(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2.0F).sound(SoundType.WOOD);
    }

    /** 台面的属性：跟原木一档，徒手可挖、吃斧更快 */
    private static BlockBehaviour.Properties countertop() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(2.0F)
                .sound(SoundType.WOOD);
    }

    private static BlockBehaviour.Properties leaves() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .strength(0.2F)
                .randomTicks()
                .sound(SoundType.GRASS)
                .noOcclusion()
                .ignitedByLava()
                .pushReaction(PushReaction.DESTROY);
    }

    // 仙灵石竹的公共部分：一碰即碎、仙人掌的音效（原版仙人掌用 WOOL）、可被活塞推到就毁、自带光照、不遮挡。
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

    /** 花盆属性：逐条照原版 {@code Blocks#flowerPot}，「空手一下就掉、不遮挡、活塞一推就毁」 */
    private static BlockBehaviour.Properties pottedFlower() {
        return BlockBehaviour.Properties.of().instabreak().noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    // 原版 Blocks.DEAD_BUSH 的属性：可被替换、无碰撞、一碰即碎、草类音效、随机 XZ 偏移；
    // 这里再加上光照 7 与满亮度渲染
    private static BlockBehaviour.Properties nightGlowBush() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .replaceable()
                .noCollission()
                .instabreak()
                .sound(SoundType.GRASS)
                .lightLevel(state -> NightGlowBushBlock.LIGHT)
                .emissiveRendering((state, level, pos) -> true)
                .offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties sapling() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .noCollission()
                .randomTicks()
                .instabreak()
                .sound(SoundType.GRASS)
                .pushReaction(PushReaction.DESTROY);
    }

    // 原版 Blocks.GRASS_BLOCK 的属性，逐字照拄 1.21.1
    // 行为来自 SnowyDirtBlock（原版 PODZOL 用的那个类）：snowy 状态加放置/更新形状，不带原版
    // GrassBlock/SpreadingSnowyDirtBlock 那些写死逻辑（它会退化成 Blocks.DIRT 并传播
    // Blocks.GRASS_BLOCK）
    private static BlockBehaviour.Properties grassBlock() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.GRASS)
                .randomTicks()
                .strength(0.6F)
                .sound(SoundType.GRASS);
    }

    // 原版 Blocks.DIRT 的属性，逐字照拄 1.21.1
    private static BlockBehaviour.Properties dirt() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(0.5F)
                .sound(SoundType.GRAVEL);
    }

    // 原版 Blocks.SNOW（net.minecraft.world.level.block.SnowLayerBlock）的属性，逐字照拄 1.21.1
    private static BlockBehaviour.Properties snowLayer() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.SNOW)
                .replaceable()
                .forceSolidOff()
                .randomTicks()
                .strength(0.1F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.SNOW)
                .isViewBlocking((state, level, pos) -> state.getValue(SnowLayerBlock.LAYERS) >= 8)
                .pushReaction(PushReaction.DESTROY);
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
}
