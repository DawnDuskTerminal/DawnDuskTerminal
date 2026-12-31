package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment046;
import com.dawnduskterminal.modules.experiment.item.ExperimentBookItem;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import com.dawnduskterminal.registry.CreativeTabRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFItems;

import java.util.List;

/**
 * 试验物品栏应紧随主栏目，每个编号对应唯一的展示位置。
 * NeoForge 按栏目间的依赖关系排序，因此还需检查两个栏目的相对位置声明。
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class CreativeTabTests {
    @GameTest(template = "ddt_empty")
    public static void experimentTabSitsRightAfterMainTab(GameTestHelper helper) {
        CreativeModeTab main = CreativeTabRegistry.MAIN.get();
        CreativeModeTab experiment = CreativeTabRegistry.EXPERIMENT_ITEMS.get();
        helper.assertTrue(
                experiment.tabsBefore.contains(DawnDuskTerminal.id("main")),
                "experiment_items must declare dawnduskterminal:main as a tab before it, got " + experiment.tabsBefore);

        List<CreativeModeTab> sorted = CreativeModeTabRegistry.getSortedCreativeModeTabs();
        int mainIndex = sorted.indexOf(main);
        int experimentIndex = sorted.indexOf(experiment);
        helper.assertTrue(
                mainIndex >= 0 && experimentIndex >= 0,
                "both tabs must appear in the sorted tab list, main=" + mainIndex + " experiment=" + experimentIndex);
        helper.assertTrue(
                experimentIndex == mainIndex + 1,
                "experiment_items must sit right after main, got " + mainIndex + " and " + experimentIndex + " in "
                        + sorted.stream().map(CreativeModeTabRegistry::getName).toList());
        helper.succeed();
    }

    /**
     * 逐格核对实际展示的物品。046 沿用权杖的注册名，115 由暮色森林注册。
     */
    @GameTest(template = "ddt_empty")
    public static void experimentTabListsEveryNumberedItemInOrder(GameTestHelper helper) {
        CreativeModeTab tab = CreativeTabRegistry.EXPERIMENT_ITEMS.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(
                FeatureFlags.VANILLA_SET, true, helper.getLevel().registryAccess()));
        List<ItemStack> listed = List.copyOf(tab.getDisplayItems());
        helper.assertTrue(listed.size() == 115, "试验物品栏应当恰有 115 格，实际为 " + listed.size() + " 格。");
        for (int number = 1; number <= 115; number++) {
            Item expected = switch (number) {
                case 46 -> Experiment046.ITEM.get();
                case 115 -> TFItems.EXPERIMENT_115.get();
                default -> item(helper, "experiment_%03d".formatted(number));
            };
            ItemStack stack = listed.get(number - 1);
            helper.assertTrue(stack.is(expected), "第 " + number + " 格应为 " + expected + "，实际为 " + stack + "。");
            if (number == 42 || number == 79) {
                helper.assertTrue(
                        stack.get(DataComponentRegistry.BOOK_ORIGIN) == ExperimentBookItem.Origin.CHEST,
                        "第 " + number + " 格应当展示书籍原本。");
            }
        }
        helper.succeed();
    }

    /**
     * 主栏目把七种石材的台阶、楼梯与墙摆在本体后面
     *
     * <p>主栏目的内容是一张手写的白名单，没写进 {@code accept} 的方块在游戏里整个不出现：
     * 创造栏里没有，JEI 的列表取的就是创造栏，同样没有。
     * 二十一件逐个查注册名，既能钉住漏写的一行，也能钉住没注册上的变体；
     * 另查三件变体紧跟在各自的本体之后，顺序为台阶、楼梯、墙，不得撑到栏目末尾。
     */
    @GameTest(template = "ddt_empty")
    public static void mainTabListsEveryStoneVariant(GameTestHelper helper) {
        CreativeModeTab tab = CreativeTabRegistry.MAIN.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(
                FeatureFlags.VANILLA_SET, true, helper.getLevel().registryAccess()));
        List<Item> listed =
                tab.getDisplayItems().stream().map(ItemStack::getItem).toList();

        for (String stone : List.of(
                "canopy_stone",
                "ochre_block",
                "greenschist",
                "cut_greenschist",
                "twilight_stone",
                "siltstone",
                "charnockite")) {
            Item base = item(helper, stone);
            helper.assertTrue(listed.contains(base), stone + " is registered but missing from the main tab");
            int at = listed.indexOf(base);
            List<String> suffixes = List.of("_slab", "_stairs", "_wall");
            for (int offset = 0; offset < suffixes.size(); offset++) {
                String id = stone + suffixes.get(offset);
                Item variant = item(helper, id);
                helper.assertTrue(variant != Items.AIR, id + " must be registered");
                helper.assertTrue(
                        listed.indexOf(variant) == at + offset + 1,
                        id + " must sit right after " + stone + ", expected slot " + (at + offset + 1) + " got "
                                + listed.indexOf(variant));
            }
        }
        helper.succeed();
    }

    private static Item item(GameTestHelper helper, String path) {
        Item item = BuiltInRegistries.ITEM.get(DawnDuskTerminal.id(path));
        helper.assertTrue(item != Items.AIR, path + " must be registered");
        return item;
    }

    private CreativeTabTests() {}
}
