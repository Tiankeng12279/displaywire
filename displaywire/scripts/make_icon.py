"""生成 DisplayWire 的商店图标与游戏内 logo（纯 PIL 几何绘制）。

产物（写到 displaywire/branding/）：

| 文件 | 尺寸 | 用途 |
|---|---|---|
| icon-1600.png | 1600x1600 | 母版（400 的 4 倍，整数下采样） |
| icon-400.png | 400x400 | CurseForge Logo Image（硬性 400x400） |
| icon-1024.png | 1024x1024 | Modrinth 图标（压到 <= 256 KiB） |
| logo-512x128.png | 512x128 | 游戏内模组列表 logo（NeoForge logoFile） |

依据：
  - 视觉规格：issue #10 决议评论（母题 / 配色 / 构图 / 禁止项，已锁，勿改方向）
  - 平台硬约束：docs/research/2026-11-27-modrinth-curseforge-publish-requirements.md §1
    （CurseForge 400x400 硬性、禁纯色/简单渐变；Modrinth <= 256 KiB、规则 6.2 禁生成式 AI 产出）
  - 色值真源：src/main/java/net/yg/displaywire/client/ClientCableRenderer.java（WIRE_COLOR = 0x36E0D0）
             src/main/java/net/yg/displaywire/client/screen/CableConfigScreen.java（BRASS = 0xFFC8A24A）

边界：全部为几何绘制，不读任何第三方素材、不调用生成式模型（因此不触发 Modrinth 6.2 的 AI 禁令），
      不复制 Create 资产，画面内不含任何文字或厂商标识；暖色点缀只有橙指示点与绿色小 LED 两处。

技法：设计坐标 1000 单位（两种画幅共用），按 8x / 4x 目标边长渲染后 LANCZOS 降采样取抗锯齿；
      内容最后按徽章圆角遮罩裁切，产物不手修，重跑即复现。

运行：py -3 displaywire/scripts/make_icon.py
"""

from __future__ import annotations

import colorsys
import hashlib
import math
import os
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

# ---------------------------------------------------------------- 常量

DESIGN_W = 1000.0            # 设计坐标宽（方图 1000x1000、横版 1000x250）
SQUARE_RENDER = 3200         # 方图渲染边长（400 的 8 倍；母版 1600 = 400 的 4 倍）
BANNER_RENDER = 2048         # 横版渲染宽（512 的 4 倍）

MASTER = 1600
CF_SIZE = 400
MODRINTH_SIZE = 1024
MODRINTH_LIMIT = 256 * 1024
LOGO_W, LOGO_H = 512, 128

OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "branding")

# 色值（issue #10 决议锁定）
BADGE_A = "#586898"
BADGE_B = "#7898F8"
BACKDROP = "#1B2140"
BODY_DARK = "#384848"
BODY_MID = "#484858"
BODY_LIGHT = "#687878"
SCREEN = "#B8D8D8"
WIRE = "#36E0D0"
LED_GREEN = "#007D4E"
AMBER = "#FF9A3C"
COPPER = "#C8843A"
COPPER_HI = "#E8A868"
COPPER_LO = "#6B4320"
COPPER_SHADE = "#9A6230"
GOLD = "#E8C86A"
GOLD_LO = "#A8813A"


# ---------------------------------------------------------------- 颜色

def rgb(hex_str, alpha=255):
    h = hex_str.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), alpha)


def desat(hex_str, factor):
    """压饱和：HSV 里把 S 乘 factor。"""
    r, g, b = rgb(hex_str)[:3]
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    r, g, b = colorsys.hsv_to_rgb(h, s * factor, v)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


def mix(c0, c1, t):
    t = 0.0 if t < 0 else (1.0 if t > 1 else t)
    return tuple(round(a + (b - a) * t) for a, b in zip(c0, c1))


# ---------------------------------------------------------------- 画布

