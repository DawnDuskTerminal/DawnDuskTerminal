package com.dawnduskterminal.modules.equipment.content;

import static com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry.ITEMS;

import com.dawnduskterminal.modules.equipment.item.ScarletMolybdArmorItem;
import com.dawnduskterminal.modules.equipment.registry.ArmorMaterialRegistry;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 装备模块的绯色钼护甲四件：T2 一档，四件穿齐时每件自己续生命恢复
 */
public final class ScarletMolybdArmor {

    /** 这一档护甲的耐久倍率，数值与 {@code ArmorMaterialRegistry} 里那套一致 */
    private static final int DURABILITY_FACTOR = 37;

    /** 四件的注册名前缀，部位名由 {@link ArmorItem.Type#getName()} 补上 */
    public static final String ID = "scarlet_molybd";

    public static final DeferredItem<ScarletMolybdArmorItem> SCARLET_MOLYBD_HELMET = armor(ArmorItem.Type.HELMET);
    public static final DeferredItem<ScarletMolybdArmorItem> SCARLET_MOLYBD_CHESTPLATE =
            armor(ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ScarletMolybdArmorItem> SCARLET_MOLYBD_LEGGINGS = armor(ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ScarletMolybdArmorItem> SCARLET_MOLYBD_BOOTS = armor(ArmorItem.Type.BOOTS);

    private static DeferredItem<ScarletMolybdArmorItem> armor(ArmorItem.Type type) {
        return ITEMS.register(
                ID + "_" + type.getName(),
                () -> new ScarletMolybdArmorItem(
                        ArmorMaterialRegistry.SCARLET_MOLYBDENUM,
                        type,
                        new Item.Properties().durability(type.getDurability(DURABILITY_FACTOR))));
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private ScarletMolybdArmor() {}
}
