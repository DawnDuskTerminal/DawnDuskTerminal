package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.goblinknight.content.GoblinKnight;
import com.dawnduskterminal.modules.experiment.registry.JukeboxSongRegistry;
import com.dawnduskterminal.world.ChronoMusicRegion;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SoundRegistry {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, DawnDuskTerminal.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_OPEN = register("portal_open");

    public static final DeferredHolder<SoundEvent, SoundEvent> GOBLIN_KNIGHT_AMBIENT =
            register(GoblinKnight.ID + "_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOBLIN_KNIGHT_HURT = register(GoblinKnight.ID + "_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOBLIN_KNIGHT_DEATH =
            register(GoblinKnight.ID + "_death");

    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_ENTER = register("portal_enter");

    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_EXIT = register("portal_exit");

    public static final DeferredHolder<SoundEvent, SoundEvent> CHRONO_AMBIENT = register("chrono_ambient");

    public static final DeferredHolder<SoundEvent, SoundEvent> PORTAL_HURT = register("portal_hurt");

    // 每个事件只对应一个曲库。暮色森林的背景音乐使用本维度的事件名，以便离开维度时识别。
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_GENERAL = register("music.general");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_TWILIGHT = register("music.twilight");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_POLAR_DAWN = register("music.polar_dawn");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_POLAR_DUSK = register("music.polar_dusk");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_SNOWY_SURFACE = register("music.snowy_surface");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_CALM_SURFACE = register("music.calm_surface");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_SKY = register("music.sky");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_UNDERGROUND = register("music.underground");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_DEEP = register("music.deep");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_FIRST_SUN = register("music.first_sun");

    /** 每组只占一个抽取名额，曲库中的曲目数量不影响组间概率。 */
    public static List<Holder<SoundEvent>> musicPools(ChronoMusicRegion region) {
        return switch (region) {
            case GENERAL -> List.of(MUSIC_GENERAL, MUSIC_TWILIGHT);
            case POLAR_DAWN -> List.of(MUSIC_GENERAL, MUSIC_TWILIGHT, MUSIC_POLAR_DAWN);
            case POLAR_DUSK -> List.of(MUSIC_GENERAL, MUSIC_TWILIGHT, MUSIC_POLAR_DUSK);
            case SNOWY_SURFACE -> List.of(MUSIC_GENERAL, MUSIC_TWILIGHT, MUSIC_SNOWY_SURFACE);
            case CALM_SURFACE -> List.of(MUSIC_GENERAL, MUSIC_TWILIGHT, MUSIC_CALM_SURFACE);
            case SKY -> List.of(MUSIC_GENERAL, MUSIC_TWILIGHT, MUSIC_SKY);
            case UNDERGROUND -> List.of(MUSIC_GENERAL, MUSIC_TWILIGHT, MUSIC_UNDERGROUND);
            case DEEP -> List.of(MUSIC_GENERAL, MUSIC_TWILIGHT, MUSIC_DEEP);
        };
    }

    /** 反应权杖发射 */
    public static final DeferredHolder<SoundEvent, SoundEvent> CARMINITE_STAFF_SHOOT =
            register("carminite_staff_shoot");

    /** 棱镜权杖发射 */
    public static final DeferredHolder<SoundEvent, SoundEvent> PRISM_STAFF_LASER = register("prism_staff_laser");

    public static final DeferredHolder<SoundEvent, SoundEvent> GREAT_HORN = register("great_horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRAP_ON_3 = register("trap_on_3");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOWER_TOOL_TRAP_LOOP = register("tower_tool_trap_loop");

    /** 西瓜炮与南瓜炮共用的发射音，音高由调用方随机 */
    public static final DeferredHolder<SoundEvent, SoundEvent> MELONGUN_SHOOT = register("melongun_shoot");

    /** 西瓜炮弹爆裂时的三种音效，{@code sounds.json} 里由原版随机挑一条 */
    public static final DeferredHolder<SoundEvent, SoundEvent> MELON_HIT = register("melon_hit");

    /** 弹体命中后炸开的反应场，也用作弹体命中地面的声音 */
    public static final DeferredHolder<SoundEvent, SoundEvent> CARMINITE_FIELD = register("carminite_field");

    /**
     * 高塔恶魂的待机语音，7 条随机取一条
     *
     * <p>变体放在 {@code sounds.json} 的同一个事件里由原版随机挑，所以这里只要注册一个事件
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> TOWER_GHAST_AMBIENT = register("tower_ghast_ambient");

    /** 高塔恶魂的受击语音，5 条随机取一条 */
    public static final DeferredHolder<SoundEvent, SoundEvent> TOWER_GHAST_HURT = register("tower_ghast_hurt");

    /** 手动动作必须选择指定的语音，不能使用待机与受击的随机组。 */
    public static final class TowerGhastVoices {
        public static final Map<String, ResourceLocation> EVENTS;

        static {
            Map<String, ResourceLocation> voices = new HashMap<>();
            for (int i = 1; i <= 7; i++) voices.put("id" + i, DawnDuskTerminal.id("tower_ghast_ambient_" + i));
            for (int i = 1; i <= 5; i++) voices.put("bad" + i, DawnDuskTerminal.id("tower_ghast_hurt_" + i));
            EVENTS = Map.copyOf(voices);
        }

        private TowerGhastVoices() {}
    }

    static {
        TowerGhastVoices.EVENTS.values().stream().sorted().forEach(id -> register(id.getPath()));
    }

    /** 「弦」的常驻音，3 条随机取一条 */
    public static final DeferredHolder<SoundEvent, SoundEvent> STRING_AMBIENT = register("string_ambient");

    /** 「弦」的受伤与死亡音，3 条随机取一条 */
    public static final DeferredHolder<SoundEvent, SoundEvent> STRING_HIT = register("string_hit");

    /**
     * 恶魂通用语音：模型包 {@code sounds/} 下那一套 7 条 moan、5 条 scream，加上
     * death / charge / fireball4 / affectionate_scream
     *
     * <p>与恶果和无人机的共享动画一样，这组素材供多种生物使用，因此事件名不包含具体生物的名称。
     * 原版会从 {@code sounds.json} 为同一事件声明的文件中随机选择一项。
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> GHAST_UNIVERSAL_AMBIENT =
            register("ghast_universal_ambient");

    public static final DeferredHolder<SoundEvent, SoundEvent> GHAYELLIUPITER_AMBIENT =
            register("ghayelliupiter_ambient");

    public static final DeferredHolder<SoundEvent, SoundEvent> GHAST_UNIVERSAL_HURT = register("ghast_universal_hurt");

    public static final DeferredHolder<SoundEvent, SoundEvent> GHAST_UNIVERSAL_DEATH =
            register("ghast_universal_death");

    /**
     * 蓄力与喷吐
     *
     * <p>原版恶魂这两声走的是 {@code levelEvent(1015 / 1016)}，客户端 {@code LevelRenderer}
     * 直接播原版音效，模组没有钩子可拦；所以这两声由实体自己的射击目标播放，见
     * {@code GhastFruityEntity.GhastShootFireballGoal}
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> GHAST_UNIVERSAL_CHARGE =
            register("ghast_universal_charge");

    public static final DeferredHolder<SoundEvent, SoundEvent> GHAST_UNIVERSAL_SHOOT =
            register("ghast_universal_shoot");

    /** 把砸在自己身上的火球拨开时的那一声 */
    public static final DeferredHolder<SoundEvent, SoundEvent> GHAST_UNIVERSAL_DEFLECT =
            register("ghast_universal_deflect");

    /** 试验物品 052 收到红石信号、点火那一下 */
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPERIMENT_052_IGNITE =
            register("experiment_052_ignite");

    /**
     * 试验物品 052 的爆炸
     *
     * <p>主爆炸走 {@code ServerLevel#explode} 的音效参数，只有这一个事件；碎片那次小爆炸是静音的
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPERIMENT_052_EXPLODE =
            register("experiment_052_explode");

    /** 试验物品 055 充能期间循环的那支 */
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPERIMENT_055_CHARGE =
            register("experiment_055_charge");

    /** 试验物品 055 充满那一下，只放一遍 */
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPERIMENT_055_FULL = register("experiment_055_full");

    /** 试验物品 055 充满之后循环的那支盖革声 */
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPERIMENT_055_GEIGER =
            register("experiment_055_geiger");

    /**
     * 试验物品 095 循环播放的那组曲子，一个下标一支
     *
     * <p>素材整份放在 {@code assets/dawnduskterminal/sounds/requiem/}，事件名与文件名一对一，
     * 与 {@code ghast_universal/moan1} 那套同一个写法。每次按住右键由服务端摇一个下标，客户端据此挑事件，
     * 所以这里必须是一张有序的表——下标就是协议里那个整数，顺序不能随手改。表名与顺序的唯一来源是
     * {@link JukeboxSongRegistry#TRACK_NAMES}。唱片机的歌曲条目与声音事件使用相同的资源标识。
     * 新增曲目时须同步更新曲名表、{@link #REQUIEM_TRACK_TICKS}、{@code sounds.json}、
     * {@code .ogg} 音频和 {@code jukebox_song/requiem/} 下的歌曲条目。
     *
     * <p>{@code sounds.json} 里每一条都写了 {@code stream: true} 与 {@code attenuation_distance: 32}：
     * 客户端以流式方式播放音频，线性衰减距离为 32 格，与 095 的伤害半径一致。
     */
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> REQUIEM_TRACKS =
            JukeboxSongRegistry.TRACK_NAMES.stream()
                    .map(name -> register(JukeboxSongRegistry.PATH_PREFIX + name))
                    .toList();

    /**
     * 每支曲子放一遍的时长，单位 tick，顺序与 {@link #REQUIEM_TRACKS} 相同
     *
     * <p>数由 {@code tools/audio/requiem_track_ticks.py} 从每个 ogg 的最后一个页所记的采样数换算而来
     * （采样数 ÷ 采样率 × 20，向上取整）。换曲子、换素材之后必须重跑那个脚本并把这张表抄回去，
     * 否则唱片机那边「放两遍就换」会落在循环中间。
     * {@code Experiment095JukeboxTests} 会重新读一遍 ogg 对这张表
     */
    public static final List<Integer> REQUIEM_TRACK_TICKS =
            List.of(351, 498, 340, 378, 371, 347, 1321, 1263, 1786, 1873, 901, 670, 491, 1296, 534, 3950, 667);

    /**
     * 一支曲子连着放几遍再换下一支
     *
     * <p>只用于唱片机那一路（{@code client/JukeboxRequiemSound}）：拿着 095 按住右键那一版是
     * 一支曲子循环到松手，中途不换
     */
    public static final int REQUIEM_LOOPS_PER_TRACK = 2;

    /** 下标越界时返回 {@code null}，让客户端干脆不出声，不抛异常 */
    @Nullable
    public static SoundEvent requiemTrack(int index) {
        return index < 0 || index >= REQUIEM_TRACKS.size()
                ? null
                : REQUIEM_TRACKS.get(index).get();
    }

    /** 试验物品 057 那类发射：血肉之书的发射音 */
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPOWHEEL_SHOOT = register("expowheel_shoot");

    /** 火箭机弩每一发的那一声「火箭发射」，素材是原版烟花的 launch1 */
    public static final DeferredHolder<SoundEvent, SoundEvent> FIREWORK_MACHINEBOW_LAUNCH =
            register("firework_machinebow_launch");

    /**
     * 火箭机弩每一发的那一声「发射」，素材是原版弩的 shoot 三条
     *
     * <p>与 {@link #FIREWORK_MACHINEBOW_DRAW} 一起放，打下一发时由
     * {@code ClientboundStopSoundPacket} 掐掉残响；三条事件是模组自己的，掐不到别人的弩
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> FIREWORK_MACHINEBOW_SHOOT =
            register("firework_machinebow_shoot");

    /** 火箭机弩每一发的那一声「拉弦」，素材是原版弩拉弦的四条 */
    public static final DeferredHolder<SoundEvent, SoundEvent> FIREWORK_MACHINEBOW_DRAW =
            register("firework_machinebow_draw");

    /**
     * 血肉之书那片飞轮的持续音
     *
     * <p>素材本身 9.98 秒，比弹体 6 秒的寿命长，所以客户端只起一支挂在弹体身上的定位音
     * （{@code client/ExpowheelSounds}），不循环、也不由服务端播
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> EXPOWHEEL_AMBIENT = register("expowheel_ambient");

    public static final DeferredHolder<SoundEvent, SoundEvent> EXPOWHEEL_RING = register("expowheel_ring");

    /**
     * 鬼花在观察期望向玩家的那一声，三个事件分别指向原版洞穴音的 cave1、cave2、cave10
     *
     * <p>不直接用 {@code SoundEvents.AMBIENT_CAVE}：那一条是从全部洞穴音里随机抽一条，
     * 而鬼花只要这三条之一。三条在 {@code sounds.json} 里各自写成一条
     * {@code minecraft:ambient/cave/caveN}，播放时三选一
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> GHOFLOWER_CAVE_1 = register("ghoflower_cave_1");

    public static final DeferredHolder<SoundEvent, SoundEvent> GHOFLOWER_CAVE_2 = register("ghoflower_cave_2");

    public static final DeferredHolder<SoundEvent, SoundEvent> GHOFLOWER_CAVE_10 = register("ghoflower_cave_10");

    public static final DeferredHolder<SoundEvent, SoundEvent> EXPERIMENT_056_TONE = register("experiment_056_tone");
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> EXPERIMENT_056_TONES = List.of(
            register("experiment_056_tone_low"),
            EXPERIMENT_056_TONE,
            register("experiment_056_tone_high"),
            register("experiment_056_tone_upper"));

    /** 一支曲子都没有时 {@code nextInt} 会抛异常，所以这边留个口子 */
    public static int requiemTrackCount() {
        return REQUIEM_TRACKS.size();
    }

    /** 某一支曲子放一遍要多少 tick；下标越界时给 0，调用方据此放弃换曲 */
    public static int requiemTrackTicks(int index) {
        return index < 0 || index >= REQUIEM_TRACK_TICKS.size() ? 0 : REQUIEM_TRACK_TICKS.get(index);
    }

    /**
     * 换一支别的曲子：永远不等于 {@code current}，只有一支曲子时只能还是它
     *
     * <p>不重复上一支是有意的——「每放两遍换一支」听得出换没换，随机到同一支等于没换
     */
    public static int nextRequiemTrack(int current, RandomSource random) {
        int count = requiemTrackCount();
        if (count <= 1) {
            return current;
        }
        if (current < 0 || current >= count) {
            return random.nextInt(count);
        }
        return (current + 1 + random.nextInt(count - 1)) % count;
    }

    private SoundRegistry() {}

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(DawnDuskTerminal.id(name)));
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
