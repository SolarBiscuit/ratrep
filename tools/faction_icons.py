#!/usr/bin/env python3
"""Render RatRep faction icons (64x64 badges) with Pillow.

Every icon shares one construction so the set reads as a family:
rounded-square badge, bevelled metal rim, radial field, centered glyph with a soft
glow and drop shadow, and a faint top gloss. Only the palette and glyph change.

Run directly to write the icons into the jar assets and the built-in theme pack:
    python tools/faction_icons.py
"""
from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
OUTPUTS = (
    ROOT / "src/main/resources/assets/ratrep/textures/gui/reputation",
    ROOT / "src/main/resources/resourcepacks/faction_themes/assets/ratrep/textures/gui/reputation",
)

SIZE = 64          # output texture size
SS = 4             # supersampling factor
S = SIZE * SS      # working canvas size

RGB = tuple[int, int, int]


def hexc(value: str) -> RGB:
    value = value.lstrip("#")
    return int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16)


# field_in/field_out: radial field. rim_hi/rim_lo: bevel gradient. glyph_hi/glyph_lo: glyph gradient.
# glow: halo behind the glyph. shadow: drop shadow under the glyph.
PALETTES: dict[str, dict[str, RGB]] = {
    "virtue": dict(field_in=hexc("FFF8E2"), field_out=hexc("C9B27A"), rim_hi=hexc("FFF4D2"), rim_lo=hexc("9C7E3A"),
                   glyph_hi=hexc("FFE07A"), glyph_lo=hexc("C8921A"), glow=hexc("FFFFFF"), shadow=hexc("7A5A14")),
    "aether": dict(field_in=hexc("9AD8F8"), field_out=hexc("2A64A8"), rim_hi=hexc("FFE89A"), rim_lo=hexc("94680E"),
                   glyph_hi=hexc("FFFFFF"), glyph_lo=hexc("FFE3A0"), glow=hexc("FFF4C8"), shadow=hexc("163C6E")),
    "nature": dict(field_in=hexc("58B85C"), field_out=hexc("173F1A"), rim_hi=hexc("B5E3A8"), rim_lo=hexc("2A4F22"),
                   glyph_hi=hexc("EAF9C8"), glyph_lo=hexc("8CC850"), glow=hexc("C8F0A0"), shadow=hexc("0E2A10")),
    "neutral": dict(field_in=hexc("F2F5F7"), field_out=hexc("A9B6BE"), rim_hi=hexc("FFFFFF"), rim_lo=hexc("7F8C94"),
                    glyph_hi=hexc("5B7380"), glyph_lo=hexc("2E3E47"), glow=hexc("FFFFFF"), shadow=hexc("8796A0")),
    "magic": dict(field_in=hexc("3A86E0"), field_out=hexc("0A1C52"), rim_hi=hexc("A8D4FF"), rim_lo=hexc("173A7A"),
                  glyph_hi=hexc("FFFFFF"), glyph_lo=hexc("8ED8FF"), glow=hexc("7FD0FF"), shadow=hexc("06123A")),
    "ender": dict(field_in=hexc("8A38B8"), field_out=hexc("1C0730"), rim_hi=hexc("DDA8F5"), rim_lo=hexc("3B1356"),
                  glyph_hi=hexc("F8EEFF"), glyph_lo=hexc("CDA8EC"), glow=hexc("E0A8FF"), shadow=hexc("12031F")),
    "nether": dict(field_in=hexc("B8281C"), field_out=hexc("330604"), rim_hi=hexc("F29A6A"), rim_lo=hexc("561608"),
                   glyph_hi=hexc("FFC35A"), glyph_lo=hexc("EC4A1C"), glow=hexc("FF7A3A"), shadow=hexc("220302")),
    "evil": dict(field_in=hexc("3A2C30"), field_out=hexc("08070A"), rim_hi=hexc("6C6A74"), rim_lo=hexc("1A191E"),
                 glyph_hi=hexc("ECE8DE"), glyph_lo=hexc("9A948A"), glow=hexc("B0202A"), shadow=hexc("000000")),
}


