"""重建 056 的四个单声道电机音。依赖 numpy 与 soundfile。"""
from pathlib import Path

import numpy as np
import soundfile as sf


# 参考录音中 F3、F4、F5 的起点分别为 56.055、55.800、56.550 秒。
# 依次取左声道、右声道与左右差分，起音窗口为 0–40 毫秒，持续段为 80–190 毫秒。
# 每行按窗口内测得的最强分音归一化。
# 自左至右为基频至第十二次谐波的幅度。
ATTACK = (
    (.641, .049, .108, .547, .055, .053, .024, .716, .141, .096, .084, 1.0),
    (.586, .508, .122, 1.0, .321, .373, .099, .063, .006, .025, .001, .012),
    (.154, 1.0, .575, .083, .005, .008, .004, .000, .000, .000, .000, .000),
)
SUSTAIN = (
    (1.0, .008, .239, .524, .065, .081, .049, .689, .224, .036, .110, .897),
    (.400, .568, .232, 1.0, .386, .422, .091, .052, .004, .028, .004, .017),
    (.063, 1.0, .586, .072, .003, .008, .003, .000, .000, .000, .000, .000),
)


def common_spectrum(records):
    amplitudes = np.mean(records, axis=0)
    # 保留电机高次谐波的比例，同时让基频在每个音区都清晰可辨。
    amplitudes[0] = max(amplitudes[0], 1.6 * max(amplitudes[1:]))
    return amplitudes / amplitudes[0]


def generate(directory):
    rate = 48000
    t = np.arange(round(3.6 * rate)) / rate
    attack = common_spectrum(ATTACK)
    sustain = common_spectrum(SUSTAIN)
    onset = np.exp(-t / .025)
    edge = np.minimum(1, t / .008) * np.clip((3.6 - t) / .040, 0, 1)
    for midi, name in zip((53, 65, 77, 89), ("tone_low", "tone", "tone_high", "tone_upper")):
        frequency = 440 * 2 ** ((midi - 69) / 12)
        wave = np.zeros_like(t)
        for harmonic, (start, held) in enumerate(zip(attack, sustain), 1):
            amplitude = held + (start - held) * onset
            wave += amplitude * np.sin(2 * np.pi * harmonic * frequency * t)
        wave *= edge * (.175 / np.sqrt(np.mean(wave[rate:2 * rate] ** 2)))
        if np.max(np.abs(wave)) >= 1:
            raise ValueError("合成波形超出编码幅度范围")
        sf.write(str(directory / (name + ".ogg")), wave, rate, subtype="VORBIS")


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[2]
    generate(root / "src/main/resources/assets/dawnduskterminal/sounds/experiment_056")
