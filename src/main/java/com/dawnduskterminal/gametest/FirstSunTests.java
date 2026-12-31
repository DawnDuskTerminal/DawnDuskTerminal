package com.dawnduskterminal.gametest;

import com.dawnduskterminal.registry.AttachmentRegistry;
import com.dawnduskterminal.registry.SoundRegistry;
import com.dawnduskterminal.world.ChronoMusicRegion;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class FirstSunTests {
    private FirstSunTests() {}

    @GameTest(template = "ddt_empty")
    public static void regularMusicGivesEachEligiblePoolOneSlot(GameTestHelper helper) {
        var exclusive = Map.of(
                ChronoMusicRegion.POLAR_DAWN, SoundRegistry.MUSIC_POLAR_DAWN,
                ChronoMusicRegion.POLAR_DUSK, SoundRegistry.MUSIC_POLAR_DUSK,
                ChronoMusicRegion.SNOWY_SURFACE, SoundRegistry.MUSIC_SNOWY_SURFACE,
                ChronoMusicRegion.CALM_SURFACE, SoundRegistry.MUSIC_CALM_SURFACE,
                ChronoMusicRegion.SKY, SoundRegistry.MUSIC_SKY,
                ChronoMusicRegion.UNDERGROUND, SoundRegistry.MUSIC_UNDERGROUND,
                ChronoMusicRegion.DEEP, SoundRegistry.MUSIC_DEEP);
        for (var region : ChronoMusicRegion.values()) {
            var pools = SoundRegistry.musicPools(region);
            var expected = region == ChronoMusicRegion.GENERAL
                    ? Set.of(SoundRegistry.MUSIC_GENERAL, SoundRegistry.MUSIC_TWILIGHT)
                    : Set.of(SoundRegistry.MUSIC_GENERAL, SoundRegistry.MUSIC_TWILIGHT, exclusive.get(region));
            helper.assertTrue(
                    pools.size() == expected.size() && expected.equals(Set.copyOf(pools)),
                    region + " 的常规曲库应各占一个名额，且不得包含首访事件。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void snowySurfaceMusicMatchesNonpolarSnowBiomes(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var actual = new HashSet<String>();
        biomes.holders().forEach(holder -> {
            if (ChronoMusicRegion.fromBiome(holder) == ChronoMusicRegion.SNOWY_SURFACE) {
                actual.add(holder.key().location().getPath());
            }
        });
        var expected = Set.of(
                "frozen_ocean",
                "frozen_peaks",
                "frozen_river",
                "grove",
                "ice_spikes",
                "jagged_peaks",
                "snowy_beach",
                "snowy_plains",
                "snowy_slopes",
                "snowy_taiga");
        helper.assertTrue(actual.equals(expected), "雪地专属曲库适用的群系有误，实际为 " + actual + "。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void calmSurfaceMusicExcludesHostileBiomes(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var actual = new HashSet<String>();
        biomes.holders().forEach(holder -> {
            if (ChronoMusicRegion.fromBiome(holder) != ChronoMusicRegion.CALM_SURFACE) return;
            var id = holder.key().location();
            var monsters = holder.value().getMobSettings().getMobs(MobCategory.MONSTER);
            helper.assertTrue(monsters.isEmpty(), id + " 有自然生成的敌对生物，不应使用温和地表曲库。");
            actual.add(id.getPath());
        });
        var expected = Set.of(
                "beach",
                "birch_forest",
                "cherry_grove",
                "flower_forest",
                "forest",
                "jungle",
                "meadow",
                "old_growth_pine_taiga",
                "plains",
                "sunflower_plains",
                "windswept_hills");
        helper.assertTrue(actual.equals(expected), "温和地表曲库适用的群系有误，实际为 " + actual + "。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void firstVisitPersistsPerPlayerAcrossReloadAndDeath(GameTestHelper helper) {
        var visited = AttachmentRegistry.VISITED_POLAR_DAWN.get();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var other = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertFalse(player.getData(visited), "新玩家不应已有极昼到访记录。");
        player.setData(visited, true);
        helper.assertFalse(other.getData(visited), "其他玩家不应共享极昼到访记录。");

        var restored = helper.makeMockPlayer(GameType.SURVIVAL);
        restored.load(player.saveWithoutId(new CompoundTag()));
        helper.assertTrue(restored.getData(visited), "重新加载玩家数据后应保留极昼到访记录。");

        var respawned = helper.makeMockPlayer(GameType.SURVIVAL);
        respawned.copyAttachmentsFrom(restored, true);
        helper.assertTrue(respawned.getData(visited), "玩家死亡并重生后应保留极昼到访记录。");
        helper.succeed();
    }
}