class Sheet:
    """设计坐标 -> 渲染像素（k = 渲染宽 / 1000）。"""

    def __init__(self, design_w, render_w, design_h=None):
        self.design_w = float(design_w)
        self.render_w = int(render_w)
        self.k = self.render_w / self.design_w
        self.design_h = design_h if design_h is not None else design_w
        self.size = (self.render_w, int(round(self.design_h * self.k)))
        self.img = Image.new("RGBA", self.size, (0, 0, 0, 0))

    def u(self, v):
        return v * self.k

    def pt(self, x, y):
        return (x * self.k, y * self.k)

    def pts(self, seq):
        return [self.pt(x, y) for x, y in seq]

    def box(self, x0, y0, x1, y1):
        return [self.u(x0), self.u(y0), self.u(x1), self.u(y1)]

    def new_layer(self):
        return Image.new("RGBA", self.size, (0, 0, 0, 0))

    def merge(self, layer):
        self.img = Image.alpha_composite(self.img, layer)

    def clip(self, mask):
        """按遮罩裁掉内容（线缆可以从徽章边缘"长出去"，但不许画出圆角外）。"""
        alpha = ImageChops.multiply(self.img.getchannel("A"), mask)
        self.img.putalpha(alpha)


def with_layer(sh, fn):
    """fn(layer, draw) 画到独立图层后半透明合成，保证 alpha 叠加正确。"""
    layer = sh.new_layer()
    fn(layer, ImageDraw.Draw(layer))
    sh.merge(layer)
    return layer


def blurred_layer(sh, fn, radius):
    """画到独立图层后高斯模糊再合成（用于软阴影）。"""
    layer = sh.new_layer()
    fn(layer, ImageDraw.Draw(layer))
    sh.merge(layer.filter(ImageFilter.GaussianBlur(sh.u(radius))))


def poly(d, sh, points, fill=None, outline=None, width=0.0):
    p = sh.pts(points)
    if fill is not None:
        d.polygon(p, fill=fill)
    if outline is not None:
        d.line(p + [p[0]], fill=outline, width=max(1, int(round(sh.u(width)))),
               joint="curve")


def line(d, sh, points, color, width):
    d.line(sh.pts(points), fill=color, width=max(1, int(round(sh.u(width)))),
           joint="curve")


class Face:
    """平行四边形参数面：p(s, t) = A + s*U + t*V。"""

    def __init__(self, a, u, v):
        self.a, self.u_, self.v = a, u, v

    def p(self, s, t):
        return (self.a[0] + s * self.u_[0] + t * self.v[0],
                self.a[1] + s * self.u_[1] + t * self.v[1])

    def rect(self, s0, t0, s1, t1):
        return [self.p(s0, t0), self.p(s1, t0), self.p(s1, t1), self.p(s0, t1)]


# ---------------------------------------------------------------- 基础纹理

def gradient_img(c0, c1, angle_deg, n=256):
    im = Image.new("RGBA", (n, n))
    px = im.load()
    rad = math.radians(angle_deg)
    dx, dy = math.cos(rad), math.sin(rad)
    proj = [(x / (n - 1)) * dx + (y / (n - 1)) * dy
            for x in (0, n - 1) for y in (0, n - 1)]
    lo, hi = min(proj), max(proj)
    span = hi - lo or 1.0
    for y in range(n):
        row = y / (n - 1) * dy
        for x in range(n):
            t = (x / (n - 1) * dx + row - lo) / span
            px[x, y] = mix(c0, c1, t)
    return im


def radial_img(n, color, alpha, power):
    im = Image.new("RGBA", (n, n))
    px = im.load()
    c = (n - 1) / 2.0
    for y in range(n):
        for x in range(n):
            dist = math.hypot(x - c, y - c) / c
            if dist >= 1.0:
                continue
            a = int((1.0 - dist) ** power * alpha)
            if a > 0:
                px[x, y] = (color[0], color[1], color[2], a)
    return im


def paste_radial(layer, sh, cx, cy, r, color, alpha, power=2.4):
    im = radial_img(128, color, alpha, power)
    w = max(1, int(round(sh.u(r) * 2)))
    h = w
    im = im.resize((w, h), Image.BILINEAR)
    layer.alpha_composite(im, (int(round(sh.u(cx) - w / 2)),
                              int(round(sh.u(cy) - h / 2))))


