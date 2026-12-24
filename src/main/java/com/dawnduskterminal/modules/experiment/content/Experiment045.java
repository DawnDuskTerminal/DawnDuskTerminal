package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment045Item;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment045：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment045 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_045";

    /**
     * 试验物品 045：一面盾，格挡那套整份照抄原版盾（{@link Experiment045Item} 继承 {@code ShieldItem}）
     *
     * <p>耐久与 {@code Items.SHIELD} 同为 336，且同样带上「旗面图案」这个组件的空表：默认没有图案时盾面走
     * {@code item/experiment_045_nopattern}，一旦被挂上图案或底色就换 {@code item/experiment_045_base}
     * 并把图案一层层叠上去（见客户端 {@code client/Experiment045ShieldRenderer}）
     */
    public static final DeferredItem<Experiment045Item> ITEM = ITEMS.register(
            ID,
            () -> new Experiment045Item(new Item.Properties()
                    .durability(Experiment045Item.DURABILITY)
                    .component(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment045() {}
}
