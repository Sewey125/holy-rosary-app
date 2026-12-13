"""Draws the 20 mystery pictures as simple vector scenes (400x240) and writes
SVG (for preview) and Android VectorDrawable XML."""
import math, re, random, sys, os

W, H = 400, 240

def f(v): return ("%.1f" % v).rstrip('0').rstrip('.')

class T:
    """Affine transform: rotate (deg), scale, flip, translate."""
    def __init__(self, ox=0, oy=0, s=1.0, rot=0.0, flip=False):
        self.ox, self.oy, self.s, self.flip = ox, oy, s, flip
        self.c, self.sn = math.cos(math.radians(rot)), math.sin(math.radians(rot))
    def p(self, x, y):
        if self.flip: x = -x
        x, y = x * self.s, y * self.s
        return self.ox + x * self.c - y * self.sn, self.oy + x * self.sn + y * self.c

ID = T()

def tpath(d, t=ID):
    """Transform a path using only absolute M L C Q Z commands."""
    out = []
    for cmd, args in re.findall(r'([MLCQZ])([^MLCQZ]*)', d):
        nums = [float(n) for n in re.findall(r'-?\d+(?:\.\d+)?', args)]
        pts = []
        for i in range(0, len(nums), 2):
            x, y = t.p(nums[i], nums[i + 1])
            pts.append(f(x) + "," + f(y))
        out.append(cmd + " ".join(pts))
    return " ".join(out)

def circle(cx, cy, r, t=ID):
    cx, cy = t.p(cx, cy); r *= t.s
    return f"M{f(cx-r)},{f(cy)} A{f(r)},{f(r)} 0 1,0 {f(cx+r)},{f(cy)} A{f(r)},{f(r)} 0 1,0 {f(cx-r)},{f(cy)} Z"

def ellipse(cx, cy, rx, ry, t=ID):
    cx, cy = t.p(cx, cy); rx *= t.s; ry *= t.s
    return f"M{f(cx-rx)},{f(cy)} A{f(rx)},{f(ry)} 0 1,0 {f(cx+rx)},{f(cy)} A{f(rx)},{f(ry)} 0 1,0 {f(cx-rx)},{f(cy)} Z"

def poly(pts, t=ID):
    q = [t.p(x, y) for x, y in pts]
    return "M" + " L".join(f(x) + "," + f(y) for x, y in q) + " Z"

def rect(x, y, w, h, t=ID):
    return poly([(x, y), (x + w, y), (x + w, y + h), (x, y + h)], t)

class Scene:
    def __init__(self, name):
        self.name, self.items = name, []
    def fill(self, d, color, op=1.0):
        self.items.append(dict(d=d, fill=color, op=op)); return self
    def stroke(self, d, color, w, op=1.0):
        self.items.append(dict(d=d, stroke=color, sw=w, op=op)); return self

# ---------- palettes ----------
GOLD, GOLD_D, CREAM, WHITE = "#E8C15A", "#B8902E", "#F7EED8", "#FFFFFF"
SKIN = "#F1D7B5"
MARY = "#3F72B8"
PAL = {
    "joy": dict(bg="#1B3160", bg2="#274A84", ground="#14254A"),
    "sor": dict(bg="#2B1330", bg2="#4B1E3E", ground="#1E0C20"),
    "glo": dict(bg="#2A2160", bg2="#45378F", ground="#1E1748"),
    "lum": dict(bg="#0C4552", bg2="#17707E", ground="#08323C"),
}

# ---------- common pieces ----------
def background(s, pal, glow=(200, 90), glow_color=CREAM, glow_r=150):
    s.fill(rect(0, 0, W, H), pal["bg"])
    s.fill(ellipse(200, 260, 330, 170), pal["bg2"], 0.55)
    for i in range(7):
        s.fill(circle(glow[0], glow[1], glow_r * (1 - i * 0.13)), glow_color, 0.05)

def stars(s, n, seed, y_max=120, color=CREAM, avoid=None):
    rnd = random.Random(seed)
    for _ in range(n):
        x, y = rnd.uniform(10, 390), rnd.uniform(8, y_max)
        if avoid and (x - avoid[0]) ** 2 + (y - avoid[1]) ** 2 < avoid[2] ** 2:
            continue
        s.fill(circle(x, y, rnd.uniform(0.8, 1.8)), color, rnd.uniform(0.4, 0.9))

