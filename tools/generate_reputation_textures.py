#!/usr/bin/env python3
"""Generate RatRep reputation GUI textures at exact blit sizes."""
from __future__ import annotations

import math
import shutil
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS_AI = Path.home() / ".cursor/projects/c-Users-epici-Desktop-My-Modding-Development-SolarsMobs-Forge-1-20-1-RatRep/assets"
JAR_ASSETS = ROOT / "src/main/resources/assets/ratrep"
JAR_TEX = JAR_ASSETS / "textures/gui/reputation"
BUILTIN = ROOT / "src/main/resources/resourcepacks/faction_themes"
RATPACK = ROOT / "RatPack DataPack"
FACTIONS_SRC = ROOT / "src/main/resources/data/ratrep/ratrep/factions"
THEMES_SRC = JAR_ASSETS / "ratrep/themes"

FACTIONS = {
    "virtue": {
        "pale": (255, 253, 231),
        "deep": (245, 240, 220),
        "neg_pale": (176, 169, 144),
        "neg_deep": (109, 103, 88),
        "border": (255, 248, 225),
        "accent": (212, 175, 55),
    },
    "neutral": {
        "pale": (245, 247, 248),
        "deep": (176, 190, 197),
        "neg_pale": (144, 164, 174),
        "neg_deep": (84, 110, 122),
        "border": (236, 239, 241),
        "accent": (207, 216, 220),
    },
    "evil": {
        "pale": (158, 158, 158),
        "deep": (33, 33, 33),
        "neg_pale": (66, 66, 66),
        "neg_deep": (0, 0, 0),
        "border": (97, 97, 97),
        "accent": (80, 80, 80),
    },
    "aether": {
        "pale": (255, 243, 196),
        "deep": (212, 175, 55),
        "neg_pale": (138, 122, 64),
        "neg_deep": (92, 74, 18),
        "border": (232, 212, 138),
        "accent": (255, 236, 160),
    },
    "nether": {
        "pale": (255, 205, 210),
        "deep": (198, 40, 40),
        "neg_pale": (122, 32, 32),
        "neg_deep": (62, 10, 10),
        "border": (239, 154, 154),
        "accent": (255, 80, 80),
    },
    "ender": {
        "pale": (224, 192, 248),
        "deep": (156, 39, 176),
        "neg_pale": (94, 58, 120),
        "neg_deep": (42, 16, 64),
        "border": (206, 147, 216),
        "accent": (200, 80, 255),
    },
    "nature": {
        "pale": (200, 240, 192),
        "deep": (46, 125, 50),
        "neg_pale": (78, 107, 72),
        "neg_deep": (27, 61, 28),
        "border": (129, 199, 132),
        "accent": (120, 220, 80),
    },
    "magic": {
        "pale": (187, 222, 251),
        "deep": (21, 101, 192),
        "neg_pale": (58, 74, 122),
        "neg_deep": (13, 27, 58),
        "border": (144, 202, 249),
        "accent": (80, 180, 255),
    },
}


def lerp(a: int, b: int, t: float) -> int:
    return int(round(a + (b - a) * max(0.0, min(1.0, t))))


