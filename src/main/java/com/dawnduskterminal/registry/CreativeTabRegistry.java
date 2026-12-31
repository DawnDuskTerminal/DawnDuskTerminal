package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.content.Ghaslime;
import com.dawnduskterminal.modules.creature.ghast.content.GhastElite;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.ghast.content.TestGhast592;
import com.dawnduskterminal.modules.creature.ghast.content.TowerGhast;
import com.dawnduskterminal.modules.creature.goblinknight.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import com.dawnduskterminal.modules.creature.mosquito.content.Mosquito;
import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import com.dawnduskterminal.modules.creature.surface.content.Sandman;
import com.dawnduskterminal.modules.creature.surface.content.Strings;
import com.dawnduskterminal.modules.creature.virtualimage.content.VirtualImage;
import com.dawnduskterminal.modules.equipment.content.GhastSpyglass;
import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import com.dawnduskterminal.modules.equipment.content.StringFishingRod;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.content.WhiteLandHolySword;
import com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.e115.content.Experiment115Pillar;
import com.dawnduskterminal.modules.experiment.item.ExperimentBookItem;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import com.dawnduskterminal.modules.fluid.content.Canocan;
import com.dawnduskterminal.modules.food.content.SusCakes;
import com.dawnduskterminal.modules.machine.content.AntibuildBlockType2;
import com.dawnduskterminal.modules.machine.content.AntibuilderType2;
import com.dawnduskterminal.modules.machine.content.AntibuiltBlock;
import com.dawnduskterminal.modules.machine.content.CampCarminiteFire;
import com.dawnduskterminal.modules.machine.content.E115Regenerator;
import com.dawnduskterminal.modules.machine.content.LockedTower;
import com.dawnduskterminal.modules.machine.content.TowerdevBuilderType2;
import com.dawnduskterminal.modules.machine.content.TowerdevBuiltType2;
import com.dawnduskterminal.modules.material.content.CanopyBoat;
import com.dawnduskterminal.modules.material.content.CarminitedLeather;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.BlazingBlock;
import com.dawnduskterminal.modules.terrain.content.BloodOrange;
import com.dawnduskterminal.modules.terrain.content.CanopyFrost;
import com.dawnduskterminal.modules.terrain.content.ChaosStone;
import com.dawnduskterminal.modules.terrain.content.CharnockitePebbles;
import com.dawnduskterminal.modules.terrain.content.Countertops;
import com.dawnduskterminal.modules.terrain.content.Cycad;
import com.dawnduskterminal.modules.terrain.content.FairyDianthus;
import com.dawnduskterminal.modules.terrain.content.GhastFoot;
import com.dawnduskterminal.modules.terrain.content.Jupitrooms;
import com.dawnduskterminal.modules.terrain.content.Lichen;
import com.dawnduskterminal.modules.terrain.content.LichenTuft;
import com.dawnduskterminal.modules.terrain.content.LunarLog;
import com.dawnduskterminal.modules.terrain.content.NightGlowBush;
import com.dawnduskterminal.modules.terrain.content.QuarterStrips;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.Sands;
import com.dawnduskterminal.modules.terrain.content.ScarletMolybdenumOre;
import com.dawnduskterminal.modules.terrain.content.SkygatePine;
import com.dawnduskterminal.modules.terrain.content.SteeleafOre;
import com.dawnduskterminal.modules.terrain.content.Sunflowers;
import com.dawnduskterminal.modules.terrain.content.TerrainStoneVariants;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.dawnduskterminal.modules.terrain.content.TowerWood;
import com.dawnduskterminal.modules.terrain.content.WhiteLand;
import com.dawnduskterminal.modules.terrain.content.WroughtIronGlass;
import com.dawnduskterminal.modules.terrain.ore.content.OwnOres;
import com.dawnduskterminal.modules.trophy.content.ArmorStatue;
import com.dawnduskterminal.modules.trophy.content.RangerFigurine;
import com.dawnduskterminal.modules.trophy.content.Trophies;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import twilightforest.init.TFItems;

