"""Handmade RatRep logo: Trebuchet MS Bold + a simple rat face."""

from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
OUT_DIR = ROOT / "docs" / "branding"

WHITE = (255, 255, 255, 255)
INK = (16, 16, 16)


def font_path() -> str:
    fonts = Path(r"C:\Windows\Fonts")
    for name in ("trebucbd.ttf", "trebuc.ttf"):
        candidate = fonts / name
        if candidate.exists():
            return str(candidate)
    raise FileNotFoundError("Trebuchet MS not found")


def load_font(size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(font_path(), size=size)


def rat_head_poly(cx: float, cy: float, rx: float, ry: float, k: float = 0.5, steps: int = 96):
    """Smooth head that is round in back and tapered toward the snout."""
    pts = []
    for i in range(steps):
        t = 2 * math.pi * i / steps
        x = cx + rx * math.cos(t)
        y = cy + ry * math.sin(t) * (1.0 - k * math.cos(t))
        pts.append((x, y))
    return pts


def draw_rat_face(draw: ImageDraw.ImageDraw, ox: float, oy: float, s: float) -> None:
    """Side-facing rat head: ears, snout, eye, whiskers."""

    def p(x: float, y: float) -> tuple[float, float]:
        return (ox + x * s, oy + y * s)

    def oval(x0, y0, x1, y1, fill=INK):
        draw.ellipse([p(x0, y0), p(x1, y1)], fill=fill)

    def disc(x: float, y: float, r: float, fill=INK):
        oval(x - r, y - r, x + r, y + r, fill=fill)

    draw.polygon(rat_head_poly(ox + 82 * s, oy + 78 * s, 66 * s, 38 * s), fill=INK)

    oval(36, 2, 64, 46)
    oval(40, 10, 54, 30, fill=WHITE)
    oval(60, 0, 90, 44)
    oval(72, 8, 86, 28, fill=WHITE)
    disc(63, 28, 8)

    disc(68, 72, 8, fill=WHITE)
    disc(70, 74, 3.5)

    width = max(2, int(2.0 * s))
    origin = p(142, 78)
    for dest in ((176, 60), (182, 78), (174, 96)):
        draw.line([origin, p(*dest)], fill=INK, width=width)


def measure(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont):
    bbox = draw.textbbox((0, 0), text, font=font)
    return bbox[2] - bbox[0], bbox[3] - bbox[1], bbox[1]


def save_rgb(img: Image.Image, path: Path, out_size: tuple[int, int]) -> None:
    if img.size != out_size:
        img = img.resize(out_size, Image.Resampling.LANCZOS)
    img.convert("RGB").save(path, "PNG")


def render_face(canvas_size: tuple[int, int], scale: float, ox: float, oy: float) -> Image.Image:
    rat = Image.new("RGBA", canvas_size, (0, 0, 0, 0))
    draw_rat_face(ImageDraw.Draw(rat), ox, oy, scale)
    crop = rat.getbbox()
    return rat.crop(crop)


def make_square(path: Path, size: int = 1024) -> None:
    render = size * 2
    img = Image.new("RGBA", (render, render), WHITE)
    draw = ImageDraw.Draw(img)

    rat = render_face((render, render), 4.4, 280, 120)
    target_w = int(render * 0.46)
    ratio = target_w / rat.width
    rat = rat.resize((target_w, int(rat.height * ratio)), Image.Resampling.LANCZOS)

    font = load_font(int(render * 0.155))
    text = "RatRep"
    tw, th, top = measure(draw, text, font)

    gap = int(render * 0.05)
    block_h = rat.height + gap + th
    top_y = (render - block_h) // 2
    img.alpha_composite(rat, ((render - rat.width) // 2, top_y))
    draw.text(((render - tw) // 2, top_y + rat.height + gap - top), text, font=font, fill=INK)
    save_rgb(img, path, (size, size))


def make_banner(path: Path, width: int = 1920, height: int = 1080) -> None:
    rw, rh = width * 2, height * 2
    img = Image.new("RGBA", (rw, rh), WHITE)
    draw = ImageDraw.Draw(img)

    rat = render_face((rw, rh), 6.2, 80, 80)
    target_h = int(rh * 0.42)
    ratio = target_h / rat.height
    rat = rat.resize((int(rat.width * ratio), target_h), Image.Resampling.LANCZOS)

    font = load_font(int(rh * 0.175))
    text = "RatRep"
    tw, th, top = measure(draw, text, font)

    gap = int(rw * 0.04)
    block_w = tw + gap + rat.width
    left = (rw - block_w) // 2
    text_y = (rh - th) // 2 - top
    draw.text((left, text_y), text, font=font, fill=INK)
    img.alpha_composite(rat, (left + tw + gap, (rh - rat.height) // 2))
    save_rgb(img, path, (width, height))


def make_icon(path: Path, size: int = 512) -> None:
    render = size * 2
    img = Image.new("RGBA", (render, render), WHITE)
    rat = render_face((render, render), 3.6, 40, 40)
    pad = int(render * 0.16)
    max_w, max_h = render - pad * 2, render - pad * 2
    ratio = min(max_w / rat.width, max_h / rat.height)
    rat = rat.resize((int(rat.width * ratio), int(rat.height * ratio)), Image.Resampling.LANCZOS)
    img.alpha_composite(rat, ((render - rat.width) // 2, (render - rat.height) // 2))
    save_rgb(img, path, (size, size))


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    make_square(OUT_DIR / "ratrep_logo.png")
    make_banner(OUT_DIR / "ratrep_banner.png")
    make_icon(OUT_DIR / "ratrep_icon.png")
    print(f"wrote {OUT_DIR}")


if __name__ == "__main__":
    main()
