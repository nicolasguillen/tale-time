"""`story studio`: what the family's private website shows (studio/, docs/studio.md).

Tale Time Studio shows content/ as it is, to two Google accounts only: every character (its bible entry in every
language, its reference sheet, and the notes in content/characters/<id>/; the ones with that folder are the recurring
characters, the others are archived), and every story (its whole text in every language, its tree of choices, every
picture delivered with what its request asked for, its style anchor and reference sheets, every narration clip
delivered, and its metadata).

The website's pages are public (they're only code), but what they show isn't. It's all built here, into one folder:

    data.json                  every story and character, naming the files below
    media/<name>-<hash>.<ext>  every picture (covers, pages, cards, style anchors and reference sheets) as WebP at the
                               app's sizes, the narration as AAC, and the placeholders (SVG) for what isn't delivered yet

`story studio publish` uploads it to studio/ in the content bucket, which only the two accounts in
backend/storage.rules can read, signed in on the website with Google. It's never part of what the app downloads. Every
command that changes content/ or uploads to Firebase ends with it, so the website is never behind the repo (cli.py).
Like packaging, it only converts (with the same cache): it never makes or changes a picture or a sound.
"""
import json
import shutil
import subprocess
from collections import Counter
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path

from . import graph, stages
from .budgets import INTRO_BAND
from .check import audio_clips, image_ids, word_count
from .package import BUILD, CARD_BOX, COVER_BOX, Encoder, HASH_CHARS, PAGE_BOX, _json, _write, cached, sha256
from .publish import BUCKET, _gcloud, _remote
from .recorded import out_of_date
from .repo import (CATALOG, CONTENT, ROOT, characters_dir, find_audio, find_image, load_json, load_story,
                   style_dir, style_home, to_remake, translation_file)

FORMAT = 1
FOLDER = "studio"  # in the bucket, and in content/.build/
DATA = "data.json"
MEDIA = "media"
SHEET_BOX = (1800, 1200)  # 3:2 reference sheets, big enough to zoom into
PLACEHOLDERS = ("cover", "page", "card", "sheet")
# The bible's lists of characters, and what the website calls each kind.
MEMBERS = (("cast", "character"), ("props", "prop"), ("extras", "extra"))
BIBLE = ("pitch", "theme", "craft", "tone", "places", "worldRules", "never", "palette", "styleFrom")
STYLE = ("name", "status", "summary", "medium")
TYPES = {".json": "application/json", ".webp": "image/webp", ".m4a": "audio/mp4", ".svg": "image/svg+xml"}
KEEP = "private, max-age=31536000, immutable"  # media files are named after their contents
FRESH = "private, no-cache"


@dataclass
class Result:
    root: Path
    stories: list[str]
    characters: int
    media: int

    @property
    def data(self) -> Path:
        return self.root / DATA


