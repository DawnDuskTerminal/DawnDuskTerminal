package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.equipment.item.MeleeWeaponItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment007：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment007 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_007";

    /**
     * 试验物品 007：近战伤害 4、攻速 5
     *
     * <p>玩家自身的底数是攻击力 1、攻速 4，所以两个修饰符分别给 +3 与 +1，面板上就是「4 攻击伤害、
     * 5 攻击速度」，每 0.2 秒一刀。两条都写全：属性表里没有 {@code ATTACK_SPEED} 这一项，面板就不显示攻速
     *
     * <p>修饰符的 ID 必须是原版的 {@link Item#BASE_ATTACK_DAMAGE_ID} 与 {@link Item#BASE_ATTACK_SPEED_ID}，
     * 面板才会像 036、057 那样直接报「4 攻击伤害 / 5 攻击速度」；换个自定义 ID 就退化成「+3 / +1」，
     * 见 {@code ItemStack#addModifierTooltip}（{@code ItemStack.java:809}）
     *
     * <p>耐久为 250，附魔值为 15，近战附魔遵循原版剑的规则。
     */
    public static final DeferredItem<Item> ITEM = ITEMS.register(
            ID,
            () -> new MeleeWeaponItem(
                    new Item.Properties().durability(250).attributes(ExperimentItemSupport.meleeAttributes()), 15));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment007() {}
}
