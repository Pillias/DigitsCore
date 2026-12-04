# 지수 게이지 도룡뇽 머리 4종을 벡터(곡선)로 정의하고 앱용 Kotlin 데이터로 내보냅니다.
# 머리 모양은 원래 아이콘 그림(512px 원본)을 아이콘 전경 좌표(432) 위에서 손으로 따라 그린 것이고,
# 먹이는 둥근 네모 앱 타일 모양입니다. 몸통 목 부분은 링 두께로 가늘어지다가 링 속으로 사라집니다.
#
# 사용: python gauge_heads_vector.py [미리보기_폴더]
#   → app/src/main/java/com/digitscore/app/ui/components/SalamanderHeadArt.kt 를 다시 씁니다.
#   미리보기 폴더를 주면 head_<단계>.svg 를 함께 저장합니다(게이지 좌표, 회전 전).
# 필요: pip install skia-python
import math, os, re, sys
import skia

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "app/src/main/java/com/digitscore/app/ui/components/SalamanderHeadArt.kt")

C = (216.0, 218.0)          # 게이지 링 중심 (SalamanderGauge.kt 의 C)
RING_R = 85.5
# 아이콘 그림 속 링 중심 (단계별로 조금씩 다름) → 게이지 중심에 맞추려고 머리를 옮김
RING_C = {"stable": (217.1, 219.2), "fair": (217.1, 217.9), "caution": (215.9, 217.2), "rest": (215.0, 218.4)}
MOUTH = {"stable": 190, "fair": 150, "caution": 76, "rest": 24}   # 아이콘 그림에서 입이 놓인 각도
NECK_KEEP = 22               # 입에서 이 각도까지는 머리 모양 그대로
NECK_TAPER = 42              # 여기까지 목이 링 두께(71~100)로 가늘어짐
NECK_FADE = (58, 14)         # 입에서 58도 뒤에서 완전히 사라지고, 그 앞 14도에 걸쳐 흐려짐
INK = "#0D1F18"


# ---------- 작은 SVG 경로 해석기 (M L C Q Z, 절대 좌표만) ----------
def parse(d):
    p = skia.Path()
    toks = re.findall(r"[MLCQZ]|-?\d*\.?\d+", d)
    i, cmd = 0, None
    def num():
        nonlocal i
        v = float(toks[i]); i += 1; return v
    while i < len(toks):
        if toks[i] in "MLCQZ":
            cmd = toks[i]; i += 1
            if cmd == "Z":
                p.close(); continue
        if cmd == "M":
            p.moveTo(num(), num()); cmd = "L"
        elif cmd == "L":
            p.lineTo(num(), num())
        elif cmd == "C":
            p.cubicTo(num(), num(), num(), num(), num(), num())
        elif cmd == "Q":
            p.quadTo(num(), num(), num(), num())
    return p

K = 0.5522847498   # 4분의 1 원을 3차 곡선으로 근사하는 계수

def ellipse(cx, cy, rx, ry, rot=0.0):
    p = skia.Path(); kx, ky = rx * K, ry * K
    p.moveTo(cx + rx, cy)
    p.cubicTo(cx + rx, cy + ky, cx + kx, cy + ry, cx, cy + ry)
    p.cubicTo(cx - kx, cy + ry, cx - rx, cy + ky, cx - rx, cy)
    p.cubicTo(cx - rx, cy - ky, cx - kx, cy - ry, cx, cy - ry)
    p.cubicTo(cx + kx, cy - ry, cx + rx, cy - ky, cx + rx, cy)
    p.close()
    if rot: p.transform(skia.Matrix.RotateDeg(rot, skia.Point(cx, cy)))
    return p

def circle(cx, cy, r): return ellipse(cx, cy, r, r)

def stroke(path, w):
    paint = skia.Paint(Style=skia.Paint.kStroke_Style, StrokeWidth=w,
                       StrokeCap=skia.Paint.kRound_Cap, StrokeJoin=skia.Paint.kRound_Join)
    out = skia.Path(); paint.getFillPath(path, out); return out

