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
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.sources.Unstitcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

/** 从作者的强化装备图集中读取整格图标，按每件物品的轮廓烘焙正反面与侧边。 */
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
    }

    // 图集首行和首列分别为符文与原装装备的参照图，余下各格按此顺序排列。
    private static final List<TowerRune> COLUMNS = List.of(
            TowerRune.GHAST_TRAP,
            TowerRune.REAPPEARING_BLOCK,
            TowerRune.ENCASED_FIRE_JET,
            TowerRune.ENCASED_SMOKER,
            TowerRune.CARMINITE_BUILDER,
            TowerRune.ANTIBUILDER,
            TowerRune.EXPERIMENT_065,
            TowerRune.EXPERIMENT_069,
            TowerRune.TOWERDEV_BUILDER_TYPE2,
            TowerRune.ANTIBUILDER_TYPE2,
            TowerRune.E_115_REGENERATOR,
            TowerRune.EXPERIMENT_052);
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

    public static void addSprites(ResourceManager resources, SpriteSource.Output output) {
        var regions = new ArrayList<Unstitcher.Region>();
        for (int row = 0; row < MOUNTS.size(); row++) {
            var mount = MOUNTS.get(row);
            for (var rune : mount.runes()) {
                var sprite = mount.sprite(rune);
                // 资源包仍可用单张贴图替换特定装备的强化图标。
                if (resources
                        .getResource(SpriteSource.TEXTURE_ID_CONVERTER.idToFile(sprite))
                        .isPresent()) continue;
                int column = COLUMNS.indexOf(rune);
                if (column < 0) throw new IllegalStateException("Missing tower upgrade column for " + rune);
                regions.add(new Unstitcher.Region(sprite, column + 1, row + 1, 1, 1));
            }
        }
        new Unstitcher(DawnDuskTerminal.id("atlas/tower_upgrades"), regions, COLUMNS.size() + 1, MOUNTS.size() + 1)
                .run(resources, output);
    }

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
