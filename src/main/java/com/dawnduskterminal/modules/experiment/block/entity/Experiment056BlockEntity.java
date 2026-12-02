package com.dawnduskterminal.modules.experiment.block.entity;

import com.dawnduskterminal.modules.experiment.block.Experiment056Block;
import com.dawnduskterminal.modules.experiment.content.Experiment056;
import com.dawnduskterminal.modules.experiment.network.Experiment056NotePayload;
import com.dawnduskterminal.modules.experiment.world.Experiment056Melody;
import com.dawnduskterminal.modules.experiment.world.music.OpeningPhrase;
import com.dawnduskterminal.modules.experiment.world.music.StyleProfile;
import com.dawnduskterminal.modules.experiment.world.music.StyleTable;
import com.dawnduskterminal.modules.experiment.world.music.Texture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public final class Experiment056BlockEntity extends BlockEntity {
    private static final int HEARING_RADIUS = 16;
    private static final int OPENING_RADIUS = 2 * HEARING_RADIUS;
    private static final int MOTOR_EVENT = 56;
    private static final float NOTE_VOLUME = 0.8F;
    private static final int OPENING_ATTEMPTS = 48;

    private final Experiment056Melody melody = new Experiment056Melody();
    private InstrumentTier tier = InstrumentTier.DEFAULT;

    @Nullable
    private BlockState previousSupport;

    @Nullable
    private OpeningPhrase pendingOpening;

    private boolean initialized;
    private boolean powerChecked;
    private boolean powered;
    private boolean restorePublicBar;
    private boolean playing;
    private long poweredMelodySeed;
    private long nextNoteAt;
    private int motorQuarterTurn;
    private int soundRevision;

    public Experiment056BlockEntity(BlockPos pos, BlockState state) {
        super(Experiment056.BLOCK_ENTITY.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, Experiment056BlockEntity entity) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (!entity.powerChecked) {
            entity.updatePower(server);
        }
        long time = server.getGameTime();
        if (!state.getValue(Experiment056Block.ENABLED)) {
            return;
        }
        if (entity.restorePublicBar) {
            entity.restorePublicBar = false;
            entity.setPlaying(server, false);
            entity.melody.advanceToBarStart();
            entity.realignToBar(server);
        }
        if (time < entity.nextNoteAt) {
            return;
        }
        entity.pendingOpening = null;
        boolean atBarStart = entity.melody.ticksIntoBar() % entity.melody.barTicks() == 0;
        if (entity.refreshSoundSource(server, atBarStart || time != entity.nextNoteAt)) {
            entity.setPlaying(server, false);
            entity.realignToBar(server);
            return;
        }
        int barTicks = entity.melody.barTicks();
        // 区块停止刻动后，将错过的小节余段留空，并回到公共小节线。
        if (time != entity.nextNoteAt || Math.floorMod(time, barTicks) != entity.melody.ticksIntoBar() % barTicks) {
            entity.melody.advanceToBarStart();
            entity.nextNoteAt = time + Math.floorMod(-time, barTicks);
            if (time < entity.nextNoteAt) {
                entity.setPlaying(server, false);
                server.blockEntityChanged(pos);
                return;
            }
        }
        Experiment056Melody.Note note = entity.melody.next();
        entity.nextNoteAt += note.ticks();
        boolean playing = note.midi() != Experiment056Melody.REST;
        entity.setPlaying(server, playing);
        if (playing) {
            entity.sendSound(server, note);
        }
        server.blockEntityChanged(pos);
    }

    /** 发音前读取底座，在小节边界或恢复演奏时重新判定风格。 */
    private boolean refreshSoundSource(ServerLevel level, boolean refreshStyle) {
        BlockPos supportPos = worldPosition.below();
        BlockState support = level.getBlockState(supportPos);
        boolean customHead = support.instrument() == NoteBlockInstrument.CUSTOM_HEAD;
        StyleProfile resolved = refreshStyle ? StyleTable.resolve(level, worldPosition) : melody.style();
        boolean styleChanged = resolved != melody.style();
        if (support != previousSupport || customHead || styleChanged) {
            boolean caveFloor = resolved == StyleTable.UNDERGROUND
                    && (support.is(BlockTags.BASE_STONE_OVERWORLD)
                            || support.is(BlockTags.BASE_STONE_NETHER)
                            || support.is(Blocks.END_STONE));
            tier = caveFloor
                    ? InstrumentTier.DEFAULT
                    : InstrumentTier.of(support, customHead ? level.getBlockEntity(supportPos) : null);
            previousSupport = support;
        }
        melody.setStyle(resolved);
        melody.setTexture(tier.texture().orElse(resolved.defaultTexture()));
        return styleChanged;
    }

    private void realignToBar(ServerLevel level) {
        long time = level.getGameTime();
        int barTicks = melody.barTicks();
        nextNoteAt = time + barTicks - Math.floorMod(time, barTicks);
        level.blockEntityChanged(worldPosition);
    }

    private List<OpeningPhrase> nearbyOpenings(ServerLevel level) {
        List<OpeningPhrase> openings = new ArrayList<>();
        int minChunkX = SectionPos.blockToSectionCoord(worldPosition.getX() - OPENING_RADIUS);
        int maxChunkX = SectionPos.blockToSectionCoord(worldPosition.getX() + OPENING_RADIUS);
        int minChunkZ = SectionPos.blockToSectionCoord(worldPosition.getZ() - OPENING_RADIUS);
        int maxChunkZ = SectionPos.blockToSectionCoord(worldPosition.getZ() + OPENING_RADIUS);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity candidate : chunk.getBlockEntities().values()) {
                    if (candidate != this
                            && candidate instanceof Experiment056BlockEntity other
                            && other.initialized
                            && other.nextNoteAt <= nextNoteAt
                            && nextNoteAt - other.nextNoteAt <= melody.barTicks()
                            && other.melody.style() == melody.style()
                            && !other.isRemoved()
                            && other.getBlockState().getValue(Experiment056Block.ENABLED)
                            && other.worldPosition.distSqr(worldPosition) < OPENING_RADIUS * OPENING_RADIUS) {
                        if (other.pendingOpening != null && other.nextNoteAt == nextNoteAt) {
                            openings.add(other.pendingOpening);
                        } else {
                            // 在副本上读出邻机即将播放的段落，避免后来放置的方块与其重合。
                            var preview = new Experiment056Melody();
                            preview.load(other.melody.save());
                            long onset = other.nextNoteAt;
                            while (onset < nextNoteAt) {
                                onset += preview.next().ticks();
                            }
                            if (onset == nextNoteAt) {
                                boolean rhythmic = other.tier.unpitched()
                                        || other.tier
                                                        .texture()
                                                        .orElse(preview.style().defaultTexture())
                                                == Texture.PERCUSSION;
                                openings.add(OpeningPhrase.read(preview, other.tier::playbackMidi, rhythmic));
                            }
                        }
                    }
                }
            }
        }
        return openings;
    }

    public void updatePower(ServerLevel level) {
        boolean hasPower = level.hasNeighborSignal(worldPosition);
        powerChecked = true;
        if (initialized && powered == hasPower) {
            return;
        }
        initialized = true;
        powered = hasPower;
        if (powered) {
            poweredMelodySeed = poweredSeed(level);
        }
        restart(level);
    }

    public void onToggle(ServerLevel level, boolean enabled) {
        if (enabled) {
            // 若信号状态已经同步，则从当前模式的乐句开头重新播放。
            if (initialized && powered == level.hasNeighborSignal(worldPosition)) {
                restart(level);
            } else {
                updatePower(level);
            }
        } else {
            setPlaying(level, false);
            pendingOpening = null;
        }
    }

    private void restart(ServerLevel level) {
        setPlaying(level, false);
        refreshSoundSource(level, true);
        restorePublicBar = false;
        pendingOpening = null;
        realignToBar(level);
        long seed = powered ? poweredMelodySeed : level.random.nextLong();
        if (!getBlockState().getValue(Experiment056Block.ENABLED)) {
            melody.reset(seed);
            return;
        }

        List<OpeningPhrase> neighbors = powered ? List.of() : nearbyOpenings(level);
        Texture texture = tier.texture().orElse(melody.style().defaultTexture());
        boolean rhythmic = texture == Texture.PERCUSSION || tier.unpitched();
        long selected = seed;
        int best = Integer.MAX_VALUE;
        RandomSource candidates = new XoroshiroRandomSource(seed);
        for (int attempt = 0; attempt < OPENING_ATTEMPTS; attempt++) {
            melody.reset(seed);
            OpeningPhrase opening = OpeningPhrase.read(melody, tier::playbackMidi, rhythmic);
            int cost = 0;
            for (OpeningPhrase neighbor : neighbors) {
                cost += opening.similarityCost(neighbor);
                if (cost >= best) {
                    break;
                }
            }
            if (cost < best) {
                best = cost;
                pendingOpening = opening;
                selected = seed;
            }
            if (best == 0) {
                break;
            }
            seed = candidates.nextLong();
        }
        melody.reset(selected);
    }

    private long poweredSeed(ServerLevel level) {
        return Experiment056Melody.redstoneSeed(
                level.getSeed(), level.dimension().location(), biomeId(level));
    }

    private ResourceLocation biomeId(ServerLevel level) {
        var biome = level.getBiome(worldPosition);
        return biome.unwrapKey()
                .map(key -> key.location())
                .orElseGet(() ->
                        level.registryAccess().registryOrThrow(Registries.BIOME).getKey(biome.value()));
    }

    private void sendSound(ServerLevel level, Experiment056Melody.Note note) {
        Experiment056NotePayload payload = null;
        for (var player : level.players()) {
            if (worldPosition.distToCenterSqr(player.position()) >= HEARING_RADIUS * HEARING_RADIUS) {
                continue;
            }
            if (payload == null) {
                payload = new Experiment056NotePayload(
                        worldPosition,
                        note.ticks(),
                        tier.soundForNote(note.midi()),
                        tier.pitch(note.midi()),
                        NOTE_VOLUME * note.intensity());
            }
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    public int advanceSoundRevision() {
        return ++soundRevision;
    }

    public int soundRevision() {
        return soundRevision;
    }

    private void setPlaying(ServerLevel level, boolean playing) {
        if (this.playing != playing) {
            this.playing = playing;
            var players = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false);
            if (!players.isEmpty()) {
                var packet = new ClientboundBlockEventPacket(
                        worldPosition, getBlockState().getBlock(), MOTOR_EVENT, playing ? 1 : 0);
                for (var player : players) {
                    player.connection.send(packet);
                }
            }
        }
    }

    @Override
    public boolean triggerEvent(int id, int value) {
        if (id != MOTOR_EVENT) {
            return super.triggerEvent(id, value);
        }
        if (level != null && level.isClientSide) {
            playing = value != 0;
            if (!playing) {
                advanceSoundRevision();
            }
        }
        return true;
    }

    public boolean isPlaying() {
        return playing;
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, Experiment056BlockEntity entity) {
        if (state.getValue(Experiment056Block.ENABLED) && entity.playing) {
            entity.motorQuarterTurn = (entity.motorQuarterTurn + 1) & 3;
        }
    }

    public int motorQuarterTurn() {
        return motorQuarterTurn;
    }

    /** 当前风格的小节长度，供调试与测试使用。 */
    public int barTicks() {
        return melody.barTicks();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Playing", playing);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        playing = tag.getBoolean("Playing");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (initialized) {
            tag.putBoolean("Powered", powered);
            if (powered) {
                tag.putLong("PoweredMelodySeed", poweredMelodySeed);
            }
            tag.putLong("NextNoteAt", nextNoteAt);
            tag.put("Melody", melody.save());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        initialized = tag.contains("Melody");
        pendingOpening = null;
        restorePublicBar = initialized && tag.contains("BarOrigin");
        if (initialized) {
            powered = tag.getBoolean("Powered");
            poweredMelodySeed = tag.getLong("PoweredMelodySeed");
            nextNoteAt = tag.getLong("NextNoteAt");
            melody.load(tag.getCompound("Melody"));
        }
    }
}