def rays(s, cx, cy, n, r1, r2, half_deg, color, op, start=0, span=360):
    for i in range(n):
        a = math.radians(start + span * i / n)
        h = math.radians(half_deg)
        pts = [(cx + r1 * math.cos(a - h), cy + r1 * math.sin(a - h)),
               (cx + r2 * math.cos(a - h * 1.6), cy + r2 * math.sin(a - h * 1.6)),
               (cx + r2 * math.cos(a + h * 1.6), cy + r2 * math.sin(a + h * 1.6)),
               (cx + r1 * math.cos(a + h), cy + r1 * math.sin(a + h))]
        s.fill(poly(pts), color, op)

def star(s, cx, cy, r, color=GOLD, points=8, inner=0.35, op=1.0):
    pts = []
    for i in range(points * 2):
        rr = r if i % 2 == 0 else r * inner
        a = math.pi * i / points - math.pi / 2
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    s.fill(poly(pts), color, op)

def halo(s, x, y, r, op=0.9):
    s.fill(circle(x, y, r), GOLD, op)
    s.stroke(circle(x, y, r), "#FFF1B8", 1.2, 0.8)

def figure(s, t, mantle=MARY, robe=CREAM, with_halo=True, halo_op=0.9):
    """Robed standing figure: feet at (0,0), head top near y=-100."""
    if with_halo:
        hx, hy = t.p(0, -84)
        halo(s, hx, hy, 15 * t.s, halo_op)
    s.fill(tpath("M-10,-72 L10,-72 L20,0 L-20,0 Z", t), robe)
    s.fill(tpath("M0,-98 C-14,-98 -17,-84 -15,-72 C-25,-50 -31,-22 -35,0 L-17,0 C-14,-24 -11,-48 -8,-66 "
                 "L8,-66 C11,-48 14,-24 17,0 L35,0 C31,-22 25,-50 15,-72 C17,-84 14,-98 0,-98 Z", t), mantle)
    s.fill(ellipse(0, -83, 7, 9, t), SKIN)

def dove(s, t, body=WHITE, wing2="#D9DEE8"):
    s.fill(tpath("M-6,-2 C-22,-20 -34,-36 -52,-42 C-42,-24 -32,-8 -18,4 Z", t), wing2)
    s.fill(tpath("M-36,6 C-20,-6 10,-8 28,-4 C38,-2 44,2 46,6 C40,9 34,9 30,11 "
                 "C14,20 -12,18 -28,12 L-50,20 L-44,6 Z", t), body)
    s.fill(circle(34, 0, 8, t), body)
    s.fill(tpath("M41,-1 L52,3 L41,6 Z", t), GOLD)
    s.fill(tpath("M-12,2 C-16,-26 -6,-50 16,-62 C10,-40 12,-18 10,0 Z", t), body)
    s.fill(circle(36, -1, 1.4, t), "#2A2A2A")

def lily(s, t, color=WHITE):
    s.stroke(tpath("M0,0 C2,-30 -2,-60 0,-92", t), "#4E8A4B", 3 * t.s)
    s.fill(tpath("M0,-30 C10,-40 22,-42 30,-38 C20,-34 10,-30 0,-24 Z", t), "#5E9C5A")
    s.fill(tpath("M0,-52 C-10,-62 -22,-64 -30,-60 C-20,-56 -10,-52 0,-46 Z", t), "#5E9C5A")
    for ang in (-35, 0, 35):
        tt = T(*t.p(0, -92), s=t.s, rot=ang)
        s.fill(tpath("M0,0 C-9,-8 -10,-24 0,-34 C10,-24 9,-8 0,0 Z", tt), color)
    s.fill(circle(0, -96, 3, t), GOLD)

def chalice(s, t, color=GOLD, shade=GOLD_D):
    s.fill(tpath("M-26,-64 L26,-64 C24,-38 13,-27 0,-25 C-13,-27 -24,-38 -26,-64 Z", t), color)
    s.fill(tpath("M-26,-64 L-14,-64 C-14,-44 -8,-32 0,-25 C-13,-27 -24,-38 -26,-64 Z", t), shade, 0.6)
    s.fill(tpath("M-4,-25 L4,-25 L5,-8 L-5,-8 Z", t), color)
    s.fill(ellipse(0, -16, 8, 4, t), shade)
    s.fill(tpath("M-24,0 C-20,-8 -8,-10 0,-10 C8,-10 20,-8 24,0 Z", t), color)