def mix(c0: tuple[int, int, int], c1: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    return (lerp(c0[0], c1[0], t), lerp(c0[1], c1[1], t), lerp(c0[2], c1[2], t))


def shade(c: tuple[int, int, int], f: float) -> tuple[int, int, int]:
    return (max(0, min(255, int(c[0] * f))), max(0, min(255, int(c[1] * f))), max(0, min(255, int(c[2] * f))))


class Canvas:
    def __init__(self, w: int, h: int, fill=(0, 0, 0, 0)):
        self.w = w
        self.h = h
        self.px = [fill[0], fill[1], fill[2], fill[3]] * (w * h)

    def _i(self, x: int, y: int) -> int:
        return (y * self.w + x) * 4

    def in_bounds(self, x: int, y: int) -> bool:
        return 0 <= x < self.w and 0 <= y < self.h

    def set(self, x: int, y: int, rgb: tuple[int, int, int], a: int = 255) -> None:
        if not self.in_bounds(x, y):
            return
        i = self._i(x, y)
        self.px[i] = rgb[0]
        self.px[i + 1] = rgb[1]
        self.px[i + 2] = rgb[2]
        self.px[i + 3] = a

    def blend(self, x: int, y: int, rgb: tuple[int, int, int], a: int) -> None:
        if not self.in_bounds(x, y) or a <= 0:
            return
        i = self._i(x, y)
        src_a = a / 255.0
        dst_a = self.px[i + 3] / 255.0
        out_a = src_a + dst_a * (1.0 - src_a)
        if out_a <= 0:
            return
        for c in range(3):
            src = rgb[c] * src_a
            dst = self.px[i + c] * dst_a * (1.0 - src_a)
            self.px[i + c] = int(round((src + dst) / out_a))
        self.px[i + 3] = int(round(out_a * 255))

    def fill_rect(self, x: int, y: int, w: int, h: int, rgb: tuple[int, int, int], a: int = 255) -> None:
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, rgb, a)

    def hline(self, x: int, y: int, w: int, rgb: tuple[int, int, int], a: int = 255) -> None:
        for xx in range(x, x + w):
            self.set(xx, y, rgb, a)

    def vline(self, x: int, y: int, h: int, rgb: tuple[int, int, int], a: int = 255) -> None:
        for yy in range(y, y + h):
            self.set(x, yy, rgb, a)

    def rect(self, x: int, y: int, w: int, h: int, rgb: tuple[int, int, int], a: int = 255) -> None:
        self.hline(x, y, w, rgb, a)
        self.hline(x, y + h - 1, w, rgb, a)
        self.vline(x, y, h, rgb, a)
        self.vline(x + w - 1, y, h, rgb, a)

    def circle(self, cx: float, cy: float, r: float, rgb: tuple[int, int, int], a: int = 255, fill: bool = False, thickness: float = 1.0) -> None:
        rr = int(math.ceil(r + thickness + 1))
        for y in range(int(cy) - rr, int(cy) + rr + 1):
            for x in range(int(cx) - rr, int(cx) + rr + 1):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if fill:
                    if d <= r:
                        fade = 1.0 if d <= r - 0.6 else max(0.0, r - d)
                        self.blend(x, y, rgb, int(a * fade))
                elif abs(d - r) <= thickness:
                    fade = 1.0 - abs(d - r) / (thickness + 0.001)
                    self.blend(x, y, rgb, int(a * fade))

    def diamond(self, cx: int, cy: int, r: int, rgb: tuple[int, int, int], a: int = 255) -> None:
        for y in range(-r, r + 1):
            span = r - abs(y)
            for x in range(-span, span + 1):
                self.set(cx + x, cy + y, rgb, a)

    def save(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        raw = bytearray()
        stride = self.w * 4
        buf = bytes(self.px)
        for y in range(self.h):
            raw.append(0)
            raw.extend(buf[y * stride:(y + 1) * stride])

        def chunk(tag: bytes, data: bytes) -> bytes:
            crc = zlib.crc32(tag + data) & 0xFFFFFFFF
            return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

        png = b"\x89PNG\r\n\x1a\n"
        png += chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0))
        png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        png += chunk(b"IEND", b"")
        path.write_bytes(png)


