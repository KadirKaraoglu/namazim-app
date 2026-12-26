"""Geniş widget önizleme görseli (G-219).

Samsung, widget eklenirken hücre sayısını (targetCell) değil önizleme görselinin oranını esas alıyor; kare önizlemeyle
geniş widget 4×2 / 3×2 açılıyordu. Bu betik geniş widget'ın yatay önizlemesini üretir: yeşil zemin üstünde kare
sahne (S-IL-01, 5. aşama) ve krem kartta fidan + örnek seri sayısı + bugünün 5 noktası; yeşil, iki parçanın
etrafından ve aralarından eşit kalınlıkta geçer (WideWidget.kt ile aynı). Oran, 5×5 ızgarada 4×1 hücrenin oranıdır
(≈ 248 × 108 dp).

Yalnızca görünüm ya da renkler değişince çalıştırılır; çıktısı commit edilir.

    python tools/gorseller/genis_onizleme.py
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
SCENE = ROOT / "assets-src" / "Namazim" / "sahneler" / "ilkbahar" / "S-IL-01" / "hazir_asama5.webp"
OUT = ROOT / "androidApp" / "src" / "main" / "res" / "drawable-nodpi" / "widget_genis_onizleme.webp"

SCALE = 3  # px / dp
WIDTH_DP, HEIGHT_DP = 248, 108
RADIUS_DP = 16
FRAME_DP = 2
INNER_RADIUS_DP = 14
# values/colors.xml ile aynı.
CREAM = (0xF7, 0xF1, 0xE3, 255)
LEAF = (0x2F, 0x6B, 0x3A, 255)
LEAF_LIGHT = (0x7B, 0xA8, 0x84, 255)  # çerçeve
SECONDARY = (0x6F, 0x65, 0x56, 255)
TEXT = (0x3B, 0x34, 0x2C, 255)  # StreakWidget TEXT_COLOR
SAMPLE_STREAK = "12"
SAMPLE_DOTS = [True, True, True, False, False]
# Windows'ta kalın sistem yazı tipi; bulunamazsa ilk bulunan.
FONTS = [Path("C:/Windows/Fonts/segoeuib.ttf"), Path("C:/Windows/Fonts/arialbd.ttf"),
         Path("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf")]

# ic_fidan.xml yolu (24 × 24 görüş alanı): gövde ve iki yaprak.
FIDAN = [
    ("M", (11.25, 21)), ("L", (11.25, 12.6)),
    ("C", (9.2, 12.6), (5, 11.4), (4.5, 5.5)),
    ("C", (9.6, 5.6), (11.6, 8.5), (12, 11.2)),
    ("C", (12.5, 7.6), (15, 4.6), (19.8, 4.5)),
    ("C", (19.6, 10.4), (15.4, 12.4), (12.75, 12.6)),
    ("L", (12.75, 21)),
]


def px(dp: float) -> int:
    return round(dp * SCALE)


def fidan_polygon(x0: float, y0: float, size: float) -> list[tuple[float, float]]:
    """Vektör yolunu (kübik Bézier) çokgene çevirir; size: simgenin px kenarı."""
    k = size / 24
    points, cur = [], (0.0, 0.0)
    for cmd, *ps in FIDAN:
        if cmd in "ML":
            cur = ps[0]
            points.append(cur)
        else:
            p1, p2, p3 = ps
            for i in range(1, 25):
                t = i / 24
                u = 1 - t
                points.append(tuple(u**3 * a + 3 * u * u * t * b + 3 * u * t * t * c + t**3 * d
                                    for a, b, c, d in zip(cur, p1, p2, p3)))
            cur = p3
    return [(x0 + x * k, y0 + y * k) for x, y in points]


def main() -> None:
    w, h, r = px(WIDTH_DP), px(HEIGHT_DP), px(RADIUS_DP)
    canvas = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(canvas)
    f, ir = px(FRAME_DP), px(INNER_RADIUS_DP)
    draw.rounded_rectangle((0, 0, w - 1, h - 1), radius=r, fill=LEAF_LIGHT)

    # Sahne: çerçevenin içinde kare, kenar = iç yükseklik, köşeleri yuvarlak.
    side = h - 2 * f
    scene = Image.open(SCENE).convert("RGBA").resize((side, side), Image.LANCZOS)
    mask = Image.new("L", (side, side), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, side - 1, side - 1), radius=ir, fill=255)
    canvas.paste(scene, (f, f), mask)
    card_left = f + side + f
    draw.rounded_rectangle((card_left, f, w - 1 - f, h - 1 - f), radius=ir, fill=CREAM)

    # Seri bölümü: StreakPanel'in geniş hâli (fidan 28 dp + sayı 32 sp, 8 dp boşluk, 8 dp noktalar).
    font_path = next(p for p in FONTS if p.exists())
    font = ImageFont.truetype(str(font_path), px(32))
    cx = card_left + (w - f - card_left) / 2
    number_w = draw.textlength(SAMPLE_STREAK, font=font)
    icon = px(28)
    row_w = icon + number_w
    top = h / 2 - px(26)
    left = cx - row_w / 2
    draw.polygon(fidan_polygon(left, top, icon), fill=LEAF)
    draw.text((left + icon, top + icon / 2), SAMPLE_STREAK, font=font, fill=TEXT, anchor="lm")

    dot, gap = px(8), px(5)
    dots_w = 5 * dot + 4 * gap
    y = top + icon + px(10)
    for i, filled in enumerate(SAMPLE_DOTS):
        x = cx - dots_w / 2 + i * (dot + gap)
        box = (x, y, x + dot, y + dot)
        if filled:
            draw.ellipse(box, fill=LEAF)
        else:
            draw.ellipse(box, outline=SECONDARY, width=max(1, round(1.5 * SCALE)))

    OUT.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(OUT, "WEBP", quality=90, method=6)
    print(f"{OUT.relative_to(ROOT)}: {w}×{h} px, {OUT.stat().st_size} bayt")


if __name__ == "__main__":
    main()
