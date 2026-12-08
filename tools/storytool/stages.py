"""Where each story is in the making, and what's left to do (docs/studio.md, "Stages"): what the studio's home page and
`story status` show.

Spanish is every story's first language (since 2026-12-01), and the first row everywhere, even for a story written in
English before then (its Spanish is a translation, but it's still the one that goes through every stage). It goes
through five stages:

    idea      the idea on the studio (title, category, what it's about), then Claude's proposed trees, one picked
    story     the bible, outline, text and editor pass, then the family's read-through, approved on the studio
    images    the shot list and its requests (REQUESTED_ASSETS.md), then every picture made (Codex) and delivered
    audio     every narration clip recorded (ElevenLabs) and delivered, none saying old words
    publish   on the shelf, approved for production, then published there with its narration

Once Spanish is published and its text approved, each other language the app reads stories in (a narrator in
content/style/voice.json) goes through three of them: story (the translation, approved by a native speaker on the
studio), audio and publish. The pictures are the same in every language.

Everything here comes from the repo: the story's files, its provenance (where the approvals are recorded, and the
studio idea it came from), the shelf (content/catalog.json) and what's live (content/production.json). The ideas
themselves and the approvals still waiting to be recorded are in Firestore: the website adds them (studio/app.js).
"""
from dataclasses import asdict, dataclass, field
from pathlib import Path

from .check import audio_clips, image_ids
from .recorded import out_of_date
from .repo import (CATALOG, CONTENT, PRODUCTION, VOICE, characters_dir, find_audio, find_image, load_json, load_story,
                   style_dir, to_remake, translation_file)

FIRST = "es"  # the first row: every story's first language
STAGES = ("idea", "story", "images", "audio", "publish")
TRANSLATION = ("story", "audio", "publish")  # another language's stages, once the first one is published
DONE, DOING, TODO = "done", "doing", "todo"
# Who does a task: the family on the studio, Claude in Claude Code (narration with ElevenLabs), Codex (the pictures).
YOU, CLAUDE, CODEX = "you", "claude", "codex"
APPROVAL = "approval"  # a provenance step: an approval made on the studio, recorded by `story approvals`


@dataclass
class Step:
    state: str = TODO
    done: int | None = None
    total: int | None = None
    note: str = ""  # what's happening in it, for the website: writing, editing, read, requested, live…


@dataclass
class Task:
    story: str
    lang: str
    stage: str
    who: str
    what: str  # write, edit, read, shots, images, translate, record, approve-publish, publish, republish
    count: int | None = None


@dataclass
class Track:
    lang: str
    first: bool
    steps: dict[str, Step] = field(default_factory=dict)

    @property
    def current(self) -> str:
        """The first stage not done, or "done" once it's published with everything."""
        return next((name for name, step in self.steps.items() if step.state != DONE), DONE)


@dataclass
class Stages:
    story: str
    idea: str | None  # the studio idea (a Firestore draft's code) it was written from
    tracks: list[Track]
    tasks: list[Task]

    def as_json(self) -> dict:
        tracks = {t.lang: {"first": t.first, "current": t.current,
                           "steps": {name: {k: v for k, v in asdict(step).items() if v not in (None, "")}
                                     for name, step in t.steps.items()}} for t in self.tracks}
        return {"tracks": tracks, "tasks": [{k: v for k, v in asdict(task).items() if v is not None and k != "story"}
                                            for task in self.tasks]}


# What the repo says ---------------------------------------------------------------------------------------------------

def _load(path: Path):
    return load_json(path) if path.is_file() else None


def provenance(folder: Path) -> dict:
    return _load(folder / "provenance.json") or {}


def approved_text(folder: Path, lang: str, first: str) -> bool:
    """The family read every path in this language and approved it: the first language's approval is recorded in the
    provenance, a translation's is its sheet's status (translations/<lang>.json)."""
    if lang != first:
        sheet = _load(translation_file(folder, lang)) or {}
        return sheet.get("status") == "approved"
    return any(s.get("step") == APPROVAL and s.get("what") == "text" and s.get("lang") == lang
               for s in provenance(folder).get("steps", []))