def polyline(pts, w):
    xs = [tuple(map(float, q.split(","))) for q in pts.split()]
    p = skia.Path(); p.moveTo(*xs[0])
    for x in xs[1:]: p.lineTo(*x)
    return stroke(p, w)

def tile(cx, cy, a, rot):
    """둥근 네모 (모서리 반지름 a*0.3)"""
    h, r = a / 2, a * 0.3; k = r * K; l, t, R, b = cx - h, cy - h, cx + h, cy + h
    p = skia.Path(); p.moveTo(l + r, t)
    p.lineTo(R - r, t); p.cubicTo(R - r + k, t, R, t + r - k, R, t + r)
    p.lineTo(R, b - r); p.cubicTo(R, b - r + k, R - r + k, b, R - r, b)
    p.lineTo(l + r, b); p.cubicTo(l + r - k, b, l, b - r + k, l, b - r)
    p.lineTo(l, t + r); p.cubicTo(l, t + r - k, l + r - k, t, l + r, t)
    p.close(); p.transform(skia.Matrix.RotateDeg(rot, skia.Point(cx, cy)))
    return p

def to_d(path):
    """skia 경로 → SVG d 문자열. 둥근 끝(원뿔 곡선)은 2차 곡선 4개로 풀어 씀."""
    f = lambda v: ("%.2f" % v).rstrip("0").rstrip(".")
    pt = lambda q: f"{f(q.x())} {f(q.y())}"
    out = []; it = skia.Path.Iter(path, False)
    while True:
        verb, pts = it.next()   # for 문으로 돌면 conicWeight()가 틀린 값을 줌
        if verb == skia.Path.kDone_Verb: break
        if verb == skia.Path.kMove_Verb: out.append("M" + pt(pts[0]))
        elif verb == skia.Path.kLine_Verb: out.append("L" + pt(pts[1]))
        elif verb == skia.Path.kQuad_Verb: out.append(f"Q{pt(pts[1])} {pt(pts[2])}")
        elif verb == skia.Path.kCubic_Verb: out.append("C" + " ".join(pt(q) for q in pts[1:4]))
        elif verb == skia.Path.kConic_Verb:
            q = skia.Path.ConvertConicToQuads(pts[0], pts[1], pts[2], it.conicWeight(), 2)
            out += [f"Q{pt(q[k])} {pt(q[k + 1])}" for k in range(1, len(q) - 1, 2)]
        elif verb == skia.Path.kClose_Verb: out.append("Z")
    return "".join(out)


# ---------- 머리 정의 ----------
class Head:
    def __init__(self):
        self.back, self.body, self.front = [], [], []   # (경로, 칠) ; 칠 = ("solid", 색, 불투명도) | ("linear", ...) | ("radial", ...)
        self.sil = None

    def add(self, layer, path, paint):
        getattr(self, layer).append((path, paint))

def solid(c, a=1.0): return ("solid", c, a)

def food(h, items, rot):
    """먹이: 둥근 네모 앱 타일 + 가운데 흰 점"""
    for i, (cx, cy, r, col) in enumerate(items):
        a = r * 1.8; q = rot + (i % 2) * 14 - 7
        h.add("front", tile(cx, cy, a, q), solid(col))
        h.add("front", circle(cx, cy, a * 0.17), solid("#FFFFFF", 0.9))