# ---------------------------------------------------------------------------
# Geometry helpers (all coordinates in 64-unit icon space)
# ---------------------------------------------------------------------------

def u(v: float) -> float:
    return v * SS


def pts(points) -> list[tuple[float, float]]:
    return [(u(x), u(y)) for x, y in points]


def new_mask() -> Image.Image:
    return Image.new("L", (S, S), 0)


def circle(draw: ImageDraw.ImageDraw, cx, cy, r, fill=255) -> None:
    draw.ellipse([u(cx - r), u(cy - r), u(cx + r), u(cy + r)], fill=fill)


def ellipse(draw: ImageDraw.ImageDraw, cx, cy, rx, ry, fill=255) -> None:
    draw.ellipse([u(cx - rx), u(cy - ry), u(cx + rx), u(cy + ry)], fill=fill)


def rotated_ellipse(cx, cy, rx, ry, angle_deg, n=48):
    a = math.radians(angle_deg)
    out = []
    for i in range(n):
        t = 2 * math.pi * i / n
        x, y = rx * math.cos(t), ry * math.sin(t)
        out.append((cx + x * math.cos(a) - y * math.sin(a), cy + x * math.sin(a) + y * math.cos(a)))
    return out


def catmull_rom(points, samples=12):
    """Closed Catmull-Rom spline through the given points."""
    out = []
    n = len(points)
    for i in range(n):
        p0, p1, p2, p3 = points[i - 1], points[i], points[(i + 1) % n], points[(i + 2) % n]
        for s in range(samples):
            t = s / samples
            t2, t3 = t * t, t * t * t
            out.append(tuple(
                0.5 * ((2 * p1[k]) + (-p0[k] + p2[k]) * t + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t2
                       + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * t3)
                for k in range(2)))
    return out


def thick_line(draw: ImageDraw.ImageDraw, points, width, fill=255) -> None:
    draw.line(pts(points), fill=fill, width=int(round(u(width))), joint="curve")
    r = width / 2
    for x, y in (points[0], points[-1]):
        circle(draw, x, y, r, fill)


def rounded_rect(draw: ImageDraw.ImageDraw, x0, y0, x1, y1, r, fill=255) -> None:
    draw.rounded_rectangle([u(x0), u(y0), u(x1), u(y1)], radius=u(r), fill=fill)


# ---------------------------------------------------------------------------
# Paint helpers
# ---------------------------------------------------------------------------

def solid(color: RGB, alpha: int = 255) -> Image.Image:
    return Image.new("RGBA", (S, S), (*color, alpha))


def vertical(top: RGB, bottom: RGB, y0: float = 0, y1: float = SIZE) -> Image.Image:
    ramp = Image.linear_gradient("L").resize((S, max(1, int(u(y1 - y0)))))
    mask = Image.new("L", (S, S), 0)
    mask.paste(ramp, (0, int(u(y0))))
    if y1 < SIZE:
        mask.paste(255, (0, int(u(y1)), S, S))
    return Image.composite(solid(bottom), solid(top), mask)


def radial(inner: RGB, outer: RGB, cx: float, cy: float, r: float) -> Image.Image:
    ramp = Image.radial_gradient("L").resize((int(u(2 * r)), int(u(2 * r))))
    mask = Image.new("L", (S, S), 255)
    mask.paste(ramp, (int(u(cx - r)), int(u(cy - r))))
    return Image.composite(solid(outer), solid(inner), mask)


def paint(base: Image.Image, layer: Image.Image, mask: Image.Image, opacity: float = 1.0) -> Image.Image:
    if opacity < 1.0:
        mask = mask.point(lambda v: int(v * opacity))
    rgba = layer.copy()
    rgba.putalpha(ImageChops.multiply(layer.getchannel("A"), mask))
    return Image.alpha_composite(base, rgba)


