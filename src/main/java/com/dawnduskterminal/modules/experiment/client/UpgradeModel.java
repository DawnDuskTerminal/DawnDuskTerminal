package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.content.Experiment047;
import com.dawnduskterminal.modules.experiment.content.Experiment048;
import com.dawnduskterminal.modules.experiment.content.Experiment049;
import com.dawnduskterminal.modules.experiment.content.Experiment050;
import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.List;

/** 先在装备图标的原生网格内镶入符文，再按合成后的轮廓烘焙物品的正反面和侧边。 */
public final class UpgradeModel extends BakedModelWrapper<BakedModel> {
    private final EnumMap<TowerRune, List<BakedModel>> passes = new EnumMap<>(TowerRune.class);

    public record Mount(DeferredItem<?> item) {
        public ResourceLocation icon() {
            return DawnDuskTerminal.id("item/" + item.getId().getPath());
        }

        public ResourceLocation sprite(TowerRune rune) {
            return icon().withSuffix("_" + rune.getSerializedName());
        }

        public List<TowerRune> runes() {
            var stack = item.toStack();
            return TowerRune.VALUES.stream()
                    .filter(rune -> UpgradeSlot.accepts(stack, rune))
                    .toList();
        }

        public void draw(NativeImage image, TowerRune rune) {
            if (image.getWidth() != image.getHeight() || image.getWidth() % 16 != 0) return;
            var art = new TowerPixels(image, image.getWidth() / 16);
            if (item.get() instanceof ExperimentArmorItem armor) {
                TowerArmorArt.icon(art, armor.getEquipmentSlot(), rune);
            } else {
                TowerToolArt.draw(art, item, rune);
            }
        }
    }

    public static final List<Mount> MOUNTS = List.of(
            new Mount(Experiment036.ITEM),
            new Mount(Experiment037.ITEM),
            new Mount(Experiment038.ITEM),
            new Mount(Experiment040.ITEM),
            new Mount(Experiment041.ITEM),
            new Mount(Experiment047.ITEM),
            new Mount(Experiment048.ITEM),
            new Mount(Experiment049.ITEM),
            new Mount(Experiment050.ITEM));

    public static void bake(ModelEvent.ModifyBakingResult event) {
        for (var mount : MOUNTS) {
            event.getModels()
                    .computeIfPresent(
                            ModelResourceLocation.inventory(mount.item().getId()),
                            (id, base) -> new UpgradeModel(base, mount, event));
        }
    }

    private UpgradeModel(BakedModel base, Mount mount, ModelEvent.ModifyBakingResult event) {
        super(base);
        for (var rune : mount.runes()) {
            var sprite = event.getTextureGetter().apply(new Material(InventoryMenu.BLOCK_ATLAS, mount.sprite(rune)));
            var builder = IModelBuilder.of(
                    false,
                    false,
                    false,
                    ItemTransforms.NO_TRANSFORMS,
                    ItemOverrides.EMPTY,
                    sprite,
                    RenderTypeGroup.EMPTY);
            var elements = UnbakedGeometryHelper.createUnbakedItemElements(0, sprite);
            UnbakedGeometryHelper.bakeElements(builder, elements, ignored -> sprite, BlockModelRotation.X0_Y0);
            passes.put(rune, List.of(builder.build()));
        }
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        var model = originalModel.applyTransform(context, pose, leftHand);
        return model == originalModel ? this : model;
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        var layers = passes.get(UpgradeSlot.get(stack));
        return layers == null ? super.getRenderPasses(stack, fabulous) : layers;
    }
}