def stable():
    h = Head()
    h.sil = parse("M120,197.5 C124,197 123.5,203 123,208 C122,216 124,224 130,227.5 C135,230 139.5,227 141,222 "
                  "C142,216 141.5,210 142.5,205 C143.5,200.5 147,199.5 150.5,201 C157,203.5 160.5,212 160.5,221 "
                  "C160.5,228 158,233 155,236.5 C165,250 178,268 200,282 L200,300 L138,300 "
                  "C128,282 117,262 110,244 C105,232 104.5,218 106.5,208 C108,201 113,197 120,197.5 Z")
    h.add("back", ellipse(121, 267.5, 8, 6.5, 30), solid("#22A35E"))
    h.add("back", parse("M123,206 C126,204 133,204 138,205 C141,206 142,212 141.5,218 C141,225 137,229.5 131,228.5 C125.5,227.5 122,221 122,214 Z"), solid("#0E241B"))
    h.add("body", h.sil, ("linear", (140, 200, 160, 290), [(0, "#55E89A"), (1, "#31D379")]))
    h.add("body", parse("M120,190 C115,200 112.5,212 113,225 C113.5,236 117,244 123.5,249 L118,250.5 L95,260 L95,190 Z"), solid("#27AD63"))
    h.add("body", parse("M150.5,205 C156,208 158.5,217 158,226 C157.5,231 156,235 154,238 L152.5,237.5 C154.5,233 155.5,227 155.5,221 C155.5,214 153.5,208 150.5,205 Z"), solid("#6DEAA8", .85))
    h.add("front", ellipse(161.5, 248.5, 10.5, 4.9, 58), solid("#4FDD95"))
    h.add("front", ellipse(166, 239.5, 11, 5, 35), solid("#7DEDB0"))
    food(h, [(132.5, 203.5, 3.8, "#FF6B5E"), (128.5, 212, 2.9, "#FFA45C"), (130.7, 220.2, 2, "#7CF0B4")], 20)
    h.add("front", circle(166.5, 217.5, 1.5), solid("#9BF5C6"))
    h.add("front", circle(170, 231, 2), solid("#9BF5C6"))
    h.add("front", circle(136.8, 228.6, 3.9), solid("#F08F8F", .55))
    h.add("front", polyline("144,219.5 149.5,224 144.5,229", 2.2), solid(INK))
    h.add("front", circle(149, 209.8, 1.3), solid(INK))
    return h

def fair():
    h = Head()
    h.sil = parse("M124.5,268.5 C126,264.5 130,264 133,266.5 C138,271 143,278 150,281 C154,282.5 158,282 159.5,279 "
                  "C160.5,275 158,268 154,262 C151,258 148,255 149,251.5 C150,248 155,246.5 159.5,247 "
                  "C165.5,247.5 170,251 173,257 C176,263 178,270 180.5,277 C190,281 200,283 213,286 L213,328 "
                  "C196,323 172,315 150,304.5 C137,298 126,290 122.5,277 C122,273 123,270.5 124.5,268.5 Z")
    h.add("back", ellipse(173.5, 316.5, 8.8, 5.6, 14), solid("#22A35E"))
    h.add("back", ellipse(189, 278.5, 12.5, 5.4, 8), solid("#46D98C"))
    h.add("back", ellipse(189, 267.2, 12.3, 5.3, -12), solid("#6CE9A6"))
    h.add("back", parse("M140,258 C143,255 148,255 150,257 C154,262 159,269 160.5,276 C161,281 157,283.5 152,283 C146,282.5 141,279 139,274 C137,269 137,262 140,258 Z"), solid("#0E241B"))
    h.add("body", h.sil, ("linear", (150, 250, 195, 315), [(0, "#43DE8A"), (1, "#2ECC72")]))
    h.add("body", parse("M116,262 L127,268 C128,276 131,282 137,287 C145,293 156,299 166,301 L165,314 C150,310 125,300 116,282 Z"), solid("#25A862"))
    h.add("body", parse("M157,250.5 C166,251 172,258 175,267 C177,273 177.5,278 177,281 L175.5,281 C175,275 173,268 170.5,262 C168,256 163,252 157,250.5 Z"), solid("#5CE69D"))
    food(h, [(141.8, 261.2, 3.8, "#FF6B5E"), (144.5, 269.8, 2.9, "#FFA45C"), (151.4, 274.8, 2, "#7CF0B4")], -15)
    h.add("front", circle(161.8, 276.8, 3.3), solid("#62E7A4", .8))
    h.add("front", polyline("166.2,264.3 163.2,270.6 170.2,271.6", 2.3), solid(INK))
    h.add("front", circle(158.8, 255.2, 1.3), solid(INK))
    return h