public final class CreativeTabRegistry {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DawnDuskTerminal.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.dawnduskterminal.main"))
                    .icon(() -> new ItemStack(Materials.ENCASED_DUST.get()))
                    .displayItems((params, output) -> {
                        accept(output, Trophies.HYDRA_TROPHY.get());
                        accept(output, Trophies.UR_GHAST_TROPHY.get());
                        accept(output, Trophies.SNOW_QUEEN_TROPHY.get());
                        accept(output, RangerFigurine.ITEM.get());
                        accept(output, ArmorStatue.CANOPY_STONE_ITEM.get());
                        accept(output, ArmorStatue.CHARNOCKITE_ITEM.get());
                        accept(output, Trophies.PAINTING_GHAST_1.get());
                        accept(output, Trophies.PAINTING_GHAST_2.get());
                        accept(output, Trophies.PAINTING_GHAST_2_SUB.get());
                        accept(output, Trophies.PAINTING_GHAST_3.get());
                        accept(output, Trophies.PAINTING_GHAST_4.get());
                        accept(output, Trophies.PAINTING_GHAST_5.get());
                        accept(output, Trophies.PAINTING_GHAST_6.get());
                        accept(output, Trophies.PAINTING_GHAST_7.get());
                        accept(output, Trophies.PAINTING_GHAST_8.get());
                        accept(output, Trophies.PAINTING_GHAST_9.get());
                        accept(output, CampCarminiteFire.ITEM.get());
                        accept(output, Materials.ENCASED_DUST.get());
                        for (PotionRegistry.PotionFamily family : PotionRegistry.FAMILIES) {
                            for (var bottle : family.bottles()) {
                                accept(output, bottle.get());
                            }
                        }
                        accept(output, RosyGround.ROSY_GRASS_ITEM.get());
                        accept(output, WhiteLand.GRASS_ITEM.get());
                        accept(output, WhiteLand.TUFT_ITEM.get());
                        accept(output, WhiteLand.TALL_ITEM.get());
                        accept(output, Experiment115Pillar.ITEM.get());
                        accept(output, Experiment115Pillar.FLAKE_ITEM.get());
                        accept(output, WhiteLand.LOG_ITEM.get());
                        accept(output, WhiteLand.RED_ITEM.get());
                        accept(output, WhiteLand.ORANGE_ITEM.get());
                        accept(output, Jupitrooms.STEM_ITEM.get());
                        accept(output, Jupitrooms.LEAVES_ITEM.get());
                        accept(output, BloodOrange.LEAVES_ITEM.get());
                        accept(output, RosyGround.ROSY_DIRT_ITEM.get());
                        accept(output, RosyGround.ROSY_FARMLAND_ITEM.get());
                        acceptStoneFamily(output, TerrainStones.CANOPY_STONE_ITEM);
                        acceptStoneFamily(output, TerrainStones.OCHRE_ITEM);
                        acceptStoneFamily(output, TerrainStones.GREENSCHIST_ITEM);
                        acceptStoneFamily(output, TerrainStones.CUT_GREENSCHIST_ITEM);
                        accept(output, TerrainStones.ECLOGITE_ITEM.get());
                        acceptStoneFamily(output, TerrainStones.CHARNOCKITE_ITEM);
                        accept(output, Lichen.CHARNOCKITE_LICHEN_ITEM.get());
                        accept(output, Lichen.LICHEN_SHEET_ITEM.get());
                        accept(output, LichenTuft.ITEM.get());
                        accept(output, Lichen.SKY_LICHEN_ITEM.get());
                        accept(output, CharnockitePebbles.BLOCK_ITEM.get());
                        accept(output, Cycad.STEM_ITEM.get());
                        accept(output, Cycad.LEAF.get());
                        accept(output, SteeleafOre.BLOCK_ITEM.get());
                        accept(output, SteeleafOre.FRAGMENT.get());
                        acceptStoneFamily(output, TerrainStones.TWILIGHT_STONE_ITEM);
                        accept(output, Sands.ROAD_SAND_ITEM.get());
                        accept(output, Sands.UNCONSCIOUS_SAND_ITEM.get());
                        acceptStoneFamily(output, TerrainStones.SILTSTONE_ITEM);
                        accept(output, TerrainStones.ORANGE_MARBLE_ITEM.get());
                        accept(output, CanopyFrost.FROZEN_CANOPY_ITEM.get());
                        accept(output, CanopyFrost.FRAGILE_CANOPY_ITEM.get());
                        accept(output, CanopyFrost.CANOPY_FROST_ITEM.get());
                        accept(output, CanopyFrost.CANOPY_FROST_BLOCK_ITEM.get());
                        accept(output, ChaosStone.CHAOS_STONE_ITEM.get());
                        accept(output, BlazingBlock.BLAZING_BLOCK_ITEM.get());
                        accept(output, TowerWood.MOUNTED_TOWERWOOD_ITEM.get());
                        accept(output, TowerWood.ENCASED_TOWERBEAM_ITEM.get());
                        accept(output, TowerWood.CHISELED_TOWERBEAM_ITEM.get());
                        accept(output, TowerWood.WARNING_TOWERWOOD_ITEM.get());
                        for (var rune : TowerRune.VALUES) {
                            accept(output, TowerRunes.block(rune).asItem());
                        }
                        accept(output, TowerWood.TOWERWOOD_SLAB_ITEM.get());
                        accept(output, TowerWood.TOWERWOOD_WALL_ITEM.get());
                        accept(output, TowerWood.ENCASED_TOWERBEAM_SLAB_ITEM.get());
                        accept(output, TowerWood.ENCASED_TOWERBEAM_STAIRS_ITEM.get());
                        accept(output, TowerWood.ENCASED_TOWERBEAM_WALL_ITEM.get());
                        accept(output, TowerWood.ENCASED_TOWERBEAM_BANISTER_ITEM.get());
                        accept(output, TowerWood.TOWERWOOD_WINDOW_ITEM.get());
                        QuarterStrips.BY_MATERIAL.values().forEach(block -> accept(output, block.get()));
                        accept(output, GhastFoot.ITEM.get());
                        accept(output, Countertops.DARK_LOG_COUNTERTOP_ITEM.get());
                        accept(output, Countertops.STRIPPED_DARK_LOG_COUNTERTOP_ITEM.get());
                        accept(output, WroughtIronGlass.WROUGHT_IRON_GLASS_ITEM.get());
                        accept(output, WroughtIronGlass.WROUGHT_IRON_GLASS_TRAPDOOR_ITEM.get());
                        accept(output, WroughtIronGlass.WROUGHT_IRON_GLASS_PANE_ITEM.get());
                        accept(output, SkygatePine.SKYGATE_PINE_LOG_ITEM.get());
                        accept(output, SkygatePine.STRIPPED_SKYGATE_PINE_LOG_ITEM.get());
                        accept(output, SkygatePine.SKYGATE_PINE_WOOD_ITEM.get());
                        accept(output, SkygatePine.STRIPPED_SKYGATE_PINE_WOOD_ITEM.get());
                        accept(output, SkygatePine.HOLLOW_SKYGATE_PINE_LOG_ITEM.get());
                        accept(output, SkygatePine.SKYGATE_PINE_LEAVES_ITEM.get());
                        accept(output, SkygatePine.SKYGATE_PINE_SAPLING_ITEM.get());
                        accept(output, FairyDianthus.FAIRY_DIANTHUS_ITEM.get());
                        accept(output, FairyDianthus.FAIRY_DIANTHUS_SMALL_ITEM.get());
                        accept(output, FairyDianthus.STELLARIA_VEGES_ITEM.get());
                        accept(output, FairyDianthus.FAIRY_HANIWA_ITEM.get());
                        accept(output, NightGlowBush.NIGHT_GLOW_BUSH_ITEM.get());
                        accept(output, LunarLog.ITEM.get());
                        accept(output, Sunflowers.SUNFLOWER_ITEM.get());
                        accept(output, Sunflowers.MOONFLOWER_ITEM.get());
                        accept(output, Sunflowers.GHOFLOWER_ITEM.get());
                        accept(output, Sunflowers.LUNAR_GHOFLOWER_ITEM.get());
                        accept(output, ScarletMolybdenumOre.SCARLET_MOLYBDENUM_ORE_ITEM.get());
                        accept(output, OwnOres.DEEP_SCARLET_ITEM.get());
                        accept(output, OwnOres.CARID_ORE_ITEM.get());
                        accept(output, OwnOres.DIRAC_ORE_ITEM.get());
                        accept(output, Materials.RAW_SCARLET_MOLYBDENUM.get());
                        accept(output, Materials.GARNET.get());
                        accept(output, Materials.BLOOD_RUPERT.get());
                        accept(output, Materials.SKY_SLICES.get());
                        accept(output, Materials.OCHRE.get());
                        accept(output, Materials.CANOPY_FROST_BALL.get());
                        accept(output, Materials.ILLUSTRIOUS_POWDER.get());
                        accept(output, OwnOres.TRANSFORE_ORE_ITEM.get());
                        accept(output, Materials.TRANSFORE.get());
                        accept(output, Materials.POTENT_TRANSFORMATION_POWDER.get());
                        accept(output, Materials.REVERSED_TRANSFORMATION_POWDER.get());
                        accept(output, Materials.CARID.get());
                        accept(output, Materials.AOI.get());
                        accept(output, Materials.CANOPY_INGOT.get());
                        accept(output, CanopyBoat.CANOPY_BOAT.get());
                        accept(output, Materials.DIRAC.get());
                        accept(output, Materials.DIRAC_MIX.get());
                        accept(output, Materials.MIXED_CARMINITE.get());
                        accept(output, Materials.CARMINITE_INGOT.get());
                        accept(output, Materials.SCARLET_MOLYBDENUM_INGOT.get());
                        accept(output, Materials.SCARLET_MOLYBDENUM_NUGGET.get());
                        accept(output, Materials.HUI_INGOT.get());
                        accept(output, Materials.DIRAC_INGOT.get());
                        accept(output, LeatherBlocks.CARMINITE_GHAST_LEATHER_ITEM.get());
                        accept(output, LeatherBlocks.CARMINITED_LEATHER_ITEM.get());
                        accept(output, LeatherBlocks.CARMINITE_GHAST_LEATHER_STAIRS_ITEM.get());
                        accept(output, CarminitedLeather.BED_ITEM.get());
                        accept(output, CarminitedLeather.TABLE_ITEM.get());
                        accept(output, CarminitedLeather.DOOR_ITEM.get());
                        accept(output, CarminitedLeather.TRAPDOOR_ITEM.get());
                        accept(output, CarminitedLeather.WALL_ITEM.get());
                        accept(output, Materials.CARMINITE_GHAST_MEAT.get());
                        accept(output, Materials.COOKED_CARMIN_GHAST_MEAT.get());
                        // 115 的七种衍生物：一片 6 饥饿 4 饱和（血橙与红丝绒是 8 与 8），摆下来那块不用撒红石粉也会自己补片
                        SusCakes.CAKES.values().forEach(cake -> accept(output, cake.get()));
                        accept(output, Materials.CARMINITE_BALL.get());
                        accept(output, Weapons.PRISM_STAFF.get());
                        accept(output, Weapons.FIREWORK_MACHINEBOW.get());
                        accept(output, Weapons.TEARS_OF_BLOOD.get());
                        accept(output, Weapons.NIGHT_MOTH.get());
                        accept(output, Weapons.DEAD_MANS_FEATHER_FAN.get());
                        accept(output, Weapons.GREAT_HORN.get());
                        accept(output, WhiteLandHolySword.ITEM.get());
                        accept(output, Weapons.MELONGUN.get());
                        accept(output, Weapons.PUMPKINGUN.get());
                        accept(output, PhantomShield.ITEM.get());
                        accept(output, GhastSpyglass.ITEM.get());
                        accept(output, Materials.STRING.get());
                        accept(output, StringFishingRod.ITEM.get());
                        accept(output, Materials.CHEELA.get());
                        accept(output, Materials.PURPLE_FISH.get());
                        accept(output, Materials.RAINBOW_FISH.get());
                        accept(output, Materials.SPOTTED_JELLYFISH.get());
                        accept(output, Materials.OUROBOROS_WORM.get());
                        accept(output, Materials.RESERVED_01.get());
                        accept(output, Materials.RESERVED_02.get());
                        accept(output, Materials.RESERVED_03.get());
                        accept(output, Materials.RESERVED_04.get());
                        accept(output, ExpowheelFleshbook.RING.get());
                        accept(output, ExpowheelFleshbook.ITEM.get());
                        // 115 再生机不是有号的试验物品，排在主栏目这一档机器里
                        // 反建器二型：暮色森林反建器的第二型，范围右键可调，没有编号，排在主栏目这一档机器里；
                        // 它生出来的反建方块二型紧跟在后，两块都能直接拿
                        accept(output, AntibuilderType2.ITEM.get());
                        accept(output, AntibuiltBlock.ITEM.get());
                        accept(output, LockedTower.ITEM.get());
                        accept(output, AntibuildBlockType2.ITEM.get());
                        // 砷铅铁建造器二型与它建出来的那一格：同样没有编号，紧跟在反建器那一对后面
                        accept(output, TowerdevBuilderType2.ITEM.get());
                        accept(output, TowerdevBuiltType2.ITEM.get());
                        accept(output, E115Regenerator.ITEM.get());
                        accept(output, ForestRanger.SPAWN_EGG.get());
                        accept(output, TowerGhast.SPAWN_EGG.get());
                        accept(output, TestGhast592.SPAWN_EGG.get());
                        accept(output, Strings.SPAWN_EGG.get());
                        accept(output, GhastFruity.SPAWN_EGG.get());
                        accept(output, Ghayelliupiter.SPAWN_EGG.get());
                        accept(output, Ghaslime.SPAWN_EGG.get());
                        accept(output, GhastElite.SPAWN_EGG.get());
                        accept(output, LivingArmor.SPAWN_EGG.get());
                        accept(output, GoblinKnight.SPAWN_EGG.get());
                        accept(output, Sandman.SPAWN_EGG.get());
                        accept(output, Mosquito.SPAWN_EGG.get());
                        accept(output, VirtualImage.SPAWN_EGG.get());
                        EquipmentRegistry.CARMINITED_LEATHER_ARMOR.forEach(item -> accept(output, item.get()));
                        EquipmentRegistry.sets()
                                .values()
                                .forEach(set -> set.items().forEach(item -> accept(output, item.get())));
                    })
                    .build());

    /**
     * 试验物品栏按编号升序排列，每个编号仅占一格。
     * {@link ExperimentRegistry#numberedItems()} 提供 001 至 114，暮色森林提供 115。
     * 书籍仅展示原本，以便玩家直接用于抄写和合成。
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXPERIMENT_ITEMS = TABS.register(
            "experiment_items",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.dawnduskterminal.experiment_items"))
                    .withTabsBefore(MAIN.getId())
                    .icon(() -> new ItemStack(TFItems.EXPERIMENT_115.get()))
                    .displayItems((params, output) -> {
                        for (var item : ExperimentRegistry.numberedItems().values()) {
                            if (item.get() instanceof ExperimentBookItem book) {
                                ItemStack stack = new ItemStack(book);
                                stack.set(DataComponentRegistry.BOOK_ORIGIN, ExperimentBookItem.Origin.CHEST);
                                output.accept(stack);
                            } else {
                                accept(output, item.get());
                            }
                        }
                        output.accept(TFItems.EXPERIMENT_115.get());
                    })
                    .build());

    /**
     * 流体栏目：苍穹罐、罐装的不稳定液体与罐装的热情的暮光
     *
     * <p>栏目位置靠 {@code withTabsBefore} 钉在试验物品栏目后面，理由与 {@link #EXPERIMENT_ITEMS} 相同
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FLUID_ITEMS = TABS.register(
            "fluid_items",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.dawnduskterminal.fluid_items"))
                    .withTabsBefore(EXPERIMENT_ITEMS.getId())
                    .icon(() -> new ItemStack(Canocan.ITEM.get()))
                    .displayItems((params, output) -> {
                        accept(output, Canocan.ITEM.get());
                        accept(output, Canocan.PORTAL_BUCKET.get());
                        accept(output, Canocan.SCORCHING_BUCKET.get());
                    })
                    .build());

    private static void accept(CreativeModeTab.Output output, ItemLike item) {
        if (item == null || item.asItem() == Items.AIR) {
            DawnDuskTerminal.LOGGER.warn("DawnDuskTerminal creative entry skipped, no item is registered for {}", item);
            return;
        }
        output.accept(item);
    }

    /** 石材本体之后依次展示台阶、楼梯与墙。 */
    private static void acceptStoneFamily(CreativeModeTab.Output output, DeferredItem<BlockItem> stone) {
        accept(output, stone.get());
        TerrainStoneVariants.Family family =
                TerrainStoneVariants.of(stone.getId().getPath());
        accept(output, family.slab().get());
        accept(output, family.stairs().get());
        accept(output, family.wall().get());
    }

    private CreativeTabRegistry() {}

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}
