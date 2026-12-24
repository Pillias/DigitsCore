#!/usr/bin/env python3
"""Play 스토어 대표 이미지(1024x500)를 전원 버튼 게이지로 만듭니다.

실행: python3 scripts/art/feature_graphic.py  (저장소 루트에서)
출력: store_assets/feature_graphic_1024x500.png(ko), store_assets/feature_graphic_1024x500_en.png
"""
import os
import subprocess
import tempfile

from power_icon import BG_BOTTOM, BG_TOP, CHROME, ROOT, TIERS, foreground_svg

TEXT = {
    "": ("폰 사용을 점수 하나로", "강제 잠금 없이, 어제의 나와 비교하는 코어 지수"),
    "_en": ("Your phone use in one score", "No forced locks. Just you, compared with yesterday."),
}


def main():
    icon = foreground_svg(TIERS[0][1], TIERS[0][2], with_bg=False, size=520)
    for suffix, (title, sub) in TEXT.items():
        size = 46 if suffix == "" else 38
        html = f"""<!DOCTYPE html><meta charset="utf-8"><style>
body{{margin:0;width:1024px;height:500px;overflow:hidden;background:linear-gradient({BG_TOP},{BG_BOTTOM});
font-family:'Apple SD Gothic Neo','Noto Sans KR',sans-serif;color:#fff;position:relative}}
.i{{position:absolute;left:-10px;top:-24px}}.t{{position:absolute;left:440px;top:148px;width:560px}}
.n{{font-size:30px;font-weight:700;color:#2ECC71}}.h{{font-size:{size}px;font-weight:800;margin:14px 0 16px;white-space:nowrap}}
.s{{font-size:23px;color:#9AA8BC;white-space:nowrap}}</style>
<div class="i">{icon}</div><div class="t"><div class="n">DigitsCore</div><div class="h">{title}</div><div class="s">{sub}</div></div>"""
        out = os.path.join(ROOT, "store_assets", f"feature_graphic_1024x500{suffix}.png")
        with tempfile.TemporaryDirectory() as tmp:
            page = os.path.join(tmp, "f.html")
            with open(page, "w", encoding="utf-8") as f:
                f.write(html)
            subprocess.run([CHROME, "--headless=new", f"--user-data-dir={tmp}/p", "--hide-scrollbars",
                            "--window-size=1024,500", f"--screenshot={out}", "file://" + page],
                           check=True, stderr=subprocess.DEVNULL)
        print("생성:", out)


if __name__ == "__main__":
    main()
