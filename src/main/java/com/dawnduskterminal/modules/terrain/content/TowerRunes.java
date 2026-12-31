package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.item.TowerRuneItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.EnumMap;

/** 符文独立放置时为透明方块，附着时由塔木的方块状态记录。 */
public final class TowerRunes {
    public static final String ID = "tower_rune";
    public static final TagKey<Item> ADVANCED =
            TagKey.create(Registries.ITEM, DawnDuskTerminal.id(ID + "s/tier_2_or_higher"));
    private static final EnumMap<TowerRune, DeferredBlock<TransparentBlock>> RUNES = new EnumMap<>(TowerRune.class);

    static {
        for (TowerRune rune : TowerRune.VALUES) {
            String name = ID + "_" + rune.getSerializedName();
            var block = BLOCKS.registerBlock(
                    name,
                    TransparentBlock::new,
                    BlockBehaviour.Properties.of()
                            .instabreak()
                            .sound(SoundType.GLASS)
                            .noOcclusion()
                            .isValidSpawn(Blocks::never)
                            .isRedstoneConductor((state, level, pos) -> false)
                            .isSuffocating((state, level, pos) -> false)
                            .isViewBlocking((state, level, pos) -> false));
            RUNES.put(rune, block);
            ITEMS.register(name, () -> new TowerRuneItem(block.get(), rune));
        }
    }

    public static TransparentBlock block(TowerRune rune) {
        return RUNES.get(rune).get();
    }

    public static void touch() {}

    private TowerRunes() {}
}
