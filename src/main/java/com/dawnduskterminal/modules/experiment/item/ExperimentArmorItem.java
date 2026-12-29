package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterial.Layer;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.EnumMap;
import java.util.List;

/** 四件护甲共用穿戴几何的纹理布局，每件各自选择底图和发光层。 */
public class ExperimentArmorItem extends ArmorItem {
    private record Skin(ResourceLocation base, ResourceLocation glow) {
        private Skin(String path) {
            this(DawnDuskTerminal.id(path + ".png"), DawnDuskTerminal.id(path + "_glow.png"));
        }
    }

    private static final EnumMap<TowerRune, Skin> SKINS = new EnumMap<>(TowerRune.class);

    static {
        String base = "textures/entities/experiment_armor";
        SKINS.put(TowerRune.NONE, new Skin(base));
        for (var rune : TowerRune.VALUES) {
            SKINS.put(rune, new Skin(base + "_" + rune.getSerializedName()));
        }
    }

    public static ResourceLocation armorTexture(ItemStack stack, boolean glow) {
        return armorTexture(UpgradeSlot.get(stack), glow);
    }

    public static ResourceLocation armorTexture(TowerRune rune, boolean glow) {
        Skin skin = SKINS.get(rune);
        return glow ? skin.glow() : skin.base();
    }

    public ExperimentArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        UpgradeSlot.describe(stack, tooltip);
    }

    @Override
    public ResourceLocation getArmorTexture(
            ItemStack stack, Entity entity, EquipmentSlot slot, Layer layer, boolean innerModel) {
        return armorTexture(stack, false);
    }

    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        stack.remove(DataComponents.TRIM);
    }
}