def rounded_mask(sh, box, radius):
    m = Image.new("L", sh.size, 0)
    ImageDraw.Draw(m).rounded_rectangle(sh.box(*box), radius=sh.u(radius), fill=255)
    return m


# ---------------------------------------------------------------- 背景

def paint_badge(sh, box, radius):
    """深海蓝底 + 蓝紫渐变徽章（星云与顶部柔光都被徽章遮罩收住）。"""
    sh.img.paste(Image.new("RGBA", sh.size, rgb(BACKDROP)), (0, 0))

    inner = sh.new_layer()
    grad = gradient_img(desat(BADGE_A, 0.9), desat(BADGE_B, 0.9), 42)
    inner.paste(grad.resize(sh.size, Image.BILINEAR), (0, 0))
    paste_radial(inner, sh, 280, 200, 430, (152, 140, 236), 64, 2.2)
    paste_radial(inner, sh, 740, 330, 380, (118, 158, 246), 48, 2.4)
    paste_radial(inner, sh, 560, 880, 520, (48, 56, 116), 78, 2.0)
    paste_radial(inner, sh, 500, 190, 640, (255, 255, 255), 24, 2.2)

    mask = rounded_mask(sh, box, radius)
    sh.img.paste(inner, (0, 0), mask)
    return mask


def paint_rim(sh, box, radius, width=13.0):
    with_layer(sh, lambda l, d: ImageDraw.Draw(l).rounded_rectangle(
        sh.box(*box), radius=sh.u(radius), outline=rgb("#101633"),
        width=int(round(sh.u(width)))))
    inset = width * 0.9
    with_layer(sh, lambda l, d: ImageDraw.Draw(l).rounded_rectangle(
        sh.box(box[0] + inset, box[1] + inset, box[2] - inset, box[3] - inset),
        radius=sh.u(max(1.0, radius - inset)), outline=(255, 255, 255, 44),
        width=max(1, int(round(sh.u(3.0))))))


def paint_stars(sh, stars):
    """星点：柔光 + 亮核，460px 缩图后仍 >= 2px；亮星带四芒。"""

    def draw(l, d):
        for (x, y, r, a) in stars:
            paste_radial(l, sh, x, y, r * 4.2, (206, 224, 255), int(a * 0.26), 2.0)
            d.ellipse(sh.box(x - r, y - r, x + r, y + r), fill=(255, 255, 255, a))
            cr = r * 0.45
            d.ellipse(sh.box(x - cr, y - cr, x + cr, y + cr), fill=(255, 255, 255, 255))

    with_layer(sh, draw)


def sample_stars(rng, count, region, exclude, gap):
    (x0, y0, x1, y1) = region
    stars = []
    tries = 0
    while len(stars) < count and tries < 80000:
        tries += 1
        x = rng.uniform(x0, x1)
        y = rng.uniform(y0, y1)
        ex0, ey0, ex1, ey1 = exclude
        if ex0 <= x <= ex1 and ey0 <= y <= ey1:
            continue
        if any(math.hypot(sx - x, sy - y) < gap for sx, sy, _, _ in stars):
            continue
        stars.append((x, y, rng.uniform(2.9, 7.0), rng.randint(150, 240)))
    return stars


# ---------------------------------------------------------------- 终端机

def terminal_geometry(ox, oy, fw, fh, depth):
    """3/4 视角机体：正面矩形 + 顶面 + 左侧面（纵深朝左上，插头从左侧接入）。"""
    fl = (ox, oy)
    fr = (ox + fw, oy)
    frb = (ox + fw, oy + fh)
    flb = (ox, oy + fh)
    front = Face(fl, (fw, 0.0), (0.0, fh))
    side = Face(fl, depth, (0.0, fh))
    top = Face(fl, (fw, 0.0), depth)
    return {
        "fl": fl, "fr": fr, "frb": frb, "flb": flb, "depth": depth,
        "front": front, "side": side, "top": top,
        "front_quad": [fl, fr, frb, flb],
        "side_quad": [fl, (fl[0] + depth[0], fl[1] + depth[1]),
                      (flb[0] + depth[0], flb[1] + depth[1]), flb],
        "top_quad": [fl, (fl[0] + depth[0], fl[1] + depth[1]),
                     (fr[0] + depth[0], fr[1] + depth[1]), fr],
        "fw": fw, "fh": fh,
    }