def shift(mask: Image.Image, dx: float, dy: float) -> Image.Image:
    return ImageChops.offset(mask, int(round(u(dx))), int(round(u(dy))))


def blur(mask: Image.Image, radius: float) -> Image.Image:
    return mask.filter(ImageFilter.GaussianBlur(u(radius)))


# ---------------------------------------------------------------------------
# Glyphs. Each returns (shape_mask, details) where details is a list of
# (mask, RGBA layer) painted over the glyph fill.
# ---------------------------------------------------------------------------

def glyph_virtue(pal):
    m = new_mask()
    d = ImageDraw.Draw(m)
    cx, cy = 32, 32
    for i in range(16):
        ang = math.radians(i * 22.5 - 90)
        long_ray = i % 2 == 0
        tip_r = 25 if long_ray else 20
        half = math.radians(7.5 if long_ray else 6.5)
        base_r = 12
        tip = (cx + math.cos(ang) * tip_r, cy + math.sin(ang) * tip_r)
        b0 = (cx + math.cos(ang - half) * base_r, cy + math.sin(ang - half) * base_r)
        b1 = (cx + math.cos(ang + half) * base_r, cy + math.sin(ang + half) * base_r)
        d.polygon(pts([b0, tip, b1]), fill=255)
    circle(d, cx, cy, 13.5)
    # heart cut-out shows the field through the sun
    heart = new_mask()
    hd = ImageDraw.Draw(heart)
    circle(hd, 28.6, 29.6, 4.1)
    circle(hd, 35.4, 29.6, 4.1)
    hd.polygon(pts([(24.6, 31.0), (39.4, 31.0), (32, 39.4)]), fill=255)
    m = ImageChops.subtract(m, heart)
    ring = new_mask()
    rd = ImageDraw.Draw(ring)
    rd.ellipse([u(32 - 13.5), u(32 - 13.5), u(32 + 13.5), u(32 + 13.5)], outline=255, width=int(u(1.2)))
    return m, [(ring, solid(pal["glyph_lo"]))]


def glyph_aether(pal):
    m = new_mask()
    d = ImageDraw.Draw(m)
    # Primary feathers fan out from the shoulder: (angle from +x, length, half-width). Negative = upward.
    shoulder = (34.5, 34.0)
    feathers = [(-34, 23.0, 4.4), (-16, 22.0, 4.2), (2, 19.0, 3.9), (20, 15.5, 3.5), (38, 11.5, 3.1)]
    lines = new_mask()
    ld = ImageDraw.Draw(lines)
    for side in (1, -1):
        sx = 32 + (shoulder[0] - 32) * side
        for ang, length, half in feathers:
            a = math.radians(ang)
            cx = sx + math.cos(a) * length / 2 * side
            cy = shoulder[1] + math.sin(a) * length / 2
            poly = rotated_ellipse(cx, cy, length / 2, half, ang if side == 1 else 180 - ang)
            d.polygon(pts(poly), fill=255)
            ld.polygon(pts(poly), outline=255, width=int(u(0.8)))
        # covert: the wing's leading arm
        arm = rotated_ellipse(sx + 7.5 * side, shoulder[1] - 4.5, 9.5, 4.0, -30 if side == 1 else 210)
        d.polygon(pts(arm), fill=255)
    circle(d, 32, 36.5, 4.6)  # soul orb between the wings
    orb = new_mask()
    circle(ImageDraw.Draw(orb), 32, 36.5, 4.6)
    lines = ImageChops.subtract(lines, blur(orb, 0.3))
    halo = new_mask()
    hd = ImageDraw.Draw(halo)
    hd.ellipse([u(23.5), u(13.5), u(40.5), u(20.5)], outline=255, width=int(u(2.4)))
    m = ImageChops.lighter(m, halo)
    return m, [
        (ImageChops.multiply(lines, m), solid(hexc("C9A24A"), 170)),
        (orb, radial(hexc("FFFFFF"), hexc("FFD86A"), 32, 35.5, 5)),
        (halo, vertical(hexc("FFF2B0"), hexc("E3A92A"), 13, 21)),
    ]