def host(s, cx, cy, r):
    s.fill(circle(cx, cy, r), CREAM)
    s.stroke(circle(cx, cy, r * 0.82), GOLD_D, 1, 0.6)
    s.stroke(f"M{f(cx)},{f(cy-r*0.5)} L{f(cx)},{f(cy+r*0.5)} M{f(cx-r*0.35)},{f(cy-r*0.15)} L{f(cx+r*0.35)},{f(cy-r*0.15)}", GOLD_D, 1.4, 0.8)

def cross(s, cx, top, h, w, thick, color, op=1.0, rot=0):
    t = T(cx, top, rot=rot)
    s.fill(rect(-thick / 2, 0, thick, h, t), color, op)
    s.fill(rect(-w / 2, h * 0.24, w, thick, t), color, op)

def flame(s, t, outer="#F08A24", inner="#FFD45C"):
    s.fill(tpath("M0,0 C-11,-3 -13,-18 -7,-28 C-5,-22 -2,-20 0,-20 C-2,-31 2,-41 9,-48 "
                 "C6,-37 13,-27 13,-16 C13,-6 8,0 0,0 Z", t), outer)
    s.fill(tpath("M0,-2 C-6,-4 -7,-12 -3,-18 C-1,-14 1,-14 2,-14 C2,-21 4,-26 7,-30 "
                 "C6,-23 9,-17 8,-10 C8,-5 5,-2 0,-2 Z", t), inner)

def cloud(s, cx, cy, sc, color=CREAM, op=0.95):
    for dx, dy, r in ((-30, 4, 16), (-12, -6, 20), (10, -10, 22), (30, 0, 17), (0, 8, 18), (-22, 10, 13), (22, 10, 14)):
        s.fill(circle(cx + dx * sc, cy + dy * sc, r * sc), color, op)

def crown(s, cx, base, w, h, color=GOLD, jewel="#C0303A"):
    x0 = cx - w / 2
    pts = [(x0, base), (x0, base - h * 0.55), (x0 + w * 0.18, base - h * 0.3), (x0 + w * 0.32, base - h),
           (cx, base - h * 0.45), (x0 + w * 0.68, base - h), (x0 + w * 0.82, base - h * 0.3),
           (x0 + w, base - h * 0.55), (x0 + w, base)]
    s.fill(poly(pts), color)
    s.fill(rect(x0, base - h * 0.2, w, h * 0.2), GOLD_D)
    for px, py in ((x0 + w * 0.32, base - h), (x0 + w * 0.68, base - h), (x0, base - h * 0.55), (x0 + w, base - h * 0.55)):
        s.fill(circle(px, py, w * 0.05), CREAM)
    for jx in (0.2, 0.5, 0.8):
        s.fill(circle(x0 + w * jx, base - h * 0.1, w * 0.045), jewel if jx != 0.5 else "#2F6FD0")

def hills(s, color, y=190, op=1.0):
    s.fill(f"M0,{y} C80,{y-22} 140,{y-8} 200,{y-14} C270,{y-22} 330,{y-6} 400,{y-18} L400,240 L0,240 Z", color, op)

# ---------- the 20 scenes ----------
def annunciation():
    s = Scene("annunciation"); p = PAL["joy"]; background(s, p, (300, 40), CREAM, 170)
    s.fill(poly([(330, 0), (400, 0), (230, 240), (120, 240)]), CREAM, 0.10)
    s.fill(poly([(345, 0), (385, 0), (205, 240), (150, 240)]), CREAM, 0.08)
    rays(s, 300, 40, 16, 20, 70, 3, GOLD, 0.35)
    dove(s, T(300, 44, 0.62, rot=20, flip=True))
    hills(s, p["ground"], 205)
    figure(s, T(150, 205, 1.25))
    s.fill(poly([(224, 205), (246, 205), (240, 176), (230, 176)]), "#A9784A")
    lily(s, T(235, 178, 0.75))
    return s

def visitation():
    s = Scene("visitation"); p = PAL["joy"]; background(s, p, (200, 70), CREAM, 150)
    stars(s, 18, 2, 80)
    s.fill("M0,190 C70,150 130,150 190,175 C260,140 330,140 400,170 L400,240 L0,240 Z", "#1F3D70")
    s.fill(poly([(300, 168), (344, 168), (344, 140), (322, 124), (300, 140)]), "#C9A878")
    s.fill(rect(316, 150, 12, 18), "#5A3E28")
    hills(s, p["ground"], 210)
    figure(s, T(168, 210, 1.2, rot=7), mantle=MARY)
    figure(s, T(238, 210, 1.2, rot=-7, flip=True), mantle="#8E4A3A", robe="#E8D3B0")
    return s

