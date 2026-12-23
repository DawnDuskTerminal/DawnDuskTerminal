/*
 * Copyright (c) 2020.
 * Author: Bernie G. (Gecko)
 */

package com.dawnduskterminal.geckolib3.util.json;

import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType;
import com.dawnduskterminal.geckolib3.core.keyframe.BoneAnimation;
import com.dawnduskterminal.geckolib3.core.keyframe.bone.BoneKeyFrame;
import com.dawnduskterminal.geckolib3.core.keyframe.bone.BoneKeyFrameProcessor;
import com.dawnduskterminal.geckolib3.core.keyframe.bone.RawBoneKeyFrame;
import com.dawnduskterminal.geckolib3.core.keyframe.event.EventKeyFrame;
import com.dawnduskterminal.geckolib3.core.molang.MolangParser;
import com.dawnduskterminal.geckolib3.core.molang.context.IContext;
import com.dawnduskterminal.geckolib3.core.molang.value.IValue;
import com.dawnduskterminal.geckolib3.util.AnimationUtils;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Lists;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import net.minecraft.server.ChainedJsonException;

import java.util.*;

@SuppressWarnings({"unchecked", "rawtypes"})
public class JsonAnimationUtils {
    public static Set<Map.Entry<String, JsonElement>> getAnimations(JsonObject json) {
        if (json.has("animations")) {
            return json.getAsJsonObject("animations").entrySet();
        }
        return ImmutableSet.of();
    }

    public static List<Map.Entry<String, JsonElement>> getBones(JsonObject json) {
        JsonObject bones = json.getAsJsonObject("bones");
        return bones == null ? List.of() : new ArrayList<>(bones.entrySet());
    }

    public static List<Map.Entry<String, JsonElement>> getCustomInstructionKeyFrames(JsonObject json) {
        JsonObject customInstructions = json.getAsJsonObject("timeline");
        return customInstructions == null ? List.of() : new ArrayList<>(customInstructions.entrySet());
    }

    private static JsonElement getObjectByKey(Set<Map.Entry<String, JsonElement>> json, String key)
            throws ChainedJsonException {
        for (Map.Entry<String, JsonElement> entry : json) {
            if (entry.getKey().equals(key)) {
                return entry.getValue();
            }
        }
        throw new ChainedJsonException("Could not find key: " + key);
    }

    public static Map.Entry<String, JsonElement> getAnimation(JsonObject animationFile, String animationName)
            throws ChainedJsonException {
        return new AbstractMap.SimpleEntry(animationName, getObjectByKey(getAnimations(animationFile), animationName));
    }

    public static Animation deserializeJsonToAnimation(Map.Entry<String, JsonElement> element, MolangParser parser)
            throws ClassCastException, IllegalStateException {
        JsonObject animationJsonObject = element.getValue().getAsJsonObject();

        // 设置有关动画的一些 metadata
        var animationName = element.getKey();
        JsonElement animationLength = animationJsonObject.get("animation_length");
        var animationLengthTicks = animationLength == null ? -1
                : AnimationUtils.convertSecondsToTicks(animationLength.getAsDouble());

        var loop = ILoopType.fromJson(animationJsonObject.get("loop"));
        var boneAnimations = new ReferenceArrayList<BoneAnimation>();
        var customInstructionKeyframes = new ReferenceArrayList<EventKeyFrame<IValue[]>>();

        // 处理自定义指令关键帧
        for (Map.Entry<String, JsonElement> keyFrame : getCustomInstructionKeyFrames(animationJsonObject)) {
            double startTick = Double.parseDouble(keyFrame.getKey()) * 20;
            JsonElement value = keyFrame.getValue();
            if (value.isJsonArray()) {
                JsonArray array = value.getAsJsonArray();
                IValue[] values = new IValue[array.size()];
                for (int i = 0; i < array.size(); i++) {
                    String parserText = array.get(i).getAsString();
                    values[i] = parser.parseExpression(parserText);
                }
                customInstructionKeyframes.add(new EventKeyFrame<>(startTick, values));
            } else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                IValue[] values = new IValue[]{parser.parseExpression(value.getAsString())};
                customInstructionKeyframes.add(new EventKeyFrame<>(startTick, values));
            }
        }