def glyph_nature(pal):
    m = new_mask()
    d = ImageDraw.Draw(m)
    base, tip = (19.0, 46.0), (47.0, 16.0)
    ax, ay = tip[0] - base[0], tip[1] - base[1]
    length = math.hypot(ax, ay)
    ux, uy = ax / length, ay / length
    nx, ny = -uy, ux
    left, right = [], []
    steps = 40
    for i in range(steps + 1):
        t = i / steps
        w = 12.0 * math.sin(math.pi * t) ** 0.85 * (1.0 - 0.18 * t)
        px, py = base[0] + ax * t, base[1] + ay * t
        left.append((px + nx * w, py + ny * w))
        right.append((px - nx * w * 0.92, py - ny * w * 0.92))
    d.polygon(pts(left + right[::-1]), fill=255)
    thick_line(d, [(13.5, 51.5), (20.5, 44.5)], 3.0)  # stem
    veins = new_mask()
    vd = ImageDraw.Draw(veins)
    vd.line(pts([(base[0] + ux * 2, base[1] + uy * 2), (base[0] + ax * 0.9, base[1] + ay * 0.9)]),
            fill=255, width=int(u(1.5)))
    for t, side in ((0.28, 1), (0.42, -1), (0.52, 1), (0.66, -1), (0.76, 1)):
        px, py = base[0] + ax * t, base[1] + ay * t
        reach = 8.5 * math.sin(math.pi * t)
        ex = px + (nx * side) * reach + ux * reach * 0.75
        ey = py + (ny * side) * reach + uy * reach * 0.75
        vd.line(pts([(px, py), (ex, ey)]), fill=255, width=int(u(1.0)))
    # light half of the leaf, split along the midrib
    half = new_mask()
    hd = ImageDraw.Draw(half)
    hd.polygon(pts([base, tip] + left[::-1]), fill=255)
    half = ImageChops.multiply(half, m)
    return m, [
        (half, solid(pal["glyph_hi"], 70)),
        (ImageChops.multiply(veins, m), solid(hexc("3F7A2A"), 210)),
    ]


def glyph_neutral(pal):
    m = new_mask()
    d = ImageDraw.Draw(m)
    rounded_rect(d, 30.6, 19.0, 33.4, 47.0, 1.0)          # post
    d.polygon(pts([(25.0, 46.0), (39.0, 46.0), (42.5, 51.0), (21.5, 51.0)]), fill=255)  # base
    circle(d, 32, 17.5, 3.3)                               # finial
    rounded_rect(d, 13.5, 21.6, 50.5, 24.6, 1.4)           # beam
    for hx in (17.5, 46.5):
        circle(d, hx, 23.1, 2.1)
        for ex in (hx - 5.5, hx + 5.5):
            d.line(pts([(hx, 24), (ex, 37.5)]), fill=255, width=int(u(1.1)))
        # pan: a shallow bowl
        d.chord([u(hx - 8), u(31.5), u(hx + 8), u(43.5)], start=0, end=180, fill=255)
    return m, []


def glyph_magic(pal):
    m = new_mask()
    d = ImageDraw.Draw(m)

    def star(cx, cy, r, inner, rot=0.0):
        out = []
        for i in range(8):
            ang = math.radians(rot + i * 45 - 90)
            rr = r if i % 2 == 0 else inner
            out.append((cx + math.cos(ang) * rr, cy + math.sin(ang) * rr))
        d.polygon(pts(out), fill=255)

    star(31, 33, 19.5, 4.6)
    star(47, 16.5, 6.5, 1.8)
    star(17.5, 48, 5.0, 1.5)
    circle(d, 48.5, 44.5, 1.6)
    circle(d, 16.0, 18.5, 1.3)
    ring = new_mask()
    rd = ImageDraw.Draw(ring)
    rd.arc([u(9), u(10), u(53), u(56)], start=200, end=330, fill=255, width=int(u(1.2)))
    rd.arc([u(9), u(10), u(53), u(56)], start=20, end=150, fill=255, width=int(u(1.2)))
    m = ImageChops.lighter(m, ring)
    core = new_mask()
    circle(ImageDraw.Draw(core), 31, 33, 3.2)
    return m, [(core, solid((255, 255, 255)))]