def nativity():
    s = Scene("nativity"); p = PAL["joy"]; background(s, p, (200, 40), CREAM, 120)
    stars(s, 40, 3, 110, avoid=(200, 40, 40))
    rays(s, 200, 40, 24, 8, 210, 1.2, CREAM, 0.12)
    star(s, 200, 40, 18, GOLD, 8, 0.3)
    s.fill(circle(200, 40, 5), WHITE)
    hills(s, p["ground"], 200)
    s.fill(poly([(100, 118), (200, 70), (300, 118), (290, 124), (200, 80), (110, 124)]), "#7A5230")
    s.fill(rect(118, 118, 9, 82), "#6A4628"); s.fill(rect(273, 118, 9, 82), "#6A4628")
    for i in range(7):
        s.fill(circle(200, 168, 60 - i * 7), GOLD, 0.06)
    s.fill(poly([(160, 176), (240, 176), (228, 200), (172, 200)]), "#8A5D34")
    s.fill("M156,178 C170,160 230,160 244,178 Z", "#E2B95A")
    s.fill(ellipse(200, 166, 16, 8), CREAM)
    s.fill(circle(186, 164, 6), SKIN)
    halo(s, 186, 164, 10, 0.5); s.fill(circle(186, 164, 6), SKIN)
    figure(s, T(140, 200, 0.85), mantle=MARY)
    figure(s, T(262, 200, 0.85, flip=True), mantle="#7A5636", robe="#D8C29C")
    return s

def presentation():
    s = Scene("presentation"); p = PAL["joy"]; background(s, p, (200, 100), GOLD, 160)
    s.fill(poly([(110, 70), (200, 30), (290, 70)]), "#E6D6B2")
    s.fill(rect(110, 70, 180, 10), "#D7C49C")
    for x in (122, 158, 230, 266):
        s.fill(rect(x, 80, 12, 96), "#EFE3C6"); s.fill(rect(x - 3, 80, 18, 5), "#D7C49C")
    s.fill("M186,176 L186,120 C186,100 214,100 214,120 L214,176 Z", "#0E1C3A")
    for i in range(5):
        s.fill(circle(200, 128, 22 - i * 4), GOLD, 0.12)
    s.fill(rect(194, 128, 12, 20), CREAM); s.fill(circle(200, 122, 4), "#FFD45C")
    s.fill(rect(96, 176, 208, 8), "#D7C49C"); s.fill(rect(84, 184, 232, 8), "#C9B58C")
    s.fill(rect(0, 192, 400, 48), p["ground"])
    dove(s, T(60, 178, 0.45, flip=False), body="#EDE7DD")
    dove(s, T(340, 178, 0.45, flip=True), body="#EDE7DD")
    return s

def finding():
    s = Scene("finding"); p = PAL["joy"]; background(s, p, (200, 100), GOLD, 150)
    s.fill("M60,240 L60,80 C60,20 340,20 340,80 L340,240 Z", "#2E4E86", 0.7)
    s.fill("M90,240 L90,90 C90,40 310,40 310,90 L310,240 Z", "#14254A", 0.8)
    for x in (70, 320):
        s.fill(rect(x - 8, 70, 16, 170), "#E6D6B2")
    s.fill(rect(0, 200, 400, 40), "#3A2A20")
    figure(s, T(200, 200, 0.9), mantle="#C7463F", robe=CREAM)
    s.fill(poly([(110, 178), (150, 170), (150, 182), (110, 190)]), CREAM)
    s.fill(circle(108, 184, 5), "#C9A878"); s.fill(circle(152, 176, 5), "#C9A878")
    figure(s, T(120, 202, 0.95, flip=False), mantle="#6E5A8A", robe="#D8C29C", with_halo=False)
    figure(s, T(286, 202, 0.95, flip=True), mantle="#5A6E5A", robe="#D8C29C", with_halo=False)
    return s

def agony():
    s = Scene("agony"); p = PAL["sor"]; background(s, p, (300, 50), CREAM, 120)
    stars(s, 25, 6, 110, avoid=(300, 50, 60))
    s.fill(circle(300, 50, 22), "#F4E9C8"); s.fill(circle(311, 44, 20), p["bg"])
    s.fill("M0,200 C40,186 70,190 100,196 L100,240 L0,240 Z", "#1A0A1C")
    s.stroke("M40,200 C44,160 30,130 50,100", "#3A2A1E", 7)
    for (x, y) in ((50, 100), (34, 118), (62, 120), (40, 140), (58, 92)):
        s.fill(ellipse(x, y, 14, 7), "#4F6A3E", 0.9)
    s.fill("M150,240 C150,190 170,160 220,150 C270,146 300,170 310,240 Z", "#4A3530")
    for i in range(6):
        s.fill(circle(230, 112, 50 - i * 7), GOLD, 0.08)
    rays(s, 230, 112, 14, 26, 90, 2.5, GOLD, 0.25)
    chalice(s, T(230, 150, 0.85))
    s.fill(rect(0, 228, 400, 12), "#14060F")
    return s

