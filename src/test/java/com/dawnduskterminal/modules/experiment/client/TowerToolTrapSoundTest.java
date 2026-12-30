package com.dawnduskterminal.modules.experiment.client;

import com.google.gson.JsonParser;
import net.minecraft.client.sounds.JOrbisAudioStream;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** 使用原版解码器和客户端实际使用的音量包络，检查陷阱音效的素材与启停。 */
public final class TowerToolTrapSoundTest {
    private TowerToolTrapSoundTest() {}

    public static void main(String[] args) throws IOException {
        try (var reader = new InputStreamReader(resource("dawnduskterminal/sounds.json"), StandardCharsets.UTF_8)) {
            var sounds = JsonParser.parseReader(reader).getAsJsonObject();
            var sword = sounds.getAsJsonObject("trap_on_3").getAsJsonArray("sounds");
            var loop = sounds.getAsJsonObject("tower_tool_trap_loop").getAsJsonArray("sounds");
            check(
                    sword.size() == 1 && sword.get(0).getAsString().equals("twilightforest:mob/ur_ghast/trap_on3"),
                    "高塔剑应固定使用 trap_on3。");
            check(
                    loop.size() == 1 && loop.get(0).getAsString().equals("twilightforest:mob/ur_ghast/trap_on2"),
                    "工具应循环播放持续通电的片段。");
        }
        for (String sample : new String[] {"trap_on3", "trap_warmup", "trap_on2", "trap_spin_down"}) {
            try (var in = resource("twilightforest/sounds/mob/ur_ghast/" + sample + ".ogg");
                    var stream = new JOrbisAudioStream(in)) {
                var pcm = stream.readAll().order(ByteOrder.nativeOrder()).asShortBuffer();
                int length = pcm.remaining();
                check(length > 0, sample + " 未能解码。");
                double energy = 0;
                for (int i = 0; i < length; i++) {
                    double value = pcm.get(i);
                    energy += value * value;
                }
                check(energy > 0, sample + " 不应为静音。");
                if (sample.equals("trap_on2")) {
                    int seam = Math.abs(pcm.get(0) - pcm.get(length - 1));
                    check(seam < Math.sqrt(energy / length), "循环接缝处的跳变不应超过整段的均方根振幅。");
                }
            }
        }
        checkEnvelope();
    }

    private static void checkEnvelope() {
        var sound = new TowerToolTrapSound.Envelope();
        for (int tick = 1; tick <= 80; tick++) {
            if (tick % 4 == 1) sound.pulse();
            check(!sound.tick() && !sound.finished(), "持续操作不应触发停转。");
            check(close(sound.loopVolume(), Math.min(tick, 6) * 0.025F), "循环音应在六刻内淡入，续播时不得重新起音。");
        }
        // 末次续播后还剩三刻，随后在淡出中途恢复操作。
        for (int tick = 1; tick <= 6; tick++) {
            check(sound.tick() == (tick == 4), "中断期间只应启动一次停转音。");
        }
        check(close(sound.loopVolume(), 0.075F) && close(sound.tailVolume(), 0.075F), "两段音效应交叉淡化。");
        sound.pulse();
        for (int tick = 1; tick <= 7; tick++) {
            check(!sound.tick(), "恢复操作后不得重复播放停转音。");
            check(close(sound.loopVolume(), Math.min(3 + tick, 6) * 0.025F), "应从当前音量恢复，避免突变。");
        }
        for (int tick = 1; tick <= 17; tick++) {
            check(sound.tick() == (tick == 1), "操作结束时只应播放一次停转音。");
            check(close(sound.loopVolume(), Math.max(0, 6 - tick) * 0.025F), "循环音应在六刻内淡出。");
            check(sound.finished() == (tick == 17), "停转音播毕后应及时释放声源。");
        }
    }

    private static InputStream resource(String path) throws IOException {
        var in = TowerToolTrapSoundTest.class.getResourceAsStream("/assets/" + path);
        if (in == null) throw new IOException("未找到陷阱音效资源 " + path + "。");
        return in;
    }

    private static boolean close(float a, float b) {
        return Math.abs(a - b) < 0.00001F;
    }

    private static void check(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}