def render_terminal(sh, g):
    f, s, t = g["front"], g["side"], g["top"]
    fw, fh = g["fw"], g["fh"]
    edge = (255, 255, 255, 100)

    # 三个可见面
    def faces(l, dd):
        poly(dd, sh, g["top_quad"], fill=rgb(BODY_LIGHT), outline=edge, width=2.0)
        poly(dd, sh, g["side_quad"], fill=rgb(BODY_MID), outline=edge, width=2.0)
        poly(dd, sh, g["front_quad"], fill=rgb(BODY_DARK), outline=edge, width=2.2)

    with_layer(sh, faces)

    # 面板内框（比机体稍亮一档，做出"嵌进去"的感觉）
    with_layer(sh, lambda l, dd: poly(
        dd, sh, f.rect(0.06, 0.07, 0.94, 0.93), fill=rgb(BODY_MID),
        outline=(255, 255, 255, 64), width=1.6))

    # 屏幕（带一圈暗框，避免浅青丝版和面板糊在一起）
    with_layer(sh, lambda l, dd: poly(dd, sh, f.rect(0.145, 0.185, 0.855, 0.805),
                                      fill=(52, 66, 66, 255)))
    with_layer(sh, lambda l, dd: poly(dd, sh, f.rect(0.155, 0.195, 0.845, 0.795),
                                      fill=rgb(SCREEN)))

    # 屏上极细横向纹理
    def scan(l, dd):
        n = 54
        w = max(1, int(round(sh.u(1.2))))
        for i in range(n):
            tt = 0.19 + (0.80 - 0.19) * i / (n - 1)
            dd.line(sh.pts([f.p(0.15, tt), f.p(0.85, tt)]), fill=(116, 164, 164, 44), width=w)

    with_layer(sh, scan)

    # 屏幕上内容：纯几何条块，无任何文字
    def widgets(l, dd):
        bars = [(0.20, 0.29, 0.58, 0.355, 215),
                (0.20, 0.41, 0.48, 0.475, 165),
                (0.20, 0.53, 0.66, 0.595, 200),
                (0.20, 0.65, 0.40, 0.715, 135)]
        for x0, y0, x1, y1, a in bars:
            poly(dd, sh, f.rect(x0, y0, x1, y1), fill=rgb(WIRE, a))
        poly(dd, sh, f.rect(0.71, 0.28, 0.81, 0.56), fill=None,
             outline=(92, 136, 136, 150), width=2.0)
        poly(dd, sh, f.rect(0.73, 0.34, 0.79, 0.50), fill=(92, 136, 136, 60))

    with_layer(sh, widgets)

    # 面板底边散热槽
    def slots(l, dd):
        for i in range(3):
            s0 = 0.20 + i * 0.075
            poly(dd, sh, f.rect(s0, 0.905, s0 + 0.048, 0.945), fill=(44, 56, 56, 255))

    with_layer(sh, slots)

    # 玻璃斜切高光
    with_layer(sh, lambda l, dd: poly(dd, sh, [
        f.p(0.15, 0.19), f.p(0.50, 0.19), f.p(0.28, 0.80), f.p(0.15, 0.80)],
        fill=(255, 255, 255, 22)))

    # 侧面散热缝
    def vents(l, dd):
        for i in range(6):
            tt = 0.14 + i * 0.075
            line(dd, sh, [s.p(0.22, tt), s.p(0.88, tt)], (132, 150, 150, 74), 2.0)

    with_layer(sh, vents)

    # 顶面拼缝 + 靠前缘的横向散热条
    def seams(l, dd):
        for ss in (0.32, 0.64):
            line(dd, sh, [t.p(ss, 0.06), t.p(ss, 0.94)], (154, 172, 172, 86), 1.6)
        for i in range(7):
            tt = 0.16 + i * 0.058
            line(dd, sh, [t.p(0.06, tt), t.p(0.94, tt)], (92, 106, 106, 120), 2.2)

    with_layer(sh, seams)

    # 底座：颈 + 底盘（颈顶与前面板下沿重合，不留缝）
    bl, br = f.p(0.32, 1.0), f.p(0.68, 1.0)
    neck_h = fh * 0.10
    neck = [bl, br, (br[0] + fw * 0.035, br[1] + neck_h), (bl[0] - fw * 0.035, bl[1] + neck_h)]
    with_layer(sh, lambda l, dd: poly(dd, sh, neck, fill=rgb(BODY_MID),
                                      outline=(255, 255, 255, 74), width=1.8))
    plate_h = fh * 0.042
    base_y = neck[3][1] + plate_h
    plate = [(neck[3][0] - fw * 0.05, neck[3][1]),
             (neck[2][0] + fw * 0.05, neck[2][1]),
             (neck[2][0] + fw * 0.015, base_y),
             (neck[3][0] - fw * 0.015, base_y)]
    with_layer(sh, lambda l, dd: poly(dd, sh, plate, fill=(52, 62, 62, 255),
                                      outline=(255, 255, 255, 66), width=1.6))

    # 暖色点缀：底部琥珀指示点 + 顶面绿色小 LED
    def accents(l, dd):
        r = fw * 0.016
        cx, cy = f.p(0.60, 0.945)
        paste_radial(l, sh, cx, cy, r * 4.6, (255, 150, 70), 100, 2.0)
        dd.ellipse(sh.box(cx - r, cy - r, cx + r, cy + r), fill=rgb(AMBER))
        r2 = fw * 0.012
        gx, gy = t.p(0.88, 0.50)
        dd.ellipse(sh.box(gx - r2, gy - r2, gx + r2, gy + r2), fill=rgb(LED_GREEN))
        dd.ellipse(sh.box(gx - r2 * 0.5, gy - r2 * 0.5, gx + r2 * 0.5, gy + r2 * 0.5),
                   fill=(180, 255, 214, 210))

    with_layer(sh, accents)

    # 左侧接口：面板上的一块口沿 + 窄缝
    collar = s.rect(0.24, 0.50, 0.44, 0.75)
    with_layer(sh, lambda l, dd: poly(dd, sh, collar, fill=(58, 70, 70, 255),
                                      outline=(255, 255, 255, 64), width=1.6))
    slot = s.rect(0.31, 0.535, 0.38, 0.715)
    with_layer(sh, lambda l, dd: poly(dd, sh, slot, fill=(11, 18, 20, 255)))
    cx, cy = s.p(0.37, 0.625)
    with_layer(sh, lambda l, dd: paste_radial(l, sh, cx, cy, fw * 0.26,
                                              (54, 224, 208), 66, 2.0))
    return cx, cy, (neck, plate)


