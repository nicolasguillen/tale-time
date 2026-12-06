"""`story screenshots`: lays out the store screenshots from the app's own captures.

`fastlane ios screenshots` captures *Noelia y Coco* held still on an iPhone 6.9" and an iPad 13" simulator, in every
store language (iosApp/iosAppUITests/StoreScreenshots.swift), into iosApp/build/screenshots/<device>/<lang>/. This puts
each capture on a store-sized canvas: its own picture blurred and washed in cream behind, a headline in the app's font
(Andika Bold) with a few words on a gold marker, like the narrated word, the screen as a rounded page with a soft
shadow, and a few gold sparkles. The headlines are in fastlane/screenshots/captions.json. It writes:

- the App Store's, in deliver's layout: fastlane/screenshots/<locale>/, iPhone 1320×2868 and iPad 2752×2064 (landscape);
- Google Play's: fastlane/metadata/android/<locale>/images/, phoneScreenshots 1080×1920 and tenInchScreenshots
  2560×1440 (landscape), with a fourth shot.

Each folder's screenshots are replaced. None of them are in git: the stores keep them, and this makes them again. The
same captures always make the same files (docs/releases.md, "Store screenshots").
"""
import json
import random
from dataclasses import dataclass
from itertools import combinations
from math import cos, pi, sin
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from .repo import ROOT

CAPTURES = ROOT / "iosApp" / "build" / "screenshots"
CAPTIONS = ROOT / "fastlane" / "screenshots" / "captions.json"
APP_STORE = ROOT / "fastlane" / "screenshots"
PLAY = ROOT / "fastlane" / "metadata" / "android"
FONT = ROOT / "shared" / "src" / "commonMain" / "appResources" / "font" / "andika_bold.ttf"

# The app's colors (designsystem/TaleColors.kt).
INK = (58, 44, 36)
CREAM = (255, 246, 227)
GOLD = (246, 196, 83)
SHADOW = (90, 60, 40)

# The capture's own picture, behind it: this much cream over it, and blurred by this share of the canvas's width.
WASH = 0.6
BLUR = 1 / 18
# The picture is the top of a phone's page and the left of a tablet's (landscape).
PICTURE_PHONE = 0.42
PICTURE_TABLET = 0.62


@dataclass(frozen=True)
class Canvas:
    """A store's screenshot size and how a shot is laid out on it.

    `side`: the headline in a column left of the screen (a wide canvas), else above it. `size`: the headline's type
    size, a share of the canvas's width. `lines`: the most lines it may take before its type gets smaller.
    """
    name: str
    device: str  # the capture it takes: iphone or ipad
    width: int
    height: int
    size: float
    lines: int
    side: bool = False


APP_STORE_CANVASES = (
    Canvas("iPhone", "iphone", 1320, 2868, size=0.088, lines=2),
    Canvas("iPad", "ipad", 2752, 2064, size=0.046, lines=1),
)
PLAY_CANVASES = (
    Canvas("phoneScreenshots", "iphone", 1080, 1920, size=0.082, lines=2),
    Canvas("tenInchScreenshots", "ipad", 2560, 1440, size=0.046, lines=3, side=True),
)


def load_captions(path: Path = CAPTIONS) -> dict:
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def capture(captures: Path, device: str, lang: str, shot: str) -> Image.Image:
    """A capture, upright: an iPad's in landscape come in its portrait frame, turned a quarter clockwise."""
    image = Image.open(captures / device / lang / f"{shot}.png").convert("RGB")
    if device == "ipad" and image.height > image.width:
        image = image.transpose(Image.Transpose.ROTATE_90)
    return image


def backdrop(shot: Image.Image, canvas: Canvas) -> Image.Image:
    """The shot's picture, covering the canvas, blurred and washed in cream: each screenshot takes its own colors."""
    w, h = canvas.width, canvas.height
    if shot.width < shot.height:
        picture = shot.crop((0, 0, shot.width, round(shot.height * PICTURE_PHONE)))
    else:
        picture = shot.crop((0, 0, round(shot.width * PICTURE_TABLET), shot.height))
    scale = max(w / picture.width, h / picture.height)
    picture = picture.resize((round(picture.width * scale) + 1, round(picture.height * scale) + 1), Image.LANCZOS)
    left, top = (picture.width - w) // 2, (picture.height - h) // 2
    picture = picture.crop((left, top, left + w, top + h)).filter(ImageFilter.GaussianBlur(w * BLUR))
    return Image.blend(picture, Image.new("RGB", (w, h), CREAM), WASH)