        // 此动画中使用的所有骨骼的列表
        for (Map.Entry<String, JsonElement> bone : getBones(animationJsonObject)) {

            List<RawBoneKeyFrame> rotationKeyFrames = Lists.newArrayList();
            List<RawBoneKeyFrame> positionKeyFrames = Lists.newArrayList();
            List<RawBoneKeyFrame> scaleKeyFrames = Lists.newArrayList();
            JsonObject boneJsonObj = bone.getValue().getAsJsonObject();

            JsonKeyFrameUtils.getKeyFrames(scaleKeyFrames, boneJsonObj.get("scale"), parser);
            JsonKeyFrameUtils.getKeyFrames(positionKeyFrames, boneJsonObj.get("position"), parser);
            JsonKeyFrameUtils.getKeyFrames(rotationKeyFrames, boneJsonObj.get("rotation"), parser);


            boneAnimations.add(new BoneAnimation(bone.getKey(),
                    BoneKeyFrameProcessor.process(rotationKeyFrames, true),
                    BoneKeyFrameProcessor.process(positionKeyFrames, false),
                    BoneKeyFrameProcessor.process(scaleKeyFrames, false)));
        }
        if (animationLengthTicks == -1) {
            animationLengthTicks = calculateLength(boneAnimations);
        }
        addSoundEffects(animationJsonObject.get("sound_effects"), animationLengthTicks, customInstructionKeyframes);
        // 稳定排序使同一时刻的时间轴指令先于声音，保留各自的声明顺序。
        customInstructionKeyframes.sort(Comparator.comparingDouble(EventKeyFrame::getStartTick));
        return new Animation(animationName, animationLengthTicks, loop, boneAnimations, customInstructionKeyframes);
    }

    private static void addSoundEffects(JsonElement effects, double length, List<EventKeyFrame<IValue[]>> frames) {
        if (effects == null || !effects.isJsonObject() || !Double.isFinite(length)) return;
        for (var entry : effects.getAsJsonObject().entrySet()) {
            double tick;
            try {
                tick = Double.parseDouble(entry.getKey()) * 20;
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (!Double.isFinite(tick) || tick < 0 || tick > length) continue;
            JsonElement value = entry.getValue();
            if (value.isJsonArray()) {
                for (JsonElement item : value.getAsJsonArray()) addSound(tick, item, frames);
            } else {
                addSound(tick, value, frames);
            }
        }
    }

    private static void addSound(double tick, JsonElement item, List<EventKeyFrame<IValue[]>> frames) {
        if (!item.isJsonObject()) return;
        JsonElement effect = item.getAsJsonObject().get("effect");
        if (effect == null || !effect.isJsonPrimitive() || !effect.getAsJsonPrimitive().isString()) return;
        String name = effect.getAsString();
        if (name.isBlank()) return;
        frames.add(new EventKeyFrame<>(Math.max(0, tick), new IValue[]{new SoundEffect(name)}, false));
    }

    private record SoundEffect(String name) implements IValue {
        @Override
        public Object evalUnsafe(ExpressionEvaluator<?> evaluator) {
            if (evaluator.entity() instanceof IContext<?> context) {
                var frame = context.animationControllerContext();
                if (frame != null) frame.playSound(name, "0", false, 1, 1);
            }
            return null;
        }
    }

    private static double calculateLength(List<BoneAnimation> boneAnimations) {
        double longestLength = 0;
        for (BoneAnimation animation : boneAnimations) {
            double xKeyframeTime = calculateKeyFrameListLength(animation.rotationKeyFrames);
            double yKeyframeTime = calculateKeyFrameListLength(animation.positionKeyFrames);
            double zKeyframeTime = calculateKeyFrameListLength(animation.scaleKeyFrames);
            longestLength = maxAll(longestLength, xKeyframeTime, yKeyframeTime, zKeyframeTime);
        }
        return longestLength == 0 ? Double.MAX_VALUE : longestLength;
    }

    private static double calculateKeyFrameListLength(List<BoneKeyFrame> boneKeyFrames) {
        if (boneKeyFrames.isEmpty()) {
            return 0;
        }
        BoneKeyFrame last = boneKeyFrames.get(boneKeyFrames.size() - 1);
        return last.getStartTick() + last.getTotalTick();
    }

    public static double maxAll(double... values) {
        double max = 0;
        for (double value : values) {
            max = Math.max(value, max);
        }
        return max;
    }
}
