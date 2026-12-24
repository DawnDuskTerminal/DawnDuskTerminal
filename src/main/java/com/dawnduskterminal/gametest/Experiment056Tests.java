package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.block.Experiment056Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment056BlockEntity;
import com.dawnduskterminal.modules.experiment.block.entity.InstrumentTier;
import com.dawnduskterminal.modules.experiment.content.Experiment056;
import com.dawnduskterminal.modules.experiment.network.Experiment056NotePayload;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import com.dawnduskterminal.modules.experiment.world.Experiment056Melody;
import com.dawnduskterminal.modules.experiment.world.music.OpeningPhrase;
import com.dawnduskterminal.modules.experiment.world.music.StyleProfile;
import com.dawnduskterminal.modules.experiment.world.music.StyleTable;
import com.dawnduskterminal.modules.experiment.world.music.Texture;
import com.dawnduskterminal.registry.SoundRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@GameTestHolder("dawnduskterminal056")
@PrefixGameTestTemplate(false)
public final class Experiment056Tests {
    private static final BlockPos FIRST = new BlockPos(1, 2, 4);
    private static final BlockPos SECOND = new BlockPos(1, 2, 7);

    private Experiment056Tests() {}

    @GameTest(template = "ddt_empty", timeoutTicks = 160)
    public static void unpoweredDirtTrioSharesBarButVariesMelody(GameTestHelper helper) {
        verifyUnpoweredTrio(helper, Blocks.DIRT);
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 160)
    public static void unpoweredStoneTrioSharesBarButVariesRhythm(GameTestHelper helper) {
        verifyUnpoweredTrio(helper, Blocks.STONE);
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 160)
    public static void unpoweredWoodTrioSharesBarButVariesArpeggios(GameTestHelper helper) {
        verifyUnpoweredTrio(helper, Blocks.OAK_PLANKS);
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 160)
    public static void unpoweredHeadTrioSharesBarButVariesRhythm(GameTestHelper helper) {
        verifyUnpoweredTrio(helper, Blocks.ZOMBIE_HEAD);
    }

    @GameTest(template = "ddt_empty")
    public static void unpoweredCaveSitesDivergeOnNaturalStone(GameTestHelper helper) {
        verifyThemeSites(helper, Biomes.DEEP_DARK, StyleTable.UNDERGROUND, Blocks.STONE);
    }