def scourging():
    s = Scene("scourging"); p = PAL["sor"]; background(s, p, (200, 80), "#E7A0A8", 150)
    s.fill(rect(0, 196, 400, 44), "#3A1420")
    s.fill(rect(176, 40, 48, 156), "#D9CFC0")
    s.fill(rect(186, 40, 8, 156), WHITE, 0.4)
    s.fill(rect(168, 30, 64, 14), "#C4B8A6"); s.fill(rect(166, 188, 68, 12), "#C4B8A6")
    for y in (96, 108):
        s.stroke(f"M170,{y} C190,{y+8} 210,{y+8} 230,{y}", "#9C7444", 5)
    s.stroke("M232,104 C250,120 246,150 262,170", "#9C7444", 4)
    s.stroke("M100,90 L140,150", "#6B4226", 6)
    for dx, dy in ((0, 0), (8, 4), (-6, 6)):
        s.stroke(f"M140,150 C{150+dx},{170+dy} {148+dx},{186+dy} {160+dx},{196+dy}", "#6B4226", 2)
    for x, y in ((150, 198), (162, 200), (246, 192), (258, 198), (234, 200)):
        s.fill(circle(x, y, 2.4), "#A3283A")
    return s

def crowning():
    s = Scene("crowning"); p = PAL["sor"]; background(s, p, (200, 110), "#C77C9A", 150)
    s.fill("M70,240 C90,170 140,150 200,150 C260,150 310,170 330,240 Z", "#6E2448")
    s.fill("M120,240 C140,190 170,176 200,176 C230,176 260,190 280,240 Z", "#8A2E58")
    s.stroke("M300,40 L250,200", "#9C8A5A", 5)
    for i in range(8):
        s.fill(circle(200, 105, 70 - i * 8), GOLD, 0.05)
    s.stroke(ellipse(200, 105, 70, 24), "#5A3A1E", 9)
    s.stroke(ellipse(200, 105, 70, 24), "#7A5430", 4)
    rnd = random.Random(8)
    for i in range(26):
        a = 2 * math.pi * i / 26 + rnd.uniform(-0.1, 0.1)
        x, y = 200 + 70 * math.cos(a), 105 + 24 * math.sin(a)
        ox, oy = math.cos(a + rnd.uniform(-1, 1)), math.sin(a + rnd.uniform(-1, 1)) - 0.6
        s.stroke(f"M{f(x)},{f(y)} L{f(x+ox*11)},{f(y+oy*11)}", "#4A2E16", 2.2)
    s.stroke(tpath("M134,96 C150,126 250,126 266,96", ID), "#7A5430", 6)
    return s

def carrying():
    s = Scene("carrying"); p = PAL["sor"]; background(s, p, (300, 60), "#E7A0A8", 140)
    for x, w, h in ((20, 40, 34), (60, 28, 50), (92, 46, 30), (330, 50, 40), (372, 24, 56)):
        s.fill(rect(x, 150 - h, w, h + 10), "#3C2040")
    s.fill("M0,240 L0,190 C100,180 200,130 400,100 L400,240 Z", "#5A3A30")
    s.fill("M0,240 L0,210 C120,200 220,160 400,130 L400,240 Z", "#3E2620")
    for i, (x, y) in enumerate(((70, 206), (110, 200), (150, 190), (190, 178))):
        s.fill(ellipse(x, y, 5, 3), "#2A1612", 0.8)
    cross(s, 250, 30, 170, 110, 16, "#7A4E2A", rot=-28)
    cross(s, 252, 32, 170, 110, 6, "#A06A3A", 0.7, rot=-28)
    return s

