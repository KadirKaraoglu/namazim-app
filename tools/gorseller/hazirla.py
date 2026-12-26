"""Görsel hazırlama betiği (G-074, G-075, G-076).

assets-src/Namazim/ altındaki sahnelerin yalnızca `hazir_asama1..5.webp` görsellerini widget boyutuna
küçültüp androidApp kaynaklarına yazar ve manifest.json'dan iki Kotlin dosyası üretir:

- sharedLogic/.../scene/SceneCatalog.kt  : sahne listesi (kimlik + grup), seçici bunu kullanır
- androidApp/.../widget/SceneImages.kt    : sahne kimliği + aşama -> drawable eşlemesi

Yalnızca görseller ya da manifest değişince çalıştırılır; çıktısı commit edilir.

    python tools/gorseller/hazirla.py            # 512 px (varsayılan)
    python tools/gorseller/hazirla.py --size 768 # cihazda bulanık görünürse (G-074)

Yeni sahne: klasörü assets-src/Namazim/sahneler/<grup>/<kimlik>/ altına koy, manifest.json'a ekle, betiği
çalıştır. Manifest'te "grup" alanı varsa o, yoksa "mevsim" sahne grubu olur (G-208).
"""

import argparse
import json
import re
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "assets-src" / "Namazim"
MANIFEST = SRC / "katmanlar" / "manifest.json"
RES_DIR = ROOT / "androidApp" / "src" / "main" / "res" / "drawable-nodpi"
CATALOG_KT = ROOT / "sharedLogic" / "src" / "commonMain" / "kotlin" / "com" / "kadir" / "namazim" / "scene" / "SceneCatalog.kt"
IMAGES_KT = ROOT / "androidApp" / "src" / "main" / "kotlin" / "com" / "kadir" / "namazim" / "widget" / "SceneImages.kt"
STAGES = range(1, 6)
PREVIEW_XML = ROOT / "androidApp" / "src" / "main" / "res" / "drawable" / "widget_onizleme.xml"
PREFIX = "sahne_"
PREVIEW = "widget_onizleme"
KNOWN_GROUPS = {"ilkbahar": "ILKBAHAR", "yaz": "YAZ", "sonbahar": "SONBAHAR", "kis": "KIS"}
ID_PATTERN = re.compile(r"^[A-Z0-9-]+$")
GROUP_PATTERN = re.compile(r"^[a-z0-9_]+$")
HEADER = "// ÜRETİLMİŞ DOSYA: tools/gorseller/hazirla.py üretir, elle düzenlenmez.\n"


def res_name(scene_id: str, stage: int) -> str:
    return f"{PREFIX}{scene_id.lower().replace('-', '_')}_{stage}"


def load_scenes() -> list[tuple[str, str, Path]]:
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    scenes = []
    for scene_id, info in manifest["sahneler"].items():
        group = info.get("grup") or info["mevsim"]
        if not ID_PATTERN.match(scene_id) or not GROUP_PATTERN.match(group):
            sys.exit(f"Geçersiz sahne kimliği ya da grup: {scene_id!r} / {group!r}")
        folder = SRC / "sahneler" / group / scene_id
        missing = [n for n in STAGES if not (folder / f"hazir_asama{n}.webp").exists()]
        if missing:
            sys.exit(f"{scene_id}: eksik hazır görseller {missing} ({folder})")
        scenes.append((scene_id, group, folder))
    if not scenes:
        sys.exit("Manifest'te sahne yok")
    return scenes


def write_images(scenes, size: int, quality: int) -> int:
    RES_DIR.mkdir(parents=True, exist_ok=True)
    wanted = {f"{res_name(s, n)}.webp" for s, _, _ in scenes for n in STAGES}
    # Kaldırılan sahnelerin eski görselleri silinir.
    for old in RES_DIR.glob(f"{PREFIX}*.webp"):
        if old.name not in wanted:
            old.unlink()
    total = 0
    for scene_id, _, folder in scenes:
        for n in STAGES:
            out = RES_DIR / f"{res_name(scene_id, n)}.webp"
            with Image.open(folder / f"hazir_asama{n}.webp") as im:
                im.convert("RGB").resize((size, size), Image.LANCZOS).save(out, "WEBP", quality=quality, method=6)
            total += out.stat().st_size
    (RES_DIR / f"{PREVIEW}.webp").unlink(missing_ok=True)
    # Widget seçicideki statik önizleme (G-091): ilk sahnenin 1. aşamasına işaret eden takma ad (kopya değil).
    PREVIEW_XML.parent.mkdir(parents=True, exist_ok=True)
    PREVIEW_XML.write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- ÜRETİLMİŞ DOSYA: tools/gorseller/hazirla.py üretir, elle düzenlenmez. -->\n"
        '<bitmap xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:src="@drawable/{res_name(scenes[0][0], 1)}" />\n',
        encoding="utf-8",
        newline="\n",
    )
    return total


def write_catalog(scenes) -> None:
    lines = []
    for scene_id, group, _ in scenes:
        ref = f"SceneGroup.{KNOWN_GROUPS[group]}" if group in KNOWN_GROUPS else f'SceneGroup("{group}")'
        lines.append(f'            Scene("{scene_id}", {ref}),')
    CATALOG_KT.write_text(
        HEADER
        + "package com.kadir.namazim.scene\n\n"
        + "/** Uygulamadaki sahneler (assets-src/Namazim/katmanlar/manifest.json). */\n"
        + "object SceneCatalog {\n"
        + "    val scenes: List<Scene> =\n"
        + "        listOf(\n"
        + "\n".join(lines)
        + "\n        )\n}\n",
        encoding="utf-8",
        newline="\n",
    )


def write_images_kt(scenes) -> None:
    entries = []
    for scene_id, _, _ in scenes:
        ids = ", ".join(f"R.drawable.{res_name(scene_id, n)}" for n in STAGES)
        entries.append(f'        "{scene_id}" to intArrayOf({ids}),')
    IMAGES_KT.parent.mkdir(parents=True, exist_ok=True)
    IMAGES_KT.write_text(
        HEADER
        + "package com.kadir.namazim.widget\n\n"
        + "import com.kadir.namazim.R\n\n"
        + "/** Sahne kimliği -> aşama 1..5 görselleri (`hazir_asamaN`). */\n"
        + "private val sceneImages: Map<String, IntArray> =\n"
        + "    mapOf(\n"
        + "\n".join(entries)
        + "\n    )\n\n"
        + "/** [sceneId] sahnesinin [stage]. aşama görseli; bilinmeyen sahne ya da aşamada `null`. */\n"
        + "internal fun sceneImage(\n    sceneId: String,\n    stage: Int,\n): Int? = sceneImages[sceneId]?.getOrNull(stage - 1)\n\n"
        + "/** Widget seçicideki önizleme ve sahnesi bilinmeyen durumlar için sakin görünüm. */\n"
        + f"internal val fallbackSceneImage: Int = R.drawable.{PREVIEW}\n",
        encoding="utf-8",
        newline="\n",
    )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--size", type=int, default=512, help="kenar uzunluğu, piksel (G-074)")
    parser.add_argument("--quality", type=int, default=85, help="WebP kalitesi")
    args = parser.parse_args()
    scenes = load_scenes()
    total = write_images(scenes, args.size, args.quality)
    write_catalog(scenes)
    write_images_kt(scenes)
    print(f"{len(scenes)} sahne, {len(scenes) * len(STAGES)} görsel, {total / 1024 / 1024:.2f} MB ({args.size} px)")


if __name__ == "__main__":
    main()