    @GameTest(template = "ddt_empty")
    public static void unpoweredSkySitesDiverge(GameTestHelper helper) {
        verifyThemeSites(
                helper,
                ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("floatrees")),
                StyleTable.FLOATREES,
                Blocks.DIRT);
    }

    @GameTest(template = "ddt_empty")
    public static void flowerForestUsesThePentatonicStyleOnTheSurface(GameTestHelper helper) {
        verifyThemeSites(helper, Biomes.FLOWER_FOREST, StyleTable.MAJOR_PENTATONIC, Blocks.DIRT);
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 150)
    public static void lateUnpoweredSkySiteComparesUpcomingBars(GameTestHelper helper) {
        helper.setBiome(ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("floatrees")));
        var level = helper.getLevel();
        var first = new BlockPos(6, 9, 8);
        var later = first.east(3);
        helper.setBlock(first.below(), Blocks.DIRT);
        helper.setBlock(later.below(), Blocks.DIRT);
        helper.setBlock(first, Experiment056.BLOCK.get());
        var pos = helper.absolutePos(first);
        var active = (Experiment056BlockEntity) level.getBlockEntity(pos);
        tick(level, pos, active);
        long start = active.saveWithoutMetadata(level.registryAccess()).getLong("NextNoteAt");
        helper.runAfterDelay(start - level.getGameTime() + 9, () -> {
            var before = active.saveWithoutMetadata(level.registryAccess());
            helper.setBlock(later, Experiment056.BLOCK.get());
            var otherPos = helper.absolutePos(later);
            var other = (Experiment056BlockEntity) level.getBlockEntity(otherPos);
            tick(level, otherPos, other);
            var saved = other.saveWithoutMetadata(level.registryAccess());
            helper.assertFalse(before.getBoolean("Powered") || saved.getBoolean("Powered"), "两台残响均应无红石");
            helper.assertTrue(before.equals(active.saveWithoutMetadata(level.registryAccess())), "邻机预读须保留原有进度");
            var score = new Experiment056Melody();
            score.load(before.getCompound("Melody"));
            long boundary = saved.getLong("NextNoteAt");
            long time = before.getLong("NextNoteAt");
            while (time < boundary) {
                time += score.next().ticks();
            }
            helper.assertTrue(time == boundary && boundary > start, "后来放置的残响应在后续小节线起奏");
            var upcoming = OpeningPhrase.read(score, midi -> midi, false);
            score.load(saved.getCompound("Melody"));
            var opening = OpeningPhrase.read(score, midi -> midi, false);
            helper.assertTrue(opening.similarityCost(upcoming) < 4, "新开场应与正在演奏的邻机有可辨差异");
            helper.succeed();
        });
    }

    private static void verifyThemeSites(
            GameTestHelper helper, ResourceKey<Biome> biome, StyleProfile profile, Block support) {
        helper.setBiome(biome);
        var level = helper.getLevel();
        var scores = new HashSet<List<List<Integer>>>();
        var openings = new ArrayList<OpeningPhrase>();
        var center = new BlockPos(5, 9, 8);
        for (var site : List.of(center, center.east(3), center.east(6))) {
            helper.setBlock(site.below(), support);
            helper.setBlock(site, Experiment056.BLOCK.get());
            var pos = helper.absolutePos(site);
            var entity = (Experiment056BlockEntity) level.getBlockEntity(pos);
            tick(level, pos, entity);
            var saved = entity.saveWithoutMetadata(level.registryAccess());
            helper.assertFalse(saved.getBoolean("Powered"), "试听方块应始终处于无红石模式");
            var melody = new Experiment056Melody();
            melody.load(saved.getCompound("Melody"));
            helper.assertTrue(melody.style() == profile, "方块应按实际群系选取风格：" + profile.name());
            helper.assertTrue(
                    saved.getCompound("Melody")
                            .getString("Texture")
                            .equals(profile.defaultTexture().name()),
                    "自然底座应保留当地声部");
            List<List<Integer>> score = new ArrayList<>();
            for (int bar = 0; bar < 8; bar++) {
                List<Integer> events = new ArrayList<>();
                int first = -1;
                for (int t = 0; t < profile.barTicks(); ) {
                    var note = melody.next();
                    if (note.midi() != Experiment056Melody.REST) {
                        if (first == -1) {
                            first = note.midi();
                        }
                        events.add(t * 128 + note.midi() - first);
                    }
                    t += note.ticks();
                }
                score.add(events);
            }
            for (var other : scores) {
                int shared = 0;
                for (int i = 0; i < score.size(); i++) {
                    if (score.get(i).equals(other.get(i))) {
                        shared++;
                    }
                }
                helper.assertTrue(shared <= 5, "不同位置的八小节应有可辨的节奏或相对音程差异");
            }
            scores.add(score);
            melody.load(saved.getCompound("Melody"));
            var opening = OpeningPhrase.read(melody, midi -> midi, false);
            for (var other : openings) {
                helper.assertTrue(opening.similarityCost(other) < 4, "邻近无红石方块应避免相同开场轮廓");
            }
            openings.add(opening);
        }
        helper.succeed();
    }

    private static void verifyUnpoweredTrio(GameTestHelper helper, Block support) {
        var level = helper.getLevel();
        var tier = InstrumentTier.of(support.defaultBlockState(), null);
        List<BlockPos> relative = List.of(FIRST, FIRST.east(), FIRST.east(2));
        for (BlockPos pos : relative) {
            helper.setBlock(pos.below(), support);
        }
        for (BlockPos pos : relative) {
            helper.setBlock(pos, Experiment056.BLOCK.get());
        }
        var trio = relative.stream()
                .map(helper::absolutePos)
                .map(pos -> (Experiment056BlockEntity) level.getBlockEntity(pos))
                .toList();
        List<OpeningPhrase> openings = new ArrayList<>();
        long start = -1;
        for (var entity : trio) {
            tick(level, entity.getBlockPos(), entity);
            var saved = entity.saveWithoutMetadata(level.registryAccess());
            long next = saved.getLong("NextNoteAt");
            helper.assertTrue(!saved.getBoolean("Powered") && next % entity.barTicks() == 0, "无红石残回应共用小节线");
            if (start == -1) {
                start = next;
            }
            helper.assertTrue(next == start, "同刻放置的三台残响应对齐首拍");
            var melody = new Experiment056Melody();
            melody.load(saved.getCompound("Melody"));
            boolean rhythmic =
                    tier.unpitched() || tier.texture().orElse(melody.style().defaultTexture()) == Texture.PERCUSSION;
            var opening = OpeningPhrase.read(melody, tier::playbackMidi, rhythmic);
            for (var other : openings) {
                helper.assertTrue(opening.similarityCost(other) < (rhythmic ? 1 : 4), "对齐演奏的开场应有不同的节奏或旋律轮廓：" + support);
            }
            openings.add(opening);
        }
        Map<BlockPos, Long> heard = new HashMap<>();
        helper.onEachTick(() -> {
            for (var entity : trio) {
                if (entity.isPlaying()) {
                    heard.putIfAbsent(entity.getBlockPos(), level.getGameTime());
                }
            }
        });
        helper.runAfterDelay(start - level.getGameTime() + 3, () -> {
            helper.assertTrue(heard.size() == 3 && new HashSet<>(heard.values()).size() == 1, "实际首个发声刻也应对齐：" + heard);
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void legacyIndependentPhaseReturnsToThePublicBar(GameTestHelper helper) {
        helper.setBlock(FIRST, Experiment056.BLOCK.get());
        var level = helper.getLevel();
        var pos = helper.absolutePos(FIRST);
        var entity = (Experiment056BlockEntity) level.getBlockEntity(pos);
        tick(level, pos, entity);
        var oldSave = entity.saveWithoutMetadata(level.registryAccess());
        long state = oldSave.getCompound("Melody").getLong("RandomState");
        oldSave.putLong("BarOrigin", level.getGameTime() + 13);
        oldSave.putLong("NextNoteAt", level.getGameTime() + 13);
        entity.loadWithComponents(oldSave, level.registryAccess());
        tick(level, pos, entity);
        var migrated = entity.saveWithoutMetadata(level.registryAccess());
        helper.assertTrue(
                !migrated.contains("BarOrigin")
                        && migrated.getLong("NextNoteAt") > level.getGameTime()
                        && migrated.getLong("NextNoteAt") % entity.barTicks() == 0,
                "旧版独立相位应恢复至下一条公共小节线");
        helper.assertTrue(migrated.getCompound("Melody").getLong("RandomState") == state, "迁移应保留旋律随机状态");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 400)
    public static void togglesAndReplaysAtAnotherPosition(GameTestHelper helper) {
        var block = Experiment056.BLOCK.get();
        helper.assertTrue(Experiment056.ITEM.get().getBlock() == block, "方块物品应放置残响");
        helper.assertFalse(ExperimentRegistry.placeholders().containsKey(56), "应移除原有占位物品");
        helper.setBlock(FIRST, block);
        helper.setBlock(SECOND, block);
        ServerLevel level = helper.getLevel();
        BlockPos first = helper.absolutePos(FIRST);
        BlockPos second = helper.absolutePos(SECOND);
        var floorSupport = level.getBlockState(first.below());
        helper.assertTrue(level.getBiome(first).equals(level.getBiome(second)), "两台残响应位于同一群系");
        helper.assertTrue(level.getBlockState(first).getValue(Experiment056Block.ENABLED), "放置时应开启");

        helper.useBlock(FIRST);
        helper.assertFalse(level.getBlockState(first).getValue(Experiment056Block.ENABLED), "右键应关闭残响");
        helper.setBlock(FIRST.below(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(SECOND.below(), Blocks.REDSTONE_BLOCK);

        Experiment056BlockEntity firstEntity = (Experiment056BlockEntity) level.getBlockEntity(first);
        Experiment056BlockEntity secondEntity = (Experiment056BlockEntity) level.getBlockEntity(second);
        CompoundTag start = firstEntity.saveWithoutMetadata(level.registryAccess());
        helper.assertTrue(start.getBoolean("Powered"), "关闭期间仍应接收红石信号");
        tick(level, first, firstEntity);
        helper.assertTrue(start.equals(firstEntity.saveWithoutMetadata(level.registryAccess())), "关闭期间应暂停演奏");

        helper.useBlock(FIRST);
        helper.assertTrue(level.getBlockState(first).getValue(Experiment056Block.ENABLED), "再次右键应开启残响");
        int untilStart = (int) (start.getLong("NextNoteAt") - level.getGameTime());
        helper.runAfterDelay(untilStart + 1, () -> {
            CompoundTag afterFirstNote = firstEntity.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(firstEntity.isPlaying(), "应在公共小节线开始演奏");
            helper.assertTrue(
                    afterFirstNote.equals(secondEntity.saveWithoutMetadata(level.registryAccess())),
                    "同一群系的不同坐标应得到相同的旋律进度");

            helper.setBlock(FIRST.west(), Blocks.REDSTONE_BLOCK);
            helper.setBlock(FIRST.below(), Blocks.CLAY);
            helper.assertTrue(
                    afterFirstNote.equals(firstEntity.saveWithoutMetadata(level.registryAccess())),
                    "保持供电时，更换下方方块不应重置旋律");
            helper.setBlock(FIRST.below(), floorSupport);

            var loaded = new Experiment056BlockEntity(first, level.getBlockState(first));
            loaded.loadWithComponents(afterFirstNote, level.registryAccess());
            helper.assertTrue(
                    afterFirstNote.equals(loaded.saveWithoutMetadata(level.registryAccess())), "应保存红石模式和旋律进度");

            helper.setBlock(FIRST.west(), Blocks.AIR);
            helper.assertFalse(
                    firstEntity.saveWithoutMetadata(level.registryAccess()).getBoolean("Powered"), "断电应退出复现模式");
            helper.setBlock(FIRST.west(), Blocks.REDSTONE_BLOCK);
            CompoundTag restart = firstEntity.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(tonal(start).equals(tonal(restart)), "重新供电应重置到乐句开头");
            int untilRestart = (int) (restart.getLong("NextNoteAt") - level.getGameTime());
            helper.runAfterDelay(untilRestart + 1, () -> {
                CompoundTag replay = firstEntity.saveWithoutMetadata(level.registryAccess());
                helper.assertTrue(tonal(afterFirstNote).equals(tonal(replay)), "重新供电后的首音应一致");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 500)
    public static void sharesBarLineAcrossPlacementsAndLateLoads(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var block = Experiment056.BLOCK.get();
        helper.setBlock(FIRST, block);
        helper.setBlock(FIRST.above(), Blocks.REDSTONE_BLOCK);

        helper.runAfterDelay(3, () -> {
            helper.setBlock(SECOND, block);
            helper.setBlock(SECOND.above(), Blocks.REDSTONE_BLOCK);
            BlockPos secondPos = helper.absolutePos(SECOND);
            var second = (Experiment056BlockEntity) level.getBlockEntity(secondPos);
            tick(level, secondPos, second);
            int secondBar = second.barTicks();
            long now = level.getGameTime();
            long next = second.saveWithoutMetadata(level.registryAccess()).getLong("NextNoteAt");
            helper.assertTrue(next > now && Math.floorMod(next, secondBar) == 0, "后放置的残响应安排在下一小节线起奏");

            int untilMidBar = Math.floorMod(-now, secondBar) + 4;
            helper.runAfterDelay(untilMidBar, () -> {
                // 模拟旧存档里已经错过的小节内音符。
                CompoundTag stale = second.saveWithoutMetadata(level.registryAccess());
                stale.putLong("NextNoteAt", level.getGameTime() - 1);
                second.loadWithComponents(stale, level.registryAccess());
                tick(level, secondPos, second);
                long realigned =
                        second.saveWithoutMetadata(level.registryAccess()).getLong("NextNoteAt");
                helper.assertTrue(
                        realigned > level.getGameTime() && Math.floorMod(realigned, secondBar) == 0,
                        "读取旧进度后应舍弃错过的音符并重回小节线：" + realigned);
                helper.assertFalse(second.isPlaying(), "抵达小节线前应保持静音");
                helper.runAfterDelay(secondBar + 1, () -> {
                    var first = (Experiment056BlockEntity) level.getBlockEntity(helper.absolutePos(FIRST));
                    helper.assertTrue(
                            first.saveWithoutMetadata(level.registryAccess())
                                            .getCompound("Melody")
                                            .getInt("BarIndex")
                                    > 0,
                            "先放置的残响应已开始演奏");
                    helper.assertTrue(
                            second.saveWithoutMetadata(level.registryAccess())
                                            .getCompound("Melody")
                                            .getInt("BarIndex")
                                    > 0,
                            "后放置且重载过进度的残响应在小节线上开始演奏");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "ddt_empty")
    public static void seedsDependOnWorldDimensionAndBiome(GameTestHelper helper) {
        var plains = ResourceLocation.withDefaultNamespace("plains");
        var forest = ResourceLocation.withDefaultNamespace("forest");
        var overworld = ResourceLocation.withDefaultNamespace("overworld");
        var nether = ResourceLocation.withDefaultNamespace("the_nether");
        long seed = Experiment056Melody.redstoneSeed(42L, overworld, plains);
        helper.assertTrue(seed != Experiment056Melody.redstoneSeed(42L, overworld, forest), "群系应参与生成种子");
        helper.assertTrue(seed != Experiment056Melody.redstoneSeed(42L, nether, plains), "维度应参与生成种子");
        helper.assertTrue(seed != Experiment056Melody.redstoneSeed(43L, overworld, plains), "世界种子应参与生成种子");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void mapsSupportBlockToInstrumentAndTexture(GameTestHelper helper) {
        var wood = InstrumentTier.of(Blocks.OAK_PLANKS.defaultBlockState(), null);
        var clay = InstrumentTier.of(Blocks.CLAY.defaultBlockState(), null);
        var gold = InstrumentTier.of(Blocks.GOLD_BLOCK.defaultBlockState(), null);
        var sand = InstrumentTier.of(Blocks.SAND.defaultBlockState(), null);
        var stone = InstrumentTier.of(Blocks.STONE.defaultBlockState(), null);
        var noteBlock = InstrumentTier.of(Blocks.NOTE_BLOCK.defaultBlockState(), null);
        var dirt = InstrumentTier.of(Blocks.DIRT.defaultBlockState(), null);
        var head = InstrumentTier.of(Blocks.ZOMBIE_HEAD.defaultBlockState(), null);

        helper.assertTrue(wood.sound().equals(Optional.of(NoteBlockInstrument.BASS.getSoundEvent())), "木板应取贝斯音源");
        helper.assertTrue(wood.texture().equals(Optional.of(Texture.ARPEGGIO)), "贝斯应走琶音");
        helper.assertTrue(clay.sound().equals(Optional.of(NoteBlockInstrument.FLUTE.getSoundEvent())), "黏土应取长笛音源");
        helper.assertTrue(clay.texture().equals(Optional.of(Texture.MELODY)), "长笛应走旋律");
        helper.assertTrue(gold.texture().equals(Optional.of(Texture.SUSTAIN)), "金块应走长音");
        helper.assertTrue(sand.texture().equals(Optional.of(Texture.PERCUSSION)), "沙子应走节奏型");
        helper.assertTrue(stone.texture().equals(Optional.of(Texture.PERCUSSION)), "石头应走节奏型");
        helper.assertTrue(noteBlock.sound().equals(Optional.of(NoteBlockInstrument.HARP.getSoundEvent())), "音符盒应取竖琴音源");
        helper.assertTrue(dirt.sound().isEmpty(), "泥土应保留模组自带音色");
        helper.assertTrue(head.texture().equals(Optional.of(Texture.IMITATE)), "头骨应走无音高模仿");
        helper.assertTrue(head.unpitched(), "头骨应按固定音高播放");
        helper.assertTrue(Math.abs(head.pitch(60) - 1.0F) < 1.0E-4F, "无音高音色应固定音高 1.0");
        helper.assertTrue(Math.abs(clay.pitch(66) - 1.0F) < 1.0E-3F, "音符盒音高应以 MIDI 66 为基准");
        int[] anchors = {53, 65, 77, 89};
        for (int midi = 48; midi <= 95; midi++) {
            int sample = SoundRegistry.EXPERIMENT_056_TONES.indexOf(dirt.soundForNote(midi));
            helper.assertTrue(sample >= 0, "自制音色应选择已注册的样本");
            float vanillaPitch = clay.pitch(midi);
            int vanillaMidi = 66 + (int) Math.round(12 * Math.log(vanillaPitch) / Math.log(2));
            helper.assertTrue(
                    vanillaPitch >= 0.5F && vanillaPitch <= 2.0F && (vanillaMidi - midi) % 12 == 0,
                    "原版样本应在其可播放音域内保留音级");
            float pitch = dirt.pitch(midi);
            double playedMidi = anchors[sample] + 12 * Math.log(pitch) / Math.log(2);
            helper.assertTrue(
                    Math.abs(playedMidi - midi) < 1.0E-3 && pitch > 0.5F && pitch < 2.0F, "选择对应音区的原始样本后，实际音高应与谱面一致");
        }

        var buffer = RegistryFriendlyByteBuf.decorator(helper.getLevel().registryAccess(), ConnectionType.OTHER)
                .apply(Unpooled.buffer());
        try {
            Experiment056NotePayload payload =
                    new Experiment056NotePayload(helper.absolutePos(FIRST), 16, clay.soundForNote(65), 0.9439F, 0.8F);
            Experiment056NotePayload.STREAM_CODEC.encode(buffer, payload);
            helper.assertTrue(
                    payload.equals(Experiment056NotePayload.STREAM_CODEC.decode(buffer)), "同步音符时应保留下方方块选择的音色");

            BlockPos pos = helper.absolutePos(FIRST);
            ResourceLocation customSound = ResourceLocation.withDefaultNamespace("entity.zombie.ambient");
            var skull = new SkullBlockEntity(pos, Blocks.PLAYER_HEAD.defaultBlockState());
            var skullTag = new CompoundTag();
            skullTag.putString("note_block_sound", customSound.toString());
            skull.loadWithComponents(skullTag, helper.getLevel().registryAccess());
            var customHead = InstrumentTier.of(skull.getBlockState(), skull);
            helper.assertTrue(
                    customHead.texture().equals(Optional.of(Texture.IMITATE)) && customHead.pitch(65) == 1.0F,
                    "自定义头颅应采用固定音高的模仿纹理");
            var customNote = new Experiment056NotePayload(pos, 7, customHead.soundForNote(65), 1.0F, 0.8F);
            Experiment056NotePayload.STREAM_CODEC.encode(buffer, customNote);
            var decoded = Experiment056NotePayload.STREAM_CODEC.decode(buffer);
            helper.assertTrue(decoded.sound().value().getLocation().equals(customSound), "应同步自定义头颅的音源");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 1600)
    public static void motorTurnsByTickAndStopsDuringRests(GameTestHelper helper) {
        helper.setBlock(FIRST, Experiment056.BLOCK.get());
        helper.setBlock(FIRST.below(), Blocks.REDSTONE_BLOCK);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(FIRST);
        var entity = (Experiment056BlockEntity) level.getBlockEntity(pos);
        CompoundTag initial = entity.saveWithoutMetadata(level.registryAccess());
        int untilStart = (int) (initial.getLong("NextNoteAt") - level.getGameTime());
        helper.runAfterDelay(untilStart + 1, () -> {
            helper.assertTrue(entity.isPlaying(), "发声时应同步电机的转动状态");
            var clientCopy = new Experiment056BlockEntity(pos, level.getBlockState(pos));
            clientCopy.handleUpdateTag(entity.getUpdateTag(level.registryAccess()), level.registryAccess());
            helper.assertTrue(clientCopy.isPlaying(), "新加载区块的客户端应收到正在演奏的电机状态");
            for (int quarter = 1; quarter <= 5; quarter++) {
                Experiment056BlockEntity.clientTick(level, pos, level.getBlockState(pos), entity);
                helper.assertTrue(entity.motorQuarterTurn() == (quarter & 3), "每刻恰好旋转四分之一圈");
            }
        });
        helper.runAfterDelay(untilStart + 3, () -> {
            int before = entity.motorQuarterTurn();
            helper.useBlock(FIRST);
            helper.assertFalse(entity.isPlaying(), "右键关闭应立即停转");
            for (int i = 0; i < 4; i++) {
                Experiment056BlockEntity.clientTick(level, pos, level.getBlockState(pos), entity);
            }
            helper.assertTrue(entity.motorQuarterTurn() == before, "静音期间电机应停在原角度");
            helper.useBlock(FIRST);
            helper.succeed();
        });
    }

    /**
     * 两种模式的种子来源不同，这是设计的一部分。
     * <p>
     * 接红石时取世界种子、维度与群系派生的种子，可复现，且与坐标无关；
     * 未接红石时按设计每次开启由运行期随机源重新抽取，因此两侧的随机状态不应相等。
     */
    @GameTest(template = "ddt_empty")
    public static void poweredAndUnpoweredUseDifferentSeeds(GameTestHelper helper) {
        helper.setBlock(FIRST, Experiment056.BLOCK.get());
        helper.setBlock(FIRST.below(), Blocks.DIRT);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(FIRST);
        var entity = (Experiment056BlockEntity) level.getBlockEntity(pos);
        ResourceLocation biomeId =
                level.getBiome(pos).unwrapKey().map(key -> key.location()).orElseThrow();
        long worldSeed = level.getSeed();
        long redstone =
                Experiment056Melody.redstoneSeed(worldSeed, level.dimension().location(), biomeId);
        helper.assertTrue(
                redstone
                        == Experiment056Melody.redstoneSeed(
                                worldSeed, level.dimension().location(), biomeId),
                "同一世界、维度与群系必须得到同一通电种子");
        helper.assertTrue(
                redstone
                        != Experiment056Melody.redstoneSeed(
                                worldSeed + 1, level.dimension().location(), biomeId),
                "换世界种子必须换通电种子");

        // 未通电：记录一次开启后的随机状态，再重新开启一次，两次应不同。
        long first = entity.saveWithoutMetadata(level.registryAccess())
                .getCompound("Melody")
                .getLong("RandomState");
        helper.useBlock(FIRST);
        helper.useBlock(FIRST);
        long second = entity.saveWithoutMetadata(level.registryAccess())
                .getCompound("Melody")
                .getLong("RandomState");
        helper.assertTrue(first != second, "未通电时重新开启应抽取新的种子：" + first + " 与 " + second + " 相同");
        var openings = new HashSet<List<Integer>>();
        for (int attempt = 0; attempt < 12; attempt++) {
            openings.add(audibleOpening(entity.saveWithoutMetadata(level.registryAccess())));
            helper.useBlock(FIRST);
            helper.useBlock(FIRST);
        }
        helper.assertTrue(openings.size() >= 5, "无红石右键重开应改变实际起奏音符：" + openings.size() + " 种");

        // 通电：同一位置的重复开启必须复现同一随机状态。
        helper.setBlock(FIRST.above(), Blocks.REDSTONE_BLOCK);
        entity.updatePower(level);
        CompoundTag initialPowered = entity.saveWithoutMetadata(level.registryAccess());
        long poweredFirst = initialPowered.getCompound("Melody").getLong("RandomState");
        helper.useBlock(FIRST);
        helper.useBlock(FIRST);
        CompoundTag restartedPowered = entity.saveWithoutMetadata(level.registryAccess());
        long poweredSecond = restartedPowered.getCompound("Melody").getLong("RandomState");
        helper.assertTrue(poweredFirst == poweredSecond, "通电时重新开启必须复现同一随机状态：" + poweredFirst + " 与 " + poweredSecond);
        helper.assertTrue(poweredFirst == redstone, "通电时的随机状态应就是世界种子派生的种子");
        helper.assertTrue(
                audibleOpening(initialPowered).equals(audibleOpening(restartedPowered)), "通电时重新开启应复现实发音高和起音时刻");
        helper.succeed();
    }

    private static List<Integer> audibleOpening(CompoundTag entity) {
        var melody = new Experiment056Melody();
        melody.load(entity.getCompound("Melody"));
        List<Integer> onsets = new ArrayList<>();
        for (int tick = 0; tick < 100; ) {
            var note = melody.next();
            if (note.midi() != Experiment056Melody.REST) {
                onsets.add(tick * 128 + note.midi());
            }
            tick += note.ticks();
        }
        return onsets;
    }

    private static void tick(ServerLevel level, BlockPos pos, Experiment056BlockEntity entity) {
        Experiment056BlockEntity.serverTick(level, pos, level.getBlockState(pos), entity);
    }

    /** 只取与旋律有关的字段，排除音色与风格这类随位置变化的记录。 */
    private static CompoundTag tonal(CompoundTag entityTag) {
        CompoundTag melody = entityTag.getCompound("Melody");
        CompoundTag out = new CompoundTag();
        out.putLong("RandomState", melody.getLong("RandomState"));
        out.putIntArray("BarMidi", melody.getIntArray("BarMidi"));
        out.putInt("Cursor", melody.getInt("Cursor"));
        out.put("Grammar", melody.getCompound("Grammar"));
        return out;
    }
}
