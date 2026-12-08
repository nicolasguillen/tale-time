"""`story briefs`: the family's own description of a picture, written on Tale Time Studio (docs/studio.md, "Picture
briefs"), and recorded in the story's shots.json.

Every picture of a story (the cover, each page and ending, each choice card) can have a brief: what it should show, in
the family's words, when the page's text isn't the whole of it or isn't what they see. On the website a brief waits in
Firestore (`briefs`, one document per picture, `<story>~<image>`) until Claude follows it:

1. `uv run story briefs` lists the pending ones, each with its page's words and its shot as it is now.
2. Claude rewrites each picture's shot to show what its brief asks (shots.json: the scene or the card's subject, the
   setting, the cast's states, mustShow, avoid), following tools/prompts/shots.md. A brief can't change a character's
   or a place's look: those are the bible's, the same in every picture.
3. `uv run story briefs apply` records each brief word for word in its shot (`brief`), deletes it from Firestore, writes
   the requests again and publishes the studio. A brief written after its picture was delivered asks for the picture
   again: the shot keeps the delivered file's SHA-256 (`remakeOf`), and the request is 🔁 until a new file is
   delivered. An empty brief takes the shot's brief away.

A brief for a story without its shot list stays pending: step 5 (the shots) follows it, then `apply` records it.

    uv run story briefs [<story id>…]
    uv run story briefs apply [<story id or brief id>…] [--dry-run]

Only names are printed, never an email: what's printed may end up in the repo, which is public.
"""
import json
from dataclasses import dataclass
from pathlib import Path

from . import firestore
from .check import image_ids
from .repo import STORIES, find_image, load_json, load_story, sha256

COLLECTION = "briefs"


@dataclass
class Brief:
    id: str  # <story>~<image>
    story: str
    image: str
    text: str  # empty: take the shot's brief away
    node: str = ""  # the page the picture belongs to (none for the cover)
    lang: str = ""  # the website's language when it was written
    by: str = ""  # the name of who wrote it
    created: str = ""
    updated: str = ""  # the document's update time: `apply` deletes the brief only if it's still the one it recorded


@dataclass
class Outcome:
    brief: Brief
    status: str  # recorded, removed, already, waiting
    why: str = ""
    remake: bool = False  # the delivered picture is asked for again


def from_document(doc: dict) -> Brief:
    d = firestore.fields(doc)
    return Brief(id=d["id"], story=d.get("story") or "", image=d.get("image") or "", text=d.get("text") or "",
                 node=d.get("node") or "", lang=d.get("lang") or "", by=d.get("authorName") or "",
                 created=d.get("created") or "", updated=doc.get("updateTime") or "")


class Firestore(firestore.Firestore):
    """The `briefs` collection."""

    def briefs(self) -> list[Brief]:
        return [from_document(doc) for doc in self.query(COLLECTION)]

    def remove(self, brief: Brief) -> str | None:
        """Deletes a brief if it hasn't changed since it was read; otherwise says why it's still there. (A commit, since
        the emulator ignores a DELETE's updateTime precondition.)"""
        name = f"projects/{self.project}/databases/(default)/documents/{COLLECTION}/{brief.id}"
        when = {"updateTime": brief.updated} if brief.updated else {"exists": True}
        try:
            self._call("POST", f"{self.base}:commit", {"writes": [{"delete": name, "currentDocument": when}]})
        except SystemExit as e:  # _call's way of saying Firestore refused: here, it changed on the website meanwhile
            return f"left on the website: it changed there meanwhile, or {e}"
        return None


# Reading them ---------------------------------------------------------------------------------------------------------

def _first(stories: Path, story_id: str) -> dict | None:
    folder = stories / story_id
    story = load_story(folder) if folder.is_dir() else None
    return next(iter(story.values())) if story else None


def _shots(stories: Path, story_id: str) -> dict | None:
    path = stories / story_id / "shots.json"
    return load_json(path) if path.is_file() else None


