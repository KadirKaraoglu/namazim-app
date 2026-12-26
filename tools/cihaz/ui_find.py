"""uiautomator dökümünde (stdin) metni ya da TalkBack açıklaması tam eşleşen ilk öğenin orta noktasını yazar."""
import re
import sys

xml = sys.stdin.buffer.read().decode("utf-8")
target = re.escape(sys.argv[1])
match = re.search(
    r'(?:text|content-desc)="' + target + r'"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml
)
if match:
    x1, y1, x2, y2 = map(int, match.groups())
    print((x1 + x2) // 2, (y1 + y2) // 2)
else:
    print("YOK")