# ---------------------------------------------------------------- 线缆与插头


def bezier(p0, p1, p2, p3, n=110):
    out = []
    for i in range(n + 1):
        t = i / n
        mt = 1 - t
        x = mt ** 3 * p0[0] + 3 * mt * mt * t * p1[0] + 3 * mt * t * t * p2[0] + t ** 3 * p3[0]
        y = mt ** 3 * p0[1] + 3 * mt * mt * t * p1[1] + 3 * mt * t * t * p2[1] + t ** 3 * p3[1]
        out.append((x, y))
    return out


def offset_path(path, offset):
    """沿路径法线偏移（正 = 顺着走向的右hand 侧）。"""
    out = []
    last = len(path) - 1
    for i, (x, y) in enumerate(path):
        x0, y0 = path[max(0, i - 1)]
        x1, y1 = path[min(last, i + 1)]
        dx, dy = x1 - x0, y1 - y0
        n = math.hypot(dx, dy) or 1.0
        out.append((x - dy / n * offset, y + dx / n * offset))
    return out


def band(path, a, b):
    """取路径两侧 offset a / b 围成的带状多边形。"""
    return offset_path(path, a) + list(reversed(offset_path(path, b)))


def render_cable(sh, path, width):
    """铜色圆管：横向分带插值出圆柱明暗，边缘再压一圈暗边。"""
    half = width / 2.0
    light_at = -0.38 * half          # 高光落点（负 = 上侧）
    dark = rgb(COPPER_SHADE)[:3]
    light = rgb(COPPER_HI)[:3]

    def shadow(l, dd):
        poly(dd, sh, band([(x + 9, y + 17) for x, y in path], half * 1.05, -half * 1.05),
             fill=(10, 14, 30, 92))

    blurred_layer(sh, shadow, 4.5)

    def body(l, dd):
        poly(dd, sh, band(path, half + 1.6, -half - 1.6), fill=rgb(COPPER_LO))
        steps = 11
        for i in range(steps):
            v0 = -half + width * i / steps
            v1 = -half + width * (i + 1) / steps
            vm = (v0 + v1) / 2.0
            b = max(0.0, min(1.0, 1.0 - abs((vm - light_at) / (1.55 * half)) ** 2))
            poly(dd, sh, band(path, v0, v1), fill=mix(dark, light, b) + (255,))

    with_layer(sh, body)


