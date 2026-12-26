"""Uygulama simgesi üretici (G-209).

Simge sabittir (Android'de simge canlı değişemez): bir kış sahnesinin 1. aşamasından uyarlanabilir simge
(adaptive icon) ve Android 13+ tema simgeleri için fidan katmanından (F1) tek renkli siluet üretir.

    python tools/gorseller/simge.py

Çıktı androidApp/src/main/res altına yazılır ve commit edilir. Şablondan kalan simge dosyaları silinir.
"""

from pathlib import Path

from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "assets-src" / "Namazim"
RES = ROOT / "androidApp" / "src" / "main" / "res"
ICON_SCENE = ("kis", "S-KS-01")
FIDAN = SRC / "katmanlar" / "F1_fidan-canli.png"
LAYER_DP = 108
DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
# Simge maskesi 108 dp katmanın ortadaki 72 dp'sini gösterir. Sahnenin tamamı görünsün diye görsel bu 72 dp'ye
# sığdırılır (kırpılmaz); dışta kalan kenar payını aynı görselin bulanık kopyası doldurur (G-209).
VISIBLE_DP = 72
BLEED_BLUR = 12
# Tek renkli siluetin yüksekliği (dp); tema simgelerinde glif ~48 dp civarında önerilir.
MONO_HEIGHT_DP = 52
TEMPLATE_FILES = [
    *(RES / f"mipmap-{d}" / name for d in DENSITIES for name in ("ic_launcher.png", "ic_launcher_round.png")),
    RES / "drawable" / "ic_launcher_background.xml",
    RES / "drawable" / "ic_launcher_foreground.xml",
]
ADAPTIVE = """<?xml version="1.0" encoding="utf-8"?>
<!-- ÜRETİLMİŞ DOSYA: tools/gorseller/simge.py üretir, elle düzenlenmez. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_sahne" />
    <foreground android:drawable="@android:color/transparent" />
    <monochrome android:drawable="@mipmap/ic_launcher_fidan" />
</adaptive-icon>
"""


def main() -> None:
    group, scene = ICON_SCENE
    with Image.open(SRC / "sahneler" / group / scene / "hazir_asama1.webp") as im:
        scene_img = im.convert("RGB")

    with Image.open(FIDAN) as im:
        fidan = im.convert("RGBA")
    fidan = fidan.crop(fidan.getbbox())
    # Tema simgesi yalnızca alfa kanalını kullanır: beyaz siluet.
    white = Image.new("RGBA", fidan.size, (255, 255, 255, 255))
    white.putalpha(fidan.getchannel("A"))

    for density, scale in DENSITIES.items():
        size = round(LAYER_DP * scale)
        out_dir = RES / f"mipmap-{density}"
        out_dir.mkdir(parents=True, exist_ok=True)
        visible = round(VISIBLE_DP * scale)
        layer_bg = scene_img.resize((size, size), Image.LANCZOS).filter(ImageFilter.GaussianBlur(BLEED_BLUR * scale))
        offset = (size - visible) // 2
        layer_bg.paste(scene_img.resize((visible, visible), Image.LANCZOS), (offset, offset))
        layer_bg.save(out_dir / "ic_launcher_sahne.webp", "WEBP", quality=90)

        mono_h = round(MONO_HEIGHT_DP * scale)
        mono_w = round(white.width * mono_h / white.height)
        glyph = white.resize((mono_w, mono_h), Image.LANCZOS)
        layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        layer.paste(glyph, ((size - mono_w) // 2, (size - mono_h) // 2), glyph)
        layer.save(out_dir / "ic_launcher_fidan.webp", "WEBP", lossless=True)

    anydpi = RES / "mipmap-anydpi"
    anydpi.mkdir(parents=True, exist_ok=True)
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        (anydpi / name).write_text(ADAPTIVE, encoding="utf-8", newline="\n")
    for f in TEMPLATE_FILES:
        f.unlink(missing_ok=True)
    print(f"Simge: {scene} (1. aşama), {len(DENSITIES)} yoğunluk")


if __name__ == "__main__":
    main()
