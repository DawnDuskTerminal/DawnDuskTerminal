package com.dawnduskterminal.gametest;

import com.dawnduskterminal.registry.DamageTypeRegistry;
import com.dawnduskterminal.registry.EffectRegistry;
import com.dawnduskterminal.world.ChronoCold;
import com.dawnduskterminal.world.ChronoSnowPalette;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 极寒缺氧的判据、豁免面与雪片配色
 *
 * <p>测试维度不是晨昏线，所以「维度在下雨且是晨昏线」那一条造不出来；
 * 这里钉的是拆开之后的每一块：群系温度、地表余量、谁能呼吸、伤害节拍与配色权重。
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ChronoColdTests {
    /** 极夜系列与蓝沙沙漠的 id */
    private static final List<String> POLAR_NIGHT = List.of(
            "blue_desert",
            "polar_dusk_coast_beach",
            "polar_dusk_coast_shore",
            "polar_dusk_near_dry_low_valley",
            "polar_dusk_near_dry_low_ridge",
            "polar_dusk_near_dry_high_valley",
            "polar_dusk_near_dry_high_ridge",
            "polar_dusk_near_wet_low_valley",
            "polar_dusk_near_wet_low_ridge",
            "polar_dusk_near_wet_high_valley",
            "polar_dusk_near_wet_high_ridge",
            "polar_dusk_far_dry_low_ridge",
            "polar_dusk_far_dry_high_valley",
            "polar_dusk_far_dry_high_ridge",
            "polar_dusk_far_wet_low_valley",
            "polar_dusk_far_wet_low_ridge",
            "polar_dusk_far_wet_high_valley",
            "polar_dusk_far_wet_high_ridge");

    /** 极昼系列与白地的 id */
    private static final List<String> POLAR_DAY = List.of(
            "white_land",
            "polar_dawn_coast_shore",
            "polar_dawn_near_dry_low_valley",
            "polar_dawn_near_dry_low_ridge",
            "polar_dawn_near_dry_high_valley",
            "polar_dawn_near_dry_high_ridge",
            "polar_dawn_near_wet_low_valley",
            "polar_dawn_near_wet_low_ridge",
            "polar_dawn_near_wet_high_valley",
            "polar_dawn_near_wet_high_ridge",
            "polar_dawn_far_dry_low_valley",
            "polar_dawn_far_dry_low_ridge",
            "polar_dawn_far_dry_high_ridge",
            "polar_dawn_far_wet_low_valley",
            "polar_dawn_far_wet_low_ridge",
            "polar_dawn_far_wet_high_valley",
            "polar_dawn_far_wet_high_ridge");

    /**
     * 温度门槛：极夜系列低于 −1，极昼系列高于 1
     *
     * <p>这条判据不依赖天气，可以直接在注册表上断言。
     */
    @GameTest(template = "ddt_empty")
    public static void polarNightBiomesAreBelowTheFreezingPoint(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        for (String path : POLAR_NIGHT) {
            Biome biome = biomes.getOrThrow(key(path)).value();
            helper.assertTrue(
                    biome.getBaseTemperature() < ChronoCold.FREEZING_TEMPERATURE,
                    path + " 的温度必须低于 " + ChronoCold.FREEZING_TEMPERATURE + "，实际 " + biome.getBaseTemperature());
        }
        for (String path : POLAR_DAY) {
            Biome biome = biomes.getOrThrow(key(path)).value();
            helper.assertTrue(biome.getBaseTemperature() > 1.0F, path + " 的温度必须高于 1，实际 " + biome.getBaseTemperature());
        }
        helper.succeed();
    }

    /**
     * 地表判定：顶面之上算地表，往下超过余量就不算
     *
     * <p>判据是「自身 y 不低于本列 {@code MOTION_BLOCKING} 顶面减余量」，与天光无关；
     * 所以屋顶在头顶两三格时仍在余量内，深挖下去才豁免。
     */
    @GameTest(template = "ddt_empty")
    public static void surfaceJudgementKeepsTheRoofExposed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(8, 1, 8));
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
        BlockPos surface = new BlockPos(at.getX(), top, at.getZ());
        helper.assertTrue(ChronoCold.atSurface(level, surface), "顶面这一格必须算地表");
        helper.assertTrue(
                ChronoCold.atSurface(level, surface.offset(0, -ChronoCold.SURFACE_MARGIN, 0)), "余量之内（屋顶下几格）仍然算地表");
        helper.assertFalse(
                ChronoCold.atSurface(level, surface.offset(0, -ChronoCold.SURFACE_MARGIN - 1, 0)), "超过余量（几十格深的洞穴）必须豁免");
        helper.succeed();
    }

    /**
     * 豁免面：敌对生物不算，水下呼吸与本来能水下呼吸的不算，稳定效果不豁免
     *
     * <p>水下那套手段是干涉本机制的入口；稳定效果是传送门流体的抗性，与氧气无关。
     */
    @GameTest(template = "ddt_empty")
    public static void coldEligibilityRespectsWaterBreathingButNotStability(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        Zombie zombie = EntityType.ZOMBIE.create(level);
        helper.assertTrue(zombie != null, "zombie must create");
        helper.assertFalse(ChronoCold.eligible(zombie), "敌对生物不挨这一下");

        Squid squid = EntityType.SQUID.create(level);
        helper.assertTrue(squid != null, "squid must create");
        helper.assertTrue(ChronoCold.breathesFreely(squid), "本来就能水下呼吸的生物算能呼吸");
        helper.assertFalse(ChronoCold.eligible(squid), "能呼吸就不冻");

        Cow breathing = EntityType.COW.create(level);
        helper.assertTrue(breathing != null, "cow must create");
        breathing.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 200));
        helper.assertTrue(ChronoCold.breathesFreely(breathing), "水下呼吸效果必须干涉");
        helper.assertFalse(ChronoCold.eligible(breathing), "有水下呼吸就不冻");

        Cow stable = EntityType.COW.create(level);
        helper.assertTrue(stable != null, "cow must create");
        stable.addEffect(new MobEffectInstance(EffectRegistry.STABILITY));
        helper.assertTrue(stable.hasEffect(EffectRegistry.STABILITY), "稳定效果本身确实在生效");
        helper.assertFalse(ChronoCold.breathesFreely(stable), "稳定效果不等于能呼吸");
        helper.assertTrue(ChronoCold.eligible(stable), "稳定效果不豁免极寒");

        Player creative = helper.makeMockPlayer(GameType.CREATIVE);
        helper.assertTrue(ChronoCold.breathesFreely(creative), "创造模式不扣氧气");
        helper.assertFalse(ChronoCold.eligible(creative), "创造模式不挨这一下");
        helper.succeed();
    }

    /** 结算节拍：每秒 2 点，共四条极寒伤害 */
    @GameTest(template = "ddt_empty")
    public static void coldDamageIsTwoPointsPerSecond(GameTestHelper helper) {
        helper.assertTrue(ChronoCold.DAMAGE_INTERVAL_TICKS == 20, "20 tick 一次即每秒一次");
        helper.assertTrue(ChronoCold.DAMAGE == 2.0F, "每次 2 点，合每秒 2 点");
        helper.assertTrue(ChronoCold.AIR_CONSUME == 1, "氧气按水下节拍消耗");
        helper.assertTrue(DamageTypeRegistry.FREEZE.size() == 4, "四条极寒伤害");
        helper.succeed();
    }

    /** 四条死亡信息的中英键都在 */
    @GameTest(template = "ddt_empty")
    public static void freezeDeathMessagesExist(GameTestHelper helper) {
        for (String locale : new String[] {"zh_cn", "en_us"}) {
            JsonObject lang = readJson(helper, "/assets/dawnduskterminal/lang/" + locale + ".json");
            for (ResourceKey<net.minecraft.world.damagesource.DamageType> key : DamageTypeRegistry.FREEZE) {
                String expected = "death.attack." + key.location().getPath();
                helper.assertTrue(lang.has(expected), locale + " 缺少 " + expected);
            }
        }
        ServerLevel level = helper.getLevel();
        var damageTypes = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        for (ResourceKey<net.minecraft.world.damagesource.DamageType> key : DamageTypeRegistry.FREEZE) {
            helper.assertTrue(damageTypes.get(key).isPresent(), "伤害类型未注册：" + key.location());
        }
        helper.succeed();
    }

    /** 雪片配色：五种、权重和为一、主色占绝对多数 */
    @GameTest(template = "ddt_empty")
    public static void snowPaletteIsWeightedTowardsCanopyFrost(GameTestHelper helper) {
        helper.assertTrue(ChronoSnowPalette.VARIANTS.size() == 5, "五张雪片");
        helper.assertTrue(
                Math.abs(ChronoSnowPalette.totalWeight() - 1.0F) < 1.0E-5F,
                "权重之和必须为 1，实际 " + ChronoSnowPalette.totalWeight());
        float primary = ChronoSnowPalette.VARIANTS.getFirst().weight();
        helper.assertTrue(primary == 0.75F, "主色权重 0.75，实际 " + primary);
        for (ChronoSnowPalette.Variant variant : ChronoSnowPalette.VARIANTS) {
            helper.assertTrue(
                    variant.texture().getPath().startsWith("textures/environment/"),
                    "雪片贴图必须在 environment 目录下：" + variant.texture());
            helper.assertTrue(variant.texture().getPath().endsWith(".png"), "贴图路径必须带 .png：" + variant.texture());
        }
        helper.succeed();
    }

    private static ResourceKey<Biome> key(String path) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("dawnduskterminal", path));
    }

    private static JsonObject readJson(GameTestHelper helper, String resource) {
        try (InputStream stream = ChronoColdTests.class.getResourceAsStream(resource)) {
            helper.assertTrue(stream != null, "资源不存在：" + resource);
            if (stream == null) {
                return new JsonObject();
            }
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (Exception exception) {
            helper.assertTrue(false, resource + " 解析失败：" + exception);
            return new JsonObject();
        }
    }
}
