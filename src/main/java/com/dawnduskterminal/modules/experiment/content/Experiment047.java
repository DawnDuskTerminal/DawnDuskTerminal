package com.dawnduskterminal.modules.experiment.content;

import com.dawnduskterminal.modules.equipment.registry.ArmorMaterialRegistry;
import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment047：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment047 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_047";

    /**
     * 试验物品 047~050：一套护甲（047 头、048 胸、049 腿、050 脚）
     *
     * <p>数值在 {@link ArmorMaterialRegistry#EXPERIMENT_ARMOR}：护甲值与铁同级（四件合计 15），每件 2 点韧性，
     * 砷铅铁锭、绯红钼锭、䤧锭 三样都能修，耐久倍率照铁
     *
     * <p>穿戴外观是源文件那一份基岩版几何加一张 64×64 贴图，四件共用：模型在
     * {@code client/model/ExperimentArmorModel}，发光层由 {@code mixin/ExperimentArmorGlowMixin} 叠上去
     */
    public static final DeferredItem<ExperimentArmorItem> ITEM = ExperimentItemSupport.armor(ID, ArmorItem.Type.HELMET);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment047() {}
}
