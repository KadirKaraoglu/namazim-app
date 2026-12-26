#!/usr/bin/env bash
# 24 saatlik cihaz testi (adım 13): zamanlama sapması ve pil. Debug sürümü gerekir (run-as ile veritabanı okunur).
#
#   tools/cihaz/olcum.sh baslat   pil istatistiklerini sıfırlar, başlangıç anını ve pil düzeyini kaydeder
#   tools/cihaz/olcum.sh rapor    başlangıçtan bu yana geçişlerin gecikmesi, alarm/uyanma sayıları, pil payı
#
# Çıktılar build/cihaz-testi/olcum/ altına yazılır. Pil ölçümü yalnızca şarjsız sürede birikir.
set -u
export MSYS_NO_PATHCONV=1
HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
if [ -z "${ADB:-}" ]; then
    ADB="${LOCALAPPDATA:-}/Android/Sdk/platform-tools/adb.exe"
    [ -x "$ADB" ] || ADB=adb
fi
PKG=com.kadir.namazim
OUT=build/cihaz-testi/olcum
mkdir -p "$OUT"

pull_db() {
    for f in namazim.db namazim.db-wal namazim.db-shm; do
        "$ADB" exec-out run-as "$PKG" cat "databases/$f" >"$OUT/$f" 2>/dev/null
    done
}

battery() { "$ADB" shell dumpsys battery | tr -d '\r' | grep -E '^  (level|AC powered|USB powered):'; }

case "${1:-}" in
    baslat)
        "$ADB" shell dumpsys batterystats --reset
        date +%s >"$OUT/baslangic"
        # Başlangıçtan önce yazılmış (ör. hızlı saatle ileri tarihli) günlük kayıtları ölçüme girmesin.
        pull_db
        python -I -X utf8 "$HERE/olcum.py" --son-kayit "$OUT" >"$OUT/son-kayit"
        battery | tee "$OUT/pil-baslangic.txt"
        echo "Başladı: $(date). Rapor: tools/cihaz/olcum.sh rapor"
        ;;
    rapor)
        start=$(cat "$OUT/baslangic") || { echo "Önce: olcum.sh baslat"; exit 1; }
        pull_db
        "$ADB" shell dumpsys package "$PKG" | tr -d '\r' | grep -m1 -o 'userId=[0-9]*' | cut -d= -f2 >"$OUT/uid"
        "$ADB" shell dumpsys batterystats "$PKG" | tr -d '\r' >"$OUT/batterystats.txt"
        "$ADB" shell dumpsys alarm | tr -d '\r' >"$OUT/alarm.txt"
        battery >"$OUT/pil-son.txt"
        python -I -X utf8 "$HERE/olcum.py" "$OUT" "$start"
        ;;
    *) sed -n '2,7p' "$0"; exit 2 ;;
esac