def wrap(text: str, font: ImageFont.FreeTypeFont, width: float, most: int) -> list[str] | None:
    """[text] in as few lines as fit in [width], at most [most], balanced so the longest is as short as can be."""
    words = text.split()
    for n in range(1, min(most, len(words)) + 1):
        best = None
        for cuts in combinations(range(1, len(words)), n - 1):
            bounds = (0, *cuts, len(words))
            lines = [" ".join(words[a:b]) for a, b in zip(bounds, bounds[1:])]
            longest = max(font.getlength(line) for line in lines)
            if longest <= width and (best is None or longest < best[0]):
                best = (longest, lines)
        if best:
            return best[1]
    return None


def headline(canvas: Canvas, text: str, width: float) -> tuple[ImageFont.FreeTypeFont, list[str]]:
    """The headline's type and lines: as big as the canvas wants, smaller only if it needs more lines than it allows."""
    size = round(canvas.width * canvas.size)
    while True:
        font = ImageFont.truetype(str(FONT), size)
        lines = wrap(text, font, width, canvas.lines)
        if lines:
            return font, lines
        size = round(size * 0.94)


def draw_headline(image: Image.Image, text: str, mark: str, box: tuple[float, float, float, float],
                  font: ImageFont.FreeTypeFont, lines: list[str]) -> tuple[float, float, float, float]:
    """Draws [lines] centered in [box], the words of [mark] on a gold marker stroke; returns where the text went."""
    draw = ImageDraw.Draw(image)
    size = font.size
    leading = size * 1.18
    x0, y0, x1, y1 = box
    top = y0 + (y1 - y0 - leading * len(lines)) / 2
    start = text.find(mark) if mark else -1
    marked = range(start, start + len(mark)) if start >= 0 else range(0)
    at = 0  # where each line starts in [text]
    for i, line in enumerate(lines):
        at = text.index(line, at)
        y = top + i * leading
        x = x0 + (x1 - x0 - font.getlength(line)) / 2
        a, b = max(marked.start, at), min(marked.stop, at + len(line))
        if marked and a < b:
            left = x + font.getlength(line[: a - at])
            right = x + font.getlength(line[: b - at])
            pad = size * 0.12
            draw.rounded_rectangle((left - pad, y + size * 0.52, right + pad, y + size * 1.1), radius=size * 0.2,
                                   fill=GOLD)
        draw.text((x, y), line, font=font, fill=INK)
        at += len(line)
    return x0, top, x1, top + leading * len(lines)


def page(image: Image.Image, shot: Image.Image, box: tuple[float, float, float, float]) -> tuple[int, int, int, int]:
    """The screen as a page as big as fits in [box], centered: a cream mat, rounded corners and a soft shadow."""
    x0, y0, x1, y1 = box
    scale = min((x1 - x0) / shot.width, (y1 - y0) / shot.height)
    w, h = round(shot.width * scale), round(shot.height * scale)
    x, y = round(x0 + (x1 - x0 - w) / 2), round(y0 + (y1 - y0 - h) / 2)
    radius = round(min(w, h) * (0.06 if w < h else 0.035))
    mat = max(6, round(min(w, h) * 0.012))
    shade = Image.new("L", image.size, 0)
    lift = round(min(w, h) * 0.025)
    ImageDraw.Draw(shade).rounded_rectangle((x - mat, y - mat + lift, x + w + mat, y + h + mat + lift),
                                            radius + mat, fill=120)
    shade = shade.filter(ImageFilter.GaussianBlur(min(w, h) * 0.035))
    image.paste(Image.new("RGB", image.size, SHADOW), (0, 0), shade)
    ImageDraw.Draw(image).rounded_rectangle((x - mat, y - mat, x + w + mat, y + h + mat), radius + mat, fill=CREAM)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), radius, fill=255)
    image.paste(shot.resize((w, h), Image.LANCZOS), (x, y), mask)
    return x - mat, y - mat, x + w + mat, y + h + mat


