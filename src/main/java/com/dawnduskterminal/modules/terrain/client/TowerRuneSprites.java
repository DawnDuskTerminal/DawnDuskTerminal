package com.dawnduskterminal.modules.terrain.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.client.UpgradeModel;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** 拼接图集时提取机关侧面的符文。物品、独立方块和塔木表层共用同一张精灵图。 */
public final class TowerRuneSprites implements SpriteSource {
    private static final SpriteSourceType TYPE = new SpriteSourceType(MapCodec.unit(new TowerRuneSprites()));
    static final String PREFIX = "block/" + TowerRunes.ID + "_";

    public static void register(RegisterSpriteSourceTypesEvent event) {
        event.register(DawnDuskTerminal.id("tower_runes"), TYPE);
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }

    @Override
    public void run(ResourceManager resources, Output output) {
        for (var mount : UpgradeModel.MOUNTS) {
            for (var rune : mount.runes()) {
                add(resources, output, mount.sprite(rune), mount.icon(), image -> mount.draw(image, rune));
            }
        }
        for (String suffix : new String[] {"", "_connected"}) {
            var side = block("warning_towerwood_side" + suffix);
            add(resources, output, side, block("encased_towerbeam" + suffix), image -> {
                try (var warning = read(resources, block("warning_towerwood_connected"))) {
                    addStripe(image, warning, suffix.isEmpty() ? 1 : 8);
                }
            });
        }
        for (TowerRune rune : TowerRune.VALUES) {
            var sprite = DawnDuskTerminal.id(PREFIX + rune.getSerializedName());
            var source = source(rune);
            add(resources, output, sprite, source, image -> {
                var base = source.getNamespace().equals("twilightforest")
                        ? ResourceLocation.fromNamespaceAndPath("twilightforest", "block/encased_towerwood")
                        : block("encased_towerbeam");
                try (var wood = read(resources, base)) {
                    removeBacking(image, wood, rune);
                }
            });
        }
    }

    private static ResourceLocation block(String name) {
        return DawnDuskTerminal.id("block/" + name);
    }

    private static ResourceLocation towerdev(String name) {
        return ResourceLocation.fromNamespaceAndPath("twilightforest", "block/towerdev_" + name);
    }

    static ResourceLocation source(TowerRune rune) {
        return switch (rune) {
            case NONE -> throw new IllegalArgumentException("Empty tower wood has no rune");
            case VANISHING_BLOCK -> towerdev("vanish_off");
            case UNBREAKABLE_VANISHING_BLOCK -> towerdev("vanish_on");
            case REAPPEARING_BLOCK -> towerdev("reappearing_off");
            case LOCKED_VANISHING_BLOCK -> towerdev("lock_on");
            case CARMINITE_BUILDER -> towerdev("builder_off");
            case ANTIBUILDER -> towerdev("antibuilder");
            case CARMINITE_REACTOR -> towerdev("reactor_off");
            case GHAST_TRAP -> towerdev("ghasttrap_off");
            case ENCASED_FIRE_JET -> towerdev("firejet_off");
            case ENCASED_SMOKER -> towerdev("smoker_off");
            case LOCKED_TOWER -> towerdev("lock_off");
            case TOWERDEV_BUILDER_TYPE2 -> block("towerdev_builder_type2_off");
            case ANTIBUILDER_TYPE2 -> block("antibuilder_type2");
            case E_115_REGENERATOR -> block("e_115_regenerator_side");
            case EXPERIMENT_052 -> block("experiment_052");
            case EXPERIMENT_065 -> block("experiment_065");
            case EXPERIMENT_069 -> block("experiment_069");
        };
    }

    static void removeBacking(NativeImage image, NativeImage wood, TowerRune rune) {
        // 部分机关采用了错位的木纹，因此按整张底板的调色板识别木材。
        Set<Integer> palette = new HashSet<>();
        for (int y = 0; y < wood.getHeight(); y++) {
            for (int x = 0; x < wood.getWidth(); x++) {
                palette.add(wood.getPixelRGBA(x, y));
            }
        }
        int width = image.getWidth();
        int height = image.getHeight();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean stripe = y * 8 < height
                        && switch (rune) {
                            case ENCASED_FIRE_JET, ENCASED_SMOKER, GHAST_TRAP -> true;
                            case E_115_REGENERATOR -> x < width / 4 || x >= 3 * width / 4;
                            default -> false;
                        };
                if (stripe || palette.contains(image.getPixelRGBA(x, y))) {
                    image.setPixelRGBA(x, y, 0);
                }
            }
        }
    }

    static void addStripe(NativeImage side, NativeImage warning, int columns) {
        // 警示图集的第 24 格左右相连且上方外露，顶边横贯整格，没有转角。
        int tile = side.getWidth() / columns;
        int sourceTile = warning.getWidth() / 8;
        if (tile < 8
                || sourceTile < 8
                || side.getWidth() != side.getHeight()
                || warning.getWidth() != warning.getHeight()
                || side.getWidth() % columns != 0) {
            throw new IllegalArgumentException("Invalid tower wood atlas dimensions");
        }
        for (int row = 0; row < side.getHeight(); row += tile) {
            for (int y = 0; y < tile / 8; y++) {
                for (int x = 0; x < side.getWidth(); x++) {
                    side.setPixelRGBA(
                            x,
                            row + y,
                            warning.getPixelRGBA(x % tile * sourceTile / tile, 3 * sourceTile + y * sourceTile / tile));
                }
            }
        }
    }

    private static NativeImage read(ResourceManager resources, ResourceLocation id) throws IOException {
        try (var stream = resources.open(TEXTURE_ID_CONVERTER.idToFile(id))) {
            return NativeImage.read(stream);
        }
    }

    @FunctionalInterface
    private interface Edit {
        void apply(NativeImage image) throws IOException;
    }

    private static void add(
            ResourceManager resources, Output output, ResourceLocation id, ResourceLocation source, Edit edit) {
        // 资源包可以直接提供成品贴图。
        if (resources.getResource(TEXTURE_ID_CONVERTER.idToFile(id)).isPresent()) {
            return;
        }
        output.add(id, loader -> {
            try {
                NativeImage image = read(resources, source);
                try {
                    edit.apply(image);
                    return new SpriteContents(
                            id, new FrameSize(image.getWidth(), image.getHeight()), image, ResourceMetadata.EMPTY);
                } catch (Exception ex) {
                    image.close();
                    throw ex;
                }
            } catch (Exception ex) {
                DawnDuskTerminal.LOGGER.error("Failed to generate sprite {}", id, ex);
                return MissingTextureAtlasSprite.create();
            }
        });
    }
}
