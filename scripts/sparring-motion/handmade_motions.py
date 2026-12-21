"""손으로 만든 상대 동작 10개 → app/src/main/assets/sparring/motions/*.json
실행(저장소 루트): python scripts/sparring-motion/handmade_motions.py
좌표: 미터, 원점 = 상대 골반 가운데, y 위, x 화면 오른쪽(상대의 왼쪽), z 나를 향하는 쪽. l/r 은 상대 기준.
2단계에서 Mixamo 에서 뽑은 파일로 같은 이름 그대로 바꿔 끼운다. 모양은 scripts/sparring-motion/preview.html 로 확인."""
import json
import pathlib

JOINTS = ["head", "neck", "lSh", "rSh", "lEl", "rEl", "lGl", "rGl", "lHip", "rHip", "lKn", "rKn", "lAn", "rAn"]
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/sparring/motions"

GUARD = {
    "head": (0.03, 1.60, 0.04), "neck": (0.02, 1.46, 0.00),
    "lSh": (0.19, 1.41, 0.06), "rSh": (-0.19, 1.39, -0.06),
    "lEl": (0.25, 1.17, 0.20), "rEl": (-0.23, 1.14, 0.06),
    "lGl": (0.13, 1.43, 0.33), "rGl": (-0.08, 1.44, 0.20),
    "lHip": (0.12, 0.95, 0.04), "rHip": (-0.12, 0.95, -0.04),
    "lKn": (0.21, 0.52, 0.16), "rKn": (-0.21, 0.50, -0.10),
    "lAn": (0.24, 0.07, 0.24), "rAn": (-0.27, 0.06, -0.22),
}


def p(base, **changes):
    d = dict(base)
    d.update(changes)
    return d


def lower(base, dy):
    """발목은 그대로 두고 몸 전체를 dy 만큼 올리거나 내린다(무릎 굽힘·숨쉬기)."""
    return {k: (v[0], v[1] + (0 if k in ("lAn", "rAn") else dy), v[2]) for k, v in base.items()}


TELL_JAB = p(GUARD, head=(0.04, 1.59, 0.03), lSh=(0.20, 1.40, 0.04), lEl=(0.29, 1.18, 0.15), lGl=(0.18, 1.37, 0.27))
JAB = p(GUARD, head=(0.00, 1.58, 0.08), neck=(0.01, 1.46, 0.05), lSh=(0.16, 1.42, 0.16), lEl=(0.10, 1.45, 0.54),
        lGl=(0.03, 1.48, 0.94), rGl=(-0.06, 1.45, 0.24))
JAB_BACK = p(GUARD, lSh=(0.18, 1.41, 0.10), lEl=(0.18, 1.30, 0.35), lGl=(0.10, 1.45, 0.45),
             rSh=(-0.21, 1.38, -0.10), rGl=(-0.12, 1.40, 0.14))
TELL_CROSS = p(GUARD, rSh=(-0.21, 1.38, -0.10), rEl=(-0.26, 1.12, 0.02), rGl=(-0.12, 1.40, 0.14), rHip=(-0.13, 0.95, -0.07))
CROSS = p(GUARD, head=(0.06, 1.58, 0.06), neck=(0.04, 1.46, 0.04), lSh=(0.21, 1.41, -0.02), rSh=(-0.14, 1.42, 0.16),
          rEl=(-0.08, 1.45, 0.55), rGl=(0.00, 1.48, 0.95), lGl=(0.10, 1.46, 0.26),
          lHip=(0.13, 0.95, -0.02), rHip=(-0.11, 0.95, 0.03))
TELL_HOOK = p(GUARD, head=(0.05, 1.59, 0.02), lSh=(0.20, 1.40, 0.00), lEl=(0.33, 1.30, 0.10), lGl=(0.30, 1.42, 0.22))
HOOK = p(GUARD, head=(-0.02, 1.58, 0.06), lSh=(0.15, 1.42, 0.15), lEl=(0.22, 1.46, 0.45), lGl=(-0.06, 1.50, 0.58),
         rGl=(-0.07, 1.45, 0.22))