def glyph_ender(pal):
    m = new_mask()
    d = ImageDraw.Draw(m)
    upper, lower = [], []
    for i in range(41):
        t = i / 40
        x = 10 + 44 * t
        bulge = math.sin(math.pi * t) ** 0.9
        upper.append((x, 32 - 13.5 * bulge))
        lower.append((x, 32 + 13.5 * bulge))
    d.polygon(pts(upper + lower[::-1]), fill=255)
    iris = new_mask()
    circle(ImageDraw.Draw(iris), 32, 32, 10.0)
    pupil = new_mask()
    ellipse(ImageDraw.Draw(pupil), 32, 32, 2.6, 7.6)
    shine = new_mask()
    circle(ImageDraw.Draw(shine), 35.6, 27.8, 2.0)
    lid = new_mask()
    ImageDraw.Draw(lid).line(pts(upper[2:-2]), fill=255, width=int(u(1.6)))
    return m, [
        (lid, solid(hexc("6A2A94"), 200)),
        (iris, radial(hexc("7CF5C8"), hexc("0E6F57"), 32, 30, 11)),
        (pupil, solid(hexc("061612"))),
        (shine, solid((255, 255, 255), 235)),
    ]


def glyph_nether(pal):
    m = new_mask()
    d = ImageDraw.Draw(m)
    outer = [(32, 54), (23.5, 51), (17.5, 44), (16.5, 35.5), (19.5, 27), (23, 33), (24.5, 25), (28.5, 17.5),
             (31, 9.5), (35, 18), (37.5, 24.5), (40.5, 19), (44.5, 27.5), (47.5, 36), (46.5, 45), (40.5, 51.5)]
    d.polygon(pts(catmull_rom(outer)), fill=255)
    core = new_mask()
    inner = [(32, 52), (27, 49), (24.5, 43), (26, 36), (29.5, 30.5), (31, 25.5), (34.5, 31.5), (37.5, 36.5),
             (39, 43), (37, 48.5)]
    ImageDraw.Draw(core).polygon(pts(catmull_rom(inner)), fill=255)
    return m, [(core, vertical(hexc("FFF8C8"), hexc("FFC03A"), 25, 52))]


def glyph_evil(pal):
    m = new_mask()
    d = ImageDraw.Draw(m)
    circle(d, 32, 27.5, 14.5)                         # cranium
    rounded_rect(d, 22.5, 32, 41.5, 46, 4.5)          # jaw
    cut = new_mask()
    cd = ImageDraw.Draw(cut)
    ellipse(cd, 25.8, 29.5, 4.4, 4.9)                 # eye sockets
    ellipse(cd, 38.2, 29.5, 4.4, 4.9)
    cd.polygon(pts([(32, 34), (29.6, 38.6), (34.4, 38.6)]), fill=255)  # nose
    for tx in (27.2, 32, 36.8):                       # teeth gaps
        cd.line(pts([(tx, 41.5), (tx, 46.5)]), fill=255, width=int(u(1.2)))
    cd.line(pts([(23, 41.2), (41, 41.2)]), fill=255, width=int(u(1.0)))
    for sx in (20.5, 43.5):                           # cheek notches
        circle(cd, sx, 37.5, 2.2)
    m = ImageChops.subtract(m, cut)
    eyes = new_mask()
    ed = ImageDraw.Draw(eyes)
    circle(ed, 25.8, 30.2, 1.9)
    circle(ed, 38.2, 30.2, 1.9)
    eye_glow = blur(eyes, 1.6)
    return m, [
        (eye_glow, solid(hexc("FF2A1E"))),
        (eyes, solid(hexc("FFB0A0"))),
    ]