def draw_symbol(c: Canvas, name: str, cx: int, cy: int, col: tuple[int, int, int], hi: tuple[int, int, int]) -> None:
    if name == "virtue":
        c.circle(cx, cy, 7, col, fill=True)
        c.circle(cx, cy, 7, hi, fill=False, thickness=1.2)
        for ang in range(8):
            rad = math.radians(ang * 45)
            x0 = int(round(cx + math.cos(rad) * 8))
            y0 = int(round(cy + math.sin(rad) * 8))
            x1 = int(round(cx + math.cos(rad) * 12))
            y1 = int(round(cy + math.sin(rad) * 12))
            steps = max(abs(x1 - x0), abs(y1 - y0), 1)
            for i in range(steps + 1):
                t = i / steps
                c.set(int(round(x0 + (x1 - x0) * t)), int(round(y0 + (y1 - y0) * t)), hi)
        c.fill_rect(cx - 1, cy - 4, 3, 9, hi)
        c.fill_rect(cx - 4, cy - 1, 9, 3, hi)
    elif name == "neutral":
        c.circle(cx, cy, 10, col, fill=False, thickness=1.6)
        c.fill_rect(cx - 8, cy - 1, 17, 3, col)
        c.diamond(cx, cy, 2, hi)
    elif name == "evil":
        for y, span in ((-6, 1), (-5, 2), (-4, 3), (-3, 4), (-2, 5), (-1, 6), (0, 7), (1, 6), (2, 5), (3, 3), (4, 2)):
            c.hline(cx - span, cy + y, span * 2 + 1, col)
        c.set(cx - 3, cy - 1, hi)
        c.set(cx + 3, cy - 1, hi)
        c.hline(cx - 2, cy + 2, 5, hi)
        c.set(cx - 4, cy + 5, col)
        c.set(cx + 4, cy + 5, col)
    elif name == "aether":
        c.fill_rect(cx - 2, cy - 11, 5, 23, col)
        c.fill_rect(cx - 8, cy - 4, 17, 5, col)
        c.fill_rect(cx - 1, cy - 10, 3, 21, hi)
        c.fill_rect(cx - 7, cy - 3, 15, 3, hi)
        c.diamond(cx, cy - 11, 2, hi)
    elif name == "nether":
        for dx, sign in ((-5, -1), (5, 1)):
            c.vline(cx + dx, cy - 10, 8, col)
            c.set(cx + dx + sign, cy - 11, col)
            c.set(cx + dx + sign * 2, cy - 10, hi)
        c.circle(cx, cy + 2, 7, col, fill=True)
        c.diamond(cx, cy + 1, 3, hi)
        c.set(cx - 3, cy + 1, shade(hi, 0.4))
        c.set(cx + 3, cy + 1, shade(hi, 0.4))
    elif name == "ender":
        for y, span in ((-4, 4), (-3, 7), (-2, 9), (-1, 10), (0, 11), (1, 10), (2, 9), (3, 7), (4, 4)):
            c.hline(cx - span, cy + y, span * 2 + 1, col)
        c.circle(cx, cy, 4, hi, fill=True)
        c.circle(cx, cy, 2, shade(col, 0.25), fill=True)
        c.set(cx + 1, cy - 1, (255, 255, 255))
    elif name == "nature":
        for y in range(-11, 10):
            for x in range(-7, 8):
                # pointed leaf
                ny = (y + 11) / 20.0
                maxs = int(7 * math.sin(ny * math.pi))
                if abs(x) <= maxs:
                    c.set(cx + x, cy + y, col if x >= -1 else shade(col, 0.75))
        c.vline(cx, cy - 9, 20, hi)
        for i in range(3):
            c.set(cx + 2 + i, cy - 4 + i * 3, hi)
            c.set(cx - 2 - i, cy - 2 + i * 3, shade(hi, 0.85))
    elif name == "magic":
        c.diamond(cx, cy, 10, col)
        c.diamond(cx, cy, 6, hi)
        c.diamond(cx, cy, 2, (255, 255, 255))
        for dx, dy in ((0, -13), (0, 13), (-13, 0), (13, 0), (9, 9), (-9, 9), (9, -9), (-9, -9)):
            c.set(cx + dx, cy + dy, hi)
            c.set(cx + dx // 2, cy + dy // 2, col)


def make_icon(name: str, pal: dict):
    # 64x64 badge from faction_icons.py (needs Pillow); returns a PIL image.
    import faction_icons
    return faction_icons.render_icon(name)


def glyph_canvas(name: str, pal: dict, size: int = 32) -> Canvas:
    """Glyph for the marker FX. Uses the faction_icons.py art when Pillow is available,
    otherwise falls back to the 32px pixel-art symbol."""
    try:
        import faction_icons
    except ImportError:
        glyph = Canvas(32, 32)
        draw_symbol(glyph, name, 16, 16, pal["accent"], pal["pale"])
        return glyph
    glyph = Canvas(size, size)
    glyph.px = list(faction_icons.render_glyph(name, size).tobytes())
    return glyph


def make_bar(pal: dict) -> Canvas:
    w, h = 360, 24
    c = Canvas(w, h)
    for x in range(w):
        t = x / (w - 1)
        base = mix(mix(pal["pale"], pal["deep"], t), pal["accent"], t * 0.72)
        for y in range(h):
            if y == 0:
                col = mix(base, (255, 255, 255), 0.45)
            elif y == 1:
                col = mix(base, pal["pale"], 0.35)
            elif y >= h - 2:
                col = shade(base, 0.62)
            elif y >= h - 4:
                col = shade(base, 0.82)
            else:
                shine = 0.12 * math.sin((x / 18.0) + y * 0.2)
                col = mix(base, pal["pale"], 0.08 + shine)
            # dither stripe
            if (x + y) % 7 == 0 and 2 < y < h - 3:
                col = mix(col, pal["accent"], 0.18)
            c.set(x, y, col)
    # inner rim
    c.hline(0, 0, w, pal["pale"])
    c.hline(0, h - 1, w, shade(pal["deep"], 0.5))
    c.vline(0, 0, h, shade(pal["deep"], 0.7))
    c.vline(w - 1, 0, h, pal["accent"])
    # sparkle ticks every 45px (roughly 25-rep steps at 2x)
    for x in range(22, w, 45):
        c.set(x, 3, pal["pale"])
        c.set(x, 4, mix(pal["pale"], pal["accent"], 0.4))
    return c


def make_frame(pal: dict) -> Canvas:
    w, h = 376, 40
    inset = 8
    c = Canvas(w, h, (*pal["neg_deep"], 255))
    track = shade(pal["neg_deep"], 0.85)
    c.fill_rect(inset, inset, w - inset * 2, h - inset * 2, track)
    # beveled border
    c.rect(0, 0, w, h, pal["pale"])
    c.rect(1, 1, w - 2, h - 2, pal["accent"])
    c.rect(2, 2, w - 4, h - 4, mix(pal["deep"], pal["accent"], 0.4))
    c.rect(3, 3, w - 6, h - 6, pal["border"])
    # inner lip
    c.rect(inset - 1, inset - 1, w - inset * 2 + 2, h - inset * 2 + 2, mix(pal["border"], pal["pale"], 0.4))
    # corner studs
    for cx, cy in ((4, 4), (w - 5, 4), (4, h - 5), (w - 5, h - 5)):
        c.fill_rect(cx - 1, cy - 1, 3, 3, pal["pale"])
        c.set(cx, cy, pal["accent"])
    # ticks at 25/50/75 of inner track ( -250 / 0 / 250 )
    inner_w = w - inset * 2
    for frac, tall in ((0.25, 5), (0.5, 7), (0.75, 5)):
        x = inset + int(round(inner_w * frac))
        c.vline(x, 3, tall, pal["pale"])
        c.vline(x, h - 3 - tall, tall, pal["pale"])
        c.set(x, inset - 2, pal["accent"])
        c.set(x, h - inset + 1, pal["accent"])
    return c


def make_fx_frame(name: str, pal: dict, frame: int, intense: bool) -> Canvas:
    c = Canvas(64, 64)
    cx, cy = 32.0, 32.0
    t = frame / 7.0
    radius = (8 if not intense else 10) + t * (20 if not intense else 24)
    ring_a = int((200 if intense else 160) * (1.0 - t * 0.35))
    c.circle(cx, cy, radius, pal["pale"], a=ring_a, fill=False, thickness=1.8 if intense else 1.3)
    c.circle(cx, cy, radius * 0.62, pal["accent"], a=int(ring_a * 0.75), fill=False, thickness=1.1)
    if intense:
        c.circle(cx, cy, radius * 1.18, pal["border"], a=int(ring_a * 0.45), fill=False, thickness=1.0)
        c.circle(cx, cy, 5 + t * 3, pal["pale"], a=int(90 + 80 * (1 - t)), fill=True)
    # rotating sparkles
    n = 10 if intense else 6
    for i in range(n):
        ang = math.radians(i * (360 / n) + frame * 18)
        rr = radius * (0.85 if i % 2 == 0 else 1.05)
        sx = int(round(cx + math.cos(ang) * rr))
        sy = int(round(cy + math.sin(ang) * rr))
        c.blend(sx, sy, pal["pale"], 220)
        c.blend(sx + 1, sy, pal["accent"], 140)
        c.blend(sx, sy + 1, pal["accent"], 140)
        if intense:
            c.blend(sx - 1, sy, (255, 255, 255), 100)
    # center glyph, rendered at the scaled size and centered on the 64 canvas
    scale = 1.0 + t * (0.35 if intense else 0.2)
    size = int(round(32 * scale))
    glyph = glyph_canvas(name, pal, size)
    ga = int(230 * (0.75 + 0.25 * math.sin(t * math.pi)))
    off = 32 - size // 2
    for y in range(glyph.h):
        for x in range(glyph.w):
            i = (y * glyph.w + x) * 4
            if glyph.px[i + 3] < 16:
                continue
            rgb = (glyph.px[i], glyph.px[i + 1], glyph.px[i + 2])
            if glyph.w == size:
                tx, ty = off + x, off + y
            else:  # 32px pixel-art fallback: spread pixels to the scaled size
                tx, ty = int(round(32 + (x - 16) * scale)), int(round(32 + (y - 16) * scale))
            c.blend(tx, ty, rgb, ga * glyph.px[i + 3] // 255)
    return c


def make_fx_strip(name: str, pal: dict, intense: bool) -> Canvas:
    strip = Canvas(64, 64 * 8)
    for frame in range(8):
        fr = make_fx_frame(name, pal, frame, intense)
        for y in range(64):
            for x in range(64):
                i = (y * 64 + x) * 4
                strip.set(x, frame * 64 + y, (fr.px[i], fr.px[i + 1], fr.px[i + 2]), fr.px[i + 3])
    return strip


def copy_tree(src: Path, dst: Path) -> None:
    dst.parent.mkdir(parents=True, exist_ok=True)
    if src.is_dir():
        if dst.exists():
            shutil.rmtree(dst)
        shutil.copytree(src, dst)
    else:
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)


def assemble_pack() -> None:
    # textures into jar
    for name, pal in FACTIONS.items():
        make_icon(name, pal).save(JAR_TEX / f"{name}.png", optimize=True)
        (JAR_TEX / f"{name}.png.mcmeta").write_text('{\n  "texture": {\n    "blur": true\n  }\n}\n', encoding="utf-8")
        make_bar(pal).save(JAR_TEX / "bars" / f"{name}.png")
        make_frame(pal).save(JAR_TEX / "frames" / f"{name}.png")
        make_fx_strip(name, pal, False).save(JAR_TEX / "fx" / f"{name}_250.png")
        make_fx_strip(name, pal, True).save(JAR_TEX / "fx" / f"{name}_500.png")
        print(f"wrote {name}")

    sounds_src = BUILTIN / "assets/ratrep/sounds.json"
    sounds_dst = JAR_ASSETS / "sounds.json"
    if sounds_src.exists():
        shutil.copy2(sounds_src, sounds_dst)

    # built-in pack: copy jar assets + existing pack.mcmeta
    builtin_assets = BUILTIN / "assets/ratrep"
    for rel in ("textures/gui/reputation", "ratrep/themes"):
        copy_tree(JAR_ASSETS / rel, builtin_assets / rel)
    if sounds_dst.exists():
        shutil.copy2(sounds_dst, builtin_assets / "sounds.json")

    # RatPack combined pack
    if RATPACK.exists():
        for child in RATPACK.iterdir():
            if child.is_dir():
                shutil.rmtree(child)
            else:
                child.unlink()
    (RATPACK / "assets/ratrep").mkdir(parents=True, exist_ok=True)
    copy_tree(JAR_ASSETS / "textures/gui/reputation", RATPACK / "assets/ratrep/textures/gui/reputation")
    copy_tree(THEMES_SRC, RATPACK / "assets/ratrep/ratrep/themes")
    if sounds_dst.exists():
        shutil.copy2(sounds_dst, RATPACK / "assets/ratrep/sounds.json")
    copy_tree(FACTIONS_SRC, RATPACK / "data/ratrep/ratrep/factions")

    (RATPACK / "pack.mcmeta").write_text(
        '{\n  "pack": {\n    "description": "RatPack — detailed RatRep bars, frames, and 250/500 marker FX.",\n    "pack_format": 15\n  }\n}\n',
        encoding="utf-8",
    )
    (BUILTIN / "pack.mcmeta").write_text(
        '{\n  "pack": {\n    "description": "RatPack faction themes: detailed bars, frames, marker FX, and sounds.",\n    "pack_format": 15\n  }\n}\n',
        encoding="utf-8",
    )

    pack_src = ASSETS_AI / "ratpack_pack.png"
    if pack_src.exists():
        try:
            from PIL import Image
            img = Image.open(pack_src).convert("RGBA").resize((256, 256), Image.Resampling.NEAREST)
            img.save(RATPACK / "pack.png")
        except Exception:
            shutil.copy2(pack_src, RATPACK / "pack.png")


if __name__ == "__main__":
    assemble_pack()
    print("done")