def _order(first: dict | None) -> list[str]:
    """The story's pictures in reading order: the cover, then each page and its cards."""
    return list(dict.fromkeys([first["cover"], *image_ids(first)])) if first else []


def _words(first: dict | None, b: Brief) -> list[str]:
    """What the picture goes with, in the story's first language: the title, a page's words, or a card's choice."""
    if not first:
        return []
    if b.image == first["cover"]:
        return [f"The cover of “{first['title']}”."]
    for nid, node in first["nodes"].items():
        if node["image"] == b.image:
            return [f"Page {nid}: {node['text']}"] + ([f"Question: {node['question']}"] if node.get("question") else [])
        for i, option in enumerate(node.get("options", [])):
            if option["image"] == b.image:
                return [f"Card {'AB'[i]} of {nid}, for “{node['question']}”: “{option['label']}”"]
    return ["(no picture with this id in the story any more)"]


def _shot_now(shot: dict | None) -> list[str]:
    if not shot:
        return ["Shot: none yet."]
    out = [f"Shot now: {shot.get('scene') or shot.get('subject') or '(no scene)'}"]
    if shot.get("brief"):
        out.append(f"Its brief now: {shot['brief']}")
    return out


def describe(found: list[Brief], stories: Path = STORIES) -> list[str]:
    """Markdown: per story, its pending briefs in reading order, each with its page's words and its shot now."""
    lines = []
    by_story: dict[str, list[Brief]] = {}
    for b in found:
        by_story.setdefault(b.story, []).append(b)
    for story_id in sorted(by_story):
        first = _first(stories, story_id)
        order = _order(first)
        shots = _shots(stories, story_id)
        shot = {s["id"]: s for s in (shots or {}).get("images", [])}
        mine = sorted(by_story[story_id], key=lambda b: (order.index(b.image) if b.image in order else len(order),
                                                          b.image))
        lines += [f"## {story_id}: {len(mine)} {'brief' if len(mine) == 1 else 'briefs'}"
                  + ("" if shots else " (no shots.json yet: step 5 follows them)"), ""]
        for b in mine:
            about = ", ".join(x for x in (b.by, b.created[:10], b.lang) if x)
            delivered = find_image(stories / story_id / "images", b.image) is not None
            lines.append(f"### {b.image}{f' ({about})' if about else ''} `{b.id}`")
            lines.append("")
            text = b.text.strip()
            lines.append(f"- **Brief:** {text}" if text else "- **Brief:** (empty: take the shot's brief away)")
            lines += [f"- {line}" for line in _words(first, b) + _shot_now(shot.get(b.image))]
            if delivered and text:
                lines.append("- Delivered: recording the brief asks for the picture again (🔁).")
            lines.append("")
    return lines


# Recording them -------------------------------------------------------------------------------------------------------

def _compact(value, indent: int = 0) -> str:
    """JSON with every object or array that holds no other one on one line, as some shots.json are written by hand."""
    def one(v) -> str:
        return json.dumps(v, ensure_ascii=False)
    pad = "  " * (indent + 1)
    if isinstance(value, dict) and value:
        if not any(isinstance(v, (dict, list)) for v in value.values()):
            return "{ " + ", ".join(f"{one(k)}: {one(v)}" for k, v in value.items()) + " }"
        return "{\n" + ",\n".join(f"{pad}{one(k)}: {_compact(v, indent + 1)}" for k, v in value.items()) \
            + "\n" + "  " * indent + "}"
    if isinstance(value, list) and value:
        if not any(isinstance(v, (dict, list)) for v in value):
            return "[" + ", ".join(one(v) for v in value) + "]"
        return "[\n" + ",\n".join(pad + _compact(v, indent + 1) for v in value) + "\n" + "  " * indent + "]"
    return one(value)