def render_plug(sh, tip, axis, length, width):
    """HDMI 形插头：金属接头 + 梯形壳体（上斜面 / 侧面 / 下暗面）+ 金手指排 + 橡胶尾套。"""
    n = math.hypot(axis[0], axis[1])
    ax = (axis[0] / n, axis[1] / n)
    nx, ny = -ax[1], ax[0]

    def p(dist, v):
        return (tip[0] - ax[0] * dist + nx * v, tip[1] - ax[1] * dist + ny * v)

    def quad(d0, w0, d1, w1):
        return [p(d0, -w0), p(d0, w0), p(d1, w1), p(d1, -w1)]

    L, w = length, width
    line_col = (10, 16, 18, 235)

    # 落影：同一轮廓轻推，模糊后压一层
    def plug_shadow(l, d):
        poly(d, sh, [(x + 9, y + 10) for x, y in quad(0.02 * L, w * 0.58, 0.94 * L, w * 0.52)],
             fill=(8, 12, 24, 80))

    blurred_layer(sh, plug_shadow, 3.4)

    # 口沿辉光：只留一圈环绕插头的青光
    def glow(l, d):
        paste_radial(l, sh, tip[0], tip[1], L * 0.26, (54, 224, 208), 120, 2.4)
        line(d, sh, [p(0.004 * L, -w * 0.58), p(0.004 * L, w * 0.58)],
             (150, 255, 246, 190), w * 0.07)

    with_layer(sh, glow)

    # 金属接头：只在口沿露窄窄一段
    with_layer(sh, lambda l, d: poly(d, sh, quad(0.0, w * 0.48, 0.055 * L, w * 0.50),
                                     fill=(202, 212, 210, 255), outline=line_col, width=1.4))

    # 壳体：梯形（口窄尾宽），尾部收在护套轮廓内，别露出尖角
    with_layer(sh, lambda l, d: poly(d, sh, quad(0.05 * L, w * 0.50, 0.605 * L, w * 0.70),
                                     fill=(62, 74, 74, 255), outline=line_col, width=2.0))
    # 壳体上斜面（受光）
    with_layer(sh, lambda l, d: poly(d, sh, [
        p(0.05 * L, -w * 0.50), p(0.05 * L, -w * 0.26),
        p(0.605 * L, -w * 0.38), p(0.605 * L, -w * 0.70)],
        fill=(122, 138, 138, 255)))
    # 壳体下暗面
    with_layer(sh, lambda l, d: poly(d, sh, [
        p(0.05 * L, w * 0.50), p(0.05 * L, w * 0.32),
        p(0.605 * L, w * 0.44), p(0.605 * L, w * 0.70)],
        fill=(34, 42, 42, 255)))

    # 金手指排（与轴平行的短条，落在壳体侧面上）
    def fingers(l, d):
        cnt = 5
        for i in range(cnt):
            v = -w * 0.22 + i * (w * 0.56 / (cnt - 1))
            line(d, sh, [p(0.11 * L, v), p(0.34 * L, v * 0.98)], rgb(GOLD_LO), w * 0.090)
            line(d, sh, [p(0.11 * L, v), p(0.34 * L, v * 0.98)], rgb(GOLD), w * 0.058)

    with_layer(sh, fingers)

    # 尾部橡胶护套
    with_layer(sh, lambda l, d: poly(d, sh, quad(0.595 * L, w * 0.71, 0.96 * L, w * 0.42),
                                     fill=(40, 48, 48, 255), outline=line_col, width=1.8))
    with_layer(sh, lambda l, d: poly(d, sh, [
        p(0.595 * L, -w * 0.71), p(0.595 * L, -w * 0.47),
        p(0.96 * L, -w * 0.23), p(0.96 * L, -w * 0.42)],
        fill=(66, 78, 78, 255)))
    # 壳体与护套之间的接缝
    with_layer(sh, lambda l, d: line(d, sh, [p(0.597 * L, -w * 0.70), p(0.597 * L, w * 0.70)],
                                     (10, 16, 18, 200), w * 0.05))

    # 护套环纹（宽度跟着护套本体收，别戳到轮廓外）
    def ribs(l, d):
        for k in (0.72, 0.86):
            half = (0.70 - (k - 0.60) / 0.36 * 0.28) * w * 0.92
            line(d, sh, [p(k * L, -half), p(k * L, half)], (14, 20, 20, 130), w * 0.045)

    with_layer(sh, ribs)


