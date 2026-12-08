"""`story walkthrough`: the App Review walkthrough video, laid out from a recording of the app.

`fastlane ios walkthrough` records an iPhone simulator's screen while iosAppUITests/ReviewWalkthrough.swift walks the
app (a fresh install of a Release build, in English), and leaves in iosApp/build/walkthrough/:

- recording.mp4, the simulator's screen, and started.txt, when it began (seconds since 1970);
- timeline.jsonl, when each step starts and where each tap and drag lands (a share of the screen);
- app-log.ndjson, the app's own system log, and clips/, the narration clips it had: a simulator's recording has no
  sound, so the narration is laid back in from them. AVAudioPlayer leaves an AudioQueue start and an immediate stop in
  the log for every clip it plays; each span is the clip of its language whose length is closest (none of the clips
  of a story are the same length to a tenth of a second), cut where the app stopped it;
- device.json, the simulator's name and iOS version, the app's version and the language the walk reads in.

This lays it out at 1920×1080 like the store screenshots (screenshots.py): the story's picture blurred and washed in
cream behind, the screen in a phone on the left, the step's number and caption on the right
(fastlane/walkthrough.json), a dot where each tap lands, a title card before and an end card after, and the narration.
It writes iosApp/build/walkthrough/TaleTime-walkthrough.mp4 (docs/releases.md, "The App Review walkthrough").
"""
import json
import re
import shutil
import subprocess
from datetime import datetime
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from .repo import ROOT
from .screenshots import BLUR, CREAM, GOLD, INK, SHADOW, WASH, sparkles, wrap

FOLDER = ROOT / "iosApp" / "build" / "walkthrough"
WORDS = ROOT / "fastlane" / "walkthrough.json"
VIDEO = "TaleTime-walkthrough.mp4"
BOLD = ROOT / "shared" / "src" / "commonMain" / "appResources" / "font" / "andika_bold.ttf"
REGULAR = ROOT / "shared" / "src" / "commonMain" / "appResources" / "font" / "andika_regular.ttf"
PICTURE = ROOT / "content" / "stories" / "noelia-and-coco" / "images" / "p01-coco.png"
ICON = ROOT / "content" / "app" / "app-icon.png"

INK_SOFT = (122, 101, 82)
BEZEL = (40, 32, 28)
W, H, FPS = 1920, 1080, 30
# The phone: its screen this tall, from this left and top edge; the bezel around it.
SCREEN_H, SCREEN_X, SCREEN_Y, RIM = 952, 300, 64, 14
# The words' column, right of the phone.
COLUMN = (880, 1820)
# Before the first step, the Home Screen this long; the title card and the end card, and their cross-fades.
LEAD, INTRO, OUTRO, FADE = 1.2, 4.0, 7.0, 0.6
# A tap's dot, around the touch: XCUITest touches about TOUCH after it's asked to tap (it returns once the app has
# taken the tap, later when an app launches). The dot shows this long before the touch and after.
TOUCH, TAP_BEFORE, TAP_AFTER, DOT = 0.3, 0.2, 0.4, 64


def font(size: int, bold: bool = False) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(BOLD if bold else REGULAR), size)


def backdrop() -> Image.Image:
    """The first page's picture covering the frame, blurred and washed in cream, as behind the store screenshots."""
    picture = Image.open(PICTURE).convert("RGB")
    scale = max(W / picture.width, H / picture.height)
    picture = picture.resize((round(picture.width * scale) + 1, round(picture.height * scale) + 1), Image.LANCZOS)
    left, top = (picture.width - W) // 2, (picture.height - H) // 2
    picture = picture.crop((left, top, left + W, top + H)).filter(ImageFilter.GaussianBlur(W * BLUR))
    return Image.blend(picture, Image.new("RGB", (W, H), CREAM), WASH)


def lines_of(text: str, face: ImageFont.FreeTypeFont, width: float, most: int = 6) -> list[str]:
    return wrap(text, face, width, most) or [text]


def marked(draw: ImageDraw.ImageDraw, xy: tuple[float, float], text: str, face: ImageFont.FreeTypeFont,
           mark: str = "") -> None:
    """[text] at [xy], the words of [mark] on a gold marker stroke, like the store screenshots' headlines."""
    x, y = xy
    if mark and mark in text:
        a = x + face.getlength(text[: text.index(mark)])
        b = a + face.getlength(mark)
        pad = face.size * 0.12
        draw.rounded_rectangle((a - pad, y + face.size * 0.52, b + pad, y + face.size * 1.1),
                               radius=face.size * 0.2, fill=GOLD)
    draw.text((x, y), text, font=face, fill=INK)


