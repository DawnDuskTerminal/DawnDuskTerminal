package com.dawnduskterminal.gametest;

import static com.dawnduskterminal.gametest.ExperimentFixtures.stillMob;
import static com.dawnduskterminal.gametest.GameTestResources.readBytes;
import static com.dawnduskterminal.gametest.GameTestResources.readJson;

import com.dawnduskterminal.modules.experiment.e095.Experiment095Item;
import com.dawnduskterminal.modules.experiment.e095.JukeboxRequiem;
import com.dawnduskterminal.modules.experiment.e095.RequiemProcess;
import com.dawnduskterminal.modules.experiment.e095.content.Experiment095;
import com.dawnduskterminal.modules.experiment.e095.network.JukeboxRequiemPayload;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import com.dawnduskterminal.modules.experiment.registry.JukeboxSongRegistry;
import com.dawnduskterminal.registry.SoundRegistry;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 试验物品 095（镇魂曲）放进唱片机之后的规格
 *
 * <p>物品的 {@code minecraft:jukebox_playable} 组件默认指向首曲。每首曲目均有独立的
 * {@code jukebox_song}（声音事件、300 秒、比较器 15）且注册表里都解析得出来、每支曲子放一遍的 tick 数
 * 与 ogg 的采样数对得上、投入之后曲子立刻开始放并且每秒扣 1 点耐久、扣到 0 就在原地毁掉并停掉曲子、
 * 每次投入都重新摇一支（于是同一件物品也会换曲子）、32 格里的活物每 tick 挨一次而投入者一点不吃、
 * 投入者写进物品自己的组件并随掉落物一路带着、漏斗那条路（{@code setTheItem}）同样摇曲子
 *
 * <p><b>推 tick 用 {@code JukeboxBlockEntity.tick} 直接调，不用 {@code runAfterDelay}</b>：
 * 一个方法体跑在同一 tick 里，中间不会插进等级自己那一拍，所以耐久扣了几次是确定的；
 * 一旦改用延时，等级那边也会跟着扣，数就对不上了
 *
 * <p>场那一条单独占一个批次（{@code experiment_095_jukebox_field}）：32 格会横跨好几个相邻结构，
 * 同一批次里并排跑的用例都会被打到，量出来的伤害是假的。每个用例都经 {@link #withMachine} 收摊，
 * 失败路径同样把唱片机拆掉——唱片机留着，场就一直在打隔壁
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class Experiment095JukeboxTests {
    /** 唱片机摆在这里；四个数都与模板 16×16×16 差得开，场不会伸到结构外面 */
    private static final BlockPos MACHINE = new BlockPos(8, 4, 8);

    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void itemCarriesThePlayableComponent(GameTestHelper helper) {
        ItemStack stack = new ItemStack(Experiment095.ITEM.get());
        JukeboxPlayable playable = stack.get(DataComponents.JUKEBOX_PLAYABLE);
        helper.assertTrue(
                playable != null,
                "experiment_095 must carry minecraft:jukebox_playable, otherwise a jukebox refuses it");
        helper.assertTrue(
                playable.song().key().equals(JukeboxSongRegistry.key(0)),
                "the default song must be the first track, got "
                        + playable.song().key());
        helper.assertFalse(
                playable.showInTooltip(),
                "the song title must not add a second line to the tooltip, the item already carries its own");
        helper.assertTrue(
                JukeboxSongRegistry.trackOf(playable.song().key()) == 0,
                "trackOf must read the key back as track 0, got "
                        + JukeboxSongRegistry.trackOf(playable.song().key()));
        helper.succeed();
    }

    /**
     * 逐项检查 {@code jukebox_song} 的声音事件、时长、比较器输出、标题和注册表解析结果。
     *
     * <p>歌曲条目的 300 秒对应每秒消耗 1 点耐久时的最大使用时长。
     * 客户端按各录音的实际时长循环播放，详见 {@code client/JukeboxRequiemSounds}。
     */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void jukeboxSongsArePinned(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(
                SoundRegistry.requiemTrackCount() == JukeboxSongRegistry.TRACK_NAMES.size(),
                "there must be one jukebox_song per track, got " + SoundRegistry.requiemTrackCount()
                        + " tracks against " + JukeboxSongRegistry.TRACK_NAMES.size() + " names");
        for (int index = 0; index < SoundRegistry.requiemTrackCount(); index++) {
            String path = SoundRegistry.requiemTrack(index).getLocation().getPath();
            JsonObject song = readJson(helper, "/data/dawnduskterminal/jukebox_song/" + path + ".json");
            helper.assertTrue(
                    song.get("sound_event").getAsString().equals("dawnduskterminal:" + path),
                    path + " must name its own sound event, got " + song.get("sound_event"));
            helper.assertTrue(
                    Math.abs(song.get("length_in_seconds").getAsFloat() - 300.0F) < 1.0E-4F,
                    path + " must stay in the jukebox for 300 seconds, got " + song.get("length_in_seconds"));
            helper.assertTrue(
                    song.get("comparator_output").getAsInt() == 15,
                    path + " must keep the comparator at 15 while it plays, got " + song.get("comparator_output"));
            helper.assertTrue(
                    song.getAsJsonObject("description")
                            .get("translate")
                            .getAsString()
                            .equals("jukebox_song.dawnduskterminal.requiem"),
                    path + " must name the requiem in the now-playing line, got " + song.get("description"));
            ResourceKey<JukeboxSong> key = JukeboxSongRegistry.key(index);
            helper.assertTrue(
                    level.registryAccess()
                            .registryOrThrow(Registries.JUKEBOX_SONG)
                            .getHolder(key)
                            .isPresent(),
                    key.location() + " must resolve in the jukebox_song registry");
            helper.assertTrue(
                    JukeboxSongRegistry.trackOf(key) == index,
                    "the registry key must read back as track " + index + ", got " + JukeboxSongRegistry.trackOf(key));
        }
        helper.succeed();
    }

    /**
     * 每支曲子放一遍的 tick 数与 ogg 的采样数对得上
     *
     * <p>「每循环两次换曲」靠的就是这张表，表错了换曲就落在循环中间
     */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void loopTicksMatchTheAudio(GameTestHelper helper) {
        helper.assertTrue(
                SoundRegistry.REQUIEM_TRACK_TICKS.size() == SoundRegistry.requiemTrackCount(),
                "REQUIEM_TRACK_TICKS must hold one entry per track, got " + SoundRegistry.REQUIEM_TRACK_TICKS.size()
                        + " against " + SoundRegistry.requiemTrackCount());
        helper.assertTrue(
                SoundRegistry.REQUIEM_LOOPS_PER_TRACK == 2,
                "a track must run through twice before the next one, got " + SoundRegistry.REQUIEM_LOOPS_PER_TRACK);
        for (int index = 0; index < SoundRegistry.requiemTrackCount(); index++) {
            String path = SoundRegistry.requiemTrack(index).getLocation().getPath();
            int measured = oggLoopTicks(helper, "/assets/dawnduskterminal/sounds/" + path + ".ogg");
            int pinned = SoundRegistry.requiemTrackTicks(index);
            helper.assertTrue(
                    Math.abs(measured - pinned) <= 1,
                    path + " is " + measured + " ticks long, the pinned table says " + pinned);
        }
        helper.succeed();
    }

    /** 投入之后曲子立刻开始放、物品躺进方块实体、耐久先不掉 */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void insertionStartsTheSong(GameTestHelper helper) {
        withMachine(helper, jukebox -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(MACHINE);
            jukebox.setTheItem(new ItemStack(Experiment095.ITEM.get()));
            helper.assertTrue(
                    jukebox.getTheItem().getItem() instanceof Experiment095Item,
                    "the jukebox must hold the requiem, got " + jukebox.getTheItem());
            helper.assertTrue(jukebox.getSongPlayer().isPlaying(), "the song must start the moment the item goes in");
            helper.assertTrue(
                    hasRecord(level, pos), "the block state must flip HAS_RECORD on, otherwise the entity never ticks");
            helper.assertTrue(
                    jukebox.getTheItem().getDamageValue() == 0,
                    "nothing may be charged before the first second, got "
                            + jukebox.getTheItem().getDamageValue());
            helper.assertTrue(
                    JukeboxRequiem.isRunning(jukebox),
                    "the requiem must consider itself running right after insertion");
            helper.succeed();
        });
    }

    /** 快照须与实际播放的曲目一致。播放停止后，即使唱片仍在机内，也不得继续发送快照。 */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void snapshotsFollowPlayback(GameTestHelper helper) {
        withMachine(helper, jukebox -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(MACHINE);
            jukebox.setTheItem(new ItemStack(Experiment095.ITEM.get()));
            JukeboxPlayable playable = jukebox.getTheItem().get(DataComponents.JUKEBOX_PLAYABLE);
            int track = JukeboxSongRegistry.trackOf(playable.song().key());
            var expected = new JukeboxRequiemPayload(level.dimension(), pos, track);
            tickMachine(helper, jukebox, 21);
            helper.assertTrue(expected.equals(JukeboxRequiemPayload.snapshot(jukebox)), "wrong late listener snapshot");
            jukebox.getSongPlayer().stop(level, level.getBlockState(pos));
            helper.assertFalse(jukebox.getTheItem().isEmpty(), "stopping playback must leave the disc in place");
            helper.assertTrue(JukeboxRequiemPayload.snapshot(jukebox) == null, "stopped jukebox still broadcasts");

            ItemStack disc = new ItemStack(Items.MUSIC_DISC_13);
            jukebox.setTheItem(disc);
            helper.assertTrue(JukeboxRequiemPayload.snapshot(jukebox) == null, "vanilla track must not broadcast");
            disc.set(DataComponents.JUKEBOX_PLAYABLE, playable);
            jukebox.setTheItem(disc);
            tickMachine(helper, jukebox, 21);
            helper.assertTrue(expected.equals(JukeboxRequiemPayload.snapshot(jukebox)), "track on another disc lost");
            helper.assertFalse(JukeboxRequiem.isRunning(jukebox), "another disc must not activate the damage field");
            helper.succeed();
        });
    }

    /** 每秒扣 1 点：第 20 tick 那一拍结算第一次，之后每 20 tick 一次 */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void durabilityIsChargedOncePerSecond(GameTestHelper helper) {
        withMachine(helper, jukebox -> {
            jukebox.setTheItem(new ItemStack(Experiment095.ITEM.get()));

            tickMachine(helper, jukebox, 20);
            helper.assertTrue(
                    jukebox.getTheItem().getDamageValue() == 0,
                    "the first point lands on the tick after one second has elapsed, got "
                            + jukebox.getTheItem().getDamageValue());
            tickMachine(helper, jukebox, 1);
            helper.assertTrue(
                    jukebox.getTheItem().getDamageValue() == 1,
                    "one second inside the jukebox must cost exactly one point, got "
                            + jukebox.getTheItem().getDamageValue());
            tickMachine(helper, jukebox, 20);
            helper.assertTrue(
                    jukebox.getTheItem().getDamageValue() == 2,
                    "two seconds must cost two points, got "
                            + jukebox.getTheItem().getDamageValue());
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void shortPlaysAccumulateAcrossMachinesAndReload(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack stack = new ItemStack(Experiment095.ITEM.get());
        for (int play = 0; play < 3; play++) {
            int expected = play == 2 ? 1 : 0;
            withMachine(helper, jukebox -> {
                jukebox.setTheItem(stack);
                tickMachine(helper, jukebox, 10);
                helper.assertTrue(stack.getDamageValue() == expected, "incorrect wear after short playback");
                jukebox.setTheItem(ItemStack.EMPTY);
            });
        }
        withMachine(helper, jukebox -> {
            jukebox.setTheItem(stack);
            tickMachine(helper, jukebox, 5);
            var saved = jukebox.saveWithoutMetadata(registries);
            jukebox.loadWithComponents(saved, registries);
            tickMachine(helper, jukebox, 5);
            helper.assertTrue(jukebox.getTheItem().getDamageValue() == 1, "reload charged too early");
            tickMachine(helper, jukebox, 1);
            helper.assertTrue(jukebox.getTheItem().getDamageValue() == 2, "reload discarded partial playback");
            helper.succeed();
        });
    }

    /** 扣到 0 就在原地毁掉：物品没了、{@code HAS_RECORD} 落回 false、曲子停 */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void breakingTheItemStopsTheSong(GameTestHelper helper) {
        withMachine(helper, jukebox -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(MACHINE);
            ItemStack stack = new ItemStack(Experiment095.ITEM.get());
            stack.setDamageValue(Experiment095Item.DURABILITY - 1);
            jukebox.setTheItem(stack);

            tickMachine(helper, jukebox, 21);
            helper.assertTrue(
                    jukebox.getTheItem().isEmpty(),
                    "a worn-out requiem must vanish, the jukebox still holds " + jukebox.getTheItem());
            helper.assertFalse(
                    jukebox.getSongPlayer().isPlaying(),
                    "the song must stop together with the item, otherwise the client keeps looping the last track");
            helper.assertFalse(hasRecord(level, pos), "HAS_RECORD must fall back to false, got true");
            helper.succeed();
        });
    }

    /**
     * 每次投入都重新摇一支：同一件物品反复放进唱片机，曲子不会永远是默认那一支
     *
     * <p>连续投入四十次应至少选中两首不同的曲目。
     */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void everyInsertionPicksOneOfTheTracks(GameTestHelper helper) {
        withMachine(helper, jukebox -> {
            Set<ResourceKey<JukeboxSong>> seen = new HashSet<>();
            for (int round = 0; round < 40; round++) {
                jukebox.setTheItem(new ItemStack(Experiment095.ITEM.get()));
                JukeboxPlayable playable = jukebox.getTheItem().get(DataComponents.JUKEBOX_PLAYABLE);
                helper.assertTrue(playable != null, "the item in the jukebox must keep its playable component");
                ResourceKey<JukeboxSong> key = playable.song().key();
                helper.assertTrue(
                        JukeboxSongRegistry.trackOf(key) >= 0,
                        "round " + round + " picked " + key.location() + ", which is not one of the requiem songs");
                seen.add(key);
            }
            helper.assertTrue(
                    seen.size() >= 2, "forty insertions all picked the same track, the roll is not random: " + seen);
            helper.succeed();
        });
    }

    /**
     * 投入者记在物品自己身上，不记在方块实体上
     *
     * <p>两条都要成立：玩家亲手投入时写进组件；物品被取出来（掉落物）再由漏斗那一路塞回去时，
     * 组件还在——否则「漏斗没有投入者」这道口子就会把主人弄丢
     */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox")
    public static void theOwnerTravelsOnTheItem(GameTestHelper helper) {
        withMachine(helper, jukebox -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(MACHINE);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack held = new ItemStack(Experiment095.ITEM.get());

            JukeboxPlayable.tryInsertIntoJukebox(level, pos, held, player);
            ItemStack stored = jukebox.getTheItem();
            helper.assertTrue(
                    stored.getItem() instanceof Experiment095Item,
                    "the requiem must have gone in through the vanilla insertion path");
            helper.assertTrue(
                    player.getUUID().equals(stored.get(DataComponentRegistry.REQUIEM_OWNER)),
                    "the player who put the item in must be written onto the item itself, got "
                            + stored.get(DataComponentRegistry.REQUIEM_OWNER));

            // 取出来（掉落物）再由没有玩家的那一路塞回去：组件必须原样带回来
            ItemStack carried = stored.copy();
            jukebox.setTheItem(ItemStack.EMPTY);
            helper.assertTrue(
                    player.getUUID().equals(carried.get(DataComponentRegistry.REQUIEM_OWNER)),
                    "taking the item out must not lose the owner, got "
                            + carried.get(DataComponentRegistry.REQUIEM_OWNER));
            jukebox.setTheItem(carried);
            helper.assertTrue(
                    player.getUUID().equals(jukebox.getTheItem().get(DataComponentRegistry.REQUIEM_OWNER)),
                    "a hopper style insertion must keep the owner the item carries, got "
                            + jukebox.getTheItem().get(DataComponentRegistry.REQUIEM_OWNER));
            helper.succeed();
        });
    }

    /**
     * 32 格里的活物挨打，投入者一点不吃
     *
     * <p>独自一个批次：这一段要真的往世界里放两个活物，同一批次里并排跑的其它用例会被 32 格的场扫到
     */
    @GameTest(template = "ddt_empty", batch = "experiment_095_jukebox_field")
    public static void theFieldHurtsEveryoneButTheOwner(GameTestHelper helper) {
        withMachine(helper, jukebox -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(MACHINE);
            jukebox.setTheItem(new ItemStack(Experiment095.ITEM.get()));

            // 木桩与「投入者」都关掉 AI 与重力：伤害按距离算，挪一格断言就推翻
            Mob golem = stillMob(helper.spawn(EntityType.IRON_GOLEM, new Vec3(12.5D, 4.0D, 8.5D)));
            Mob owner = stillMob(helper.spawn(EntityType.ZOMBIE, new Vec3(4.5D, 4.0D, 8.5D)));
            // 直接写物品上的组件：与玩家亲手投入是同一条读法
            jukebox.getTheItem().set(DataComponentRegistry.REQUIEM_OWNER, owner.getUUID());

            float golemBefore = golem.getHealth();
            float ownerBefore = owner.getHealth();
            Vec3 centre = Vec3.atCenterOf(pos);
            float expected = RequiemProcess.damageAt(centre.distanceTo(golem.position()));

            try {
                tickMachine(helper, jukebox, 1);
                helper.assertTrue(
                        Math.abs(golem.getHealth() - (golemBefore - expected)) < 1.0E-4F,
                        "the golem stands " + centre.distanceTo(golem.position()) + " blocks out and must take "
                                + expected + ", went from " + golemBefore + " to " + golem.getHealth());
                helper.assertTrue(
                        Math.abs(owner.getHealth() - ownerBefore) < 1.0E-4F,
                        "the player who put the item in must never catch the field, went from " + ownerBefore + " to "
                                + owner.getHealth());
            } finally {
                golem.discard();
                owner.discard();
            }
            helper.succeed();
        });
    }

    /**
     * 摆一台唱片机跑一段用例，退场时无论成败都拆掉
     *
     * <p>场内每秒扣 1 点耐久、每 tick 扫一遍 32 格，留着它就等于给隔壁用例挂了一台常驻伤害源；
     * gametest 的世界跨轮次保留，所以失败路径也必须清
     */
    private static void withMachine(GameTestHelper helper, Consumer<JukeboxBlockEntity> body) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(MACHINE);
        helper.setBlock(MACHINE, Blocks.JUKEBOX);
        JukeboxBlockEntity jukebox = level.getBlockEntity(pos) instanceof JukeboxBlockEntity found ? found : null;
        helper.assertTrue(jukebox != null, "a placed jukebox must carry its block entity");
        try {
            body.accept(jukebox);
        } finally {
            // 先取走物品（顺手停曲），再把方块换回空气，免得留下一颗掉落物
            jukebox.setTheItem(ItemStack.EMPTY);
            helper.setBlock(MACHINE, Blocks.AIR);
        }
    }

    /** 推一次方块实体那一拍，与等级里「有唱片才 tick」的顺序一致 */
    private static void tickMachine(GameTestHelper helper, JukeboxBlockEntity jukebox, int ticks) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(MACHINE);
        BlockState state = level.getBlockState(pos);
        for (int i = 0; i < ticks; i++) {
            JukeboxBlockEntity.tick(level, pos, state, jukebox);
        }
    }

    private static boolean hasRecord(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getValue(JukeboxBlock.HAS_RECORD);
    }

    /**
     * 从一个 ogg 里量出「放一遍要多少 tick」
     *
     * <p>Ogg 的最后一个页记着整条流的总采样数，开头的识别头记着采样率，两者一除再乘 20 就是 tick 数。
     * 与 {@code tools/audio/requiem_track_ticks.py} 用的是同一套办法
     */
    private static int oggLoopTicks(GameTestHelper helper, String resource) {
        byte[] data = readBytes(helper, resource);
        byte[] header = {1, 'v', 'o', 'r', 'b', 'i', 's'};
        int headerAt = indexOf(data, header, 0);
        helper.assertTrue(headerAt >= 0, resource + " must carry a Vorbis identification header");
        int rate = littleEndianInt(data, headerAt + 12);
        helper.assertTrue(rate > 0, resource + " must name its sample rate, got " + rate);

        long granule = -1L;
        int offset = 0;
        while (true) {
            int index = indexOf(data, new byte[] {'O', 'g', 'g', 'S'}, offset);
            if (index < 0 || index + 27 > data.length) {
                break;
            }
            long page = littleEndianLong(data, index + 6);
            int segments = data[index + 26] & 0xFF;
            int body = index + 27 + segments;
            if (body > data.length) {
                break;
            }
            int size = 0;
            for (int i = 0; i < segments; i++) {
                size += data[index + 27 + i] & 0xFF;
            }
            if (page >= 0L) {
                granule = page;
            }
            offset = body + size;
        }
        helper.assertTrue(granule > 0L, resource + " must hold at least one complete page, got " + granule);
        return (int) Math.ceil((double) granule * 20.0D / (double) rate);
    }

    private static int indexOf(byte[] data, byte[] needle, int from) {
        outer:
        for (int i = from; i + needle.length <= data.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (data[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    private static int littleEndianInt(byte[] data, int offset) {
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }

    private static long littleEndianLong(byte[] data, int offset) {
        long value = 0L;
        for (int i = 7; i >= 0; i--) {
            value = (value << 8) | (long) (data[offset + i] & 0xFF);
        }
        return value;
    }

    private Experiment095JukeboxTests() {}
}