class Studio:
    def __init__(self, content: Path = CONTENT, out: Path | None = None, cache: Path | None = None,
                 encoder: Encoder | None = None):
        self.content = content
        self.root = out or BUILD / FOLDER
        self.cache = cache or BUILD / "cache"
        self.encoder = encoder or Encoder()

    def build(self) -> Result:
        """Writes data.json and every file it names into an emptied folder, data.json last."""
        if self.root.exists():
            shutil.rmtree(self.root)
        (self.root / MEDIA).mkdir(parents=True)
        placeholders = {name: self._file(f"placeholder-{name}", ".svg", path.read_bytes())
                        for name in PLACEHOLDERS if (path := self.content / "placeholders" / f"{name}.svg").is_file()}
        folders = self._folders()
        shelf = self._shelf()
        self._live = stages.live(self.content / "production.json")
        self._languages = stages.target_languages(self.content / "style" / "voice.json")
        stories = [self._story(folder, shelf.get(folder.name)) for folder in folders]
        characters = self._characters(folders)
        doc = {"format": FORMAT, "built": datetime.now(timezone.utc).isoformat(timespec="seconds"),
               "commit": _commit(), "languages": self._languages, "placeholders": placeholders, "stories": stories,
               "characters": characters}
        _write(self.root / DATA, _json(doc, pretty=False))
        media = sum(1 for _ in (self.root / MEDIA).iterdir())
        return Result(self.root, [s["id"] for s in stories], len(characters), media)

    # Stories ----------------------------------------------------------------------------------------------------------

    def _shelf(self) -> dict[str, dict]:
        path = self.content / CATALOG.relative_to(CONTENT)
        return {entry["id"]: entry for entry in load_json(path)["stories"]} if path.is_file() else {}

    def _folders(self) -> list[Path]:
        """Every story that has started the pipeline: the shelf's first, in its order, then the others by id."""
        root = self.content / "stories"
        started = {p.name: p for p in root.iterdir() if p.is_dir()
                   and ((p / "bible.json").is_file() or any((p / "story").glob("*.json")))} if root.is_dir() else {}
        order = list(self._shelf())
        return sorted(started.values(), key=lambda p: (order.index(p.name) if p.name in order else len(order), p.name))

    def _story(self, folder: Path, entry: dict | None) -> dict:
        sid = folder.name
        bible = _load(folder / "bible.json") or {}
        story = load_story(folder) or {}
        langs = list(story)
        first = story[langs[0]] if langs else None
        sheets = {lang: sheet for lang in langs[1:] if (sheet := _load(translation_file(folder, lang)))}
        style = _load(style_dir(style_home(folder, bible)) / "style.json") or {}
        doc = {
            "id": sid,
            "shelf": {"access": entry["access"], "approved": entry.get("approved", [])} if entry else None,
            "title": bible.get("title") or {lang: story[lang]["title"] for lang in langs},
            "languages": langs,
            "translations": {lang: sheet.get("status") for lang, sheet in sheets.items()},
            "ageBand": first["ageBand"] if first else bible.get("ageBand"),
            "version": first.get("version") if first else None,
            "pitch": _in_languages(bible, sheets, "pitch", langs[0] if langs else None),
            "bible": {k: bible[k] for k in BIBLE if k in bible},
            "style": {k: style[k] for k in STYLE if k in style},
            "provenance": [{k: step[k] for k in ("step", "date", "via", "model", "prompt", "notes") if k in step}
                           for step in (_load(folder / "provenance.json") or {}).get("steps", [])],
            "text": story,
        }
        # Where it is in the making, per language, and what's left to do (stages.py; the home page).
        found = stages.of(folder, entry, self._live.get(sid), self._languages)
        if found.idea:
            doc["idea"] = found.idea
        doc.update(found.as_json())
        if not first:
            return doc
        images = folder / "images"
        wanted, clips = set(image_ids(first)), audio_clips(first)
        # Every clip delivered, per language: clip id (title, <node>, <fork>-q, -a, -b) -> its file.
        doc["audio"] = {lang: {clip: self._audio(f"{sid}-{lang}-{clip}", path) for clip in clips
                               if (path := find_audio(folder / "audio" / lang, clip))} for lang in langs}
        doc["outdated"] = out_of_date(folder)  # per language, the clips that say the old words
        doc["cover"] = self._image(f"{sid}-cover", find_image(images, first["cover"]), COVER_BOX)
        shots = {shot["id"]: shot for shot in (_load(folder / "shots.json") or {}).get("images", [])}
        doc["pictures"] = self._pictures(sid, first, images, shots)
        doc["references"] = self._references(folder, bible, style)
        doc["stats"] = _stats(story)
        doc["assets"] = {
            "images": [sum(1 for i in wanted if find_image(images, i) and not to_remake(images, i, shots.get(i))),
                       len(wanted)],
            "audio": {lang: [sum(1 for c in clips if find_audio(folder / "audio" / lang, c)), len(clips)]
                      for lang in langs},
        }
        return doc

    def _pictures(self, sid: str, first: dict, images: Path, shots: dict[str, dict]) -> list[dict]:
        """Every picture the story uses, in reading order (the cover, then each page and its choice cards), at the size
        the app shows it, with what its shot asked for. A picture not delivered yet has no file."""
        where = {first["cover"]: ("cover", None)}
        for nid, node in first["nodes"].items():
            where.setdefault(node["image"], (graph.kind(node), nid))
            for option in node.get("options", []):
                where.setdefault(option["image"], ("card", nid))
        pictures = []
        for image_id, (kind, node) in where.items():
            box = COVER_BOX if kind == "cover" else CARD_BOX if kind == "card" else PAGE_BOX
            stem = f"{sid}-cover" if kind == "cover" else f"{sid}-{image_id}"  # the cover: the same file as doc["cover"]
            shot = shots.get(image_id) or {}
            entry = {"id": image_id, "kind": kind, "node": node,
                     "file": self._image(stem, find_image(images, image_id), box), "asked": _asked(shot),
                     # the family's own description of it (`story briefs`), and whether it's asked for again after it
                     "brief": shot.get("brief"), "remake": to_remake(images, image_id, shot) or None}
            pictures.append({k: v for k, v in entry.items() if v is not None or k == "file"})
        return pictures

    def _references(self, folder: Path, bible: dict, style: dict) -> list[dict]:
        """What every prompt of the story attaches: its art style's anchor (another story's, with `styleFrom`), then
        the reference sheets of its characters and props (another story's, with `from`)."""
        refs = []
        home = style_home(folder, bible)
        if anchor := style.get("anchor"):
            refs.append({"id": anchor["id"], "kind": "anchor", "story": home.name,
                         "file": self._image(f"{home.name}-{anchor['id']}", find_image(style_dir(home), anchor["id"]),
                                             PAGE_BOX), "asked": _asked(anchor)})
        for field, _ in MEMBERS:
            for member in bible.get(field, []):
                if not member.get("sheet"):
                    continue
                owner = folder.parent / member["from"] if member.get("from") else folder
                refs.append({"id": member["id"], "kind": "sheet", "story": owner.name, "key": f"{owner.name}/{member['id']}",
                             "file": self._image(f"{owner.name}-{member['id']}-sheet",
                                                 find_image(characters_dir(owner), member["id"]), SHEET_BOX)})
        return [{k: v for k, v in ref.items() if v is not None or k == "file"} for ref in refs]

    # Characters -------------------------------------------------------------------------------------------------------

    def _characters(self, folders: list[Path]) -> list[dict]:
        """Every character, prop and extra in the stories' bibles, in story order. One that a bible takes `from`
        another story is listed once, under the story it comes from, and lists every story it's in."""
        found: dict[str, dict] = {}
        intros: set[str] = set()
        for folder in folders:
            bible = _load(folder / "bible.json")
            if not bible:
                continue
            if bible.get("ageBand") == INTRO_BAND:
                intros.add(folder.name)
            story = load_story(folder) or {}
            langs = list(story) or list(bible.get("title") or ["en"])[:1]
            sheets = {lang: sheet for lang in langs[1:] if (sheet := _load(translation_file(folder, lang)))}
            for field, kind in MEMBERS:
                for member in bible.get(field, []):
                    home = member.get("from") or folder.name
                    entry = found.setdefault(f"{home}/{member['id']}", {"key": f"{home}/{member['id']}",
                                                                         "id": member["id"], "stories": []})
                    entry["stories"].append(folder.name)
                    if not member.get("from"):
                        entry.update(self._member(folder, member, kind, langs[0], sheets))
        for entry in found.values():  # the story it comes from first
            entry["stories"].sort(key=lambda sid: sid != entry.get("story"))
        characters = list(found.values())
        self._notes(characters, intros)
        return characters

    def _member(self, folder: Path, member: dict, kind: str, first: str, sheets: dict[str, dict]) -> dict:
        """One bible entry, its words in every language the story has a translation sheet for."""
        translated = {lang: (sheet.get("cast") or {}).get(member["id"]) or {} for lang, sheet in sheets.items()}

        def words(field: str) -> dict | None:
            values = {first: member[field]} if member.get(field) else {}
            values.update({lang: t[field] for lang, t in translated.items() if t.get(field)})
            return values or None

        sheet = find_image(characters_dir(folder), member["id"])
        doc = {
            "story": folder.name, "kind": kind,
            "name": words("name"), "pronounce": words("pronounce"), "personality": words("personality"),
            "refrain": words("refrain"), "role": member.get("role"), "age": member.get("age"),
            "look": member.get("look"), "expressions": member.get("expressions"), "views": member.get("views"),
            "sheet": self._image(f"{folder.name}-{member['id']}-sheet", sheet, SHEET_BOX),
            "sheetWanted": bool(member.get("sheet")),
        }
        return {k: v for k, v in doc.items() if v is not None}

    def _notes(self, characters: list[dict], intros: set[str]) -> None:
        """A folder in content/characters/ makes the character of that id a recurring one (plan.md §3), with its
        Markdown notes: its intro story's (plan.md §5), or else the first story's that has it. It makes an entry of its
        own while no story has that character yet."""
        root = self.content / "characters"
        for folder in sorted(p for p in root.iterdir() if p.is_dir()) if root.is_dir() else []:
            owners = [c for c in characters if c["id"] == folder.name and c.get("kind") == "character"]
            owner = next((c for c in owners if c.get("story") in intros), owners[0] if owners else None)
            if owner is None:
                owner = {"key": f"characters/{folder.name}", "id": folder.name, "kind": "character", "stories": [],
                         "name": {"en": folder.name.replace("-", " ").title()}}
                characters.append(owner)
            owner["recurring"] = True
            notes = [{"file": md.name, "markdown": md.read_text(encoding="utf-8")} for md in sorted(folder.glob("*.md"))
                     if md.name != "REQUESTED_ASSETS.md"]  # generated image requests, not notes
            if notes:
                owner["notes"] = notes

    # Files ------------------------------------------------------------------------------------------------------------

    def _file(self, stem: str, ext: str, data: bytes) -> str:
        """Writes `data` into media/ under a name made from its contents and returns its path in the folder."""
        name = f"{MEDIA}/{stem}-{sha256(data)[:HASH_CHARS]}{ext}"
        if not (self.root / name).is_file():
            _write(self.root / name, data)
        return name

    def _image(self, stem: str, source: Path | None, box: tuple[int, int]) -> str | None:
        if source is None:
            return None
        converted = cached(self.cache, self.encoder.version, f"image {box[0]}x{box[1]}", ".webp", source,
                           lambda dest: self.encoder.image(source, box, dest))
        return self._file(stem, ".webp", converted.read_bytes())

    def _audio(self, stem: str, source: Path) -> str:
        converted = cached(self.cache, self.encoder.version, "audio", ".m4a", source,
                           lambda dest: self.encoder.audio(source, dest))
        return self._file(stem, ".m4a", converted.read_bytes())