def crucifixion():
    s = Scene("crucifixion"); p = PAL["sor"]; background(s, p, (200, 60), "#E79A7A", 170)
    s.fill(rect(0, 120, 400, 70), "#7A2A2A", 0.25)
    s.fill("M40,240 C110,170 160,150 200,148 C240,150 290,170 360,240 Z", "#1E0C18")
    for x, top, h, w in ((120, 110, 70, 44), (280, 110, 70, 44)):
        cross(s, x, top, h, w, 6, "#3C1E24")
    for i in range(6):
        s.fill(circle(200, 64, 46 - i * 6), GOLD, 0.09)
    cross(s, 200, 26, 126, 84, 10, "#2A1218")
    s.fill(rect(188, 30, 24, 10), CREAM, 0.9)
    s.stroke("M192,35 L208,35", "#7A2A2A", 1.4)
    return s

def resurrection():
    s = Scene("resurrection"); p = PAL["glo"]; background(s, p, (230, 120), GOLD, 190)
    rays(s, 230, 120, 22, 30, 260, 3, GOLD, 0.22)
    s.fill(circle(230, 120, 36), "#FFE9A6"); s.fill(circle(230, 120, 26), WHITE, 0.8)
    s.fill("M90,240 C90,150 140,110 210,108 C290,108 330,160 340,240 Z", "#6A5A80")
    s.fill("M110,240 C120,170 160,140 210,140 C270,140 300,180 310,240 Z", "#57486E")
    s.fill("M180,240 L180,190 C180,160 250,160 250,190 L250,240 Z", "#1A1430")
    s.fill(circle(285, 210, 30), "#7C6C92"); s.fill(circle(285, 210, 22), "#8A7AA0")
    for x in (60, 340):
        lily(s, T(x, 240, 0.8))
    return s

def ascension():
    s = Scene("ascension"); p = PAL["glo"]; background(s, p, (200, 40), GOLD, 190)
    rays(s, 200, 30, 26, 20, 240, 2.5, GOLD, 0.2)
    for i in range(6):
        s.fill(circle(200, 50, 40 - i * 6), WHITE, 0.1)
    cloud(s, 200, 86, 1.6)
    s.fill("M0,240 C100,210 150,190 200,188 C250,190 300,210 400,240 Z", "#3A4E30")
    s.fill(ellipse(188, 196, 6, 10), "#1E2A18"); s.fill(ellipse(212, 196, 6, 10), "#1E2A18")
    figure(s, T(70, 236, 0.8), mantle=MARY, with_halo=True, halo_op=0.5)
    figure(s, T(330, 236, 0.8, flip=True), mantle="#8E4A3A", robe="#E8D3B0", with_halo=False)
    return s

def pentecost():
    s = Scene("pentecost"); p = PAL["glo"]; background(s, p, (200, 50), GOLD, 160)
    rays(s, 200, 50, 20, 30, 200, 3, GOLD, 0.25)
    dove(s, T(200, 56, 0.7))
    for i in range(7):
        x = 60 + i * 47
        y = 200 - 30 * math.sin(math.pi * i / 6)
        flame(s, T(x, y, 0.8))
    s.fill(rect(0, 214, 400, 26), p["ground"])
    return s

def assumption():
    s = Scene("assumption"); p = PAL["glo"]; background(s, p, (200, 100), "#BFD3FF", 180)
    stars(s, 30, 14, 230, avoid=(200, 110, 70))
    rays(s, 200, 110, 24, 50, 220, 2, GOLD, 0.18)
    cloud(s, 120, 214, 1.1, op=0.8); cloud(s, 280, 214, 1.1, op=0.8)
    s.fill("M150,196 C170,216 230,216 250,196 C232,206 168,206 150,196 Z", GOLD)
    figure(s, T(200, 196, 1.3), mantle=MARY)
    for i in range(12):
        a = math.pi + math.pi * i / 11
        star(s, 200 + 64 * math.cos(a), 72 + 40 * math.sin(a), 5, GOLD, 5, 0.45)
    return s

def coronation():
    s = Scene("coronation"); p = PAL["glo"]; background(s, p, (200, 110), GOLD, 190)
    rays(s, 200, 110, 30, 40, 240, 2.2, GOLD, 0.2)
    for i in range(12):
        a = 2 * math.pi * i / 12 - math.pi / 2
        star(s, 200 + 92 * math.cos(a), 110 + 78 * math.sin(a), 7, CREAM, 5, 0.45)
    s.fill(circle(200, 110, 58), "#5A4AA0", 0.6)
    crown(s, 200, 142, 104, 70)
    cloud(s, 200, 222, 1.5, op=0.6)
    return s