def screen_size(recording: Path) -> tuple[int, int]:
    """The recording's frame scaled to the phone's screen height (even sizes, for the encoder)."""
    out = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=width,height",
                          "-of", "csv=p=0", str(recording)], capture_output=True, text=True, check=True).stdout
    width, height = (int(v) for v in out.strip().split(","))
    return round(SCREEN_H * width / height / 2) * 2, SCREEN_H


def stage(size: tuple[int, int], footer: str, words: dict) -> Image.Image:
    """What stays behind the whole walkthrough: the backdrop, the phone's bezel and shadow, the title and the footer."""
    image = backdrop()
    w, h = size
    radius = round(w * 0.13)
    box = (SCREEN_X - RIM, SCREEN_Y - RIM, SCREEN_X + w + RIM, SCREEN_Y + h + RIM)
    shade = Image.new("L", (W, H), 0)
    ImageDraw.Draw(shade).rounded_rectangle((box[0], box[1] + 18, box[2], box[3] + 18), radius + RIM, fill=130)
    image.paste(Image.new("RGB", (W, H), SHADOW), (0, 0), shade.filter(ImageFilter.GaussianBlur(28)))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle(box, radius + RIM, fill=BEZEL)
    draw.rounded_rectangle((box[0] + 3, box[1] + 3, box[2] - 3, box[3] - 3), radius + RIM - 3, outline=(88, 74, 64),
                           width=2)
    title, subtitle = font(76, bold=True), font(34)
    marked(draw, (COLUMN[0], 96), words["title"], title, mark=words["title"].split()[-1])
    draw.text((COLUMN[0], 196), words["subtitle"].upper(), font=subtitle, fill=INK_SOFT)
    draw.text((COLUMN[0], H - 70), footer, font=font(24), fill=INK_SOFT)
    sparkles(image, (COLUMN[0] - 40, 40, W - 20, H - 90), [(COLUMN[0], 80, 1500, 250), (COLUMN[0], 360, W, 820),
                                                           (COLUMN[0], H - 80, W, H)], 7, "walkthrough")
    return image


def caption(number: int, text: str) -> Image.Image:
    """A step's number on a gold disc, and its caption beside it: transparent around them."""
    image = Image.new("RGBA", (COLUMN[1] - COLUMN[0], 460), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    disc, words = 84, font(46)
    draw.ellipse((0, 4, disc, 4 + disc), fill=GOLD)
    label = str(number)
    face = font(44, bold=True)
    draw.text((disc / 2 - face.getlength(label) / 2, 4 + disc / 2 - 30), label, font=face, fill=INK)
    left = disc + 34
    for i, line in enumerate(lines_of(text, words, image.width - left)):
        draw.text((left, 2 + i * 64), line, font=words, fill=INK)
    return image


def card(heading: str, lines: list[str], big: bool) -> Image.Image:
    """The title card or the end card: the app's icon, a heading and a few lines, centered."""
    # Every line with its type, its color and the space it takes, to center the whole block.
    title = font(110 if big else 64, bold=True)
    rows = [(line, title, INK, title.size * 1.2) for line in lines_of(heading, title, W * 0.8, 2)]
    for i, text in enumerate(lines):
        face = font(44 if i == 0 else 32)
        rows += [(line, face, INK if i == 0 else INK_SOFT, face.size * 1.35) for line in lines_of(text, face, W * 0.8, 2)]
    icon_size, gap = 220, 50
    top = (H - icon_size - gap - sum(r[3] for r in rows) - 24) / 2
    image = backdrop()
    draw = ImageDraw.Draw(image)
    icon = Image.open(ICON).convert("RGBA").resize((icon_size, icon_size), Image.LANCZOS)
    mask = Image.new("L", icon.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, icon_size - 1, icon_size - 1), 50, fill=255)
    shade = Image.new("L", (W, H), 0)
    ImageDraw.Draw(shade).rounded_rectangle((W / 2 - 110, top + 14, W / 2 + 110, top + 234), 50, fill=120)
    image.paste(Image.new("RGB", (W, H), SHADOW), (0, 0), shade.filter(ImageFilter.GaussianBlur(20)))
    image.paste(icon, (W // 2 - icon_size // 2, round(top)), mask)
    y = top + icon_size + gap
    for i, (line, face, color, space) in enumerate(rows):
        if face is title:
            marked(draw, ((W - face.getlength(line)) / 2, y), line, face, mark="Time" if big else "")
        else:
            draw.text(((W - face.getlength(line)) / 2, y), line, font=face, fill=color)
        y += space + (24 if face is title and (i + 1 == len(rows) or rows[i + 1][1] is not title) else 0)
    sparkles(image, (40, 40, W - 40, H - 40), [(W * 0.1, top - 20, W * 0.9, y + 10)], 9, heading)
    return image


def dot() -> Image.Image:
    """A tap's mark, as big as a fingertip: a dark translucent disc in a white ring, seen on paper and on pictures."""
    scale = 4
    big = Image.new("RGBA", (DOT * scale, DOT * scale), (0, 0, 0, 0))
    ImageDraw.Draw(big).ellipse((4 * scale, 4 * scale, (DOT - 4) * scale, (DOT - 4) * scale),
                                fill=INK + (110,), outline=(255, 255, 255, 235), width=4 * scale)
    return big.resize((DOT, DOT), Image.LANCZOS)


def read_lines(path: Path) -> list[dict]:
    return [json.loads(line) for line in path.read_text().splitlines() if line.strip()] if path.is_file() else []


def length_of(clip: Path) -> float:
    out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(clip)],
                         capture_output=True, text=True, check=True).stdout
    return float(out.strip())


