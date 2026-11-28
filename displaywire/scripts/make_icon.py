"""生成 DisplayWire 的商店图标与游戏内 logo。

**视觉真源**：YG 提供的 `logo.png`（已收录为 `branding/logo-source.png`）——
像素风蓝色圆盘 + 等轴视角白描边 HDMI 插头。这里不重画图形，只做"分层重采样合成"：
像素底用最近邻放大保住方块锐利，插头贴纸用 LANCZOS + 轻微锐化，最后套矢量圆遮罩取抗锯齿边缘。

产物（写到 displaywire/branding/）：

| 文件 | 尺寸 | 用途 |
|---|---|---|
| icon-1600.png | 1600x1600 | 母版（400 的 4 倍，整数下采样） |
| icon-400.png | 400x400 | CurseForge Logo Image（硬性 400x400） |
| icon-1024.png | 1024x1024 | Modrinth 图标（压到 <= 256 KiB） |
| logo-512x128.png | 512x128 | 游戏内模组列表 logo（NeoForge logoFile） |

依据：
  - 素材与方向：YG 于本次会话直接给出 `logo.png`，取代《0.1.0 的模组图标走什么风格》里
    "终端 + 线缆直插"的几何绘制方案
  - 平台硬约束：docs/research/2026-11-27-modrinth-curseforge-publish-requirements.md `1
    （CurseForge 400x400 硬性、禁纯色/简单渐变；Modrinth <= 256 KiB、规则 6.2 禁生成式 AI 产出）
  - 本脚本不改图形、不做生成式补全，只做重采样与排版，故不触发 6.2；素材为作者自有

运行：py -3 displaywire/scripts/make_icon.py
"""

from __future__ import annotations

import hashlib
import os
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.join(HERE, "..", "branding")
SRC = os.path.join(OUT_DIR, "logo-source.png")

MASTER = 1600
CF_SIZE = 400
MODRINTH_SIZE = 1024
MODRINTH_LIMIT = 256 * 1024
LOGO_W, LOGO_H = 512, 128
DISC_RATIO = 0.955          # 圆盘占方图边长（留一点边距，免得被平台裁掉描边）
SS = 8                      # 圆遮罩超采样倍数

# 源图色板（直方图实测）
BLUE_A = (117, 148, 240)    # #7594F0
BLUE_B = (124, 157, 251)    # #7C9DFB
BLUE_C = (140, 169, 255)    # #8CA9FF
BLUE_D = (158, 184, 255)    # #9EB8FF
BLUE_E = (181, 204, 255)    # #B5CCFF


def load_disc():
    """裁出圆盘，并把"像素底"与"插头贴纸"分成两层。"""
    src = Image.open(SRC).convert("RGBA")
    box = src.getchannel("A").getbbox()
    disc = src.crop(box)
    w, h = disc.size

    # 插头掩膜：蓝底（B 远大于 R）判 0，其余（白描边 / 黑壳 / 银头 / 金手指）判 1
    mask = Image.new("L", (w, h), 0)
    mp, dp = mask.load(), disc.load()
    for y in range(h):
        for x in range(w):
            r, _g, b, _a = dp[x, y]
            diff = b - r
            if diff >= 55:
                mp[x, y] = 0
            elif diff <= 12:
                mp[x, y] = 255
            else:
                mp[x, y] = int(255 * (55 - diff) / 43.0)
    mask = mask.filter(ImageFilter.MedianFilter(5)).point(lambda v: 255 if v > 110 else 0)
    # 圆外与圆边那一圈（RGB 是白、alpha 渐变）会被判成"插头"，用内缩 7px 的几何圆门掉
    inside = Image.new("L", (w, h), 0)
    ImageDraw.Draw(inside).ellipse([7, 7, w - 8, h - 8], fill=255)
    mask = ImageChops.multiply(mask, inside)
    mask = mask.filter(ImageFilter.MinFilter(5)).filter(ImageFilter.MaxFilter(5))

    # 像素底：已知蓝底保留，被插头压住的区域用迭代模糊扩散补齐（最终会被贴纸盖住）
    known = mask.point(lambda v: 0 if v > 100 else 255)
    base = disc.copy()
    for _ in range(6):
        base = Image.composite(base, base.filter(ImageFilter.GaussianBlur(26)), known)
    return disc, mask, base


def disc_mask(size, off, diameter):
    big = Image.new("L", (size * SS, size * SS), 0)
    ImageDraw.Draw(big).ellipse([off * SS - SS // 2, off * SS - SS // 2,
                                 (off + diameter) * SS, (off + diameter) * SS], fill=255)
    return big.resize((size, size), Image.LANCZOS)


def plug_layer(disc, mask, d):
    """贴纸层：Lanczos 放大 + 轻微锐化，alpha 边缘再补一点抗锯齿。"""
    p = disc.resize((d, d), Image.LANCZOS)
    p = p.filter(ImageFilter.UnsharpMask(radius=max(1.0, 2.0 * d / 764), percent=45, threshold=2))
    m = mask.resize((d, d), Image.LANCZOS)
    m = m.filter(ImageFilter.GaussianBlur(max(0.6, 0.9 * d / 764)))
    p.putalpha(m)
    return p