def baptism():
    s = Scene("baptism"); p = PAL["lum"]; background(s, p, (200, 40), WHITE, 160)
    rays(s, 200, 30, 16, 20, 200, 3, CREAM, 0.18)
    dove(s, T(200, 44, 0.6))
    s.fill("M0,170 C60,150 120,160 200,166 C280,160 340,150 400,170 L400,240 L0,240 Z", "#3F8C7A")
    s.fill(rect(0, 186, 400, 54), "#1F6E8A")
    for y in (196, 210, 224):
        s.stroke(f"M0,{y} C40,{y-6} 60,{y+6} 100,{y} C140,{y-6} 160,{y+6} 200,{y} C240,{y-6} 260,{y+6} 300,{y} C340,{y-6} 360,{y+6} 400,{y}",
                 "#9FD8E6", 2, 0.6)
    t = T(200, 120, 1.0)
    s.fill(tpath("M-28,-6 C-26,-30 26,-30 28,-6 L8,12 L-8,12 Z", t), "#F3E2C2")
    for dx in (-18, -9, 0, 9, 18):
        s.stroke(tpath(f"M0,10 L{dx},-24", t), "#C9A878", 1.6)
    for i, y in enumerate((140, 154, 168)):
        s.fill(tpath("M0,0 C-4,6 -4,10 0,10 C4,10 4,6 0,0 Z", T(200 + (i - 1) * 6, y, 1.3)), "#BEEBF6")
    return s

def cana():
    s = Scene("cana"); p = PAL["lum"]; background(s, p, (200, 90), GOLD, 160)
    s.fill(rect(0, 196, 400, 44), "#4A3324")
    for i, x in enumerate((90, 160, 240, 310)):
        h = 82 if i % 2 == 0 else 92
        top = 196 - h
        s.fill(f"M{x-24},196 C{x-34},{196-h*0.5} {x-26},{top+10} {x-16},{top} L{x+16},{top} C{x+26},{top+10} {x+34},{196-h*0.5} {x+24},196 Z", "#C9B394")
        s.fill(rect(x - 18, top - 6, 36, 8), "#B39B7A")
        s.stroke(f"M{x-28},{196-h*0.45} L{x+28},{196-h*0.45}", "#A88A66", 2, 0.6)
        if i in (1, 2):
            s.fill(ellipse(x, top + 1, 16, 4), "#7A1E3A")
    s.fill("M262,58 C258,72 262,84 274,88 L300,88 C312,84 314,70 308,58 Z", "#B07A4A")
    s.fill(rect(266, 52, 40, 8), "#9C6A3C")
    s.stroke("M308,66 C322,66 322,82 306,84", "#9C6A3C", 4)
    s.stroke("M262,62 C250,70 244,88 242,104", "#8E2448", 5, 0.95)
    for cx in (186, 206):
        s.stroke(circle(cx, 46, 13), GOLD, 4)
    star(s, 196, 22, 5, CREAM, 4, 0.4, 0.8)
    return s

def proclamation():
    s = Scene("proclamation"); p = PAL["lum"]; background(s, p, (300, 70), GOLD, 160)
    rays(s, 300, 70, 18, 26, 160, 3, GOLD, 0.2)
    s.fill(circle(300, 70, 24), "#FFE9A6")
    s.fill("M0,150 C80,120 160,124 240,150 L240,240 L0,240 Z", "#2E6A50")
    s.fill(rect(0, 160, 400, 80), "#1E6A86")
    for y in (176, 196, 216):
        s.stroke(f"M0,{y} C50,{y-5} 70,{y+5} 120,{y} C170,{y-5} 190,{y+5} 240,{y} C290,{y-5} 310,{y+5} 360,{y} C380,{y-3} 390,{y} 400,{y}",
                 "#9FD8E6", 1.6, 0.5)
    s.fill("M250,176 L330,176 L318,192 L262,192 Z", "#7A4E2A")
    s.stroke("M290,176 L290,120", "#5A3A1E", 3)
    s.fill("M292,124 L292,170 L324,170 Z", CREAM)
    for i, x in enumerate((40, 62, 84, 106, 128, 150, 172)):
        y = 150 - 10 * math.sin(math.pi * i / 6) - 2
        s.fill(circle(x, y - 10, 5), "#E3C9A0"); s.fill(poly([(x - 7, y + 8), (x - 5, y - 5), (x + 5, y - 5), (x + 7, y + 8)]), "#B07A4A" if i % 2 else "#4E6E9E")
    return s

