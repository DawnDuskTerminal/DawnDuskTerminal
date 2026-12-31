package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.GhaslimeEntity;
import com.dawnduskterminal.modules.creature.ghast.GhaslimeFireball;
import com.dawnduskterminal.modules.creature.ghast.GhaslimeHatchling;
import com.dawnduskterminal.modules.creature.ghast.content.Ghaslime;
import com.dawnduskterminal.modules.experiment.e115.Experiment115Shot;
import com.dawnduskterminal.modules.experiment.e115.content.Experiment115Pillar;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.machine.content.CarminiteFire;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.terrain.block.AbstractSunflowerBlock;
import com.dawnduskterminal.modules.terrain.content.CharnockitePebbles;
import com.dawnduskterminal.modules.terrain.content.Cycad;
import com.dawnduskterminal.modules.terrain.content.Jupitrooms;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.SteeleafOre;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.modules.terrain.content.WhiteLand;
import com.dawnduskterminal.modules.terrain.world.SunflowerFeature;
import com.dawnduskterminal.registry.FeatureRegistry;
import com.dawnduskterminal.world.UnderIslandSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.Experiment115Block;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFItems;

import java.util.List;
import java.util.Set;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TerrainDecorationTests {
    @GameTest(template = "ddt_empty", skyAccess = true)
    public static void sunflowerFollowsCandidateLayer(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = sunflowerOrigin(helper);
        BlockPos upper = origin.above(7);
        level.setBlock(origin.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(upper.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        // 种子 0 在半径为 1 时选中西侧邻列。
        level.setBlock(upper.west().below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertFalse(placeSunflower(helper, origin), "邻列缺少下层地表时应当跳过该列。");
        BlockPos slope = origin.west().above();
        level.setBlock(slope.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(placeSunflower(helper, origin), "下层候选点应当允许邻列地表升高一格。");
        helper.assertTrue(level.getBlockState(slope).getBlock() instanceof AbstractSunflowerBlock, "下层斜坡应当长出植株。");
        helper.assertTrue(level.isEmptyBlock(upper.west()), "下层候选点不得在上层生成植株。");
        helper.assertTrue(placeSunflower(helper, upper), "顶层候选点应当正常生成植株。");
        helper.assertTrue(level.getBlockState(upper.west()).getBlock() instanceof AbstractSunflowerBlock, "顶层应当长出植株。");
        BlockPos single = origin.south(3);
        level.setBlock(single.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(single.west().below(2), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(placeSunflower(helper, single), "单层地表应当允许邻列降低一格。");
        helper.assertTrue(
                level.getBlockState(single.west().below()).getBlock() instanceof AbstractSunflowerBlock, "单层斜坡应当长出植株。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", skyAccess = true)
    public static void sunflowerFollowsDescendingLayers(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = sunflowerOrigin(helper);
        BlockPos lower = origin.west().below(2);
        for (BlockPos base : List.of(origin, lower)) {
            level.setBlock(base.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.above(4), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        helper.assertTrue(placeSunflower(helper, origin), "两层地表均降低两格时，下层应当生成植株。");
        helper.assertTrue(level.getBlockState(lower).getBlock() instanceof AbstractSunflowerBlock, "植株应当位于下层。");
        helper.assertTrue(level.isEmptyBlock(lower.above(5)), "下层候选点不得在下降后的上层生成植株。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", skyAccess = true)
    public static void sunflowerFollowsSteepSurface(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = sunflowerOrigin(helper);
        BlockPos slope = origin.west().above(4);
        level.setBlock(origin.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(slope.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(placeSunflower(helper, origin), "单层地表应当允许邻列升高四格。");
        helper.assertTrue(level.getBlockState(slope).getBlock() instanceof AbstractSunflowerBlock, "植株应当位于坡面上。");
        helper.succeed();
    }

    private static BlockPos sunflowerOrigin(GameTestHelper helper) {
        BlockPos center = helper.absolutePos(new BlockPos(7, 4, 7));
        return center.atY(Math.max(center.getY(), UnderIslandSurface.MIN_TOP_Y));
    }

    private static boolean placeSunflower(GameTestHelper helper, BlockPos origin) {
        var level = helper.getLevel();
        return FeatureRegistry.SUNFLOWER
                .get()
                .place(
                        new SunflowerFeature.Configuration(1, 1),
                        level,
                        level.getChunkSource().getGenerator(),
                        RandomSource.create(0),
                        origin);
    }

    @GameTest(template = "ddt_empty")
    public static void ghaslimeLegacyHatchling(GameTestHelper helper) {
        var pos = new BlockPos(7, 5, 7);
        var legacy = helper.spawn(Ghaslime.ENTITY.get(), pos);
        legacy.setSize(1, true);
        legacy.setHealth(2);
        helper.succeedWhen(() -> {
            var children = helper.getLevel()
                    .getEntitiesOfClass(GhaslimeHatchling.class, new AABB(helper.absolutePos(pos)).inflate(3));
            helper.assertTrue(
                    legacy.isRemoved()
                            && children.size() == 1
                            && children.getFirst().getHealth() == 2,
                    "旧存档中的幼体应转换为独立的飞行实体并保留生命值。");
        });
    }

    @GameTest(template = "ddt_empty")
    public static void ghaslimeFlightDescent(GameTestHelper helper) {
        var floor = new BlockPos(7, 2, 7);
        helper.setBlock(floor, Blocks.STONE);
        var mob = helper.spawn(Ghaslime.HATCHLING.get(), floor.above(9));
        for (int i = 0; i < 16; i++) {
            mob.move(MoverType.SELF, new Vec3(0, -0.5, 0));
            helper.assertTrue(mob.fallDistance == 0, "飞行幼体下降时不应累计摔落距离。");
        }
        mob.move(MoverType.SELF, new Vec3(0, -0.5, 0));
        helper.assertTrue(mob.onGround() && mob.getHealth() == 3, "幼体应当实际触地且生命值不变。");
        var medium = helper.spawn(Ghaslime.ENTITY.get(), floor.above(6));
        medium.setSize(2, true);
        medium.move(MoverType.SELF, new Vec3(0, -1, 0));
        helper.assertTrue(medium.fallDistance > 0, "中型个体应当保留正常的摔落判定。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void ghaslimeLandingAndLoot(GameTestHelper helper) {
        var pos = new BlockPos(7, 3, 7);
        var mob = helper.spawn(Ghaslime.HATCHLING.get(), pos);
        helper.assertTrue(
                Ghaslime.ENTITY
                        .get()
                        .create(helper.getLevel())
                        .getParticleType()
                        .getState()
                        .is(LeatherBlocks.CARMINITE_GHAST_LEATHER.get()),
                "落地粒子应使用高塔恶魂皮。");

        helper.assertTrue(mob.getHealth() == 3, "飞行幼体不应受到摔落伤害。");
        mob.hurt(mob.damageSources().generic(), 20);
        helper.assertItemEntityCountIs(Materials.CARMINITE_BALL.get(), pos, 2, 1);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void ghaslimeAvoidsFluid(GameTestHelper helper) {
        var pos = new BlockPos(7, 3, 7);
        helper.setBlock(pos.east(), Blocks.WATER);
        for (int size : new int[] {1, 2, 4}) {
            Mob mob = size == 1
                    ? Ghaslime.HATCHLING.get().create(helper.getLevel())
                    : Ghaslime.ENTITY.get().create(helper.getLevel());
            if (mob instanceof GhaslimeEntity mobSlime) mobSlime.setSize(size, true);
            var start = helper.absolutePos(pos);
            mob.setPos(start.getX() + 0.95 - mob.getBbWidth() / 2, start.getY(), start.getZ() + 0.5);
            mob.setDeltaMovement(0.35, 0, 0);
            mob.travel(net.minecraft.world.phys.Vec3.ZERO);
            helper.assertTrue(!helper.getLevel().containsAnyLiquid(mob.getBoundingBox()), "恶魂史莱姆应避开前方的水。");
            Mob other = size == 1
                    ? Ghaslime.HATCHLING.get().create(helper.getLevel())
                    : Ghaslime.ENTITY.get().create(helper.getLevel());
            if (other instanceof GhaslimeEntity otherSlime) otherSlime.setSize(size, true);
            helper.setBlock(
                    pos.east(3), UnstableLiquid.SOURCE.get().defaultFluidState().createLegacyBlock());
            other.setPos(start.getX() + 0.5, start.getY() + 2, start.getZ() + 0.5);
            if (size == 1) other.tick();
            else other.travel(Vec3.ZERO);
            helper.assertTrue(other.getX() < start.getX() + 0.5, "恶魂史莱姆应主动远离不稳定液体。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void ghaslimeSplit(GameTestHelper helper) {
        var center = new BlockPos(7, 4, 7);
        var mob = helper.spawn(Ghaslime.ENTITY.get(), center);
        mob.setSize(2, true);
        mob.kill();
        helper.succeedWhen(() -> {
            var children = helper.getLevel()
                    .getEntitiesOfClass(
                            GhaslimeHatchling.class, new AABB(helper.absolutePos(center)).inflate(4), e -> e.isAlive());
            helper.assertTrue(
                    children.size() >= 2
                            && children.stream()
                                    .allMatch(e -> e.getHealth() == 3
                                            && e.getMoveControl().getClass()
                                                    == EntityType.GHAST
                                                            .create(helper.getLevel())
                                                            .getMoveControl()
                                                            .getClass()),
                    "分裂后的幼体应当漂浮并具有三点生命值。");
        });
    }

    @GameTest(template = "ddt_empty")
    public static void ghaslimeFire(GameTestHelper helper) {
        var center = new BlockPos(7, 2, 7);
        for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++) helper.setBlock(center.offset(x, -1, z), Blocks.OBSIDIAN);
        var owner = helper.spawn(Ghaslime.ENTITY.get(), center.above(5));
        owner.setNoAi(true);
        owner.setNoGravity(true);
        GhaslimeFireball ball = helper.spawn(Ghaslime.FIREBALL.get(), center.above(3));
        ball.setOwner(owner);
        ball.setDeltaMovement(0, -0.8, 0);
        helper.assertTrue(ball.getItem().is(Materials.CARMINITE_BALL.get()), "火球应当显示砷铅铁球。");
        helper.succeedWhen(() -> {
            var pos = helper.absolutePos(center);
            helper.assertTrue(
                    ball.isRemoved()
                            && BlockPos.betweenClosedStream(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))
                                    .anyMatch(p ->
                                            helper.getLevel().getBlockState(p).is(CarminiteFire.BLOCK.get())),
                    "火球落地后应当留下砷铅铁火焰。");
        });
    }

    @GameTest(template = "ddt_empty")
    public static void ghaslimeSizes(GameTestHelper helper) {
        var mob = Ghaslime.ENTITY.get().create(helper.getLevel());
        for (int size : new int[] {4, 2}) {
            mob.setSize(size, true);
            helper.assertTrue(
                    mob.getHealth() == size * size * 3 && mob.getMaxHealth() == mob.getHealth(), "恶魂史莱姆的生命值错误。");
            helper.assertTrue(mob.isNoGravity() == (size == 1), "仅最小体型应当漂浮。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void experiment115CapLaunch(GameTestHelper helper) {
        var base = new BlockPos(4, 2, 7);
        helper.setBlock(base.below(), Experiment115Pillar.PILLAR.get());
        helper.setBlock(
                base, Experiment115Pillar.CAP.get().defaultBlockState().setValue(Experiment115Block.BITES_TAKEN, 0));
        var enemy = helper.spawn(EntityType.ZOMBIE, base.west(2));
        enemy.setNoAi(true);
        enemy.setNoGravity(true);
        var golem = helper.spawn(EntityType.SNOW_GOLEM, base.east(8));
        golem.setNoAi(true);
        golem.setNoGravity(true);
        golem.setPos(golem.position().add(0, 0.5 - golem.getBbHeight() / 2, 0));
        var pos = helper.absolutePos(base);
        helper.succeedWhen(() -> {
            var shots = helper.getLevel().getEntitiesOfClass(Experiment115Shot.class, new AABB(pos).inflate(3));
            helper.assertTrue(shots.size() == 1 && helper.getLevel().isEmptyBlock(pos), "柱顶应当离开原位。");
            var speed = shots.getFirst().getDeltaMovement();
            helper.assertTrue(
                    speed.x > 0 && speed.length() < 0.52 && speed.y > 0.65 * speed.x && speed.y < speed.x,
                    "柱顶的发射方向错误。");
            shots.getFirst().discard();
        });
    }

    @GameTest(template = "ddt_empty", skyAccess = true)
    public static void experiment115Cluster(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(0, 2, 0));
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) helper.setBlock(new BlockPos(x, 1, z), WhiteLand.GRASS.get());
        long seed = 0;
        while (RandomSource.create(seed).nextInt(24) != 0) seed++;
        FeatureRegistry.WHITE_LAND
                .get()
                .place(
                        NoneFeatureConfiguration.INSTANCE,
                        level,
                        level.getChunkSource().getGenerator(),
                        RandomSource.create(seed),
                        origin);
        int count = 0, shortest = 0, oneStem = 0;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                var pos = origin.offset(x, 0, z);
                int height = 0;
                while (level.getBlockState(pos.above(height)).is(Experiment115Pillar.PILLAR.get())) height++;
                if (level.getBlockState(pos.above(height)).getBlock() instanceof Experiment115Block) {
                    count++;
                    if (height == 0) shortest++;
                    if (height == 1) oneStem++;
                }
            }
        helper.assertTrue(count >= 8 && shortest > 0 && oneStem > 0, "空地上的团簇应当包含至少八根柱及两种短柱。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void whiteLandMatchesRedGroveColors(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var grove = biomes.get(DawnDuskTerminal.id("old_growth_birch_forest"));
        for (String name : List.of("white_land", "polar_dawn_far_dry_high_ridge")) {
            var biome = biomes.get(DawnDuskTerminal.id(name));
            helper.assertTrue(biome.getGrassColor(0, 0) == grove.getGrassColor(0, 0), name + " 的草色应与红草树林一致。");
            helper.assertTrue(biome.getFoliageColor() == grove.getFoliageColor(), name + " 的树叶色应与红草树林一致。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void jupitroomsUsesTreeCrown(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new BlockPos(7, 2, 7);
        var origin = helper.absolutePos(base);
        var feature = level.registryAccess()
                .registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(DawnDuskTerminal.id(Jupitrooms.ID));
        var generator = level.getChunkSource().getGenerator();
        var obstacle = base.above(3);
        helper.setBlock(base.below(), WhiteLand.GRASS.get());
        helper.setBlock(obstacle, Blocks.STONE);
        helper.assertFalse(feature.place(level, generator, RandomSource.create(42), origin), "菌柄受到阻挡时应当取消整株生成。");
        helper.assertBlockPresent(Blocks.AIR, base);
        helper.setBlock(obstacle, Blocks.AIR);
        helper.assertTrue(feature.place(level, generator, RandomSource.create(42), origin), "空旷的白地应当允许木菌生长。");
        int height = 0;
        while (height < 12 && level.getBlockState(origin.above(height)).is(Jupitrooms.STEM.get())) height++;
        helper.assertTrue(height >= 7 && height <= 11, "木菌菌柄应当高七至十一格。");
        var top = base.above(height);
        helper.assertBlockPresent(Jupitrooms.LEAVES.get(), top);
        for (var dir : Direction.Plane.HORIZONTAL) {
            helper.assertBlockPresent(Jupitrooms.LEAVES.get(), top.relative(dir));
            helper.assertBlockPresent(Blocks.AIR, top.relative(dir, 2));
            helper.assertBlockPresent(Jupitrooms.LEAVES.get(), top.below(3).relative(dir, 2));
            helper.assertBlockPresent(Blocks.AIR, top.below(4).relative(dir, 2));
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void whiteLandDecorations(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new BlockPos(5, 2, 5);
        var pos = helper.absolutePos(base.above());
        helper.setBlock(base, WhiteLand.GRASS.get());
        helper.setBlock(base.above(), WhiteLand.TUFT.get());
        var tuft = level.getBlockState(pos);
        helper.assertTrue(tuft.canSurvive(level, pos), "白地草方块应当支撑白地皮草。");
        WhiteLand.TUFT.get().performBonemeal(level, level.random, pos, tuft);
        helper.assertBlockPresent(WhiteLand.TALL.get(), base.above());
        helper.assertBlockPresent(WhiteLand.TALL.get(), base.above(2));
        helper.assertTrue(
                level.getBlockState(pos)
                        .getOffset(level, pos)
                        .equals(level.getBlockState(pos.above()).getOffset(level, pos.above())),
                "高白地皮草上下两段的偏移量应当相同。");
        helper.setBlock(base.above(), Experiment115Pillar.PILLAR.get());
        var cap = TFBlocks.EXPERIMENT_115.get().defaultBlockState().setValue(Experiment115Block.BITES_TAKEN, 0);
        helper.assertTrue(cap.canSurvive(level, pos.above()), "柱体应当能够支撑完整的试验物品115。");
        var flake = Experiment115Pillar.FLAKE.get().defaultBlockState();
        var drops = Block.getDrops(flake, level, pos, null);
        helper.assertTrue(
                drops.size() == 1
                        && drops.getFirst().is(Items.REDSTONE)
                        && drops.getFirst().getCount() == 1,
                "挖掘一块薄片应当掉落一份红石粉。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void cycadCrownRequiresStem(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new BlockPos(5, 2, 5);
        var top = base.above();
        var pos = helper.absolutePos(top);
        var leaves = Cycad.LEAVES.get();
        helper.setBlock(base, Blocks.OAK_LOG);
        helper.assertTrue(!leaves.defaultBlockState().canSurvive(level, pos), "普通原木不能支撑铁树叶。");
        helper.setBlock(base, Cycad.STEM.get());
        helper.setBlock(top, leaves);
        helper.setBlock(top.east(), Blocks.STONE);
        helper.assertBlockPresent(leaves, top);
        helper.assertTrue(level.getBlockState(pos).canSurvive(level, pos), "铁树茎应当支撑铁树叶。");
        helper.setBlock(base, Blocks.AIR);
        helper.assertBlockPresent(Blocks.AIR, top);
        int count = level
                .getEntitiesOfClass(
                        net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(pos).inflate(1))
                .stream()
                .map(entity -> entity.getItem())
                .filter(stack -> stack.is(Cycad.LEAF.get()))
                .mapToInt(ItemStack::getCount)
                .sum();
        helper.assertTrue(count >= 4 && count <= 8, "铁树叶失去支撑后应掉落四至八片叶片。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void steeleafRequiresTwoDistinctMaterials(GameTestHelper helper) {
        var level = helper.getLevel();
        var materials = List.of(TFBlocks.DARK_LEAVES.get().asItem(), Cycad.LEAF.get(), SteeleafOre.FRAGMENT.get());
        for (var first : materials) {
            for (var second : materials) {
                var input = CraftingInput.of(
                        2, 2, List.of(new ItemStack(first), ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(second)));
                var result = level.getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, input, level)
                        .map(match -> match.value().assemble(input, level.registryAccess()))
                        .orElse(ItemStack.EMPTY);
                if (first == second) {
                    helper.assertTrue(!result.is(TFItems.STEELEAF_INGOT.get()), "相同材料不能合成钢叶。");
                } else {
                    helper.assertTrue(
                            result.is(TFItems.STEELEAF_INGOT.get()) && result.getCount() == 1, "两种不同的材料应当合成一个钢叶。");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void decorationShapesAndItems(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 2, 4));
        var pile = CharnockitePebbles.BLOCK.get().defaultBlockState();
        var heights = new java.util.HashSet<Integer>();
        for (int i = 0; i < 256; i++) {
            var point = pos.offset(i & 15, 0, i >> 4);
            var bounds = pile.getCollisionShape(level, point).bounds();
            helper.assertTrue(bounds.equals(pile.getShape(level, point).bounds()), "碎石堆碰撞箱和框选箱不同。");
            heights.add((int) (bounds.maxY * 16));
        }
        helper.assertTrue(heights.equals(java.util.Set.of(4, 5, 6, 7, 9, 11, 13, 15)), "碎石堆高度分布错误。");
        var stem = Cycad.STEM
                .get()
                .defaultBlockState()
                .getCollisionShape(level, pos)
                .bounds();
        helper.assertTrue(stem.getXsize() == 0.75 && stem.getZsize() == 0.75 && stem.getYsize() == 1, "铁树茎的柱体尺寸错误。");
        helper.assertTrue(Cycad.LEAVES.get().asItem() == Items.AIR, "铁树叶不应注册方块物品。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void lamppostsNeedClearGrass(GameTestHelper helper) {
        var level = helper.getLevel();
        var feature = level.registryAccess()
                .registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(DawnDuskTerminal.id("lamppost_placer"));
        var generator = level.getChunkSource().getGenerator();
        var base = new BlockPos(5, 2, 5);
        var origin = helper.absolutePos(base);
        helper.setBlock(base.below(), RosyGround.ROSY_DIRT.get());
        helper.assertFalse(feature.place(level, generator, RandomSource.create(1), origin), "灯柱不应在裸露的霞土上生成。");

        // 种子 1 选中一格高的萤火虫灯柱，种子 4096 选中四格高的蝉罐灯柱。
        helper.setBlock(base.below(), RosyGround.ROSY_GRASS.get());
        helper.assertTrue(feature.place(level, generator, RandomSource.create(1), origin), "灯柱应能在霞草方块上生成。");
        helper.assertBlockPresent(TFBlocks.CANOPY_FENCE.get(), base);
        helper.assertBlockPresent(TFBlocks.FIREFLY_JAR.get(), base.above());

        var tall = base.east(4);
        var pos = helper.absolutePos(tall);
        helper.setBlock(tall.below(), WhiteLand.GRASS.get());
        helper.setBlock(tall.above(4), Blocks.STONE);
        helper.assertFalse(feature.place(level, generator, RandomSource.create(4096), pos), "灯顶受阻时应取消整根灯柱。");
        helper.assertBlockPresent(Blocks.AIR, tall);
        helper.assertBlockPresent(Blocks.STONE, tall.above(4));
        helper.setBlock(tall.above(4), Blocks.AIR);
        helper.assertTrue(feature.place(level, generator, RandomSource.create(4096), pos), "灯柱应能在白地草方块上生成。");
        for (int y = 0; y < 4; y++) helper.assertBlockPresent(TFBlocks.CANOPY_FENCE.get(), tall.above(y));
        helper.assertBlockPresent(TFBlocks.CICADA_JAR.get(), tall.above(4));
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void landmarkFeatureCoverage(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var biomes = access.registryOrThrow(Registries.BIOME);
        var features = access.registryOrThrow(Registries.PLACED_FEATURE);
        var rock = features.get(DawnDuskTerminal.id("forest_rock"));
        helper.assertTrue(
                rock.feature().value().config() instanceof BlockStateConfiguration config
                        && config.state.is(TerrainStones.TWILIGHT_STONE.get()),
                "林间石堆应使用暮光石。");
        var lamps = Set.of("birch_forest", "old_growth_birch_forest", "floatrees");
        var rocks = Set.of("old_growth_pine_taiga", "old_growth_spruce_taiga", "windswept_hills");
        var excluded = Set.of("desert_well", "fossil_upper", "fossil_lower");
        var palette = TagKey.create(Registries.BIOME, DawnDuskTerminal.id("palette_biomes"));
        for (var biome : biomes.getTag(palette).orElseThrow()) {
            var name = biome.unwrapKey().orElseThrow().location().getPath();
            var settings = biome.value().getGenerationSettings();
            helper.assertTrue(settings.hasFeature(rock) == rocks.contains(name), "暮光石堆的生成范围错误。" + name);
            int lampposts = 0;
            for (var step : settings.features()) {
                for (var feature : step) {
                    var key = feature.unwrapKey();
                    if (key.isEmpty()) continue;
                    var id = key.get().location();
                    helper.assertFalse(excluded.contains(id.getPath()), name + " 仍包含已移除的地物 " + id);
                    if (id.getPath().equals("lamppost_placer")) {
                        helper.assertTrue(id.equals(DawnDuskTerminal.id("lamppost_placer")), name + " 的灯柱未适配草地。");
                        lampposts++;
                    }
                }
            }
            helper.assertTrue(lampposts == (lamps.contains(name) ? 1 : 0), "灯柱的生成范围错误。" + name);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void decorationBiomeCoverage(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var biomes = access.registryOrThrow(Registries.BIOME);
        var features = access.registryOrThrow(Registries.PLACED_FEATURE);
        var piles = features.get(DawnDuskTerminal.id(CharnockitePebbles.ID));
        var ore = features.get(DawnDuskTerminal.id(SteeleafOre.ID));
        var cycad = features.get(DawnDuskTerminal.id(Cycad.ID));
        var warm = TagKey.create(Registries.BIOME, DawnDuskTerminal.id("has_cycad"));
        var palette = TagKey.create(Registries.BIOME, DawnDuskTerminal.id("palette_biomes"));
        for (var biome : biomes.getTag(palette).orElseThrow()) {
            var settings = biome.value().getGenerationSettings();
            helper.assertTrue(settings.hasFeature(piles) && settings.hasFeature(ore), "群系缺少碎石堆或钢叶矿。" + biome);
            helper.assertTrue(settings.hasFeature(cycad) == biome.is(warm), "铁树生成范围错误。" + biome);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void pebbleLandingMatchesStalagmite(GameTestHelper helper) {
        var stone = TerrainStones.CHARNOCKITE.get();
        var pile = CharnockitePebbles.BLOCK.get();
        var tip = Blocks.POINTED_DRIPSTONE
                .defaultBlockState()
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP);
        var positions = new java.util.TreeMap<Double, BlockPos>();
        for (int x = 1; x < 15; x += 2)
            for (int z = 1; z < 15; z += 2) {
                for (int y = 1; y <= 4; y++) {
                    var base = new BlockPos(x, y, z);
                    var absolute = helper.absolutePos(base.above());
                    double height = pile.defaultBlockState()
                            .getCollisionShape(helper.getLevel(), absolute)
                            .bounds()
                            .maxY;
                    if (positions.putIfAbsent(height, base) == null) break;
                }
            }
        helper.assertTrue(positions.size() == 8, "测试场地未覆盖全部碎石堆高度。");
        var bases = new java.util.ArrayList<>(positions.values());
        bases.add(new BlockPos(3, 1, 15));
        bases.add(new BlockPos(9, 1, 15));
        Cow[] cows = new Cow[bases.size()];
        for (int i = 0; i < bases.size(); i++) {
            var base = bases.get(i);
            helper.setBlock(base, stone);
            if (i < 8) helper.setBlock(base.above(), pile);
            if (i == 8) helper.setBlock(base.above(), tip);
            cows[i] = helper.spawn(EntityType.COW, base.above(6));
            cows[i].getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                    .setBaseValue(0);
            var above = helper.absolutePos(base.above());
            var shape = helper.getLevel().getBlockState(above).getCollisionShape(helper.getLevel(), above);
            double surface = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
            cows[i].setPos(above.getX() + 0.5, above.getY() + surface + 4.5, above.getZ() + 0.5);
        }
        helper.succeedWhen(() -> {
            for (var cow : cows) helper.assertTrue(cow.onGround(), "牛尚未落地。" + cow.position() + " " + cow.getHealth());
            for (int i = 0; i < 8; i++) {
                helper.assertTrue(cows[i].getHealth() == cows[8].getHealth(), "碎石堆与滴水石尖端的伤害不同，变体序号为 " + i + "。");
                helper.assertTrue(cows[i].getHealth() < cows[9].getHealth(), "碎石堆未造成额外伤害。");
            }
        });
    }

    @GameTest(template = "ddt_empty")
    public static void terrainDropsAndHosts(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(4, 2, 4));
        var ore = SteeleafOre.BLOCK.get();
        var grass = RosyGround.ROSY_GRASS.get().defaultBlockState().setValue(SnowyDirtBlock.SNOWY, true);
        helper.assertTrue(ore.forHost(grass).getValue(SnowyDirtBlock.SNOWY), "霞草的覆雪状态丢失。");
        for (var tool :
                java.util.List.of(ItemStack.EMPTY, new ItemStack(Items.SHEARS), new ItemStack(Items.DIAMOND_PICKAXE))) {
            for (int i = 0; i < 32; i++) {
                var leaves = Block.getDrops(Cycad.LEAVES.get().defaultBlockState(), level, pos, null, null, tool);
                helper.assertTrue(
                        leaves.size() == 1
                                && leaves.getFirst().is(Cycad.LEAF.get())
                                && leaves.getFirst().getCount() >= 4
                                && leaves.getFirst().getCount() <= 8,
                        "铁树叶掉落错误。");
                var drops = Block.getDrops(
                        CharnockitePebbles.BLOCK.get().defaultBlockState(), level, pos, null, null, tool);
                helper.assertTrue(
                        drops.size() <= 1
                                && drops.stream()
                                        .allMatch(s -> s.is(Items.FLINT) || s.is(TerrainStones.CHARNOCKITE_ITEM.get())),
                        "碎石堆掉落错误。");
            }
        }
        var fragments = Block.getDrops(ore.forHost(grass), level, pos, null);
        helper.assertTrue(fragments.size() == 1 && fragments.getFirst().is(SteeleafOre.FRAGMENT.get()), "钢叶矿掉落错误。");
        helper.succeed();
    }
}
