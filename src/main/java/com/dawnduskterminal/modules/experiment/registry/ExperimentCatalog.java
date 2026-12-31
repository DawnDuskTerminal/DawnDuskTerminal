package com.dawnduskterminal.modules.experiment.registry;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.content.Experiment001;
import com.dawnduskterminal.modules.experiment.content.Experiment003;
import com.dawnduskterminal.modules.experiment.content.Experiment007;
import com.dawnduskterminal.modules.experiment.content.Experiment008;
import com.dawnduskterminal.modules.experiment.content.Experiment015;
import com.dawnduskterminal.modules.experiment.content.Experiment017;
import com.dawnduskterminal.modules.experiment.content.Experiment019;
import com.dawnduskterminal.modules.experiment.content.Experiment020;
import com.dawnduskterminal.modules.experiment.content.Experiment032;
import com.dawnduskterminal.modules.experiment.content.Experiment033;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.content.Experiment042;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.content.Experiment046;
import com.dawnduskterminal.modules.experiment.content.Experiment047;
import com.dawnduskterminal.modules.experiment.content.Experiment048;
import com.dawnduskterminal.modules.experiment.content.Experiment049;
import com.dawnduskterminal.modules.experiment.content.Experiment050;
import com.dawnduskterminal.modules.experiment.content.Experiment059;
import com.dawnduskterminal.modules.experiment.content.Experiment060;
import com.dawnduskterminal.modules.experiment.content.Experiment061;
import com.dawnduskterminal.modules.experiment.content.Experiment066;
import com.dawnduskterminal.modules.experiment.content.Experiment070;
import com.dawnduskterminal.modules.experiment.content.Experiment074;
import com.dawnduskterminal.modules.experiment.content.Experiment079;
import com.dawnduskterminal.modules.experiment.content.Experiment104;
import com.dawnduskterminal.modules.experiment.content.Experiment107;
import com.dawnduskterminal.modules.experiment.e004.content.Experiment004;
import com.dawnduskterminal.modules.experiment.e010.content.Experiment010;
import com.dawnduskterminal.modules.experiment.e011.content.Experiment011;
import com.dawnduskterminal.modules.experiment.e012.content.Experiment012;
import com.dawnduskterminal.modules.experiment.e027.content.Experiment027;
import com.dawnduskterminal.modules.experiment.e028.content.Experiment028;
import com.dawnduskterminal.modules.experiment.e045.content.Experiment045;
import com.dawnduskterminal.modules.experiment.e051.content.Experiment051;
import com.dawnduskterminal.modules.experiment.e052.content.Experiment052;
import com.dawnduskterminal.modules.experiment.e055.content.Experiment055;
import com.dawnduskterminal.modules.experiment.e056.content.Experiment056;
import com.dawnduskterminal.modules.experiment.e057.content.Experiment057;
import com.dawnduskterminal.modules.experiment.e065.content.Experiment065;
import com.dawnduskterminal.modules.experiment.e069.content.Experiment069;
import com.dawnduskterminal.modules.experiment.e076.content.Experiment076;
import com.dawnduskterminal.modules.experiment.e095.content.Experiment095;
import com.dawnduskterminal.modules.experiment.e114.content.Experiment114;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Collections;
import java.util.Locale;
import java.util.SortedMap;
import java.util.TreeMap;

/** 仅在注册时构建清单，按编号依次初始化各内容类。 */
final class ExperimentCatalog {
    private final SortedMap<Integer, DeferredItem<Item>> textured = new TreeMap<>();
    private final SortedMap<Integer, DeferredItem<Item>> placeholders = new TreeMap<>();
    private final SortedMap<Integer, DeferredItem<Item>> simpleItems = new TreeMap<>();
    private final SortedMap<Integer, DeferredItem<? extends Item>> behaviorItems = new TreeMap<>();
    private final SortedMap<Integer, DeferredItem<? extends Item>> numberedItems = new TreeMap<>();

