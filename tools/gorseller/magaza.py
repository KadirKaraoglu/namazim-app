"""Google Play mağaza grafikleri (G-176).

- Yüksek çözünürlüklü simge: 512×512, 32 bit PNG. Uygulama simgesiyle aynı sahne (S-KS-01, 1. aşama, G-209),
  tamamı görünür; köşeleri Play kendisi yuvarlar, gölge eklenmez.
- Öne çıkan görsel: 1024×500, saydamlıksız PNG. Krem zemin, solda "Namazım" ve slogan (Lora), sağda dört
  mevsimden birer sahne.

    python tools/gorseller/magaza.py

Çıktı docs/magaza/ altına yazılır ve commit edilir; Play Console'a elle yüklenir.
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "assets-src" / "Namazim" / "sahneler"
OUT = ROOT / "docs" / "magaza"
LORA = ROOT / "sharedUI" / "src" / "commonMain" / "composeResources" / "font" / "lora.ttf"

ICON_SCENE = ("kis", "S-KS-01")
# Dört mevsim, sırayla (G-208: mevsimler ilk sürümün dört sahne grubu).
SEASONS = [("ilkbahar", "S-IL-01"), ("yaz", "S-YZ-01"), ("sonbahar", "S-SB-01"), ("kis", "S-KS-01")]

# Uygulamanın renkleri (sharedUI theme/NamazimColors.kt).
CREAM = (0xF7, 0xF1, 0xE3)
TEXT = (0x3B, 0x34, 0x2C)
TEXT_SECONDARY = (0x6F, 0x65, 0x56)
LEAF = (0x2F, 0x6B, 0x3A)

FEATURE_SIZE = (1024, 500)
MARGIN = 64
TILE = 200
GAP = 16
RADIUS = 24
# Play yalnızca yuvarlatır; kenara yakın yazı küçük ekranlarda kırpılabilir, metin güvenli alanda kalır.
TITLE_SIZE = 92
SLOGAN_SIZE = 34


def scene(group: str, name: str, stage: int = 1) -> Image.Image:
    with Image.open(SRC / group / name / f"hazir_asama{stage}.webp") as im:
        return im.convert("RGB")


def lora(size: int, weight: str) -> ImageFont.FreeTypeFont:
    font = ImageFont.truetype(str(LORA), size)
    font.set_variation_by_name(weight)
    return font


def rounded(img: Image.Image, size: int, radius: int) -> tuple[Image.Image, Image.Image]:
    tile = img.resize((size, size), Image.LANCZOS)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), radius, fill=255)
    return tile, mask


def icon() -> None:
    scene(*ICON_SCENE).resize((512, 512), Image.LANCZOS).convert("RGBA").save(OUT / "simge-512.png")


def feature() -> None:
    canvas = Image.new("RGB", FEATURE_SIZE, CREAM)
    width, height = FEATURE_SIZE
    grid = 2 * TILE + GAP
    left = width - MARGIN - grid
    top = (height - grid) // 2
    for i, (group, name) in enumerate(SEASONS):
        tile, mask = rounded(scene(group, name), TILE, RADIUS)
        x = left + (i % 2) * (TILE + GAP)
        y = top + (i // 2) * (TILE + GAP)
        canvas.paste(tile, (x, y), mask)

    draw = ImageDraw.Draw(canvas)
    title = lora(TITLE_SIZE, "SemiBold")
    slogan = lora(SLOGAN_SIZE, "Regular")
    lines = ["Mevsimler değişir,", "namaz kalır."]
    title_box = draw.textbbox((0, 0), "Namazım", font=title)
    line_h = SLOGAN_SIZE + 12
    block_h = (title_box[3] - title_box[1]) + 64 + line_h * len(lines)
    y = (height - block_h) // 2 - title_box[1]
    draw.text((MARGIN, y), "Namazım", font=title, fill=TEXT)
    y += title_box[3] + 30
    # İnce yeşil çizgi: başlıkla sloganı ayırır (uygulamadaki yaprak rengi).
    draw.rounded_rectangle((MARGIN + 4, y, MARGIN + 64, y + 4), 2, fill=LEAF)
    y += 30
    for line in lines:
        draw.text((MARGIN, y), line, font=slogan, fill=TEXT_SECONDARY)
        y += line_h
    canvas.save(OUT / "one-cikan-1024x500.png")


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    icon()
    feature()
    for path in sorted(OUT.glob("*.png")):
        with Image.open(path) as im:
            print(f"{path.relative_to(ROOT)}: {im.size[0]}x{im.size[1]} {im.mode}, {path.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
