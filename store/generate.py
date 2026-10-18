"""Store visuals of Carbure: framed screenshots with a title, from the captures of raw/.

Usage: python generate.py ios|android   (needs Pillow; run from this folder)

The captures come from the demo mode, in French, with the status bar at 9:41.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).parent
PINK = (255, 45, 85)
PINK_DEEP = (194, 24, 91)
DARK_TOP = (58, 13, 28)
DARK_BOTTOM = (11, 11, 15)
WHITE = (255, 255, 255)
BEZEL_RATIO = 0.028

SLIDES = [
    ("tx", "01-transactions", "Toutes vos dépenses au même endroit", "Vos opérations bancaires, classées par catégorie", False),
    ("budget", "02-budgets", "Vos budgets sous contrôle", "Voyez où vous en êtes ce mois-ci, catégorie par catégorie", False),
    ("insights", "03-apercus", "Votre mois en un coup d'œil", "Dépenses, revenus et reste du mois", False),
    ("trend", "04-tendances", "Suivez vos tendances", "24 mois d'historique pour mieux épargner", False),
    ("budget_dark", "05-mode-sombre", "Belle de jour comme de nuit", "Le mode sombre suit votre téléphone", True),
    ("login", "06-votre-serveur", "Votre serveur, vos données", "Carbure se connecte à votre propre serveur. Essayez-la sans compte avec la démo", False),
]

PLATFORMS = {
    # App Store: iPhone 6.9" display
    "ios": dict(size=(1320, 2868), corner=0.125, fonts=("/System/Library/Fonts/SFNS.ttf", "Bold", "Regular")),
    # Google Play: phone, 1:2 at most
    "android": dict(size=(1260, 2520), corner=0.085, fonts=(str(HERE / "fonts/Roboto-Bold.ttf"), None, str(HERE / "fonts/Roboto-Regular.ttf"))),
}


def font(platform: str, bold: bool, size: int) -> ImageFont.FreeTypeFont:
    path, bold_name, regular = PLATFORMS[platform]["fonts"]
    if bold_name is None:
        return ImageFont.truetype(path if bold else regular, size)
    face = ImageFont.truetype(path, size)
    face.set_variation_by_name(bold_name if bold else regular)
    return face


def gradient(size, top, bottom) -> Image.Image:
    width, height = size
    column = Image.new("RGB", (1, height))
    for y in range(height):
        t = y / (height - 1)
        column.putpixel((0, y), tuple(round(a + (b - a) * t) for a, b in zip(top, bottom)))
    return column.resize(size)


def wrap(draw, text, face, max_width):
    """Lines fitting in max_width, as even as possible: no word left alone on the last line."""
    lines, line = [], ""
    for word in text.split():
        candidate = f"{line} {word}".strip()
        if draw.textlength(candidate, font=face) <= max_width or not line:
            line = candidate
        else:
            lines.append(line)
            line = word
    lines.append(line)
    return balanced(draw, text.split(), face, len(lines), max_width) or lines


def balanced(draw, words, face, count, max_width):
    """The split of words in count lines whose longest line is the shortest."""
    if count == 1:
        return [" ".join(words)]
    best, best_width = None, None
    for cut in range(1, len(words) - count + 2):
        rest = balanced(draw, words[cut:], face, count - 1, max_width)
        if rest is None:
            continue
        lines = [" ".join(words[:cut])] + rest
        width = max(draw.textlength(line, font=face) for line in lines)
        if width <= max_width and (best_width is None or width < best_width):
            best, best_width = lines, width
    return best


def draw_centered(draw, lines, face, top, width, color, spacing):
    y = top
    for line in lines:
        x = (width - draw.textlength(line, font=face)) / 2
        draw.text((x, y), line, font=face, fill=color)
        y += face.size + spacing
    return y


def framed_phone(screen: Image.Image, width: int, corner_ratio: float) -> Image.Image:
    bezel = round(width * BEZEL_RATIO)
    inner_w = width - 2 * bezel
    inner_h = round(screen.height * inner_w / screen.width)
    height = inner_h + 2 * bezel
    radius = round(width * corner_ratio)

    phone = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    body = ImageDraw.Draw(phone)
    body.rounded_rectangle((0, 0, width - 1, height - 1), radius, fill=(18, 18, 20), outline=(70, 70, 76), width=max(2, bezel // 6))

    content = screen.convert("RGB").resize((inner_w, inner_h), Image.LANCZOS)
    mask = Image.new("L", (inner_w, inner_h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, inner_w - 1, inner_h - 1), radius - bezel, fill=255)
    phone.paste(content, (bezel, bezel), mask)
    return phone


def with_shadow(canvas: Image.Image, phone: Image.Image, position):
    blur = phone.width // 18
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    alpha = phone.split()[3].point(lambda a: a * 0.45)
    shadow.paste((0, 0, 0, 255), (position[0], position[1] + blur // 2), alpha)
    canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(blur)))
    canvas.alpha_composite(phone, position)


def slide(platform, raw, title, subtitle, dark) -> Image.Image:
    config = PLATFORMS[platform]
    width, height = config["size"]
    background = gradient((width, height), DARK_TOP if dark else PINK, DARK_BOTTOM if dark else PINK_DEEP)
    canvas = background.convert("RGBA")
    draw = ImageDraw.Draw(canvas)

    title_face = font(platform, True, round(width * 0.074))
    subtitle_face = font(platform, False, round(width * 0.038))
    max_text = width * 0.84
    y = draw_centered(draw, wrap(draw, title, title_face, max_text), title_face, round(height * 0.055), width, WHITE, round(title_face.size * 0.12))
    y = draw_centered(draw, wrap(draw, subtitle, subtitle_face, max_text), subtitle_face, y + round(height * 0.012), width, (255, 255, 255, 215), round(subtitle_face.size * 0.25))

    screen = Image.open(HERE / "raw" / f"{raw}.png")
    top = y + round(height * 0.035)
    bottom_margin = round(height * 0.03)
    aspect = screen.height / screen.width
    bezels = 2 * BEZEL_RATIO
    phone_width = min(round(width * 0.80), round((height - top - bottom_margin) / ((1 - bezels) * aspect + bezels)))
    phone = framed_phone(screen, phone_width, config["corner"])
    with_shadow(canvas, phone, ((width - phone.width) // 2, top))
    return canvas.convert("RGB")


def feature_graphic():
    """Google Play feature graphic, 1024 x 500."""
    size = (1024, 500)
    canvas = gradient(size, PINK, PINK_DEEP).convert("RGBA")
    draw = ImageDraw.Draw(canvas)
    icon = Image.open(HERE / "icon.png").convert("RGBA").resize((132, 132), Image.LANCZOS)
    mask = Image.new("L", icon.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, 131, 131), 30, fill=255)
    tile = Image.new("RGBA", icon.size, (0, 0, 0, 0))
    tile.paste(icon, (0, 0), mask)
    with_shadow(canvas, tile, (64, 92))
    draw.text((64, 250), "Carbure", font=font("android", True, 76), fill=WHITE)
    tagline = wrap(draw, "Reprenez le contrôle de votre budget", font("android", False, 32), 470)
    draw_centered_left(draw, tagline, font("android", False, 32), 64, 350)

    phone = framed_phone(Image.open(HERE / "raw" / "budget.png"), 330, PLATFORMS["android"]["corner"])
    with_shadow(canvas, phone, (620, 60))
    return canvas.convert("RGB")


def draw_centered_left(draw, lines, face, x, top):
    for index, line in enumerate(lines):
        draw.text((x, top + index * round(face.size * 1.3)), line, font=face, fill=(255, 255, 255, 225))


def main(platform):
    output = HERE / "fr"
    output.mkdir(exist_ok=True)
    for raw, name, title, subtitle, dark in SLIDES:
        slide(platform, raw, title, subtitle, dark).save(output / f"{name}.png", optimize=True)
        print(output / f"{name}.png")
    if platform == "android":
        feature_graphic().save(HERE / "feature-graphic.png", optimize=True)
        Image.open(HERE / "icon.png").convert("RGBA").resize((512, 512), Image.LANCZOS).save(HERE / "icon-512.png", optimize=True)
        print(HERE / "feature-graphic.png", HERE / "icon-512.png")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "ios")