    ExperimentCatalog() {
        behavior(1, Experiment001.ITEM);
        placeholder(2);
        textured(3, Experiment003.ITEM);
        behavior(4, Experiment004.ITEM);
        textured(5);
        textured(6);
        behavior(7, Experiment007.ITEM);
        behavior(8, Experiment008.ITEM);
        textured(9);
        behavior(10, Experiment010.ITEM);
        behavior(11, Experiment011.ITEM);
        behavior(12, Experiment012.ITEM);
        textured(13);
        placeholder(14);
        textured(15, Experiment015.ITEM);
        textured(16);
        behavior(17, Experiment017.ITEM);
        textured(18);
        behavior(19, Experiment019.ITEM);
        behavior(20, Experiment020.ITEM);
        textured(21);
        textured(22);
        textured(23);
        textured(24);
        placeholder(25);
        placeholder(26);
        behavior(27, Experiment027.ITEM);
        textured(28, Experiment028.ITEM);
        textured(29);
        textured(30);
        placeholder(31);
        behavior(32, Experiment032.ITEM);
        behavior(33, Experiment033.ITEM);
        placeholder(34);
        textured(35);
        behavior(36, Experiment036.ITEM);
        behavior(37, Experiment037.ITEM);
        behavior(38, Experiment038.ITEM);
        placeholder(39);
        behavior(40, Experiment040.ITEM);
        behavior(41, Experiment041.ITEM);
        behavior(42, Experiment042.ITEM);
        behavior(43, Experiment043.ITEM);
        placeholder(44);
        behavior(45, Experiment045.ITEM);
        behavior(46, Experiment046.ITEM);
        behavior(47, Experiment047.ITEM);
        behavior(48, Experiment048.ITEM);
        behavior(49, Experiment049.ITEM);
        behavior(50, Experiment050.ITEM);
        behavior(51, Experiment051.ITEM);
        behavior(52, Experiment052.ITEM);
        placeholder(53);
        placeholder(54);
        behavior(55, Experiment055.ITEM);
        behavior(56, Experiment056.ITEM);
        behavior(57, Experiment057.ITEM);
        textured(58);
        behavior(59, Experiment059.ITEM);
        behavior(60, Experiment060.ITEM);
        behavior(61, Experiment061.ITEM);
        placeholder(62);
        placeholder(63);
        textured(64);
        behavior(65, Experiment065.ITEM);
        behavior(66, Experiment066.ITEM);
        placeholder(67);
        textured(68);
        behavior(69, Experiment069.ITEM);
        behavior(70, Experiment070.ITEM);
        placeholder(71);
        textured(72);
        textured(73);
        behavior(74, Experiment074.ITEM);
        textured(75);
        behavior(76, Experiment076.ITEM);
        textured(77);
        placeholder(78);
        textured(79, Experiment079.ITEM);
        placeholder(80);
        placeholder(81);
        textured(82);
        placeholder(83);
        placeholder(84);
        textured(85);
        placeholder(86);
        placeholder(87);
        textured(88);
        placeholder(89);
        textured(90);
        placeholder(91);
        placeholder(92);
        placeholder(93);
        placeholder(94);
        behavior(95, Experiment095.ITEM);
        placeholder(96);
        placeholder(97);
        placeholder(98);
        placeholder(99);
        textured(100);
        placeholder(101);
        placeholder(102);
        placeholder(103);
        behavior(104, Experiment104.ITEM);
        textured(105);
        placeholder(106);
        behavior(107, Experiment107.ITEM);
        placeholder(108);
        placeholder(109);
        textured(110);
        placeholder(111);
        placeholder(112);
        textured(113);
        behavior(114, Experiment114.ITEM);
        if (numberedItems.size() != 114) {
            throw new IllegalStateException("试验物品清单必须包含 001 至 114 号物品。");
        }
    }

    private void add(int number, DeferredItem<? extends Item> item) {
        if (number != numberedItems.size() + 1) {
            throw new IllegalStateException("试验物品编号不连续或重复：" + number);
        }
        numberedItems.put(number, item);
    }

    private void behavior(int number, DeferredItem<? extends Item> item) {
        add(number, item);
        behaviorItems.put(number, item);
    }

    private void placeholder(int number) {
        DeferredItem<Item> item = registerSimple(number);
        add(number, item);
        simpleItems.put(number, item);
        placeholders.put(number, item);
    }

    private void textured(int number) {
        textured(number, registerSimple(number));
    }

    private void textured(int number, DeferredItem<Item> item) {
        add(number, item);
        simpleItems.put(number, item);
        textured.put(number, item);
    }

    private static DeferredItem<Item> registerSimple(int number) {
        String name = String.format(Locale.ROOT, "experiment_%03d", number);
        return ITEMS.registerSimpleItem(name);
    }

    SortedMap<Integer, DeferredItem<Item>> textured() {
        return Collections.unmodifiableSortedMap(textured);
    }

    SortedMap<Integer, DeferredItem<Item>> placeholders() {
        return Collections.unmodifiableSortedMap(placeholders);
    }

    SortedMap<Integer, DeferredItem<? extends Item>> behaviorItems() {
        return Collections.unmodifiableSortedMap(behaviorItems);
    }

    SortedMap<Integer, DeferredItem<Item>> simpleItems() {
        return Collections.unmodifiableSortedMap(simpleItems);
    }

    SortedMap<Integer, DeferredItem<? extends Item>> numberedItems() {
        return Collections.unmodifiableSortedMap(numberedItems);
    }
}
