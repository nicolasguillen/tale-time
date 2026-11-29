"""What each delivered narration clip says, so a clip whose words have changed since it was recorded is known.

Every story's language folder keeps `audio/<lang>/recorded.json` (in git):

    {"clips": {"<clip id>": {"sha256": "<the delivered file's hash>", "words": "<what it says>"}}}

`sync()` writes it: a clip delivered for the first time, or delivered again (a new take, so a new hash), is recorded
with the words the text has now. It runs after every delivery (`story originals push`) and before corrections change
the text (`story corrections approve`), so a record always holds the words a take was made from.

A clip whose file is still the one recorded but whose words are no longer the text's is **out of date**: it says the
old words. `story check` warns, its REQUESTED_AUDIO.md asks for it again, the studio marks it, and `story publish
production` waits until it's recorded again (docs/audio.md, "When the words change").
"""
import hashlib
import json
from pathlib import Path

from .repo import AUDIO_EXTENSIONS, find_audio, load_json, load_story

FILE = "recorded.json"


def script(story: dict, clip: str) -> str | None:
    """The words a clip says, from one language's story/<lang>.json: the title, a page's text, a fork's question
    (`<fork>-q`) or one of its labels (`<fork>-a`, `<fork>-b`)."""
    if clip == "title":
        return story["title"]
    nodes = story["nodes"]
    if clip in nodes:
        return nodes[clip]["text"]
    fork, _, part = clip.rpartition("-")
    node = nodes.get(fork)
    if node is None or "options" not in node:
        return None
    if part == "q":
        return node["question"]
    if part in ("a", "b"):
        return node["options"]["ab".index(part)]["label"]
    return None


def _reading_order(story: dict) -> list[str]:
    """Every clip id of the story in reading order (the same as check.audio_clips)."""
    ids = ["title"]
    for nid, node in story["nodes"].items():
        ids.append(nid)
        if "options" in node:
            ids += [f"{nid}-q", f"{nid}-a", f"{nid}-b"]
    return ids


def _hash(path: Path) -> str:
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def _delivered(folder: Path) -> dict[str, Path]:
    """The clips delivered in a language folder: clip id -> its file."""
    if not folder.is_dir():
        return {}
    ids = sorted({p.stem for p in folder.iterdir() if p.suffix.lower() in AUDIO_EXTENSIONS})
    return {clip: path for clip in ids if (path := find_audio(folder, clip))}


def read(folder: Path) -> dict[str, dict]:
    path = folder / FILE
    return load_json(path).get("clips", {}) if path.is_file() else {}


def sync(story_folder: Path) -> list[Path]:
    """Records every clip delivered for the first time or delivered again, with the words the text has now, and forgets
    the clips no longer there. Returns the files it changed."""
    story = load_story(story_folder) or {}
    changed = []
    for lang, doc in story.items():
        folder = story_folder / "audio" / lang
        delivered = _delivered(folder)
        old = read(folder)
        new = {}
        for clip, path in delivered.items():
            words = script(doc, clip)
            if words is None:
                continue  # not a clip of this story (an `<ending>-end` from before, say)
            digest = _hash(path)
            kept = old.get(clip)
            new[clip] = kept if kept and kept.get("sha256") == digest else {"sha256": digest, "words": words}
        if new != old:
            if new:
                (folder / FILE).write_text(json.dumps({"clips": new}, ensure_ascii=False, indent=2) + "\n",
                                           encoding="utf-8")
            else:
                (folder / FILE).unlink(missing_ok=True)
            changed.append(folder / FILE)
    return changed


def out_of_date(story_folder: Path) -> dict[str, list[str]]:
    """Per language, the delivered clips that still are the take recorded but whose words have changed since."""
    story = load_story(story_folder) or {}
    found = {}
    for lang, doc in story.items():
        folder = story_folder / "audio" / lang
        records = read(folder)
        delivered = _delivered(folder)
        order = {clip: i for i, clip in enumerate(_reading_order(doc))}
        old = [clip for clip, path in sorted(delivered.items(), key=lambda item: order.get(item[0], len(order)))
               if clip in records and records[clip].get("words") != script(doc, clip)
               and script(doc, clip) is not None and records[clip].get("sha256") == _hash(path)]
        if old:
            found[lang] = old
    return found


def unrecorded(story_folder: Path) -> dict[str, list[str]]:
    """Per language, the delivered clips with no record of what they say yet (`story originals push` records them)."""
    story = load_story(story_folder) or {}
    found = {}
    for lang, doc in story.items():
        folder = story_folder / "audio" / lang
        records = read(folder)
        order = {clip: i for i, clip in enumerate(_reading_order(doc))}
        missing = sorted((clip for clip in _delivered(folder) if clip not in records and script(doc, clip) is not None),
                         key=lambda clip: order.get(clip, len(order)))
        if missing:
            found[lang] = missing
    return found