def narration(folder: Path, language: str) -> list[tuple[float, float, Path]]:
    """Every clip the app played, from its log: when it started (seconds since 1970), how long it played, which file."""
    clips = {clip: length_of(clip) for clip in (folder / "clips").glob(f"{language}-*.m4a")}
    started, played = {}, []
    for line in (folder / "app-log.ndjson").read_text().splitlines():
        try:
            entry = json.loads(line)
        except json.JSONDecodeError:
            continue
        message = entry.get("eventMessage", "")
        found = re.search(r"AudioQueue(StartWithFlags|Stop): ->(0x[0-9a-f]+)( immediate)?", message)
        if not found:
            continue
        at = datetime.strptime(entry["timestamp"], "%Y-%m-%d %H:%M:%S.%f%z").timestamp()
        kind, queue, immediate = found.groups()
        if kind == "StartWithFlags":
            started.setdefault(queue, at)
        elif immediate and queue in started:
            begin = started.pop(queue)
            # A clip can't play longer than it is: the closest of those at least this long, else the closest.
            span = at - begin
            fits = [c for c, length in clips.items() if length >= span - 0.08] or list(clips)
            clip = min(fits, key=lambda c: abs(clips[c] - span))
            played.append((begin, span, clip))
    return played


def make(folder: Path = FOLDER, words_file: Path = WORDS) -> Path:
    """The walkthrough video from the recording in [folder]. Returns the file."""
    if not shutil.which("ffmpeg"):
        raise SystemExit("ffmpeg is needed: brew install ffmpeg")
    words = json.loads(words_file.read_text(encoding="utf-8"))
    recording = folder / "recording.mp4"
    started = float((folder / "started.txt").read_text().strip())
    timeline = read_lines(folder / "timeline.jsonl")
    device = json.loads((folder / "device.json").read_text())
    steps = [(e["step"], e["t"] - started) for e in timeline if "step" in e]
    first, last = steps[0][1] - LEAD, steps[-1][1]
    length = last - first

    work = folder / "layers"
    shutil.rmtree(work, ignore_errors=True)
    work.mkdir(parents=True)
    w, h = screen_size(recording)
    footer = f"Recorded in the iOS Simulator  ·  {device['name']}, iOS {device['os']}  ·  Release build {device['version']}"
    stage(size=(w, h), footer=footer, words=words).save(work / "stage.png")
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), round(w * 0.13), fill=255)
    mask.save(work / "mask.png")
    dot().save(work / "dot.png")
    intro, outro = words["intro"], words["outro"]
    card(intro["heading"], intro["lines"], big=True).save(work / "intro.png")
    card(outro["heading"], outro["lines"], big=False).save(work / "outro.png")

    # The simulator writes a frame only when the screen changes: the recording is read from its start, and fps holds
    # each frame until the next, so the walk's first second shows the screen as it was then (a seek would find none).
    inputs = ["-loop", "1", "-framerate", str(FPS), "-t", f"{length:.3f}", "-i", str(work / "stage.png"),
              "-t", f"{first + length + 1:.3f}", "-i", str(recording),
              "-loop", "1", "-framerate", str(FPS), "-t", f"{length:.3f}", "-i", str(work / "mask.png")]
    graph = [f"[1:v]fps={FPS},trim=start={first:.3f}:duration={length:.3f},setpts=PTS-STARTPTS,"
             f"scale={w}:{h}:flags=lanczos,format=rgba[raw]",
             "[2:v]format=gray[mask]", "[raw][mask]alphamerge[screen]",
             f"[0:v][screen]overlay={SCREEN_X}:{SCREEN_Y}:shortest=1[v0]"]
    layer, n = "v0", 3

    # The captions: each step's from its mark until the next step's, fading in.
    shown = [(number, at - first, (steps[i + 1][1] if i + 1 < len(steps) else last) - first)
             for i, (number, at) in enumerate(steps) if str(number) in words["steps"]]
    for number, start, end in shown:
        file = work / f"step-{number}.png"
        caption(number, words["steps"][str(number)]).save(file)
        inputs += ["-loop", "1", "-framerate", str(FPS), "-t", f"{length:.3f}", "-i", str(file)]
        graph.append(f"[{n}:v]format=rgba,fade=t=in:st={max(start, 0):.3f}:d=0.35:alpha=1[c{n}]")
        graph.append(f"[{layer}][c{n}]overlay={COLUMN[0]}:400:enable='between(t,{start:.3f},{end:.3f})'[v{n}]")
        layer, n = f"v{n}", n + 1

    # A dot where each tap lands, and one that follows each drag.
    touches = []
    for i, e in enumerate(timeline):
        if "tap" in e:
            done = next((x["t"] for x in timeline[i + 1:] if "tapped" in x), e["t"] + TOUCH)
            at = min(e["t"] + TOUCH, done) - started - first
            x, y = SCREEN_X + e["tap"][0] * w - DOT / 2, SCREEN_Y + e["tap"][1] * h - DOT / 2
            touches.append((at - TAP_BEFORE, at + TAP_AFTER, f"{x:.1f}", f"{y:.1f}"))
        elif "drag" in e:
            x0, y0, x1, y1 = e["drag"]
            start, span = e["t"] - started - first, 1.1
            p = f"min(max((t-{start:.3f})/{span},0),1)"
            x = f"{SCREEN_X - DOT / 2:.1f}+({x0}+({x1}-{x0})*{p})*{w}"
            y = f"{SCREEN_Y - DOT / 2:.1f}+({y0}+({y1}-{y0})*{p})*{h}"
            touches.append((start, start + span + 0.2, x, y))
    if touches:
        inputs += ["-loop", "1", "-framerate", str(FPS), "-t", f"{length:.3f}", "-i", str(work / "dot.png")]
        graph.append(f"[{n}:v]format=rgba,split={len(touches)}" + "".join(f"[d{i}]" for i in range(len(touches))))
        n += 1
        for i, (a, b, x, y) in enumerate(touches):
            graph.append(f"[{layer}][d{i}]overlay=x='{x}':y='{y}':enable='between(t,{a:.3f},{b:.3f})'[t{i}]")
            layer = f"t{i}"

    # The title card before, the end card after, cross-faded.
    for file, span in (("intro.png", INTRO), ("outro.png", OUTRO)):
        inputs += ["-loop", "1", "-framerate", str(FPS), "-t", f"{span:.3f}", "-i", str(work / file)]
    graph.append(f"[{layer}]format=yuv420p,setsar=1[main]")
    graph.append(f"[{n}:v]format=yuv420p,setsar=1[intro]")
    graph.append(f"[{n + 1}:v]format=yuv420p,setsar=1[outro]")
    graph.append(f"[intro][main]xfade=transition=fade:duration={FADE}:offset={INTRO - FADE:.3f}[im]")
    graph.append(f"[im][outro]xfade=transition=fade:duration={FADE}:offset={INTRO - FADE + length - FADE:.3f}[video]")
    n += 2
    total = INTRO + length + OUTRO - 2 * FADE

    # The narration, each clip where the app started it and as long as it played, shifted by the title card.
    clips = [(begin - started - first, span, clip) for begin, span, clip in narration(folder, device["language"])]
    clips = [(at, span, clip) for at, span, clip in clips if 0 <= at < length]
    for i, (at, span, clip) in enumerate(clips):
        inputs += ["-i", str(clip)]
        delay = round((INTRO - FADE + at) * 1000)
        graph.append(f"[{n + i}:a]atrim=0:{span:.3f},aresample=48000,aformat=channel_layouts=stereo,"
                     f"adelay={delay}|{delay}[a{i}]")
    if clips:
        graph.append("".join(f"[a{i}]" for i in range(len(clips))) +
                     f"amix=inputs={len(clips)}:normalize=0,apad,atrim=0:{total:.3f}[audio]")
    else:
        graph.append(f"anullsrc=r=48000:cl=stereo,atrim=0:{total:.3f}[audio]")

    out = folder / VIDEO
    script = work / "graph.txt"
    script.write_text(";\n".join(graph))
    subprocess.run(["ffmpeg", "-y", "-v", "error", *inputs, "-filter_complex_script", str(script),
                    "-map", "[video]", "-map", "[audio]", "-r", str(FPS), "-c:v", "libx264", "-preset", "medium",
                    "-crf", "20", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart",
                    "-t", f"{total:.3f}", str(out)], check=True)
    return out
