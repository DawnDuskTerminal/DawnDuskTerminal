package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.surface.content.SurfaceAnomaly;
import com.dawnduskterminal.modules.equipment.content.WhiteLandHolySword;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.content.Experiment066;
import com.dawnduskterminal.modules.experiment.e055.content.Experiment055;
import com.dawnduskterminal.modules.experiment.e095.content.Experiment095;
import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.machine.content.CarminiteFire;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/**
 * 伤害类型键。条目本身由数据包驱动（{@code data/dawnduskterminal/damage_type/*.json}），这里只放代码里
 * 构建 {@link net.minecraft.world.damagesource.DamageSource} 用到的键
 */
public final class DamageTypeRegistry {
    public static final ResourceKey<DamageType> WHITE_LAND_HOLY_SWORD =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id(WhiteLandHolySword.ID));

    /** 大号角每次粉碎方块时对同一区域内的生物造成伤害。 */
    public static final ResourceKey<DamageType> GREAT_HORN =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("great_horn"));

    /** 「热情的暮光」(enthu_fluid) 的接触伤害，每次 6 点，自定义死亡信息 */
    public static final ResourceKey<DamageType> ENTHU_FLUID =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id(PassionateTwilight.ID));

    /** 「稳定」(stability) 的接触伤害，待在不稳定液体里每 2 秒 2 点 */
    public static final ResourceKey<DamageType> STABILITY =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("stability"));

    /** 反应权杖弹体的范围伤害，死在里面的玩家有专属死亡信息 */
    public static final ResourceKey<DamageType> CARMINITE_FIELD =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("carminite_field"));

    /**
     * 试验物品 043 的喷火伤害：火焰伤害、不击退，标签在 {@code data/minecraft/tags/damage_type/} 下的
     * {@code is_fire}、{@code no_knockback}、{@code ignites_armor_stands} 三条里，与暮色森林那台喷火器的
     * {@code twilightforest:fire_jet} 同一套
     */
    public static final ResourceKey<DamageType> FIRE_REACT =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("fire_react"));

    public static final ResourceKey<DamageType> EXPERIMENT_043 =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id(Experiment043.ID));

    /**
     * 试验物品 055 那个外泄的场造成的伤害，玩家死在里面就成了甜菜汤
     *
     * <p>圈内每一次 {@code 系数 × (半径 − 距离)}、以及充满之后对自己每 tick 1 点，用的都是这一个类型
     *
     * <p>只进 {@code data/minecraft/tags/damage_type/} 下的 {@code no_knockback}（不产生击退）；
     * <b>不进 {@code bypasses_cooldown}</b>：过程每 tick 都调一次 {@code hurt}，节拍由原版无敌帧排成
     * 每 0.5 秒一下（与 066、095 同一个理由）。也不进 {@code is_fire}，它不是火
     *
     * <p>死亡信息见 {@code death.attack.experiment_055}：「… 变成了甜菜汤」
     */
    public static final ResourceKey<DamageType> EXPERIMENT_055 =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id(Experiment055.ID));

    /**
     * 试验物品 066 那本恶魂陷阱书的持续伤害，每一下 7 点
     *
     * <p>只进 {@code data/minecraft/tags/damage_type/} 下的 {@code no_knockback}：书自己每 tick 把场里的
     * 活物往视线轴上拽，伤害要是再推一把，两边会互相打架
     *
     * <p><b>不进 {@code bypasses_cooldown}</b>：场每 tick 都试一次 {@code hurt}，原版无敌帧会把连续的施压
     * 自动排成每 0.5 秒一下——无敌帧就是这个场的节拍，绕过去反而是错的。也不进 {@code is_fire}，它不是火
     */
    public static final ResourceKey<DamageType> EXPERIMENT_066 =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id(Experiment066.ID));

    /**
     * 试验物品 095（镇魂曲）按住右键时对 32 格内除使用者以外的活物造成的那点伤害，
     * 大小是 {@code 0.5 × (32 - 距离)}
     *
     * <p>只进 {@code data/minecraft/tags/damage_type/} 下的 {@code no_knockback}：曲子把人送走的时候
     * 不该把人推走，圈里的生物要留在原地
     *
     * <p><b>不进 {@code bypasses_cooldown}</b>：与 066 那本恶魂陷阱书同一个理由——过程每 tick 都调一次
     * {@code hurt}，原版无敌帧会把连续的施压自动排成每 0.5 秒一下，无敌帧本身就是这里的节拍。也不进
     * {@code is_fire}，它不是火
     *
     * <p>死亡信息见 {@code death.attack.experiment_095}：「… 得到安眠」
     */
    public static final ResourceKey<DamageType> EXPERIMENT_095 =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id(Experiment095.ID));

    /**
     * 砷铅铁火焰的接触伤害，每次 2 点，自定义死亡信息
     *
     * <p>只进 {@code data/minecraft/tags/damage_type/} 下的 {@code no_knockback}（不产生击退），
     * <b>不进 {@code is_fire}</b>：进了那条标签就会被 {@code Entity#isInvulnerableTo} 里的
     * 「火焰免疫」挡住，烈焰人那一类就烧不着了。砷铅铁火焰要能烧穿火焰免疫，所以按独立的伤害类型算
     */
    public static final ResourceKey<DamageType> CARMINITE_FIRE =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id(CarminiteFire.ID));

    public static final ResourceKey<DamageType> HUI_DEATH =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("hui_death"));

    /**
     * 极寒缺氧的四条伤害类型，每次结算随机取一条
     *
     * <ul>
     *   <li>{@code freeze_pluto}：「… 认为他找到了冥王星」
     *   <li>{@code freeze_snow}：「… 喜欢玩雪」
     *   <li>{@code freeze_eternal}：「… 永恒了」
     *   <li>{@code freeze_dried}：「… 变成了冻干」
     * </ul>
     *
     * <p>四条都进 {@code no_knockback}：冻毙不该把人推走。伤害由 {@code ChronoCold} 结算，
     * 每秒 2 点。
     */
    public static final ResourceKey<DamageType> FREEZE_PLUTO =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("freeze_pluto"));

    public static final ResourceKey<DamageType> FREEZE_SNOW =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("freeze_snow"));

    public static final ResourceKey<DamageType> FREEZE_ETERNAL =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("freeze_eternal"));

    public static final ResourceKey<DamageType> FREEZE_DRIED =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("freeze_dried"));

    /** 四条极寒伤害，顺序即抽签顺序 */
    public static final java.util.List<ResourceKey<DamageType>> FREEZE =
            java.util.List.of(FREEZE_PLUTO, FREEZE_SNOW, FREEZE_ETERNAL, FREEZE_DRIED);

    /** 随机取一条极寒伤害 */
    public static ResourceKey<DamageType> randomFreeze(net.minecraft.util.RandomSource random) {
        return FREEZE.get(random.nextInt(FREEZE.size()));
    }

    /**
     * 鬼花射弹的三条伤害类型，每次命中随机取一条，三条各有一句死亡信息
     *
     * <ul>
     *   <li>{@code ghoflower_fertiliser}：「… 变成了太阳花肥」
     *   <li>{@code ghoflower_beauty}：「… 见识了太阳花的美」
     *   <li>{@code ghoflower_ghost}：「… 见鬼了」
     * </ul>
     *
     * <p>三条都进 {@code no_knockback}，命中不产生击退。
     */
    public static final ResourceKey<DamageType> GHOFLOWER_FERTILISER =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("ghoflower_fertiliser"));

    public static final ResourceKey<DamageType> GHOFLOWER_BEAUTY =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("ghoflower_beauty"));

    public static final ResourceKey<DamageType> GHOFLOWER_GHOST =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id("ghoflower_ghost"));

    public static final ResourceKey<DamageType> SURFACE_ANOMALY =
            ResourceKey.create(Registries.DAMAGE_TYPE, DawnDuskTerminal.id(SurfaceAnomaly.ID));

    private DamageTypeRegistry() {}
}