def caution():
    h = Head()
    h.sil = parse("M216,289 C215.5,283 219,277.5 226,275 C234,272 245,272 253,276.5 L300,248 L332,214 L350,258 L318,285 "
                  "C300,300 275,315 255,322 C246,325.5 238,328.5 231,328.5 C224,328.5 219.5,325 219.5,320.5 "
                  "C220,315.5 224,313 230,311.5 C236,310 241,308.5 244,305 C247,301 246,296 242,294 "
                  "C236,291.5 228,292.5 222,292.5 C218.5,292.5 216.3,291.5 216,289 Z")
    h.add("back", ellipse(285.5, 298.5, 7, 8.8, -20), solid("#6A9E36"))
    h.add("back", ellipse(257, 267, 5.5, 11, 38), solid("#E07A28"))
    h.add("back", ellipse(248.5, 263, 5.5, 11, 12), solid("#F5AE3E"))
    h.add("back", parse("M222,293 C228,291.5 238,291 243,294.5 C246.5,297.5 245.5,304 241,307 C236,310.5 228,311.5 222,311 C219,307 219,297 222,293 Z"), solid("#2A1610"))
    h.add("body", h.sil, ("radial", (233, 283, 30), [(0, "#D9AA44"), (0.5, "#CFAA42"), (1, "#84BE43")]))
    h.add("body", parse("M214,318 C230,318 248,314 259,309 L267.5,301 L270.5,307 C285,300 300,292 310,284 L320,340 L210,340 Z"), solid("#78942F"))
    h.add("body", parse("M219,283 C222,277.5 230,275 238,275.5 C244,276 249,277.5 252,279 L251,280 C246,278.6 240,278 234,278.2 C227,278.5 222,280.5 219,283 Z"), solid("#E8C35E", .75))
    food(h, [(220.5, 303.5, 4.3, "#F0504A"), (229.5, 306, 3.4, "#F78A3A"), (237.5, 302.5, 2.3, "#F5A23A")], -12)
    h.add("front", stroke(parse("M230.5,280.6 Q236.5,279.2 242.5,281.7"), 2), solid("#1A1208"))
    h.add("front", circle(238.5, 286, 3.8), solid("#140C06"))
    h.add("front", circle(237.2, 284.9, 1.3), solid("#FFFFFF"))
    h.add("front", circle(223.5, 286.6, 1.3), solid("#1A1208"))
    h.add("front", circle(249.7, 286.2, 2.6), solid("#79C8F5"))
    h.add("front", circle(248.6, 285.2, 0.8), solid("#FFFFFF"))
    return h

def rest():
    h = Head()
    h.sil = parse("M272,150 L334,150 L316,186 C319,205 321,225 320,245 C319.5,258 315,268 308,273.5 C303,277.5 297,277 295.5,272.5 "
                  "C294.5,268 297,264 299.5,260 C302,256 303,250 300.5,246 C298,242 294,240.5 290,241.5 "
                  "C286,243 284,248 283,252 C281.5,257 279,260 275,260.5 C270,261 266.5,256 266.3,248 "
                  "C266.2,240 268,233 272.5,229 C275,226.5 278,225 280.5,223.5 C283,212 281,198 279,186 L272,150 Z")
    h.add("back", ellipse(322, 208.5, 6.5, 8, 20), solid("#707B35"))
    h.add("back", ellipse(279, 213.5, 5, 10.5, -20), solid("#D63C30"))
    h.add("back", ellipse(270.5, 219, 4.8, 11, -45), solid("#F2675A"))
    h.add("back", parse("M290,240 C296,239 302,244 303.5,250 C304.5,256 302,262 297,265 C292,267.5 285,265 282,260 C281,254 284,242 290,240 Z"), solid("#2A120E"))
    h.add("body", h.sil, ("radial", (279, 242, 25), [(0, "#DE6F4F"), (0.6, "#DC8461"), (1, "#8FAB49")]))
    h.add("body", parse("M303,150 L309,186 C312,215 313,245 307,262 C302,270 297,273 294,272 L296,282 L340,282 L340,150 Z"), solid("#8D5437", .9))
    h.add("body", parse("M268,250 C267.5,242 270,234 275,230 L276,231 C272.5,236 271.5,243 272,250 Z"), solid("#E8A27A", .6))
    food(h, [(296, 250, 3, "#F2614E"), (294.5, 258, 3.9, "#F05040")], 25)
    h.add("front", circle(294, 239, 4), solid("#F04A3C", .85))
    h.add("front", stroke(parse("M277.8,233 Q277.4,239 278.4,245.5"), 1.9), solid("#1A0C08"))
    h.add("front", circle(283.8, 240.5, 4.6), solid("#FFF6EE"))
    h.add("front", circle(284, 240.6, 1.9), solid("#140806"))
    h.add("front", circle(283.4, 240, 0.6), solid("#FFFFFF"))
    h.add("front", circle(275.2, 252.8, 1.25), solid("#1A0C08"))
    h.add("front", circle(286.5, 226, 2), solid("#73C2F2"))
    h.add("front", circle(291, 231, 2.8), solid("#73C2F2"))
    return h

