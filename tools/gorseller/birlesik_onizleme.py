"""Sahne ve seri widget'ının önizleme görseli (G-230).

Widget seçicide sahne widget'ından ayırt edilsin diye kare önizleme ikiye bölünür: solda sahnenin ortası (S-IL-01,
1. aşama: kılınmamış vakit), sağda krem kartta seri (fidan, örnek sayı, bugünün 5 noktası; o anki vaktin noktası
büyük). Kare: sahne widget'ı gibi 2×1 hücrede açılsın (Samsung önizleme oranını esas alır, bkz. genis_onizleme.py).

Yalnızca görünüm ya da renkler değişince çalıştırılır; çıktısı commit edilir.

    python tools/gorseller/birlesik_onizleme.py
"""

from PIL import Image, ImageDraw, ImageFont

from genis_onizleme import CREAM, FONTS, LEAF, ROOT, SECONDARY, TEXT, fidan_polygon, px

SCENE = ROOT / "assets-src" / "Namazim" / "sahneler" / "ilkbahar" / "S-IL-01" / "hazir_asama1.webp"
OUT = ROOT / "androidApp" / "src" / "main" / "res" / "drawable-nodpi" / "widget_birlesik_onizleme.webp"

SIDE_DP = 108
RADIUS_DP = 16
SAMPLE_STREAK = "12"
SAMPLE_DOTS = [True, True, False, False, False]
HIGHLIGHT = 1  # öğle: kılınan vakit


def main() -> None:
    side, r = px(SIDE_DP), px(RADIUS_DP)
    half = side // 2
    canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    # Sol yarı: sahnenin ortası (fidan görünsün), sağ yarı krem kart; dış köşeler yuvarlak.
    scene = Image.open(SCENE).convert("RGBA").resize((side, side), Image.LANCZOS)
    body = Image.new("RGBA", (side, side), CREAM)
    body.paste(scene.crop((side // 4, 0, side // 4 + half, side)), (0, 0))
    mask = Image.new("L", (side, side), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, side - 1, side - 1), radius=r, fill=255)
    canvas.paste(body, (0, 0), mask)

    draw = ImageDraw.Draw(canvas)
    cx = half + half / 2
    icon = px(22)
    top = side / 2 - px(30)
    draw.polygon(fidan_polygon(cx - icon / 2, top, icon), fill=LEAF)
    font = ImageFont.truetype(str(next(p for p in FONTS if p.exists())), px(24))
    draw.text((cx, top + icon + px(14)), SAMPLE_STREAK, font=font, fill=TEXT, anchor="mm")

    dot, big, gap = px(5), px(7), px(3)
    y = top + icon + px(30)
    widths = [big if i == HIGHLIGHT else dot for i in range(5)]
    x = cx - (sum(widths) + 4 * gap) / 2
    for i, filled in enumerate(SAMPLE_DOTS):
        d = widths[i]
        box = (x, y + (big - d) / 2, x + d, y + (big + d) / 2)
        if filled:
            draw.ellipse(box, fill=LEAF)
        else:
            draw.ellipse(box, outline=SECONDARY, width=max(1, px(1)))
        x += d + gap

    canvas.save(OUT, "WEBP", quality=90, method=6)
    print(f"{OUT.relative_to(ROOT)}: {side}×{side} px, {OUT.stat().st_size} bayt")


if __name__ == "__main__":
    main()
