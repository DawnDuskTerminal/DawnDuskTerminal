package com.dawnduskterminal.gametest;

import static com.dawnduskterminal.gametest.GameTestResources.readJson;

import com.dawnduskterminal.modules.trophy.content.RangerFigurine;
import com.dawnduskterminal.modules.trophy.entity.RangerFigurineEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * 游侠雕像的红石规格：通入信号就找落点飞一条高抛物线，砸中时是铁砧伤害，落地变回方块
 *
 * <p>落点分两档：8 格内最近的活物脚下那一格优先；没有活物时在 4 格半径内的地面上随机挑一处。
 * 抛物线从高到低找一条不撞方块的，路径受阻时按实际碰撞结果移动。
 * 伤害按原版铁砧的公式随落下高度增长，类型是 {@code minecraft:falling_anvil}。
 * 每个用例给一个独立 batch：8 格搜索半径会把同场别的用例刷出来的生物也算进去。
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class RangerFigurineTests {
    /** 没有活物时通入信号：方块离场，实体飞出一条高抛物线，落地放回同朝向的方块 */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_launch", timeoutTicks = 160)
    public static void poweredFigurineFliesAHighArcAndBecomesABlockAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos statue = new BlockPos(5, 2, 5);
        BlockPos absStatue = helper.absolutePos(statue);
        BlockState placed =
                RangerFigurine.BLOCK.get().defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 5);
        level.setBlock(absStatue, placed, 3);

        helper.setBlock(statue.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(statue.west(), Blocks.AIR);

        helper.assertTrue(
                level.getBlockState(absStatue).isAir(),
                "a powered figurine must leave its place and become an entity, got " + level.getBlockState(absStatue));
        helper.assertTrue(
                figurines(helper).size() == 1,
                "a powered figurine must spawn exactly one flying entity, got "
                        + figurines(helper).size());

        helper.runAfterDelay(20, () -> {
            List<RangerFigurineEntity> flying = figurines(helper);
            helper.assertTrue(flying.size() == 1, "the figurine must still be flying after 20 ticks");
            helper.assertTrue(
                    flying.get(0).getY() > absStatue.getY() + 4.0D,
                    "the arc must climb well above the launch point, was at y="
                            + flying.get(0).getY());
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(
                    figurines(helper).isEmpty(), "the figurine must have landed and turned back into a block");
            BlockPos landed = findFigurine(helper);
            helper.assertTrue(landed != null, "a landed figurine must be a block again, none found in the template");
            helper.assertTrue(
                    Math.abs(landed.getX() - absStatue.getX()) <= RangerFigurineEntity.RANDOM_RADIUS
                            && Math.abs(landed.getZ() - absStatue.getZ()) <= RangerFigurineEntity.RANDOM_RADIUS,
                    "with no mob around the landing spot must sit within 4 blocks, landed at " + landed + " from "
                            + absStatue);
            helper.assertTrue(
                    level.getBlockState(landed).getValue(BlockStateProperties.ROTATION_16) == 5,
                    "the landed figurine must keep the rotation it was launched with, got "
                            + level.getBlockState(landed));
            helper.succeed();
        });
    }

    /** 落点位于发射列时，雕像应当落回原位，不得穿过支撑方块落至下层。 */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_origin")
    public static void originColumnLandingStaysOnItsFloor(GameTestHelper helper) throws ReflectiveOperationException {
        BlockPos statue = new BlockPos(5, 5, 5);
        helper.setBlock(statue.below(4), Blocks.STONE);
        helper.setBlock(statue.below(), Blocks.STONE);
        helper.setBlock(statue, RangerFigurine.BLOCK.get().defaultBlockState());
        BlockPos origin = helper.absolutePos(statue);

        var groundSpot = RangerFigurineEntity.class.getDeclaredMethod(
                "groundSpot", Level.class, BlockPos.class, int.class, int.class);
        groundSpot.setAccessible(true);
        BlockPos landing = (BlockPos) groundSpot.invoke(null, helper.getLevel(), origin, origin.getX(), origin.getZ());
        helper.assertTrue(origin.equals(landing), "expected landing at " + origin + ", got " + landing);
        helper.succeed();
    }

    /** 8 格内的最近活物是目标：抛物线砸在它身上，伤害类型是 falling_anvil，随后方块落在它站的那一格 */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_mob", timeoutTicks = 160)
    public static void nearestMobIsSmashedWithAnvilDamage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos statue = new BlockPos(3, 2, 3);
        helper.setBlock(statue, RangerFigurine.BLOCK.get().defaultBlockState());
        // 目标脚下是一朵花：脆弱方块不挡路，落点就落在花那一格并把花顶掉
        helper.setBlock(new BlockPos(7, 2, 3), Blocks.POPPY);
        Mob golem = helper.spawn(EntityType.IRON_GOLEM, 7, 2, 3);
        golem.setNoAi(true);
        float health = golem.getHealth();

        helper.setBlock(statue.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(statue.west(), Blocks.AIR);
        // 伤害来源在受击后 40 tick 就过期，落地后要在这个窗口内读，不能等到 80 tick
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(figurines(helper).isEmpty(), "the figurine must have landed on the mob");
            // 拱顶比落点高 8 格，离散运动实际到达 7.6 格：ceil(7.6 - 1) = 7，7 × 2 = 14 点
            helper.assertTrue(
                    golem.getHealth() == health - 14.0F,
                    "the mob must take 14 anvil damage, health " + health + " -> " + golem.getHealth());
            helper.assertTrue(
                    golem.getLastDamageSource() != null
                            && golem.getLastDamageSource().is(DamageTypes.FALLING_ANVIL),
                    "the damage type must be falling_anvil, got " + golem.getLastDamageSource());
            helper.assertTrue(
                    level.getBlockState(helper.absolutePos(new BlockPos(7, 2, 3)))
                            .is(RangerFigurine.BLOCK.get()),
                    "the figurine must turn back into a block where the mob stood and destroy the poppy, got "
                            + level.getBlockState(helper.absolutePos(new BlockPos(7, 2, 3))));
            helper.succeed();
        });
    }

    /** 没有活物时落点在 4 格半径内随机取，落地仍是方块 */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_random", timeoutTicks = 160)
    public static void randomLandingStaysWithinFourBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos statue = new BlockPos(8, 2, 8);
        BlockPos absStatue = helper.absolutePos(statue);
        helper.setBlock(statue, RangerFigurine.BLOCK.get().defaultBlockState());
        helper.setBlock(statue.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(statue.west(), Blocks.AIR);
        helper.assertTrue(figurines(helper).size() == 1, "the figurine must take off before the landing check");

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(figurines(helper).isEmpty(), "the figurine must have landed");
            BlockPos landed = findFigurine(helper);
            helper.assertTrue(landed != null, "the landed figurine must be a block again, none found");
            double dx = landed.getX() + 0.5D - (absStatue.getX() + 0.5D);
            double dz = landed.getZ() + 0.5D - (absStatue.getZ() + 0.5D);
            helper.assertTrue(
                    dx * dx + dz * dz <= RangerFigurineEntity.RANDOM_RADIUS * RangerFigurineEntity.RANDOM_RADIUS,
                    "the random landing spot must stay within 4 blocks, landed at " + landed + " from " + absStatue);
            helper.succeed();
        });
    }

    /** 摆到已有红石信号的位置上也要当场发射（onPlace 这一路） */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_onplace", timeoutTicks = 160)
    public static void placedIntoPowerLaunchesImmediately(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos statue = new BlockPos(8, 2, 8);
        BlockPos absStatue = helper.absolutePos(statue);
        helper.setBlock(statue.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(statue, RangerFigurine.BLOCK.get().defaultBlockState());
        helper.setBlock(statue.west(), Blocks.AIR);

        helper.assertTrue(
                level.getBlockState(absStatue).isAir(),
                "a figurine placed next to an existing signal must launch at once, got "
                        + level.getBlockState(absStatue));
        helper.assertTrue(figurines(helper).size() == 1, "the launch must spawn exactly one flying entity");

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(figurines(helper).isEmpty(), "the figurine must land and turn back into a block");
            helper.assertTrue(findFigurine(helper) != null, "the landed figurine must be a block again");
            helper.succeed();
        });
    }

    /** 飞行途中新增的墙体应阻挡雕像，并保护墙后的目标。 */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_wall", timeoutTicks = 100)
    public static void wallAddedInFlightStopsFigurine(GameTestHelper helper) {
        floor(helper);
        BlockPos statue = new BlockPos(3, 2, 5);
        Mob target = helper.spawn(EntityType.IRON_GOLEM, 9, 2, 5);
        target.setNoAi(true);
        float health = target.getHealth();
        helper.setBlock(statue, RangerFigurine.BLOCK.get().defaultBlockState());
        helper.setBlock(statue.west(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(figurines(helper).size() == 1, "expected a figurine in flight");
            for (int y = 2; y <= 12; y++) {
                helper.setBlock(new BlockPos(6, y, 5), Blocks.STONE);
            }
        });
        helper.runAfterDelay(55, () -> {
            helper.assertTrue(target.getHealth() == health, "the wall must prevent remote damage");
            helper.assertTrue(
                    helper.getBlockState(new BlockPos(5, 2, 5)).is(RangerFigurine.BLOCK.get()),
                    "the figurine must land on the near side of the wall");
            helper.succeed();
        });
    }

    /** 雕像撞击顶板后应在顶板下方着地。 */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_blocked", timeoutTicks = 120)
    public static void blockedArcStopsAtCeiling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos statue = new BlockPos(8, 2, 8);
        BlockPos absStatue = helper.absolutePos(statue);
        helper.setBlock(statue, RangerFigurine.BLOCK.get().defaultBlockState());
        helper.setBlock(statue.above(), Blocks.STONE);
        helper.setBlock(statue.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(statue.west(), Blocks.AIR);

        helper.assertTrue(
                level.getBlockState(absStatue).isAir(),
                "a powered figurine must launch even under a solid ceiling, got " + level.getBlockState(absStatue));
        helper.assertTrue(
                figurines(helper).size() == 1,
                "a blocked figurine must still spawn one flying entity, got "
                        + figurines(helper).size());
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(figurines(helper).isEmpty(), "the figurine must land and turn back into a block");
            helper.assertTrue(findFigurine(helper) != null, "the figurine must be a block again");
            helper.succeed();
        });
    }

    /** 头顶只剩一格空也要发射：8 到 2 格的弧线都会被顶上的方块挡住，1 格弧线走得通 */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_onegap", timeoutTicks = 120)
    public static void oneBlockClearanceStillLaunches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos statue = new BlockPos(8, 2, 8);
        BlockPos absStatue = helper.absolutePos(statue);
        helper.setBlock(statue, RangerFigurine.BLOCK.get().defaultBlockState());
        // 雕像头顶 y=3 是唯一一格空，y=4 封顶
        helper.setBlock(statue.above().above(), Blocks.STONE);
        helper.setBlock(statue.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(statue.west(), Blocks.AIR);

        helper.assertTrue(
                level.getBlockState(absStatue).isAir(),
                "with one block of headroom the figurine must still launch, got " + level.getBlockState(absStatue));
        helper.assertTrue(figurines(helper).size() == 1, "the one-block gap launch must spawn one entity");
        helper.runAfterDelay(7, () -> {
            List<RangerFigurineEntity> flying = figurines(helper);
            helper.assertTrue(flying.size() == 1, "the figurine must still be in the air after 7 ticks");
            helper.assertTrue(
                    flying.get(0).getY() > absStatue.getY() + 0.5D,
                    "the one-block arc must still lift the figurine, was at y="
                            + flying.get(0).getY());
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(figurines(helper).isEmpty(), "the figurine must land and turn back into a block");
            helper.assertTrue(findFigurine(helper) != null, "the figurine must be a block again");
            helper.succeed();
        });
    }

    /** 落地那一格旁边就有红石信号：放回方块走 onPlace，当场再次发射 */
    @GameTest(template = "ddt_empty", batch = "ranger_figurine_relaunch", timeoutTicks = 140)
    public static void landingNextToPowerLaunchesAgain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos statue = new BlockPos(3, 2, 3);
        helper.setBlock(statue, RangerFigurine.BLOCK.get().defaultBlockState());
        Mob golem = helper.spawn(EntityType.IRON_GOLEM, 7, 2, 3);
        golem.setNoAi(true);
        // 落点 (7,2,3) 的东边紧贴红石块
        helper.setBlock(new BlockPos(8, 2, 3), Blocks.REDSTONE_BLOCK);
        helper.setBlock(statue.west(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(statue.west(), Blocks.AIR);

        helper.runAfterDelay(50, () -> {
            BlockPos landing = helper.absolutePos(new BlockPos(7, 2, 3));
            helper.assertTrue(
                    figurines(helper).size() == 1,
                    "landing next to a redstone signal must launch again, got "
                            + figurines(helper).size() + " flying entities");
            helper.assertTrue(
                    level.getBlockState(landing).isAir(),
                    "the landed block must be launched away at once, got " + level.getBlockState(landing));
            helper.succeed();
        });
    }

    /** 铁砧伤害公式与原版落体一致，常量与搜索半径是规格的一部分 */
    @GameTest(template = "ddt_empty")
    public static void anvilDamageFollowsTheVanillaFormula(GameTestHelper helper) {
        helper.assertTrue(
                RangerFigurineEntity.TARGET_RADIUS == 8.0D,
                "the nearest-mob search radius is 8 blocks, got " + RangerFigurineEntity.TARGET_RADIUS);
        helper.assertTrue(
                RangerFigurineEntity.RANDOM_RADIUS == 4.0D,
                "the random landing radius is 4 blocks, got " + RangerFigurineEntity.RANDOM_RADIUS);
        helper.assertTrue(RangerFigurineEntity.anvilDamage(0.0D) == 0, "no fall, no damage");
        helper.assertTrue(RangerFigurineEntity.anvilDamage(1.0D) == 0, "one block of fall is free of damage");
        helper.assertTrue(RangerFigurineEntity.anvilDamage(2.0D) == 2, "two blocks of fall deal 2 damage");
        helper.assertTrue(RangerFigurineEntity.anvilDamage(8.0D) == 14, "eight blocks of fall deal 14 damage");
        helper.assertTrue(
                RangerFigurineEntity.anvilDamage(21.0D) == RangerFigurineEntity.ANVIL_DAMAGE_MAX,
                "twenty-one blocks of fall reach the 40 damage cap");
        helper.assertTrue(
                RangerFigurineEntity.anvilDamage(100.0D) == RangerFigurineEntity.ANVIL_DAMAGE_MAX,
                "the anvil damage never exceeds 40");
        helper.succeed();
    }

    /** 方块属性照石质那一套：硬度 1.5、抗爆 6、需镐、石质音效、石质地图色 */
    @GameTest(template = "ddt_empty")
    @SuppressWarnings("deprecation") // 爆炸抗性只有这个没带 Explosion 的取值入口，NeoForge 把它标了废弃
    public static void figurineUsesStoneProperties(GameTestHelper helper) {
        BlockState state = RangerFigurine.BLOCK.get().defaultBlockState();
        helper.assertTrue(
                state.getDestroySpeed(helper.getLevel(), BlockPos.ZERO) == 1.5F,
                "the figurine must be as hard as stone (1.5), got "
                        + state.getDestroySpeed(helper.getLevel(), BlockPos.ZERO));
        helper.assertTrue(
                RangerFigurine.BLOCK.get().getExplosionResistance() == 6.0F,
                "the figurine must be as blast resistant as stone (6.0), got "
                        + RangerFigurine.BLOCK.get().getExplosionResistance());
        helper.assertTrue(state.requiresCorrectToolForDrops(), "the figurine must need the right tool, like stone");
        helper.assertTrue(
                state.getSoundType(helper.getLevel(), BlockPos.ZERO, null) == SoundType.STONE,
                "the figurine must use the stone sound set, got "
                        + state.getSoundType(helper.getLevel(), BlockPos.ZERO, null));
        helper.assertTrue(
                state.is(BlockTags.MINEABLE_WITH_PICKAXE),
                "the figurine must stay in #minecraft:mineable/pickaxe, otherwise a pickaxe cannot drop it");
        helper.assertTrue(
                RangerFigurine.BLOCK.get().defaultMapColor() == MapColor.STONE,
                "the figurine map color must be STONE, got "
                        + RangerFigurine.BLOCK.get().defaultMapColor());
        helper.succeed();
    }

    /** 检查展示变换是否齐全，并验证第一人称双手使用相同的雕像姿态。 */
    @GameTest(template = "ddt_empty")
    public static void itemModelDefinesEveryDisplayContext(GameTestHelper helper) {
        JsonObject model = readJson(helper, "/assets/dawnduskterminal/models/item/forest_ranger_figurine.json");
        helper.assertTrue(model != null, "the figurine item model is missing");
        JsonObject display = model.getAsJsonObject("display");
        helper.assertTrue(display != null, "the figurine item model must define display transforms");
        for (String context : new String[] {
            "gui",
            "ground",
            "fixed",
            "thirdperson_righthand",
            "thirdperson_lefthand",
            "firstperson_righthand",
            "firstperson_lefthand"
        }) {
            helper.assertTrue(display.has(context), "the figurine item model is missing display " + context);
            JsonObject transform = display.getAsJsonObject(context);
            helper.assertTrue(
                    transform.has("rotation") && transform.has("translation") && transform.has("scale"),
                    "display " + context + " must carry rotation, translation and scale, got " + transform);
        }
        JsonObject right = display.getAsJsonObject("firstperson_righthand");
        helper.assertTrue(right.equals(display.get("firstperson_lefthand")), "the game mirrors the left hand");
        helper.assertTrue(
                right.get("rotation").equals(JsonParser.parseString("[-9,155,-3]"))
                        && right.get("translation").equals(JsonParser.parseString("[0.5,4,0]"))
                        && right.get("scale").equals(JsonParser.parseString("[0.5,0.5,0.5]")),
                "the first-person pose must match the seated doll reference");
        helper.succeed();
    }

    /** 在模板里铺一层 y=1 的石地板，y=2 起是活动层 */
    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /** 模板范围内的飞行实体 */
    private static List<RangerFigurineEntity> figurines(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(8, 8, 8));
        AABB box = new AABB(
                origin.getX() - 24.0D,
                origin.getY() - 24.0D,
                origin.getZ() - 24.0D,
                origin.getX() + 24.0D,
                origin.getY() + 24.0D,
                origin.getZ() + 24.0D);
        return helper.getLevel().getEntitiesOfClass(RangerFigurineEntity.class, box);
    }

    /** 模板里放着的那一尊雕像方块；没有时返回 {@code null} */
    private static BlockPos findFigurine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
                    if (level.getBlockState(pos).is(RangerFigurine.BLOCK.get())) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private RangerFigurineTests() {}
}