def pictures(folder: Path, bible: dict, first: dict) -> tuple[int, int]:
    """Delivered and wanted: every image the story shows, its own reference sheets and its own style's anchor. A picture
    asked for again (the family's brief came after it: `remakeOf`, `story briefs`) isn't delivered yet."""
    images = folder / "images"
    shots = {s["id"]: s for s in (_load(folder / "shots.json") or {}).get("images", [])}
    wanted = [(images, i) for i in sorted(set(image_ids(first)))]
    wanted += [(characters_dir(folder), m["id"]) for m in bible.get("cast", []) + bible.get("props", [])
               if m.get("sheet") and not m.get("from")]
    style = _load(style_dir(folder) / "style.json")
    if not bible.get("styleFrom") and style and style.get("anchor", {}).get("id"):
        wanted.append((style_dir(folder), style["anchor"]["id"]))
    done = sum(find_image(where, i) is not None and not (where == images and to_remake(images, i, shots.get(i)))
               for where, i in wanted)
    return done, len(wanted)


def clips(folder: Path, lang: str, doc: dict, outdated: dict[str, list[str]]) -> tuple[int, int, int]:
    """Delivered, wanted and saying the old words, in one language."""
    wanted = audio_clips(doc)
    have = sum(find_audio(folder / "audio" / lang, c) is not None for c in wanted)
    return have, len(wanted), len(outdated.get(lang, []))


def target_languages(voice: Path = VOICE) -> list[str]:
    """The languages the app reads stories in: one narrator each."""
    return list((_load(voice) or {}).get("narrators", {}))


def shelf(catalog: Path = CATALOG) -> dict[str, dict]:
    return {e["id"]: e for e in (_load(catalog) or {}).get("stories", [])}


def live(production: Path = PRODUCTION) -> dict[str, dict]:
    """What's on production (content/production.json, written by `story publish production`): story -> its languages,
    each {"narration": bool}."""
    return (_load(production) or {}).get("stories", {})


# The stages -----------------------------------------------------------------------------------------------------------

def of(folder: Path, entry: dict | None = None, published: dict | None = None,
       languages: list[str] | None = None, first: str = FIRST) -> Stages:
    """A story's stages, in the first language (Spanish) and in each other one, and what's left to do."""
    sid = folder.name
    bible = _load(folder / "bible.json") or {}
    story = load_story(folder) or {}
    prov = provenance(folder)
    tasks: list[Task] = []
    # The language it was written in: its text is approved in the provenance, any other's in its translation sheet.
    source = next(iter(story), None) or (next(iter(bible.get("title") or {}), None)) or first
    outdated = out_of_date(folder) if story else {}
    langs = (published or {}).get("languages", {})

    def task(lang: str, stage: str, who: str, what: str, count: int | None = None) -> None:
        tasks.append(Task(sid, lang, stage, who, what, count))

    def text_step(lang: str) -> Step:
        if lang == source:
            if lang not in story:
                task(lang, "story", CLAUDE, "write")
                return Step(DOING, note="writing")
            if not (folder / "review.md").is_file():
                task(lang, "story", CLAUDE, "edit")
                return Step(DOING, note="editing")
        elif lang not in story:
            task(lang, "story", CLAUDE, "translate")
            return Step(TODO, note="translate")
        if approved_text(folder, lang, source):
            return Step(DONE)
        task(lang, "story", YOU, "read")
        return Step(DOING, note="read")

    def audio_step(lang: str, ready: bool) -> Step:
        if lang not in story:
            return Step(TODO)
        have, total, old = clips(folder, lang, story[lang], outdated)
        step = Step(DONE if have == total and not old else DOING if have else TODO, have, total,
                    "old-words" if old else "")
        if ready and step.state != DONE:
            task(lang, "audio", CLAUDE, "record", total - have + old)
        return step

    def publish_step(lang: str, ready: bool, narrated: bool) -> Step:
        there = langs.get(lang)
        if there is not None:
            if there.get("narration") or not narrated:
                # Live. Without its narration while that isn't finished: published again once it is.
                return Step(DONE) if there.get("narration") else Step(DOING, note="live")
            if ready:
                task(lang, "publish", CLAUDE, "republish")
            return Step(DOING, note="republish")
        if not ready:
            return Step(TODO)
        if not entry or lang not in entry.get("approved", []):
            task(lang, "publish", YOU, "approve-publish")
            return Step(DOING, note="approve")
        task(lang, "publish", CLAUDE, "publish")
        return Step(DOING, note="publish")

    tracks = []
    # Spanish: idea, story, images, audio, publish.
    main = Track(first, True)
    main.steps["idea"] = Step(DONE)
    main.steps["story"] = text_step(first)
    written = main.steps["story"].state == DONE
    if story:
        done, total = pictures(folder, bible, story[source])
        shots = (folder / "shots.json").is_file()
        images = Step(DONE if shots and done == total else DOING if shots or done else TODO, done, total,
                      "requested" if shots and done < total else "")
        if written and not shots:
            task(first, "images", CLAUDE, "shots")
        elif written and done < total:
            task(first, "images", CODEX, "images", total - done)
    else:
        images = Step(TODO)
    main.steps["images"] = images
    main.steps["audio"] = audio_step(first, written)
    pictured = images.state == DONE
    narrated = main.steps["audio"].state == DONE
    main.steps["publish"] = publish_step(first, written and pictured and narrated, narrated)
    tracks.append(main)
    # Every other language, once Spanish is live with its text approved (or once it's written): story, audio, publish.
    for lang in dict.fromkeys([*story, *(languages or [])]):
        if lang == first or not ((first in langs and written) or lang in story):
            continue
        track = Track(lang, False)
        track.steps["story"] = text_step(lang)
        ok = track.steps["story"].state == DONE
        track.steps["audio"] = audio_step(lang, ok)
        heard = track.steps["audio"].state == DONE
        track.steps["publish"] = publish_step(lang, ok and pictured and heard, heard)
        tracks.append(track)
    return Stages(sid, prov.get("draft"), tracks, tasks)