HEADS = {"stable": stable, "fair": fair, "caution": caution, "rest": rest}


# ---------- 목 처리: 머리 모양 그대로인 부채꼴 ∪ 링 두께로 가늘어지는 띠 ----------
def polar(m, d, r):
    a = math.radians(m - d); return (C[0] + r * math.cos(a), C[1] + r * math.sin(a))

def neck_keep(m):
    p = skia.Path(); p.moveTo(*C)
    for k in range(25):
        p.lineTo(*polar(m, NECK_KEEP - (NECK_KEEP + 90) * k / 24, 220))
    p.close(); return p

def neck_taper(m, far=70):
    def radii(d):
        u = min(1, max(0, (d - NECK_KEEP) / (NECK_TAPER - NECK_KEEP))); u = u * u * (3 - 2 * u)
        return 56 + 15 * u, 114 - 14 * u
    ds = [NECK_KEEP - 1 + (far - NECK_KEEP + 1) * k / 48 for k in range(49)]
    p = skia.Path(); p.moveTo(*polar(m, ds[0], radii(ds[0])[1]))
    for d in ds[1:]: p.lineTo(*polar(m, d, radii(d)[1]))
    for d in reversed(ds): p.lineTo(*polar(m, d, radii(d)[0]))
    p.close(); return p

def build(t):
    h = HEADS[t]()
    m = MOUTH[t]
    dx, dy = C[0] - RING_C[t][0], C[1] - RING_C[t][1]
    shift = skia.Matrix.Translate(dx, dy)
    keep = skia.Op(neck_keep(m), neck_taper(m), skia.PathOp.kUnion_PathOp)
    sil = skia.Path(h.sil); sil.transform(shift)
    clip = skia.Op(sil, keep, skia.PathOp.kIntersect_PathOp)

    def place(path, paint, clip_to=None):
        p = skia.Path(path); p.transform(shift)
        if clip_to is not None: p = skia.Op(p, clip_to, skia.PathOp.kIntersect_PathOp)
        if paint[0] == "linear":
            x1, y1, x2, y2 = paint[1]; paint = ("linear", (x1 + dx, y1 + dy, x2 + dx, y2 + dy), paint[2])
        elif paint[0] == "radial":
            cx, cy, r = paint[1]; paint = ("radial", (cx + dx, cy + dy, r), paint[2])
        return to_d(p), paint

    back = [place(p, c) for p, c in h.back]
    body = [place(p, c, clip) for p, c in h.body]
    front = [place(p, c) for p, c in h.front]
    fade0 = polar(m, NECK_FADE[0], RING_R); fade1 = polar(m, NECK_FADE[0] - NECK_FADE[1], RING_R)
    return dict(mouth=m, back=back, body=body, front=front, fade=(fade0, fade1))


# ---------- 내보내기 ----------
def kf(v): return ("%.2f" % v).rstrip("0").rstrip(".") + "f"
def kc(c, a=1.0): return "0x%02X%s" % (round(a * 255), c.lstrip("#").upper())

