"""README görselleri: bir sahnenin beş aşaması ve dört mevsimin sahneleri (saydam zemin, yuvarlak köşe)."""
from pathlib import Path
from PIL import Image, ImageDraw
ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "androidApp/src/main/res/drawable-nodpi"
OUT = ROOT / "docs/readme"
SIZE, GAP, RADIUS = 300, 20, 44

def kare(sahne: str, asama: int) -> Image.Image:
    im = Image.open(SRC / f"sahne_{sahne}_{asama}.webp").convert("RGBA").resize((SIZE * 2, SIZE * 2), Image.LANCZOS)
    maske = Image.new("L", im.size, 0)
    ImageDraw.Draw(maske).rounded_rectangle((0, 0, SIZE * 2 - 1, SIZE * 2 - 1), RADIUS * 2, fill=255)
    im.putalpha(maske)
    return im.resize((SIZE, SIZE), Image.LANCZOS)

def izgara(satirlar, ad):
    w = max(map(len, satirlar))
    tuval = Image.new("RGBA", (w * SIZE + (w - 1) * GAP, len(satirlar) * SIZE + (len(satirlar) - 1) * GAP))
    for y, satir in enumerate(satirlar):
        for x, (sahne, asama) in enumerate(satir):
            tuval.paste(kare(sahne, asama), (x * (SIZE + GAP), y * (SIZE + GAP)))
    OUT.mkdir(parents=True, exist_ok=True)
    tuval.save(OUT / ad, quality=88, method=6)

if __name__ == "__main__":
    izgara([[(s, a) for a in range(1, 6)] for s in ("s_il_02", "s_yz_03", "s_sb_03", "s_ks_01")], "asamalar.webp")
