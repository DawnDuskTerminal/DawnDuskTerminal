package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.TreeNodePosition;
import net.minecraft.advancements.critereon.RecipeCraftedTrigger;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.ServerAdvancementManager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AdvancementTreeTests {
    private AdvancementTreeTests() {}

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