def kpaint(p):
    if p[0] == "solid": return f"HeadPaint.Solid({kc(p[1], p[2])})"
    stops = ", ".join(kf(s) for s, _ in p[2]); cols = ", ".join(kc(c) for _, c in p[2])
    if p[0] == "linear":
        x1, y1, x2, y2 = p[1]
        return f"HeadPaint.Linear({kf(x1)}, {kf(y1)}, {kf(x2)}, {kf(y2)}, floatArrayOf({stops}), longArrayOf({cols}))"
    cx, cy, r = p[1]
    return f"HeadPaint.Radial({kf(cx)}, {kf(cy)}, {kf(r)}, floatArrayOf({stops}), longArrayOf({cols}))"

def kotlin(data):
    L = ["// 자동 생성 파일: scripts/art/gauge_heads_vector.py 로 다시 만듭니다. 직접 고치지 마세요.",
         "package com.digitscore.app.ui.components", "",
         "import com.digitscore.app.model.ScoreTier", "",
         "/** 지수 게이지 도룡뇽 머리 4종의 벡터 그림 (게이지 좌표, 입이 [HeadArt.mouth] 각도에 놓인 자세). */",
         "internal object SalamanderHeadArt {",
         "    val heads: Map<ScoreTier, HeadArt> by lazy {", "        mapOf("]
    names = {"stable": "STABLE", "fair": "FAIR", "caution": "CAUTION", "rest": "REST"}
    for t, d in data.items():
        (f0x, f0y), (f1x, f1y) = d["fade"]
        L.append(f"            ScoreTier.{names[t]} to HeadArt(")
        L.append(f"                mouth = {kf(d['mouth'])},")
        L.append(f"                fadeFrom = floatArrayOf({kf(f0x)}, {kf(f0y)}), fadeTo = floatArrayOf({kf(f1x)}, {kf(f1y)}),")
        for layer in ("back", "body", "front"):
            L.append(f"                {layer} = listOf(")
            for path, paint in d[layer]:
                L.append(f'                    HeadPart("{path}", {kpaint(paint)}),')
            L.append("                ),")
        L.append("            ),")
    L += ["        )", "    }", "}", ""]
    return "\n".join(L)

def svg(t, d):
    """미리보기 SVG (회전 전, 게이지 좌표)"""
    defs, els, n = [], [], 0
    def fill(p):
        nonlocal n
        if p[0] == "solid": return f'fill="{p[1]}" fill-opacity="{p[2]}"'
        n += 1; gid = f"g{t}{n}"
        stops = "".join(f'<stop offset="{s}" stop-color="{c}"/>' for s, c in p[2])
        if p[0] == "linear":
            x1, y1, x2, y2 = p[1]
            defs.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}">{stops}</linearGradient>')
        else:
            cx, cy, r = p[1]
            defs.append(f'<radialGradient id="{gid}" gradientUnits="userSpaceOnUse" cx="{cx}" cy="{cy}" r="{r}">{stops}</radialGradient>')
        return f'fill="url(#{gid})"'
    (x0, y0), (x1, y1) = d["fade"]
    defs.append(f'<linearGradient id="f{t}" gradientUnits="userSpaceOnUse" x1="{x0}" y1="{y0}" x2="{x1}" y2="{y1}"><stop offset="0" stop-color="#000"/><stop offset="1" stop-color="#fff"/></linearGradient>'
                f'<mask id="m{t}" maskUnits="userSpaceOnUse" x="0" y="0" width="432" height="432"><rect width="432" height="432" fill="url(#f{t})"/></mask>')
    els += [f'<path d="{p}" {fill(c)}/>' for p, c in d["back"]]
    els.append(f'<g mask="url(#m{t})">' + "".join(f'<path d="{p}" {fill(c)}/>' for p, c in d["body"]) + "</g>")
    els += [f'<path d="{p}" {fill(c)}/>' for p, c in d["front"]]
    return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 432 432"><defs>' + "".join(defs) + "</defs>" + "".join(els) + "</svg>"

if __name__ == "__main__":
    data = {t: build(t) for t in HEADS}
    open(OUT, "w").write(kotlin(data))
    print("wrote", OUT, os.path.getsize(OUT), "bytes")
    if len(sys.argv) > 1:
        os.makedirs(sys.argv[1], exist_ok=True)
        for t, d in data.items():
            open(os.path.join(sys.argv[1], f"head_{t}.svg"), "w").write(svg(t, d))