def make_square(size, disc, mask, base):
    d = int(round(size * DISC_RATIO))
    off = (size - d) // 2

    under = base.resize((d, d), Image.NEAREST)          # 方块边缘保持锐利
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.paste(under, (off, off))
    canvas.alpha_composite(plug_layer(disc, mask, d), (off, off))

    ring = disc_mask(size, off, d)
    canvas.putalpha(ImageChops.multiply(canvas.getchannel("A"), ring))
    return canvas


def pixel_star(draw, x, y, unit, color):
    """像素十字星：中心 2x2 + 四臂，源图里就是这个形状。"""
    cx, cy = x - unit, y - unit
    for ox, oy in ((0, 0), (1, 0), (0, 1), (1, 1),
                   (-1, 0), (2, 0), (0, -1), (0, 2)):
        draw.rectangle([cx + ox * unit, cy + oy * unit,
                        cx + (ox + 1) * unit - 1, cy + (oy + 1) * unit - 1], fill=color)


def make_banner(disc, mask):
    w, h = LOGO_W, LOGO_H
    block = 16
    rng = random.Random(20261128)

    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for by in range(0, h, block):
        for bx in range(0, w, block):
            checker = (bx // block + by // block) % 2
            col = BLUE_A if checker == 0 else BLUE_B
            roll = rng.random()
            if roll < 0.07:
                col = BLUE_C
            elif roll < 0.10:
                col = BLUE_D
            elif roll < 0.105:
                col = BLUE_E
            d.rectangle([bx, by, bx + block - 1, by + block - 1], fill=col + (255,))

    # 圆角裁切（像素底铺满后再收边）
    shape = Image.new("L", (w, h), 0)
    ImageDraw.Draw(shape).rounded_rectangle([0, 0, w - 1, h - 1], radius=26, fill=255)
    img.putalpha(shape)

    # 星点
    d = ImageDraw.Draw(img)
    pixel_star(d, 82, 32, 5, (255, 255, 255, 205))
    pixel_star(d, 446, 94, 4, (226, 236, 255, 175))
    pixel_star(d, 128, 100, 3, (255, 255, 255, 150))

    # 插头贴纸：按高度铺满
    mb = mask.point(lambda v: 255 if v > 100 else 0).getbbox()
    clip = disc.crop(mb)
    cm = mask.crop(mb)
    ph = 100
    pw = int(round(ph * clip.width / clip.height))
    plug = clip.resize((pw, ph), Image.LANCZOS)
    plug = plug.filter(ImageFilter.UnsharpMask(radius=1.6, percent=45, threshold=2))
    plug.putalpha(cm.resize((pw, ph), Image.LANCZOS))
    img.alpha_composite(plug, ((w - pw) // 2 + 6, (h - ph) // 2))

    # 再裁一次，防止贴纸越出圆角
    img.putalpha(ImageChops.multiply(img.getchannel("A"), shape))
    return img


def save_png(path, image, limit=None):
    image.save(path, "PNG", optimize=True)
    if limit is not None and os.path.getsize(path) > limit:
        for colors, dither in ((256, Image.Dither.NONE), (192, Image.Dither.NONE),
                              (256, Image.Dither.FLOYDSTEINBERG)):
            q = image.convert("RGB").quantize(colors=colors,
                                              method=Image.Quantize.MEDIANCUT, dither=dither)
            q.save(path, "PNG", optimize=True)
            if os.path.getsize(path) <= limit:
                break
    return path


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    disc, mask, base = load_disc()

    targets = [
        ("icon-1600.png", make_square(MASTER, disc, mask, base), None),
        ("icon-400.png", make_square(CF_SIZE, disc, mask, base), None),
        ("icon-1024.png", make_square(MODRINTH_SIZE, disc, mask, base), MODRINTH_LIMIT),
        ("logo-512x128.png", make_banner(disc, mask), None),
    ]

    results = {}
    for name, image, limit in targets:
        path = os.path.join(OUT_DIR, name)
        save_png(path, image, limit)
        with open(path, "rb") as fh:
            data = fh.read()
        with Image.open(path) as check:
            results[name] = {"size": check.size, "format": check.format,
                             "bytes": len(data), "md5": hashlib.md5(data).hexdigest()}

    # ---- 验收断言
    assert results["icon-400.png"]["size"] == (CF_SIZE, CF_SIZE), "icon-400 必须精确 400x400"
    assert results["icon-1024.png"]["bytes"] <= MODRINTH_LIMIT, "icon-1024 超过 256 KiB"
    assert results["logo-512x128.png"]["size"] == (LOGO_W, LOGO_H), "横版尺寸不对"
    for name, r in results.items():
        assert r["format"] == "PNG", name + " 不是 PNG"

    colors = len(Image.open(os.path.join(OUT_DIR, "icon-400.png")).convert("RGB")
                 .getcolors(maxcolors=1 << 24) or [])
    assert colors > 200, "icon-400 颜色过少，疑似退化成纯色"

    print("== displaywire branding ==")
    for name, r in results.items():
        print("%-18s %5dx%-5d %9d bytes  md5 %s" %
              (name, r["size"][0], r["size"][1], r["bytes"], r["md5"]))
    print("icon-400 unique colors:", colors)


if __name__ == "__main__":
    main()
