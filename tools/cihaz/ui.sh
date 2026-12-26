#!/usr/bin/env bash
# Cihaz testi yardımcısı (Claude ve geliştirici için). Ekrandaki öğeleri metinle bulur, dokunur, görüntü alır.
#
#   tools/cihaz/ui.sh tap "Metin"    metni ya da TalkBack açıklaması tam eşleşen öğenin ortasına dokunur
#   tools/cihaz/ui.sh texts          ekrandaki metinler ve TalkBack açıklamaları
#   tools/cihaz/ui.sh shot <ad>      ekran görüntüsü: $NAMAZIM_SHOTS/<ad>.png (varsayılan build/cihaz-testi)
#   tools/cihaz/ui.sh adb <args...>  adb'ye aynen geçirir
set -u
export MSYS_NO_PATHCONV=1 # Git Bash, /sdcard gibi yolları Windows yoluna çevirmesin.
# Windows Python /c/... yolunu açamaz; Git Bash'te Windows biçimi (pwd -W) kullanılır.
HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
if [ -z "${ADB:-}" ]; then
    ADB="${LOCALAPPDATA:-}/Android/Sdk/platform-tools/adb.exe"
    [ -x "$ADB" ] || ADB=adb
fi
SHOTS="${NAMAZIM_SHOTS:-build/cihaz-testi}"

dump() {
    "$ADB" shell uiautomator dump /sdcard/namazim-ui.xml >/dev/null 2>&1
    "$ADB" shell cat /sdcard/namazim-ui.xml
}

case "${1:-}" in
    tap)
        point=$(dump | python -I "$HERE/ui_find.py" "$2")
        echo "dokun: $2 -> $point"
        [ "$point" != "YOK" ] && "$ADB" shell input tap $point
        ;;
    texts) dump | grep -o '\(text\|content-desc\)="[^"]*"' | grep -v '=""' ;;
    shot)
        mkdir -p "$SHOTS"
        "$ADB" exec-out screencap -p >"$SHOTS/$2.png" && echo "$SHOTS/$2.png"
        ;;
    adb) shift; "$ADB" "$@" ;;
    *) sed -n '2,8p' "$0"; exit 2 ;;
esac
