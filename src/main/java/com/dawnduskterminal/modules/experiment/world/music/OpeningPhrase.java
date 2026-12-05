package com.dawnduskterminal.modules.experiment.world.music;

import com.dawnduskterminal.modules.experiment.world.Experiment056Melody;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** 取实际发出的起音序列，比较同一小节线上的开场。 */
public record OpeningPhrase(List<Integer> onsets, List<Integer> contour) {
    private static final int CONTOUR_NOTES = 8;

    /** 读取两小节。固定音高音源只比较节奏。 */
    public static OpeningPhrase read(Experiment056Melody melody, IntUnaryOperator playbackMidi, boolean rhythmic) {
        List<Integer> onsets = new ArrayList<>();
        List<Integer> contour = new ArrayList<>(CONTOUR_NOTES);
        int firstMidi = 0;
        int end = melody.barTicks() * 2;
        for (int elapsed = 0; elapsed < end; ) {
            var note = melody.next();
            if (note.midi() != Experiment056Melody.REST) {
                onsets.add(elapsed);
                if (!rhythmic && contour.size() < CONTOUR_NOTES) {
                    int midi = playbackMidi.applyAsInt(note.midi());
                    if (contour.isEmpty()) {
                        firstMidi = midi;
                    }
                    contour.add(midi - firstMidi);
                }
            }
            elapsed += note.ticks();
        }
        return new OpeningPhrase(onsets, contour);
    }

    /** 比较前八音的相对音高，并把相差一刻以内的起音视作同一拍位。 */
    public int similarityCost(OpeningPhrase other) {
        int matched = 0;
        int left = 0;
        int right = 0;
        while (left < onsets.size() && right < other.onsets.size()) {
            int delta = onsets.get(left) - other.onsets.get(right);
            if (delta < -1) {
                left++;
            } else if (delta > 1) {
                right++;
            } else {
                matched++;
                left++;
                right++;
            }
        }
        int common = Math.min(contour.size(), other.contour.size());
        int close = 0;
        for (int i = 0; i < common; i++) {
            if (Math.abs(contour.get(i) - other.contour.get(i)) <= 2) {
                close++;
            }
        }
        boolean similarContour = common > 0 && close * 4 >= 3 * Math.max(contour.size(), other.contour.size());
        boolean similarRhythm = matched * 5 >= (onsets.size() + other.onsets.size()) * 2;
        return (similarContour ? 4 : 0) + (similarRhythm ? 1 : 0);
    }
}