TELL_UPPER = p(lower(GUARD, -0.04), rSh=(-0.20, 1.33, -0.04), rEl=(-0.22, 1.02, 0.10), rGl=(-0.12, 1.10, 0.16))
UPPER = p(GUARD, head=(0.04, 1.61, 0.05), rSh=(-0.15, 1.42, 0.12), rEl=(-0.12, 1.25, 0.45), rGl=(-0.02, 1.52, 0.62))
GUARD_DOWN = p(GUARD, head=(0.03, 1.61, 0.02), lEl=(0.27, 1.05, 0.12), rEl=(-0.25, 1.03, 0.02),
               lGl=(0.20, 1.12, 0.26), rGl=(-0.16, 1.10, 0.18))
FEINT_POP = p(TELL_JAB, lSh=(0.19, 1.41, 0.10), lEl=(0.20, 1.30, 0.30), lGl=(0.12, 1.42, 0.45))
HIT = p(GUARD, head=(0.10, 1.61, -0.10), neck=(0.05, 1.47, -0.04), lSh=(0.21, 1.42, 0.00), rSh=(-0.16, 1.40, -0.10),
        lEl=(0.33, 1.16, 0.10), lGl=(0.34, 1.30, 0.22), rEl=(-0.27, 1.12, 0.00), rGl=(-0.22, 1.30, 0.12))
BLOCK = p(GUARD, head=(0.03, 1.57, 0.02), lEl=(0.18, 1.25, 0.22), rEl=(-0.18, 1.24, 0.18),
          lGl=(0.07, 1.52, 0.28), rGl=(-0.07, 1.52, 0.26))


def clip(clip_id, keys, hits=(), open_=None):
    data = {
        "id": clip_id,
        "joints": JOINTS,
        "keys": [{"t": t, "pose": [[round(c, 3) for c in pose[j]] for j in JOINTS]} for t, pose in keys],
        "marks": {"hits": [{"tell": a, "impact": b, "hand": h} for a, b, h in hits], "end": keys[-1][0]},
    }
    if open_ is not None:
        data["marks"]["open"] = open_
    return data


CLIPS = [
    clip("guard", [(0, GUARD), (600, lower(GUARD, -0.012)), (1200, GUARD)]),
    clip("jab", [(0, GUARD), (300, TELL_JAB), (520, JAB), (850, GUARD)], hits=[(0, 520, "l")]),
    clip("cross", [(0, GUARD), (300, TELL_CROSS), (520, CROSS), (880, GUARD)], hits=[(0, 520, "r")]),
    clip("lead_hook", [(0, GUARD), (300, TELL_HOOK), (540, HOOK), (900, GUARD)], hits=[(0, 540, "l")]),
    clip("uppercut", [(0, GUARD), (300, TELL_UPPER), (540, UPPER), (900, GUARD)], hits=[(0, 540, "r")]),
    clip("onetwo", [(0, GUARD), (300, TELL_JAB), (520, JAB), (600, JAB_BACK), (820, CROSS), (1150, GUARD)],
         hits=[(0, 520, "l"), (600, 820, "r")]),
    clip("guard_drop", [(0, GUARD), (250, GUARD_DOWN), (950, GUARD_DOWN), (1200, GUARD)], open_=250),
    clip("jab_feint", [(0, GUARD), (300, TELL_JAB), (420, FEINT_POP), (700, GUARD)], hits=[(0, 520, "l")]),
    clip("hit_react", [(0, GUARD), (90, HIT), (450, GUARD)]),
    clip("block", [(0, GUARD), (80, BLOCK), (300, BLOCK), (500, GUARD)]),
]


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for c in CLIPS:
        (OUT / f"{c['id']}.json").write_text(json.dumps(c, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"{len(CLIPS)}개 → {OUT}")


if __name__ == "__main__":
    main()
