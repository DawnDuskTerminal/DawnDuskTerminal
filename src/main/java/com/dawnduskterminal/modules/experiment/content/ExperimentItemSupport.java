package com.dawnduskterminal.modules.experiment.content;

import com.dawnduskterminal.modules.equipment.registry.ArmorMaterialRegistry;
import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import com.dawnduskterminal.modules.experiment.item.UnknownMeatItem;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * 内容类共用的物品构造辅助
 *
 * <p>放在 content 包里而非注册类里：这些方法只服务本模块内容，与注册表无关。
 */
public final class ExperimentItemSupport {

    /** 空手的面板 4 点伤害、5 点攻速；玩家的底数是 1 与 4 */
    private static final double BARE_ATTACK_DAMAGE = 4.0D;

    private static final double BARE_ATTACK_SPEED = 5.0D;

    private static final double PLAYER_ATTACK_DAMAGE = 1.0D;

    private static final double PLAYER_ATTACK_SPEED = 4.0D;

    /** 铁级护甲的耐久倍率，试验物品 047~050 那套照铁 */
    private static final int IRON_DURABILITY_FACTOR = 15;

    /**
     * 近战面板：总伤害与攻速按「裸手 4/5」反推，ID 取原版的
     * {@link Item#BASE_ATTACK_DAMAGE_ID} 与 {@link Item#BASE_ATTACK_SPEED_ID}，面板才会显示最终值
     */
    static ItemAttributeModifiers meleeAttributes() {
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(
                                Item.BASE_ATTACK_DAMAGE_ID,
                                BARE_ATTACK_DAMAGE - PLAYER_ATTACK_DAMAGE,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(
                                Item.BASE_ATTACK_SPEED_ID,
                                BARE_ATTACK_SPEED - PLAYER_ATTACK_SPEED,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    public static BlockItem describedBlock(Block block) {
        return new BlockItem(block, new Item.Properties()) {
            @Override
            public void appendHoverText(
                    ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                super.appendHoverText(stack, context, tooltip, flag);
                describe(tooltip, getDescriptionId() + ".desc");
            }
        };
    }

    public static void describe(List<Component> tooltip, String key) {
        tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }

    /** 试验物品 047~050 四件护甲，材质固定在 {@link ArmorMaterialRegistry#EXPERIMENT_ARMOR} */
    static DeferredItem<ExperimentArmorItem> armor(String name, ArmorItem.Type type) {
        return ExperimentRegistry.ITEMS.register(
                name,
                () -> new ExperimentArmorItem(
                        ArmorMaterialRegistry.EXPERIMENT_ARMOR,
                        type,
                        new Item.Properties().durability(type.getDurability(IRON_DURABILITY_FACTOR))));
    }

    /** 不明肉块：三块共用 {@link UnknownMeatItem#FOOD}，只有注册名不同 */
    static DeferredItem<UnknownMeatItem> unknownMeat(String name) {
        return ExperimentRegistry.ITEMS.register(
                name, () -> new UnknownMeatItem(new Item.Properties().food(UnknownMeatItem.FOOD)));
    }

    private ExperimentItemSupport() {}
}
