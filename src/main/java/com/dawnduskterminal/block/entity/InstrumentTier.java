package com.dawnduskterminal.block.entity;

import com.dawnduskterminal.registry.ModSounds;
import com.dawnduskterminal.world.music.Texture;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/**
 * 残响下方方块的音色：决定发声方式（纹理）、音源、是否按固定音高播放。
 * <p>
 * 判据与原版音符盒一致，向下取支撑方块；头骨类原版不可调音，因此固定音高 1.0 并改走节奏型。
 * 自定义头颅从 {@link SkullBlockEntity#getNoteBlockSound()} 取音源，取不到时退回模组自带音色。
 * <p>
 * 残响只是电机：音源只有模组自带的一组样本，风格差异全部由音高、时值与力度表达，
 * 音源本身不随风格换样本，也不做任何加工。
 */
public final class InstrumentTier {
    public static final InstrumentTier DEFAULT = new InstrumentTier(Optional.empty(), Optional.empty(), false);
    private static final float UNPITCHED = 1.0F;
    private static final int LOWEST_TONE_MIDI = 53;
    private static final int OCTAVE = 12;

    private final Optional<Texture> texture;
    private final Optional<Holder<SoundEvent>> sound;
    private final boolean unpitched;

    private InstrumentTier(Optional<Texture> texture, Optional<Holder<SoundEvent>> sound, boolean unpitched) {
        this.texture = texture;
        this.sound = sound;
        this.unpitched = unpitched;
    }

    public static InstrumentTier of(BlockState support, @Nullable BlockEntity supportEntity) {
        if (support.is(Blocks.NOTE_BLOCK)) {
            return new InstrumentTier(
                    Optional.of(Texture.MELODY), Optional.of(NoteBlockInstrument.HARP.getSoundEvent()), false);
        }
        NoteBlockInstrument instrument = support.instrument();
        if (instrument == NoteBlockInstrument.CUSTOM_HEAD) {
            if (supportEntity instanceof SkullBlockEntity skull) {
                ResourceLocation custom = skull.getNoteBlockSound();
                if (custom != null) {
                    return new InstrumentTier(
                            Optional.of(Texture.IMITATE),
                            Optional.of(Holder.direct(SoundEvent.createVariableRangeEvent(custom))),
                            true);
                }
            }
            return DEFAULT;
        }
        Optional<Texture> texture =
                switch (instrument) {
                    case BASEDRUM, SNARE, HAT -> Optional.of(Texture.PERCUSSION);
                    case GUITAR, BANJO, BASS, XYLOPHONE, IRON_XYLOPHONE -> Optional.of(Texture.ARPEGGIO);
                    case BELL, CHIME, PLING -> Optional.of(Texture.SUSTAIN);
                    case FLUTE, DIDGERIDOO, COW_BELL, BIT -> Optional.of(Texture.MELODY);
                    case ZOMBIE, SKELETON, CREEPER, DRAGON, WITHER_SKELETON, PIGLIN -> Optional.of(Texture.IMITATE);
                    default -> Optional.empty();
                };
        boolean unpitched = !instrument.isTunable();
        if (texture.isEmpty()) {
            return DEFAULT;
        }
        return new InstrumentTier(texture, Optional.of(instrument.getSoundEvent()), unpitched);
    }

    /** 发声方式；为空表示交给风格决定。 */
    public Optional<Texture> texture() {
        return texture;
    }

    /** 音源；为空表示使用模组自带音色。 */
    public Optional<Holder<SoundEvent>> sound() {
        return sound;
    }

    public Holder<SoundEvent> soundForNote(int midi) {
        if (sound.isPresent()) {
            return sound.get();
        }
        return ModSounds.EXPERIMENT_056_TONES.get(toneIndex(midi));
    }

    private static int toneIndex(int midi) {
        return Mth.clamp(
                Math.floorDiv(midi - LOWEST_TONE_MIDI + OCTAVE / 2, OCTAVE),
                0,
                ModSounds.EXPERIMENT_056_TONES.size() - 1);
    }

    public boolean unpitched() {
        return unpitched;
    }

    /** 由 MIDI 换算播放音高：原版音符盒的第零键是 F♯3，即 MIDI 54。 */
    public float pitch(int midi) {
        if (unpitched) {
            return UNPITCHED;
        }
        if (sound.isPresent()) {
            return NoteBlock.getPitchFromNote(playbackMidi(midi) - 54);
        }
        int base = LOWEST_TONE_MIDI + OCTAVE * toneIndex(midi);
        return (float) Math.pow(2.0, (midi - base) / (double) OCTAVE);
    }

    /** 将旋律音高映射到客户端实际使用的音域。 */
    public int playbackMidi(int midi) {
        if (unpitched) {
            return 0;
        }
        if (sound.isPresent()) {
            while (midi < 54) {
                midi += OCTAVE;
            }
            while (midi > 78) {
                midi -= OCTAVE;
            }
        }
        return midi;
    }
}
