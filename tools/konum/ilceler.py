"""Türkiye'nin il → ilçe listesini ve ilçe merkezlerini OpenStreetMap'ten üretir (G-222).

Geliştirme sırasında bilgisayarda bir kez çalıştırılır; uygulama internete bağlanmaz. Veri © OpenStreetMap
katkıcıları, ODbL. Çıktı CSV'si türetilmiş veri tabanıdır ve aynı lisansla erişilebilir tutulur.

Adımlar:
1. Overpass'tan iki sorgu (önbellek: <veri klasörü>/*.json; varsa yeniden indirilmez):
   il (admin_level 4) ve ilçe (admin_level 6) sınır ilişkileri + ilçe merkezi düğümleri;
   ilçelerin etiket düğümleri + bütün şehir/kasaba düğümleri.
2. İlçe → il: ilin "subarea" üyeleri. Türkiye dışı (ISO3166-2 "TR-" olmayan) iller atılır.
3. İlçe merkezi: OSM'nin admin_centre düğümü; yoksa ilçenin sınır kutusu içindeki aynı adlı şehir/kasaba
   (birden çoksa etiket noktasına en yakını); yoksa etiket noktası; o da yoksa kutu içindeki aynı adlı herhangi
   bir yerleşim (ek sorgu). Hangisinin kullanıldığı CSV'de yazar.
4. Doğrulama: 81 il, 973 ilçe (resmî sayı); tutmazsa durur.

Kullanım: python tools/konum/ilceler.py <veri klasörü>
Çıktı: tools/konum/ilceler.csv ve sharedLogic/.../location/DistrictData.kt
"""
import csv
import json
import math
import os
import pathlib
import re
import sys
import time
import urllib.parse
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
CSV_OUT = ROOT / "tools" / "konum" / "ilceler.csv"
KT_OUT = ROOT / "sharedLogic" / "src" / "commonMain" / "kotlin" / "com" / "kadir" / "namazim" / "location" / "DistrictData.kt"
SERVERS = ["https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter"]
UA = "NamazimDev/0.1 (gelistirme betigi)"
IL_SAYISI, ILCE_SAYISI = 81, 973
# OSM'de merkez düğümü, etiketi ve aynı adlı kasabası olmayan ilçeler: Nominatim'in (OSM) verdiği nokta,
# ilçe merkezi kasabayla örtüştüğü elle doğrulandı (2026-10-18).
ELLE = {
    1801992: (41.60256, 33.83709),  # Kastamonu / Devrekani
}

Q_SINIRLAR = """[out:json][timeout:300];
area["ISO3166-1"="TR"][admin_level=2]->.tr;
rel(area.tr)["boundary"="administrative"]["admin_level"~"^(4|6)$"]->.all;
.all out body;
node(r.all:"admin_centre");
out;"""
Q_YERLER = """[out:json][timeout:300];
area["ISO3166-1"="TR"][admin_level=2]->.tr;
rel(area.tr)["boundary"="administrative"]["admin_level"="6"]->.d;
node(r.d:"label");
out;
node(area.tr)["place"~"^(city|town)$"];
out;"""
Q_KUTULAR = """[out:json][timeout:300];
area["ISO3166-1"="TR"][admin_level=2]->.tr;
rel(area.tr)["boundary"="administrative"]["admin_level"="6"];
out ids bb;"""
# Merkezi başka yoldan bulunamayan ilçeler için: ilçenin sınır kutusundaki aynı adlı her türden yerleşim.
Q_EK = """[out:json][timeout:300];
(%s);
out;"""

ALFABE = "abcçdefgğhıijklmnoöprsştuüvyz"


def tr_lower(s):
    return "".join({"I": "ı", "İ": "i"}.get(c, c.lower()) for c in s)


def tr_key(s):
    return [ALFABE.index(c) if c in ALFABE else 100 + ord(c) for c in tr_lower(s.replace("â", "a").replace("Â", "A"))]


