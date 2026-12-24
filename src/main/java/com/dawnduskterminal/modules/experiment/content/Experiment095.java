package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment095Item;
import com.dawnduskterminal.modules.experiment.registry.JukeboxSongRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment095：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment095 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_095";

    /**
     * 试验物品 095：镇魂曲，按住右键奏一支循环曲、每 0.5 秒甩出一圈音符，32 格内除自己以外的活物
     * 每 tick 挨一次 {@code 0.5 × (32 - 距离)} 的伤害，按住期间每秒扣 1 点耐久
     *
     * <p>整个过程在 {@link com.dawnduskterminal.modules.experiment.item.RequiemProcess}：这一段挂在服务端 tick 上推进，
     * 不写在 {@code onUseTick} 里，因为每次结束都要给客户端发一颗「停止循环音」的包，而松手之外的
     * 几种结束（换物品、物品碎掉、死亡、换维度）在 {@code onUseTick} 那条路上收不齐
     *
     * <p>{@value Experiment095Item#DURABILITY} 点耐久，每次按住扣 1 点、每秒一次，从头按到尾 5 分钟
     */
    public static final DeferredItem<Experiment095Item> ITEM = ITEMS.register(
            ID,
            () -> new Experiment095Item(new Item.Properties()
                    .durability(Experiment095Item.DURABILITY)
                    .component(DataComponents.JUKEBOX_PLAYABLE, JukeboxSongRegistry.playable(0))));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment095() {}
}