# ---------------------------------------------------------------- 两张画幅


def make_square():
    sh = Sheet(DESIGN_W, SQUARE_RENDER)
    box = (30, 30, 970, 970)
    mask = paint_badge(sh, box, radius=180)

    rng = random.Random(20261127)
    stars = sample_stars(rng, 24, (90, 90, 910, 910), (215, 330, 800, 900), 44)
    paint_stars(sh, stars)

    # 机体背后柔光
    with_layer(sh, lambda l, d: paste_radial(l, sh, 560, 620, 380, (198, 220, 228), 48, 2.2))

    ox, oy, fw, fh = 458.0, 478.0, 300.0, 300.0
    g = terminal_geometry(ox, oy, fw, fh, (-115.0, -62.0))

    # 落影（在机体之前，压在整个装置下方）
    def shadow(l, d):
        im = radial_img(128, (8, 12, 28), 160, 2.0)
        im = im.resize((int(sh.u(520)), int(sh.u(140))), Image.BILINEAR)
        l.alpha_composite(im, (int(round(sh.u(620) - sh.u(260))),
                               int(round(sh.u(868) - sh.u(70)))))
    with_layer(sh, shadow)

    cx, cy, _ = render_terminal(sh, g)

    axis = (-g["depth"][0], -g["depth"][1])
    L, W = 170.0, 61.0
    an = math.hypot(*axis)
    back = (cx - axis[0] / an * L, cy - axis[1] / an * L)

    path = bezier((-40, 748), (108, 786), (224, 640), back)
    render_cable(sh, path, 28.0)
    render_plug(sh, (cx, cy), axis, L, W)

    paint_rim(sh, box, radius=180)
    sh.clip(mask)
    return sh.img, stars