def fetch(veri, name, query):
    path = os.path.join(veri, name)
    if os.path.exists(path):
        return json.load(open(path, encoding="utf-8"))["elements"]
    wait = 60
    for _ in range(6):
        for url in SERVERS:
            try:
                req = urllib.request.Request(url, data=urllib.parse.urlencode({"data": query}).encode(),
                                             headers={"User-Agent": UA})
                body = urllib.request.urlopen(req, timeout=500).read()
                data = json.loads(body)
                if data.get("elements"):
                    open(path, "wb").write(body)
                    return data["elements"]
            except Exception as e:  # noqa: BLE001
                print("tekrar", url, e, flush=True)
        time.sleep(wait)
        wait *= 2  # Overpass'ın istediği gibi: aralığı katlayarak
    raise SystemExit("Overpass'tan alınamadı")


def dist(a, b):
    return math.hypot(a[0] - b[0], (a[1] - b[1]) * math.cos(math.radians(a[0])))


def main():
    veri = sys.argv[1]
    os.makedirs(veri, exist_ok=True)
    sinir = fetch(veri, "sinirlar.json", Q_SINIRLAR)
    yerler = fetch(veri, "yerler.json", Q_YERLER)
    kutular = {e["id"]: e["bounds"] for e in fetch(veri, "kutular.json", Q_KUTULAR) if "bounds" in e}
    nodes = {e["id"]: (e["lat"], e["lon"]) for e in sinir + yerler if e["type"] == "node"}
    places = {}
    for e in yerler:
        if e["type"] == "node" and e.get("tags", {}).get("place") in ("city", "town") and "name" in e["tags"]:
            places.setdefault(tr_lower(e["tags"]["name"]), []).append((e["lat"], e["lon"]))
    rels = [e for e in sinir if e["type"] == "relation"]
    iller = [r for r in rels if r["tags"].get("admin_level") == "4" and r["tags"].get("ISO3166-2", "").startswith("TR-")]
    ilceler = {r["id"]: r for r in rels if r["tags"].get("admin_level") == "6"}

    rows, kaynak_say, eksik = [], {}, []
    for il in iller:
        il_ad = il["tags"].get("name:tr", il["tags"]["name"])
        plaka = il["tags"]["ISO3166-2"][3:]
        for m in il["members"]:
            ilce = ilceler.get(m["ref"]) if m["type"] == "relation" and m["role"] == "subarea" else None
            if ilce is None:
                continue
            ad = ilce["tags"].get("name:tr", ilce["tags"]["name"])
            role = {mm["role"]: mm["ref"] for mm in ilce["members"] if mm["type"] == "node"}
            label = nodes.get(role.get("label"))
            kutu = kutular[ilce["id"]]

            def icinde(pt, k=kutu):
                return k["minlat"] <= pt[0] <= k["maxlat"] and k["minlon"] <= pt[1] <= k["maxlon"]

            yer_adi = tr_lower(re.sub(r"\s+Merkez$", "", ad))
            aday = [pt for pt in places.get(yer_adi, []) if icinde(pt)]
            if role.get("admin_centre") in nodes:
                nokta, kaynak = nodes[role["admin_centre"]], "admin_centre"
            elif aday:
                nokta = min(aday, key=lambda pt: dist(pt, label)) if label else aday[0]
                kaynak = "yer_adi"
            elif label:
                nokta, kaynak = label, "etiket"
            elif ilce["id"] in ELLE:
                nokta, kaynak = ELLE[ilce["id"]], "elle_nominatim"
            else:
                eksik.append((il_ad, ad, yer_adi, ilce["id"]))
                continue
            kaynak_say[kaynak] = kaynak_say.get(kaynak, 0) + 1
            merkez = ad.endswith(" Merkez")
            rows.append({
                "plaka": plaka, "il": il_ad, "osm_id": ilce["id"], "ilce": "Merkez" if merkez else ad,
                "enlem": round(nokta[0], 5), "boylam": round(nokta[1], 5), "merkez_kaynagi": kaynak,
            })

    if eksik:
        sorgu = "".join(
            'node["name"="%s"]["place"](%s,%s,%s,%s);'
            % (re.sub(r"\s+Merkez$", "", ad), *(kutular[r][k] for k in ("minlat", "minlon", "maxlat", "maxlon")))
            for _, ad, _, r in eksik
        )
        ek = [e for e in fetch(veri, "ek.json", Q_EK % sorgu) if e["type"] == "node"]
        for il_ad, ad, yer_adi, rel_id in eksik:
            k = kutular[rel_id]
            aday = [(e["lat"], e["lon"]) for e in ek if tr_lower(e["tags"]["name"]) == yer_adi
                    and k["minlat"] <= e["lat"] <= k["maxlat"] and k["minlon"] <= e["lon"] <= k["maxlon"]]
            if not aday:
                raise SystemExit("merkez bulunamadı: %s / %s" % (il_ad, ad))
            kaynak_say["ek_yer"] = kaynak_say.get("ek_yer", 0) + 1
            merkez = ad.endswith(" Merkez")
            plaka = next(r["plaka"] for r in rows if r["il"] == il_ad)
            rows.append({
                "plaka": plaka, "il": il_ad, "osm_id": rel_id, "ilce": "Merkez" if merkez else ad,
                "enlem": round(aday[0][0], 5), "boylam": round(aday[0][1], 5), "merkez_kaynagi": "ek_yer",
            })
    il_say = len({r["plaka"] for r in rows})
    print("il", il_say, "ilçe", len(rows), "merkez kaynağı", kaynak_say)
    if il_say != IL_SAYISI or len(rows) != ILCE_SAYISI:
        raise SystemExit("sayılar resmî sayıyla tutmuyor")
    # İl merkezi ilçesi ("Merkez" ya da büyükşehirde ille aynı adlı ilçe yok) önce, diğerleri Türkçe alfabeyle.
    rows.sort(key=lambda r: (tr_key(r["il"]), r["ilce"] != "Merkez", tr_key(r["ilce"])))
    with open(CSV_OUT, "w", newline="", encoding="utf-8") as f:
        f.write("# Kaynak: © OpenStreetMap katkıcıları, ODbL 1.0 (https://www.openstreetmap.org/copyright). "
                "Üreten: tools/konum/ilceler.py\n")
        w = csv.DictWriter(f, fieldnames=list(rows[0]))
        w.writeheader()
        w.writerows(rows)
    write_kotlin(rows)
    print("yazıldı:", CSV_OUT.relative_to(ROOT), KT_OUT.relative_to(ROOT))


def write_kotlin(rows):
    lines = []
    for r in rows:
        assert ";" not in r["ilce"] and ";" not in r["il"], r
        lines.append('        "%s;%s;%s;%s;%.5f;%.5f",\n'
                     % (r["plaka"], r["il"], r["osm_id"], r["ilce"], r["enlem"], r["boylam"]))
    KT_OUT.write_text(
        "// OTOMATİK ÜRETİLDİ: tools/konum/ilceler.py. Elle düzenlemeyin.\n"
        "package com.kadir.namazim.location\n\n"
        "/**\n"
        " * Türkiye'nin il → ilçe listesi ve ilçe merkezleri. © OpenStreetMap katkıcıları, ODbL 1.0.\n"
        " * Satır: \"plaka;il;ilçe kimliği;ilçe;enlem;boylam\" (kimlik OSM sınır ilişkisinin numarası). Sıra: iller\n"
        " * ve ilçeler Türkçe alfabeyle, merkez ilçe ilin başında.\n"
        " */\n"
        "internal val DISTRICT_DATA: List<String> =\n"
        "    listOf(\n" + "".join(lines) + "    )\n",
        encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