def _load(path: Path):
    return load_json(path) if path.is_file() else None


def _asked(shot: dict | None) -> dict | None:
    """What a picture's request asked for (shots.json, or the style's anchor; in English): its scene, or a card's
    subject, what it must show and what to avoid."""
    if not shot:
        return None
    asked = {"scene": shot.get("scene") or shot.get("subject"), "mustShow": shot.get("mustShow"),
             "avoid": shot.get("avoid")}
    return {k: v for k, v in asked.items() if v} or None


def _in_languages(bible: dict, sheets: dict[str, dict], field: str, first: str | None) -> dict | None:
    """A bible field written in the story's first language, with each translation sheet's version of it."""
    values = {first or "en": bible[field]} if bible.get(field) else {}
    values.update({lang: sheet[field] for lang, sheet in sheets.items() if sheet.get(field)})
    return values or None


def _stats(story: dict[str, dict]) -> dict:
    """The shape of the story, and its length in words in each language."""
    first = next(iter(story.values()))
    nodes = first["nodes"]
    kinds = Counter(graph.kind(node) for node in nodes.values())
    stats = {"pages": kinds[graph.PAGE], "forks": kinds[graph.FORK], "endings": kinds[graph.ENDING],
             "words": {lang: sum(word_count(node["text"]) for node in doc["nodes"].values())
                       for lang, doc in story.items()}}
    linked = all(t in nodes for node in nodes.values() for t in graph.successors(node))
    if first["start"] in nodes and linked and graph.find_cycle(first) is None:
        s = graph.stats(first)
        stats.update(paths=s.paths, pathPages=[s.min_pages, s.max_pages], pathForks=[s.min_forks, s.max_forks])
    return stats