def write_shots(path: Path, shots: dict) -> None:
    """shots.json in the layout it already has (the compact one some are written in by hand), or else indented."""
    was = path.read_text(encoding="utf-8") if path.is_file() else ""
    compact = was and _compact(json.loads(was)) + "\n" == was
    text = _compact(shots) if compact else json.dumps(shots, ensure_ascii=False, indent=2)
    path.write_text(text + "\n", encoding="utf-8")


def apply(found: list[Brief], stories: Path = STORIES, write: bool = True) -> list[Outcome]:
    """Records each brief in its shot. A story without its shot list, or a picture without its shot, keeps its brief
    pending."""
    outcomes = []
    by_story: dict[str, list[Brief]] = {}
    for b in found:
        by_story.setdefault(b.story, []).append(b)
    for story_id, mine in sorted(by_story.items()):
        path = stories / story_id / "shots.json"
        shots = _shots(stories, story_id)
        if shots is None:
            outcomes += [Outcome(b, "waiting", "no shots.json yet: the shot list (step 5) follows it, then apply")
                         for b in mine]
            continue
        order = _order(_first(stories, story_id))
        shot = {s["id"]: s for s in shots["images"]}
        changed = False
        for b in sorted(mine, key=lambda b: order.index(b.image) if b.image in order else len(order)):
            s = shot.get(b.image)
            text = b.text.strip()
            if s is None:
                outcomes.append(Outcome(b, "waiting", f"shots.json has no shot `{b.image}`"))
            elif not text:
                had = s.pop("brief", None) is not None
                if had:
                    s.pop("remakeOf", None)
                changed |= had
                outcomes.append(Outcome(b, "removed" if had else "already"))
            elif s.get("brief") == text:
                outcomes.append(Outcome(b, "already"))
            else:
                s["brief"] = text
                delivered = find_image(stories / story_id / "images", b.image)
                if delivered:
                    s["remakeOf"] = sha256(delivered)
                changed = True
                outcomes.append(Outcome(b, "recorded", remake=delivered is not None))
        if changed and write:
            write_shots(path, shots)
    return outcomes


# The command ---------------------------------------------------------------------------------------------------------

def run(action: str, ids: list[str], dry_run: bool = False, store: Firestore | None = None,
        stories: Path = STORIES) -> tuple[int, bool]:
    """Lists or applies the pending briefs (of these stories, or these briefs). Returns the exit code, and whether a
    shots.json changed (then the requests are written again)."""
    store = store or Firestore()
    pending = store.briefs()
    unknown = [x for x in ids if not any(x in (b.id, b.story) for b in pending)]
    if unknown and action == "apply":
        raise SystemExit(f"No pending brief and no story with one called: {', '.join(unknown)} "
                         "(`uv run story briefs` lists them)")
    chosen = [b for b in pending if not ids or b.id in ids or b.story in ids]
    if not chosen:
        print("No pending picture briefs" + (f" on {', '.join(ids)}" if ids else "") + ".")
        return 0, False
    if action == "list":
        print("\n".join(describe(chosen, stories)).rstrip())
        return 0, False
    outcomes = apply(chosen, stories=stories, write=not dry_run)
    for o in outcomes:
        head = {"recorded": "Would record" if dry_run else "Recorded", "removed": "Would take away" if dry_run
                else "Took away", "already": "Already recorded", "waiting": "Left pending"}[o.status]
        why = o.why or ("the delivered picture is asked for again (🔁)" if o.remake else "")
        print(f"{head}: {o.brief.story} · {o.brief.image}{f', {o.brief.by}' if o.brief.by else ''}"
              f"{f' ({why})' if why else ''}")
        if not dry_run and o.status != "waiting":
            kept = store.remove(o.brief)
            if kept:
                print(f"  {o.brief.id}: {kept}")
    changed = any(o.status in ("recorded", "removed") for o in outcomes)
    if changed and not dry_run:
        print("Next: look at `git diff content`.")
    return 0, changed and not dry_run
