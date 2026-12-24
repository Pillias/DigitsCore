#!/usr/bin/env python3
"""전원 버튼 게이지 앱 아이콘(E1)을 만듭니다.

단계마다 색(ScorePalette.FILL)과 고리가 차는 양이 함께 바뀝니다. 전경은 PNG(432px)로 만들고,
배경(세로 그라데이션)과 흑백 아이콘은 벡터 XML로 둡니다. Google Chrome(headless)으로 SVG를 PNG로 찍습니다.

실행: python3 scripts/art/power_icon.py  (저장소 루트에서)
"""
import math
import os
import subprocess
import tempfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
RES = os.path.join(ROOT, "app", "src", "main", "res", "drawable")
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"

# 이름, 색(ScorePalette.FILL과 같음), 고리가 차는 비율
TIERS = [
    ("green", "#2ECC71", 0.90),
    ("", "#F1C40F", 0.75),  # 기본(노랑) = ic_launcher_foreground
    ("orange", "#E67E22", 0.60),
    ("red", "#E74C3C", 0.42),
]
TRACK = "#2A3546"
BG_TOP, BG_BOTTOM = "#1C2738", "#111925"

CX, CY, R, SW = 54.0, 57.0, 21.0, 8.0
GAP = 42.0  # 위쪽 틈 반각
BAR = "M54,29 L54,52"


def pt(deg):
    a = math.radians(deg)
    return CX + R * math.cos(a), CY + R * math.sin(a)


def arc(frac):
    start = -90 + GAP
    sweep = (360 - 2 * GAP) * frac
    x0, y0 = pt(start)
    x1, y1 = pt(start + sweep)
    large = 1 if sweep > 180 else 0
    return f"M{x0:.2f},{y0:.2f} A{R},{R} 0 {large} 1 {x1:.2f},{y1:.2f}"


def foreground_svg(color, frac, with_bg=False, size=432):
    bg = ""
    if with_bg:
        bg = (f'<defs><linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{BG_TOP}"/>'
              f'<stop offset="1" stop-color="{BG_BOTTOM}"/></linearGradient></defs><rect width="108" height="108" fill="url(#bg)"/>')
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 108 108">{bg}
<path d="{arc(1.0)}" fill="none" stroke="{TRACK}" stroke-width="{SW}" stroke-linecap="round"/>
<g fill="none" stroke="{color}" stroke-width="{SW}" stroke-linecap="round"><path d="{arc(frac)}"/><path d="{BAR}"/></g>
<path d="M52.7,31 L52.7,41" fill="none" stroke="#fff" stroke-opacity=".4" stroke-width="1.6" stroke-linecap="round"/>
</svg>"""


def render(svg, out, size):
    with tempfile.TemporaryDirectory() as d:
        html = os.path.join(d, "i.html")
        with open(html, "w") as f:
            f.write(f'<!doctype html><style>html,body{{margin:0;background:transparent}}svg{{display:block}}</style>{svg}')
        subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars",
                        "--default-background-color=00000000", f"--window-size={size},{size}",
                        f"--screenshot={out}", "file://" + html],
                       check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def vector_xml(body):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- scripts/art/power_icon.py 로 생성. 손으로 고치지 말고 스크립트를 고쳐 다시 실행하세요. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    xmlns:aapt="http://schemas.android.com/aapt"\n'
            '    android:width="108dp"\n    android:height="108dp"\n'
            '    android:viewportWidth="108"\n    android:viewportHeight="108">\n' + body + '</vector>\n')


def main():
    for name, color, frac in TIERS:
        fname = "ic_launcher_foreground" + (f"_{name}" if name else "") + ".png"
        render(foreground_svg(color, frac), os.path.join(RES, fname), 432)
    # 배경: 세로 그라데이션
    bg = (f'    <path android:pathData="M0,0h108v108h-108z">\n'
          f'        <aapt:attr name="android:fillColor">\n'
          f'            <gradient android:type="linear" android:startX="54" android:startY="0" android:endX="54" android:endY="108"\n'
          f'                android:startColor="{BG_TOP}" android:endColor="{BG_BOTTOM}" />\n'
          f'        </aapt:attr>\n    </path>\n')
    with open(os.path.join(RES, "ic_launcher_background.xml"), "w") as f:
        f.write(vector_xml(bg))
    # 흑백(테마 아이콘): 고리 전체 + 막대
    mono = (f'    <path android:pathData="{arc(1.0)}" android:strokeColor="#FFFFFFFF" android:strokeWidth="{SW:g}"\n'
            f'        android:strokeLineCap="round" android:fillColor="#00000000" />\n'
            f'    <path android:pathData="{BAR}" android:strokeColor="#FFFFFFFF" android:strokeWidth="{SW:g}"\n'
            f'        android:strokeLineCap="round" android:fillColor="#00000000" />\n')
    with open(os.path.join(RES, "ic_launcher_monochrome.xml"), "w") as f:
        f.write(vector_xml(mono))
    # 스토어 아이콘 512 (배경 포함, 모서리는 Play가 둥글게 처리), 초록 단계
    render(foreground_svg(TIERS[0][1], TIERS[0][2], with_bg=True, size=512),
           os.path.join(ROOT, "store_assets", "icon_512.png"), 512)


if __name__ == "__main__":
    main()