def _commit() -> str | None:
    """The commit the content comes from, marked when content/ has changes that aren't committed."""
    try:
        head = subprocess.run(["git", "-C", str(ROOT), "rev-parse", "--short", "HEAD"], capture_output=True,
                              text=True, check=True).stdout.strip()
        dirty = subprocess.run(["git", "-C", str(ROOT), "status", "--porcelain", "--", "content"],
                               capture_output=True, text=True, check=True).stdout.strip()
    except (OSError, subprocess.CalledProcessError):
        return None
    return f"{head}+changes" if dirty else head


def build(**kw) -> Result:
    return Studio(**kw).build()


def describe(result: Result) -> list[str]:
    return [f"studio: {len(result.stories)} stories, {result.characters} characters, {result.media} media files in "
            f"{result.root}"]


# Upload -------------------------------------------------------------------------------------------------------------

def _target() -> str:
    return f"gs://{BUCKET}/{FOLDER}/"


def upload(result: Result, have: list[str] = (), dry_run: bool = False) -> None:
    """The media the host doesn't have yet (`have`: its gs:// URLs), never replacing one already there (they're named
    after their contents), then data.json."""
    have = set(have)
    media = sorted(p for p in (result.root / MEDIA).iterdir()
                   if p.is_file() and f"{_target()}{MEDIA}/{p.name}" not in have)
    for ext, kind in TYPES.items():
        batch = [str(p) for p in media if p.suffix == ext]
        if batch:
            _gcloud("cp", "--no-clobber", f"--cache-control={KEEP}", f"--content-type={kind}", *batch,
                    f"{_target()}{MEDIA}/", dry_run=dry_run)
    _gcloud("cp", f"--cache-control={FRESH}", "--content-type=application/json", str(result.data),
            f"{_target()}{DATA}", dry_run=dry_run)