GLYPHS = {
    "virtue": glyph_virtue,
    "aether": glyph_aether,
    "nature": glyph_nature,
    "neutral": glyph_neutral,
    "magic": glyph_magic,
    "ender": glyph_ender,
    "nether": glyph_nether,
    "evil": glyph_evil,
}


# ---------------------------------------------------------------------------
# Composition
# ---------------------------------------------------------------------------

def glyph_layer(name: str, glow: bool = True) -> Image.Image:
    """Glyph with glow, shadow and details on a transparent S x S canvas."""
    pal = PALETTES[name]
    shape, details = GLYPHS[name](pal)
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    if glow:
        img = paint(img, solid(pal["glow"]), blur(shape, 3.2), 0.55)
    img = paint(img, solid(pal["shadow"]), blur(shift(shape, 0, 1.4), 0.7), 0.85)
    img = paint(img, vertical(pal["glyph_hi"], pal["glyph_lo"], 10, 54), shape)
    # top-edge highlight: the glyph minus itself nudged down
    edge = ImageChops.subtract(shape, shift(shape, 0, 0.9))
    img = paint(img, solid((255, 255, 255)), edge, 0.35)
    for mask, layer in details:
        img = paint(img, layer, mask)
    return img


def render_icon(name: str) -> Image.Image:
    pal = PALETTES[name]
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    outer = new_mask()
    rounded_rect(ImageDraw.Draw(outer), 0.5, 0.5, 63.5, 63.5, 13)
    rim = new_mask()
    rounded_rect(ImageDraw.Draw(rim), 1.5, 1.5, 62.5, 62.5, 12)
    field = new_mask()
    rounded_rect(ImageDraw.Draw(field), 5, 5, 59, 59, 9)

    # dark outline, then bevelled rim, then field
    img = paint(img, solid(tuple(int(c * 0.45) for c in pal["rim_lo"])), outer)
    img = paint(img, vertical(pal["rim_hi"], pal["rim_lo"], 1, 63), rim)
    bevel_light = ImageChops.subtract(rim, shift(rim, 0.8, 0.8))
    img = paint(img, solid((255, 255, 255)), bevel_light, 0.45)
    lip = new_mask()
    rounded_rect(ImageDraw.Draw(lip), 4, 4, 60, 60, 10)
    img = paint(img, solid(tuple(int(c * 0.55) for c in pal["rim_lo"])), lip)
    img = paint(img, radial(pal["field_in"], pal["field_out"], 32, 28, 40), field)

    # inner shadow along the top of the field
    inner_shadow = ImageChops.subtract(field, shift(field, 0, 2.2))
    img = paint(img, solid((0, 0, 0)), blur(inner_shadow, 1.0), 0.35)

    glyph = glyph_layer(name)
    glyph.putalpha(ImageChops.multiply(glyph.getchannel("A"), field))
    img = Image.alpha_composite(img, glyph)

    # faint gloss on the upper half of the field
    gloss = new_mask()
    ImageDraw.Draw(gloss).ellipse([u(-6), u(-30), u(70), u(26)], fill=255)
    gloss = ImageChops.multiply(blur(gloss, 2.5), field)
    img = paint(img, solid((255, 255, 255)), gloss, 0.10)

    return img.resize((SIZE, SIZE), Image.LANCZOS)


def render_glyph(name: str, size: int) -> Image.Image:
    """Glyph only (no badge), for marker FX overlays."""
    return glyph_layer(name).resize((size, size), Image.LANCZOS)


def main() -> None:
    for name in PALETTES:
        icon = render_icon(name)
        for out in OUTPUTS:
            out.mkdir(parents=True, exist_ok=True)
            icon.save(out / f"{name}.png", optimize=True)
            (out / f"{name}.png.mcmeta").write_text(
                '{\n  "texture": {\n    "blur": true\n  }\n}\n', encoding="utf-8")
        print(f"wrote {name}")


if __name__ == "__main__":
    main()