def sparkles(image: Image.Image, area: tuple[float, float, float, float], avoid: list[tuple], count: int,
             seed: str) -> None:
    """A few four-pointed gold sparkles in [area], none over the headline or the page ([avoid])."""
    rnd = random.Random(seed)
    draw = ImageDraw.Draw(image)
    unit = min(image.size) / 60
    x0, y0, x1, y1 = area
    placed = 0
    for _ in range(count * 40):
        if placed == count:
            break
        r = rnd.uniform(0.5, 1.2) * unit
        cx, cy = rnd.uniform(x0 + r, x1 - r), rnd.uniform(y0 + r, y1 - r)
        if any(a - r * 1.5 < cx < c + r * 1.5 and b - r * 1.5 < cy < d + r * 1.5 for a, b, c, d in avoid):
            continue
        points = []
        for i in range(8):
            reach = r if i % 2 == 0 else r * 0.3
            points.append((cx + reach * sin(i * pi / 4), cy - reach * cos(i * pi / 4)))
        draw.polygon(points, fill=GOLD)
        avoid = [*avoid, (cx - r * 2, cy - r * 2, cx + r * 2, cy + r * 2)]
        placed += 1


def compose(shot: Image.Image, canvas: Canvas, text: str, mark: str, seed: str) -> Image.Image:
    """One store screenshot: [shot] on [canvas] under (or beside) its headline."""
    w, h = canvas.width, canvas.height
    image = backdrop(shot, canvas)
    if canvas.side:
        margin = w * 0.04
        column = (margin, h * 0.08, w * 0.34, h * 0.92)
        font, lines = headline(canvas, text, column[2] - column[0])
        words = draw_headline(image, text, mark, column, font, lines)
        card = page(image, shot, (w * 0.37, h * 0.07, w - margin, h * 0.93))
        sparkles(image, (margin / 2, h * 0.04, w * 0.36, h * 0.96), [words, card], 7, seed)
    else:
        side = w * 0.07
        font, lines = headline(canvas, text, w - 2 * side)
        leading = font.size * 1.18
        top = h * 0.045
        bottom = top + max(len(lines), 2 if w < h else 1) * leading + font.size * 0.5
        words = draw_headline(image, text, mark, (side, top, w - side, bottom), font, lines)
        card = page(image, shot, (side * 0.9, bottom + h * 0.02, w - side * 0.9, h * 0.965))
        sparkles(image, (side / 3, h * 0.015, w - side / 3, bottom + h * 0.02), [words, card], 6, seed)
    return image


def clear(folder: Path) -> None:
    """Takes out the screenshots made before, so none from an older set stays in the store's folder."""
    folder.mkdir(parents=True, exist_ok=True)
    for old in [*folder.glob("*.png"), *folder.glob("*.jpg")]:
        old.unlink()


def missing(captures: Path, captions: dict) -> list[Path]:
    """The captures a screenshot needs that aren't there."""
    needed = {captures / c.device / lang / f"{shot['id']}.png"
              for lang in captions["languages"] for shot in captions["shots"]
              for store, canvases in (("appStore", APP_STORE_CANVASES), ("play", PLAY_CANVASES))
              if store in shot["stores"] for c in canvases}
    return sorted(p for p in needed if not p.is_file())


def make(captures: Path = CAPTURES, captions: dict | None = None, app_store: Path = APP_STORE,
         play: Path = PLAY) -> list[Path]:
    """Every store screenshot, in every language of [captions], from the captures in [captures]. Returns the files."""
    captions = captions or load_captions()
    written = []
    for lang, stores in captions["languages"].items():
        targets = [(app_store / stores["appStore"], "appStore", c) for c in APP_STORE_CANVASES]
        targets += [(play / stores["play"] / "images" / c.name, "play", c) for c in PLAY_CANVASES]
        for folder in {folder for folder, _, _ in targets}:
            clear(folder)
        for folder, store, canvas in targets:
            for shot in (s for s in captions["shots"] if store in s["stores"]):
                words = shot[lang]
                image = compose(capture(captures, canvas.device, lang, shot["id"]), canvas, words["text"],
                                words.get("mark", ""), seed=f"{shot['id']}-{canvas.name}")
                # Each store shows them in the order of their names; the App Store tells the devices by their size.
                out = folder / (f"{canvas.name}-{shot['id']}.png" if store == "appStore" else f"{shot['id']}.png")
                image.save(out, optimize=True)
                written.append(out)
    return written
