"""가상 스파링 효과음 6개를 합성해 app/src/main/res/raw/sparring_*.wav 로 쓴다(직접 만든 소리라 저작권 걱정 없음).
실행(저장소 루트): python scripts/sparring-motion/make_sounds.py   — numpy 필요."""
import pathlib
import wave

import numpy as np

SR = 22050
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/res/raw"
rng = np.random.default_rng(7)


def t(sec):
    return np.arange(int(SR * sec)) / SR


def env(n, attack, decay):
    """빠르게 올라가 지수로 사라지는 포락선."""
    x = np.arange(n) / SR
    return np.clip(x / max(attack, 1e-4), 0, 1) * np.exp(-x / decay)


def lowpass(x, cutoff):
    a = np.exp(-2 * np.pi * cutoff / SR)
    y = np.zeros_like(x)
    acc = 0.0
    for i, v in enumerate(x):
        acc = (1 - a) * v + a * acc
        y[i] = acc
    return y


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def sweep(f0, f1, sec):
    x = t(sec)
    f = f0 * (f1 / f0) ** (x / sec)
    return np.sin(2 * np.pi * np.cumsum(f) / SR)


def noise(sec):
    return rng.uniform(-1, 1, int(SR * sec))


def norm(x, peak=0.9):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def save(name, x):
    OUT.mkdir(parents=True, exist_ok=True)
    data = (np.clip(x, -1, 1) * 32767).astype("<i2")
    with wave.open(str(OUT / f"sparring_{name}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data.tobytes())
    print(name, f"{len(x) / SR:.2f}초")


def hurt():  # 둔탁한 "퍽"
    n = int(SR * 0.22)
    body = sweep(120, 50, 0.22) * env(n, 0.003, 0.07)
    thump = lowpass(noise(0.22), 400) * env(n, 0.001, 0.03) * 1.5
    return norm(body + thump)


def whoosh():  # "휙"
    sec = 0.28
    x = highpass(lowpass(noise(sec), 2500), 500)
    shape = np.sin(np.pi * np.clip(t(sec) / sec, 0, 1)) ** 2
    return norm(x * shape, 0.6)


def hit():  # 선명한 "팍"
    n = int(SR * 0.12)
    crack = highpass(noise(0.12), 1500) * env(n, 0.0005, 0.012)
    body = sweep(260, 110, 0.12) * env(n, 0.001, 0.04)
    return norm(crack * 1.2 + body)


def block():  # 가죽 부딪히는 "탁"
    n = int(SR * 0.09)
    click = highpass(lowpass(noise(0.09), 3000), 800) * env(n, 0.0005, 0.01)
    tone = np.sin(2 * np.pi * 420 * t(0.09)) * env(n, 0.001, 0.025)
    return norm(click + tone * 0.6, 0.7)


def tick():  # 작은 "틱"
    return norm(np.sin(2 * np.pi * 2000 * t(0.04)) * env(int(SR * 0.04), 0.001, 0.008), 0.5)


def bell():  # 공 소리 "땡"
    x = t(1.4)
    tone = sum(a * np.sin(2 * np.pi * 880 * r * x) for r, a in [(1, 1), (2.76, 0.5), (5.4, 0.25), (8.93, 0.12)])
    return norm(tone * env(len(x), 0.002, 0.45), 0.8)


if __name__ == "__main__":
    for name, fn in [("hurt", hurt), ("whoosh", whoosh), ("hit", hit), ("block", block), ("tick", tick), ("bell", bell)]:
        save(name, fn())