def stale(remote: list[str], result: Result) -> list[str]:
    """The objects in studio/ on the host (gs:// URLs) that this build doesn't have."""
    base = _target()
    local = {p.relative_to(result.root).as_posix() for p in result.root.rglob("*") if p.is_file()}
    return [u for u in remote if u.startswith(base) and u[len(base):] and u[len(base):] not in local]


def publish(dry_run: bool = False) -> int:
    if not dry_run and not shutil.which("gcloud"):
        raise SystemExit("`gcloud` isn't installed or isn't on the PATH (and needs `gcloud auth login`).")
    result = build()
    for line in describe(result):
        print(line)
    # One listing of the host, so only the new media is uploaded: checking every file costs 40 s, and the commands that
    # change content/ publish the studio every time (cli.py, _publish_studio).
    have = [] if dry_run else _remote(_target())
    upload(result, have=have, dry_run=dry_run)
    if dry_run:
        print(f"  would delete the files in {_target()} that this build doesn't use")
    elif old := stale(have, result):
        _gcloud("rm", *old, dry_run=False)
        print(f"Deleted {len(old)} old studio {'file' if len(old) == 1 else 'files'} from the host.")
    print(("Would publish" if dry_run else "Published") + f" the studio's data to {_target()}{DATA}")
    return 0