def transfiguration():
    s = Scene("transfiguration"); p = PAL["lum"]; background(s, p, (200, 60), WHITE, 190)
    rays(s, 200, 60, 28, 26, 240, 2.4, WHITE, 0.22)
    s.fill("M0,240 L120,120 L170,150 L200,90 L250,140 L300,110 L400,240 Z", "#2C5A50")
    s.fill("M120,240 L200,90 L280,240 Z", "#3E7266", 0.7)
    for i in range(7):
        s.fill(circle(200, 60, 56 - i * 7), WHITE, 0.12)
    cloud(s, 200, 22, 1.0, WHITE, 0.45)
    figure(s, T(200, 96, 0.78), mantle=WHITE, robe="#E4EEF8", halo_op=1.0)
    s.stroke(tpath("M0,-98 C-14,-98 -17,-84 -15,-72 C-25,-50 -31,-22 -35,0 L35,0 C31,-22 25,-50 15,-72 C17,-84 14,-98 0,-98 Z", T(200, 96, 0.78)), GOLD, 1.5, 0.9)
    return s

def eucharist():
    s = Scene("eucharist"); p = PAL["lum"]; background(s, p, (200, 70), GOLD, 170)
    rays(s, 200, 62, 26, 30, 220, 2.6, GOLD, 0.28)
    s.fill(rect(60, 196, 280, 44), "#E9DFC9"); s.fill(rect(60, 196, 280, 6), "#C9B58C")
    chalice(s, T(200, 196, 1.3))
    host(s, 200, 62, 26)
    for side in (-1, 1):
        x = 200 + side * 105
        s.stroke(f"M{x},196 C{x+side*4},170 {x-side*2},150 {x+side*6},126", "#C9A24A", 2.4)
        for k in range(6):
            yy = 128 + k * 9
            s.fill(ellipse(x + side * 6 - 5, yy, 4, 7, T()), "#E0B85A")
            s.fill(ellipse(x + side * 6 + 5, yy + 3, 4, 7), "#E0B85A")
    for k, (dx, dy) in enumerate(((0, 0), (9, 0), (-9, 0), (4, 8), (-4, 8), (0, 16))):
        s.fill(circle(120 + dx, 172 + dy, 6), "#6A2A6E")
    return s

SCENES = [annunciation, visitation, nativity, presentation, finding,
          agony, scourging, crowning, carrying, crucifixion,
          resurrection, ascension, pentecost, assumption, coronation,
          baptism, cana, proclamation, transfiguration, eucharist]

def to_svg(s, standalone=True):
    parts = []
    for it in s.items:
        if "fill" in it:
            parts.append(f'<path d="{it["d"]}" fill="{it["fill"]}" fill-opacity="{it["op"]}"/>')
        else:
            parts.append(f'<path d="{it["d"]}" fill="none" stroke="{it["stroke"]}" stroke-width="{it["sw"]}" stroke-opacity="{it["op"]}" stroke-linecap="round" stroke-linejoin="round"/>')
    body = "\n".join(parts)
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}">{body}</svg>' if standalone else body

def to_vector(s):
    parts = []
    for it in s.items:
        if "fill" in it:
            parts.append(f'    <path android:fillColor="{it["fill"]}" android:fillAlpha="{it["op"]:.2f}" android:pathData="{it["d"]}" />')
        else:
            parts.append(f'    <path android:strokeColor="{it["stroke"]}" android:strokeAlpha="{it["op"]:.2f}" android:strokeWidth="{it["sw"]}" '
                         f'android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{it["d"]}" />')
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated by tools/mystery_art.py; edit there. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{W}dp" android:height="{H}dp"\n    android:viewportWidth="{W}" android:viewportHeight="{H}">\n'
            + "\n".join(parts) + "\n</vector>\n")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "."
    scenes = [fn() for fn in SCENES]
    cols = 4
    sheet = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {cols*(W+10)} {cols*(W+10)}" width="{cols*(W+10)}" height="{cols*(W+10)}"><rect width="100%" height="100%" fill="#888"/>']
    for i, s in enumerate(scenes):
        x, y = (i % cols) * (W + 10), (i // cols) * (H + 10)
        sheet.append(f'<g transform="translate({x},{y})"><clipPath id="c{i}"><rect width="{W}" height="{H}"/></clipPath><g clip-path="url(#c{i})">{to_svg(s, False)}</g></g>')
        if out != ".":
            with open(os.path.join(out, f"mystery_{s.name}.xml"), "w") as fh:
                fh.write(to_vector(s))
    sheet.append("</svg>")
    open("sheet.svg", "w").write("\n".join(sheet))
    print("ok", len(scenes), sum(len(s.items) for s in scenes), "paths")
