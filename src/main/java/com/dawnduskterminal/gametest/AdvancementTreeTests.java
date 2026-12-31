package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.advancement.ChronoAdvancements;
import com.dawnduskterminal.advancement.ExplorationAdvancements;
import com.dawnduskterminal.modules.trophy.content.Trophies;
import com.dawnduskterminal.progression.BossProgressTracker;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.dawnduskterminal.world.SkyIslandDensity;
import com.mojang.authlib.GameProfile;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.TreeNodePosition;
import net.minecraft.advancements.critereon.RecipeCraftedTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.ServerAdvancementManager;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFEntities;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AdvancementTreeTests {
    private AdvancementTreeTests() {}

    @GameTest(template = "ddt_empty")
    public static void loginRestoresVisitsButNotRootFromKills(GameTestHelper helper)
            throws ReflectiveOperationException {
        var level = helper.getLevel();
        UUID id = UUID.randomUUID();
        var online = BossProgressTests.onlineIndex(helper, id);
        var player = player(level, id);
        helper.assertTrue(online.putIfAbsent(id, player) == null, "测试玩家的在线索引不应发生冲突。");
        player.setPos(0, -11, 0);
        ChronoAdvancements.restoreProgress(player);
        ExplorationAdvancements.tick(player);
        helper.assertFalse(done(player, "enter_chrono") || done(player, "deep_light"), "主世界的地下不应计入晨昏线探索。");
        player.setData(AttachmentRegistry.VISITED_POLAR_DAWN, true);
        ChronoAdvancements.restoreProgress(player);
        helper.assertTrue(done(player, "enter_chrono") && done(player, "polar_dawn"), "极昼首访记录应当补发两项到访进度。");
        helper.assertFalse(done(player, "root") || done(player, "polar_dusk"), "极昼首访记录不能代替奖杯或极夜记录。");
        var queen = TFEntities.SNOW_QUEEN.get().create(level);
        BossProgressTracker.onBossKilled(
                new LivingDeathEvent(queen, level.damageSources().playerAttack(player)), player);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(BossProgressTracker.unlocked(player), "服务器刻结束后应当记录首领击杀。");
            helper.assertFalse(done(player, "root"), "仅击杀首领不应完成根进度。");
            ChronoAdvancements.restoreProgress(player);
            helper.assertFalse(done(player, "root"), "登录时不应依据击杀记录补发根进度。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void anyEncasedDustTrophyCompletesRoot(GameTestHelper helper) {
        for (var trophy : List.of(Trophies.UR_GHAST_TROPHY, Trophies.HYDRA_TROPHY, Trophies.SNOW_QUEEN_TROPHY)) {
            var player = player(helper.getLevel());
            var stack = trophy.get().getDefaultInstance();
            player.getInventory().setItem(0, stack);
            CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), stack);
            helper.assertTrue(done(player, "root"), trophy.getId() + " 应当独立完成根进度。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void briefDescentBelowBoundaryCounts(GameTestHelper helper) {
        PortalTeleporterTests.withChronoLevel(helper, level -> {
            var player = player(level);
            player.setPos(0, -10, 0);
            ChronoAdvancements.restoreProgress(player);
            helper.assertTrue(done(player, "enter_chrono"), "在晨昏线登录时应当补发到访进度。");
            ExplorationAdvancements.tick(player);
            helper.assertFalse(done(player, "deep_light"), "恰好位于高度下限时不应完成进度。");
            player.tickCount = 1 - Math.floorMod(player.getId(), 20) + 20;
            player.setPos(0, -10.01, 0);
            ExplorationAdvancements.tick(player);
            helper.assertTrue(done(player, "deep_light"), "短暂越过高度下限也应完成进度。");
        });
        helper.succeed();
    }

    private static ServerPlayer player(ServerLevel level) {
        return player(level, UUID.randomUUID());
    }

    private static ServerPlayer player(ServerLevel level, UUID id) {
        return new ServerPlayer(
                level.getServer(), level, new GameProfile(id, "explorer"), ClientInformation.createDefault()) {
            @Override
            public void displayClientMessage(Component message, boolean overlay) {}
        };
    }

    @GameTest(template = "ddt_empty")
    public static void skyGateRequiresLandingOnAnIsland(GameTestHelper helper) {
        PortalTeleporterTests.withGeneratedChronoLevel(helper, level -> {
            var islands = SkyIslandDensity.of(level.getChunkSource().randomState());
            BlockPos top = findIsland(level, islands);
            var player = player(level);
            var surface = top.above();
            while (!level.isEmptyBlock(surface)) surface = surface.above();
            player.setPos(top.getX() + 0.5, surface.getY(), top.getZ() + 0.5);
            player.setOnGround(false);
            ExplorationAdvancements.tick(player);
            helper.assertFalse(done(player, "sky_gate"), "飞过空岛时不应完成天门进度。");
            player.setOnGround(true);
            ExplorationAdvancements.tick(player);
            helper.assertTrue(done(player, "sky_gate"), "踏上自然生成的空岛应当完成天门进度。");
            player = player(level);
            for (int i = 1; i <= 6; i++) level.setBlockAndUpdate(top.above(i), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(top.above(2), Blocks.AIR.defaultBlockState());
            player.setPos(top.getX() + 0.5, top.getY() + 7, top.getZ() + 0.5);
            player.setOnGround(true);
            ExplorationAdvancements.tick(player);
            helper.assertFalse(done(player, "sky_gate"), "与岛体分离的平台不应计入空岛。");
            level.setBlockAndUpdate(top.above(2), Blocks.STONE.defaultBlockState());
            player.mainSupportingBlockPos = Optional.empty();
            helper.assertTrue(player.onGround() && player.getOnPos().equals(top.above(6)), "玩家应站在覆盖层上。");
            ExplorationAdvancements.tick(player);
            helper.assertTrue(done(player, "sky_gate"), "踏上与岛体相连的覆盖层应当完成天门进度。");
        });
        helper.succeed();
    }

    private static BlockPos findIsland(ServerLevel level, SkyIslandDensity islands) {
        if (!islands.ready()) throw new AssertionError("晨昏线维度未加载空岛密度函数。");
        for (int x = -2048; x <= 2048; x += 32) {
            for (int z = -2048; z <= 2048; z += 32) {
                for (int y = 310; y >= 220; y--) {
                    if (!islands.isIsland(x, y, z)) continue;
                    var pos = new BlockPos(x, y, z);
                    // 每列仅取密度判据命中的最高点，确保测试平台本身位于岛体之外。
                    if (!level.isEmptyBlock(pos)) return pos;
                    break;
                }
            }
        }
        throw new AssertionError("未找到可供测试的空岛。");
    }

    private static boolean done(ServerPlayer player, String path) {
        var entry = player.server.getAdvancements().get(DawnDuskTerminal.id(path));
        return player.getAdvancements().getOrStartProgress(entry).isDone();
    }

    @GameTest(template = "ddt_empty")
    public static void reviewedTreeLoadsWithItsLayoutAndRequirements(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var manager = server.getAdvancements();
        var visible = manager.getAllAdvancements().stream()
                .filter(entry -> entry.id().getNamespace().equals(DawnDuskTerminal.MOD_ID))
                .filter(entry -> entry.value().display().isPresent())
                .toList();
        helper.assertTrue(visible.size() == 31, "晨昏线应当载入审核稿中的全部 31 项可见进度。");
        var root = manager.tree().get(DawnDuskTerminal.id("root"));
        helper.assertTrue(root != null, "应当载入晨昏线进度树的根节点。");
        record Position(float x, float y) {}
        var positions = new ArrayList<Position>();
        for (var entry : visible) {
            var node = manager.tree().get(entry);
            helper.assertTrue(node != null && node.root() == root, entry.id() + " 应当连入晨昏线进度树。");
            var display = entry.value().display().orElseThrow();
            positions.add(new Position(display.getX(), display.getY()));
        }
        TreeNodePosition.run(root);
        for (int i = 0; i < visible.size(); i++) {
            var entry = visible.get(i);
            var display = entry.value().display().orElseThrow();
            helper.assertTrue(
                    positions.get(i).equals(new Position(display.getX(), display.getY())),
                    entry.id() + " 应使用原版进度树的自动排列。");
        }

        int model = 1;
        for (var path : List.of("routes", "deep_light", "tidal_night", "tidal_day", "all_experiments")) {
            var icon = advancement(manager, path).display().orElseThrow().getIcon();
            var component = icon.get(DataComponents.CUSTOM_MODEL_DATA);
            helper.assertTrue(component != null && component.value() == model++, path + " 应当使用对应的自定义图标。");
        }

        var collection = advancement(manager, "all_experiments");
        helper.assertTrue(collection.criteria().size() == 115, "试验物品应当涵盖全部 115 个编号。");
        for (int i = 1; i <= 115; i++) {
            var criterion = String.format(Locale.ROOT, "number_%03d", i);
            helper.assertFalse(
                    collection.requirements().test(name -> !name.equals(criterion)), "缺少 " + criterion + " 时不应完成收集。");
        }
        for (var path : List.of("tower_tech_1", "tower_tech_2", "tower_tech_3")) {
            var technology = advancement(manager, path);
            for (var criterion : technology.criteria().entrySet()) {
                helper.assertTrue(technology.requirements().test(criterion.getKey()::equals), path + " 中任一配方都应独立满足条件。");
                helper.assertTrue(
                        criterion.getValue().triggerInstance() instanceof RecipeCraftedTrigger.TriggerInstance recipe
                                && server.getRecipeManager()
                                        .byKey(recipe.recipeId())
                                        .isPresent(),
                        path + " 应当监听已加载配方的实际制作事件。");
            }
        }
        helper.succeed();
    }

    private static Advancement advancement(ServerAdvancementManager manager, String path) {
        return java.util.Objects.requireNonNull(manager.get(DawnDuskTerminal.id(path)), path)
                .value();
    }
}
