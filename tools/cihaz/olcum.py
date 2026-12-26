"""24 saatlik testin raporu: olcum.sh çağırır. Girdi: cihazdan çekilen veritabanı ve dumpsys çıktıları.

    olcum.py <klasör> <başlangıç sn> <paket>   rapor
    olcum.py --son-kayit <klasör>              zamanlama günlüğünün son kayıt numarası (başlangıçta saklanır)
"""

import re
import sqlite3
import sys
import time
from pathlib import Path

LATE_SECONDS = 120  # kabul kriteri: en fazla 2 dk (alarm izni yoksa 10 dk)


def stamp(millis: int) -> str:
    return time.strftime("%d.%m %H:%M", time.localtime(millis / 1000))


def timing(out: Path, start_ms: int) -> None:
    db = sqlite3.connect(out / "namazim.db")
    now_ms = int(time.time() * 1000)
    # Başlangıçtan önce yazılmış kayıtlar (ör. hızlı saatle ileri tarihli) ölçüme girmez.
    first_id = int((out / "son-kayit").read_text().strip() or 0) if (out / "son-kayit").exists() else 0
    rows = db.execute(
        "SELECT plannedMillis, actualMillis FROM timing_log WHERE id > ? AND plannedMillis BETWEEN ? AND ? "
        "ORDER BY plannedMillis",
        (first_id, start_ms, now_ms),
    ).fetchall()
    print(f"\n== Zamanlama ({len(rows)} geçiş, saatler bilgisayarın saat diliminde) ==")
    if rows:
        delays = [(a - p) / 1000 for p, a in rows]
        for (p, _), d in zip(rows, delays):
            mark = "  <-- 2 dk'yı aştı" if d > LATE_SECONDS else ""
            print(f"{stamp(p)}  +{d:7.1f} sn{mark}")
        ordered = sorted(delays)
        print(
            f"en az {ordered[0]:.1f} sn · ortanca {ordered[len(ordered) // 2]:.1f} sn · "
            f"en çok {ordered[-1]:.1f} sn · 2 dk üstü {sum(d > LATE_SECONDS for d in delays)}"
        )
    errors = db.execute(
        "SELECT atMillis, place, message FROM error_log WHERE atMillis BETWEEN ? AND ?", (start_ms, now_ms)
    ).fetchall()
    print(f"\n== Hata günlüğü ({len(errors)}) ==")
    for at, place, message in errors:
        print(f"{stamp(at)} · {place} · {message}")


def battery(out: Path) -> None:
    print("\n== Pil ==")
    for name in ("pil-baslangic.txt", "pil-son.txt"):
        print(name, " ".join(line.strip() for line in (out / name).read_text().splitlines()))
    stats = (out / "batterystats.txt").read_text(errors="replace")
    uid = "u0a" + str(int((out / "uid").read_text().strip()) - 10000)
    for pattern in (r"Time on battery: .*", r"  Discharge: .*", rf"UID {uid}: .*"):
        match = re.search(pattern, stats)
        if match:
            print(match.group(0).strip())
    # Uygulamanın kendi bölümü: "  u0aNNN:" satırından bir sonraki aynı girintili satıra kadar.
    section = re.search(rf"^  {uid}:\n((?:    .*\n)+)", stats, re.M)
    if section:
        for line in section.group(1).splitlines():
            if re.search(r"Wake lock|Wakeup alarm|Total cpu time:|Foreground|Proc ", line):
                print(line.strip())


def last_id(out: Path) -> None:
    print(sqlite3.connect(out / "namazim.db").execute("SELECT IFNULL(MAX(id), 0) FROM timing_log").fetchone()[0])


def main() -> None:
    if sys.argv[1] == "--son-kayit":
        last_id(Path(sys.argv[2]))
        return
    out, start = Path(sys.argv[1]), int(sys.argv[2])
    hours = (time.time() - start) / 3600
    print(f"Ölçüm süresi: {hours:.1f} saat (başlangıç {stamp(start * 1000)})")
    timing(out, start * 1000)
    battery(out)


main()