def every(stories: Path | None = None, content: Path = CONTENT, first: str = FIRST) -> list[Stages]:
    """Every story's stages (the folders that have started the pipeline)."""
    root = stories or content / "stories"
    on_shelf = shelf(content / "catalog.json")
    is_live = live(content / PRODUCTION.name)
    languages = target_languages(content / "style" / "voice.json")
    folders = sorted(p for p in root.iterdir() if p.is_dir() and ((p / "bible.json").is_file()
                                                                    or any((p / "story").glob("*.json"))))
    return [of(p, on_shelf.get(p.name), is_live.get(p.name), languages, first) for p in folders]


# For `story status` ---------------------------------------------------------------------------------------------------

STAGE_NAMES = {"idea": "1 idea", "story": "2 story", "images": "3 images", "audio": "4 audio", "publish": "5 publish"}
TASKS = {
    "write": "Claude: write the story (bible, outline, text, editor pass)",
    "edit": "Claude: the editor pass (review.md)",
    "read": "you: read every path and approve the text on the studio",
    "shots": "Claude: the shot list and the image requests (REQUESTED_ASSETS.md)",
    "images": "Codex: make the pictures in REQUESTED_ASSETS.md",
    "translate": "Claude: translate it",
    "record": "Claude: record the narration with ElevenLabs (REQUESTED_AUDIO.md)",
    "approve-publish": "you: approve it for production on the studio (free or subscription)",
    "publish": "Claude: publish it to production (`story publish production`, when you say so)",
    "republish": "Claude: publish it to production again, now with its narration",
}


def describe(stages: Stages) -> list[str]:
    lines = []
    for t in stages.tracks:
        bits = []
        for name, step in t.steps.items():
            mark = {"done": "✓", "doing": "◐", "todo": "·"}[step.state]
            count = f" {step.done}/{step.total}" if step.total is not None else ""
            bits.append(f"{mark} {name}{count}{f' ({step.note})' if step.note else ''}")
        where = "published" if t.current == DONE else STAGE_NAMES[t.current]
        lines.append(f"  {t.lang}{' (first)' if t.first else ''}: at {where} · " + " · ".join(bits))
    for task in stages.tasks:
        lines.append(f"  to do ({task.lang}): {TASKS[task.what]}{f' ({task.count})' if task.count else ''}")
    return lines