def make_banner():
    sh = Sheet(DESIGN_W, BANNER_RENDER, design_h=250.0)
    box = (12, 14, 988, 236)
    mask = paint_badge(sh, box, radius=46)

    rng = random.Random(7)
    stars = sample_stars(rng, 11, (55, 30, 640, 225), (0, 0, -1, -1), 46)
    paint_stars(sh, stars)

    with_layer(sh, lambda l, d: paste_radial(l, sh, 760, 150, 220, (198, 220, 228), 46, 2.2))

    ox, oy, fw, fh = 668.0, 60.0, 216.0, 128.0
    g = terminal_geometry(ox, oy, fw, fh, (-66.0, -36.0))

    def shadow(l, d):
        im = radial_img(128, (8, 12, 28), 165, 2.0)
        im = im.resize((int(sh.u(360)), int(sh.u(58))), Image.BILINEAR)
        l.alpha_composite(im, (int(round(sh.u(800) - sh.u(180))),
                               int(round(sh.u(222) - sh.u(29)))))
    with_layer(sh, shadow)

    cx, cy, _ = render_terminal(sh, g)

    axis = (-g["depth"][0], -g["depth"][1])
    L, W = 98.0, 42.0
    an = math.hypot(*axis)
    back = (cx - axis[0] / an * L, cy - axis[1] / an * L)

    path = bezier((-30, 190), (208, 206), (452, 104), back)
    render_cable(sh, path, 15.5)
    render_plug(sh, (cx, cy), axis, L, W)

    paint_rim(sh, box, radius=46, width=8.0)
    sh.clip(mask)
    return sh.img


# ---------------------------------------------------------------- 导出与断言


def save_png(path, image, limit=None):
    """存 PNG；给了 limit 就换更省的编码直到达标。"""
    image.save(path, "PNG", optimize=True)
    if limit is not None and os.path.getsize(path) > limit:
        for colors, dither in ((256, Image.Dither.NONE), (192, Image.Dither.NONE),
                              (256, Image.Dither.FLOYDSTEINBERG)):
            q = image.convert("RGB").quantize(colors=colors, method=Image.Quantize.MEDIANCUT,
                                              dither=dither)
            q.save(path, "PNG", optimize=True)
            if os.path.getsize(path) <= limit:
                break
    return path


def main():
    os.makedirs(OUT_DIR, exist_ok=True)

    square, stars = make_square()
    banner = make_banner()

    master = square.resize((MASTER, MASTER), Image.LANCZOS)
    cf = square.resize((CF_SIZE, CF_SIZE), Image.LANCZOS)
    modrinth = square.resize((MODRINTH_SIZE, MODRINTH_SIZE), Image.LANCZOS)
    logo = banner.resize((LOGO_W, LOGO_H), Image.LANCZOS)

    targets = [
        ("icon-1600.png", master, None),
        ("icon-400.png", cf, None),
        ("icon-1024.png", modrinth, MODRINTH_LIMIT),
        ("logo-512x128.png", logo, None),
    ]
    results = {}
    for name, image, limit in targets:
        path = os.path.join(OUT_DIR, name)
        save_png(path, image, limit)
        with open(path, "rb") as fh:
            data = fh.read()
        with Image.open(path) as check:
            results[name] = {
                "path": path,
                "size": check.size,
                "format": check.format,
                "bytes": len(data),
                "md5": hashlib.md5(data).hexdigest(),
            }

    # ---- 验收断言（issue #13）
    assert results["icon-400.png"]["size"] == (CF_SIZE, CF_SIZE), "icon-400 必须精确 400x400"
    assert results["icon-1024.png"]["bytes"] <= MODRINTH_LIMIT, "icon-1024 超过 256 KiB"
    for name, r in results.items():
        assert r["format"] == "PNG", name + " 不是 PNG"

    # 400x400 下星点直径仍 >= 2px（CF 禁「简单渐变」，缩下来不能糊成噪点）
    min_diameter = 2 * min(sr for _, _, sr, _ in stars) * CF_SIZE / DESIGN_W
    assert len(stars) >= 12, "星点少于 12 颗"
    assert min_diameter >= 2.0, "最小星点在 400px 下不足 2px（实为 %.2fpx）" % min_diameter

    colors = len(cf.convert("RGB").getcolors(maxcolors=1 << 24) or [])
    assert colors > 2000, "icon-400 颜色过少，疑似退化成纯色/简单渐变"

    print("== displaywire branding ==")
    for name, r in results.items():
        print("%-18s %5dx%-5d %9d bytes  md5 %s" %
              (name, r["size"][0], r["size"][1], r["bytes"], r["md5"]))
    print("icon-400 unique colors:", colors)
    print("stars:", len(stars), "min diameter @400px: %.2fpx" % min_diameter)


if __name__ == "__main__":
    main()
