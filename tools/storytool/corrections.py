"""`story corrections`: the text corrections suggested on Tale Time Studio, the family's private website (docs/studio.md).

A reader of the website suggests a change to a page's words, in one language: its text, its question, its two choices'
labels or its ending's title. Each suggestion waits in Firestore (`corrections`, project tale-time-b537d) as `pending`,
with the words as they were and as they should be. Approving brings them into the master text:

    uv run story corrections                   list the pending ones, word by word
    uv run story corrections approve [<id>…]   write them into content/stories/<id>/story/<lang>.json, mark them approved,
                                               and list the narration clips to record again
    uv run story corrections reject <id>…      mark them rejected (they leave the website's list)

A correction is approved only while the page still says what it said when it was made; if it has changed since, it's
left pending and reported. Approving changes nothing else in the file. A clip that said the changed words is now out of
date (recorded.py records what every clip says, first): it's listed with the credits a new take costs, requested again
in its REQUESTED_AUDIO.md, and recorded again with ElevenLabs once that batch is confirmed (docs/audio.md). Nothing here
makes audio. Look at `git diff` before committing, then `story studio publish`.

It talks to Firestore with the owner's gcloud login (or to the emulator, with FIRESTORE_EMULATOR_HOST), never with a
key in the repo.
"""
import difflib
import json
import os
import shutil
import ssl
import subprocess
import urllib.error
import urllib.request
from dataclasses import dataclass, field
from datetime import datetime, timezone
from pathlib import Path

import certifi

from . import recorded
from .check import ERROR, WARNING, check_folder
from .repo import STORIES, first_language, load_json, load_story, story_file

PROJECT = "tale-time-b537d"
COLLECTION = "corrections"
# Where each kind of change lives in a node.
FIELDS = {
    "text": ("text",),
    "question": ("question",),
    "optionA": ("options", 0, "label"),
    "optionB": ("options", 1, "label"),
    "endingTitle": ("ending", "title"),
}
# The tags in front of each script sent to ElevenLabs (docs/audio.md), counted in the credits.
TAG = "[warmly] "
QUESTION_TAG = "[curious] "


@dataclass
class Correction:
    id: str
    story: str
    lang: str
    node: str
    changes: dict[str, dict]  # field -> {"before": ..., "after": ...}
    note: str = ""
    author: str = ""
    created: str = ""


@dataclass
class Outcome:
    correction: Correction
    status: str  # approved, already (the page already says it), conflict (left pending)
    why: str = ""
    warnings: list[str] = field(default_factory=list)


# Applying ------------------------------------------------------------------------------------------------------------

def _get(node: dict, path: tuple):
    value = node
    for step in path:
        try:
            value = value[step]
        except (KeyError, IndexError, TypeError):
            return None
    return value


def _set(node: dict, path: tuple, value: str) -> None:
    target = node
    for step in path[:-1]:
        target = target[step]
    target[path[-1]] = value


def apply(corrections: list[Correction], stories: Path = STORIES, write: bool = True) -> list[Outcome]:
    """Writes each correction into its story's file, oldest first, while the page still says what it said."""
    outcomes = []
    groups: dict[tuple[str, str], list[Correction]] = {}
    for c in sorted(corrections, key=lambda c: c.created):
        groups.setdefault((c.story, c.lang), []).append(c)
    for (sid, lang), group in groups.items():
        folder = stories / sid
        path = story_file(folder, lang)
        if not path.is_file():
            outcomes += [Outcome(c, "conflict", f"there's no {sid}/story/{lang}.json") for c in group]
            continue
        doc = load_json(path)
        story = load_story(folder) or {}
        first = first_language(story) if story else lang
        changed = False
        for c in group:
            node = doc["nodes"].get(c.node)
            unknown = [f for f in c.changes if f not in FIELDS]
            if node is None or unknown:
                why = f"there's no page {c.node}" if node is None else f"unknown fields: {', '.join(unknown)}"
                outcomes.append(Outcome(c, "conflict", why))
                continue
            now = {f: _get(node, FIELDS[f]) for f in c.changes}
            moved = [f for f, ch in c.changes.items() if now[f] not in (ch["before"], ch["after"])]
            if moved:
                outcomes.append(Outcome(c, "conflict", f"the page's {', '.join(moved)} changed since the correction was "
                                                       "made"))
                continue
            if all(now[f] == ch["after"] for f, ch in c.changes.items()):
                outcomes.append(Outcome(c, "already"))
                continue
            for f, ch in c.changes.items():
                _set(node, FIELDS[f], ch["after"])
            changed = True
            outcomes.append(Outcome(c, "approved", warnings=_warnings(c, lang, first, list(story))))
        if changed and write:
            path.write_text(json.dumps(doc, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return outcomes


def _warnings(c: Correction, lang: str, first: str, langs: list[str]) -> list[str]:
    found = []
    others = [other for other in langs if other != lang]
    if lang == first and others:
        found.append(f"{lang} is the story's first language: change {c.node} in {', '.join(others)} too if it needs "
                     "it")
    return found


# Showing -------------------------------------------------------------------------------------------------------------

def word_diff(before: str, after: str, context: int | None = None) -> str:
    """The words removed as [-…-] and added as {+…+}, the rest as it was (or only `context` words of it around each
    change)."""
    a, b = before.split(), after.split()
    out = []
    ops = difflib.SequenceMatcher(a=a, b=b, autojunk=False).get_opcodes()
    for n, (op, i1, i2, j1, j2) in enumerate(ops):
        if op == "equal":
            words = a[i1:i2]
            if context is not None and len(words) > context * 2:
                head = words[:context] if n > 0 else []
                tail = words[-context:] if n < len(ops) - 1 else []
                words = head + ["…"] + tail
            out.append(" ".join(words))
        if op in ("delete", "replace"):
            out.append(f"[-{' '.join(a[i1:i2])}-]")
        if op in ("insert", "replace"):
            out.append(f"{{+{' '.join(b[j1:j2])}+}}")
    return " ".join(out)


def describe(c: Correction) -> list[str]:
    lines = [f"{c.id}  {c.story} · {c.lang} · {c.node}  ({c.author or '?'}, {c.created[:10]})"]
    for f, ch in c.changes.items():
        lines.append(f"  {f}: {word_diff(ch['before'], ch['after'], context=8)}")
    if c.note:
        lines.append(f"  note: {c.note}")
    return lines


# Firestore -----------------------------------------------------------------------------------------------------------

def _decode(value: dict):
    if "mapValue" in value:
        return {k: _decode(v) for k, v in value["mapValue"].get("fields", {}).items()}
    if "arrayValue" in value:
        return [_decode(v) for v in value["arrayValue"].get("values", [])]
    if "integerValue" in value:
        return int(value["integerValue"])
    for kind in ("stringValue", "timestampValue", "booleanValue", "doubleValue"):
        if kind in value:
            return value[kind]
    return None


def from_document(doc: dict) -> Correction:
    data = {k: _decode(v) for k, v in doc.get("fields", {}).items()}
    return Correction(id=doc["name"].rsplit("/", 1)[-1], story=data.get("story", ""), lang=data.get("lang", ""),
                      node=data.get("node", ""), changes=data.get("changes") or {}, note=data.get("note") or "",
                      author=data.get("author") or "", created=data.get("created") or "")


class Firestore:
    """The `corrections` collection over Firestore's REST API, with the owner's gcloud login (rules don't apply), or the
    emulator's when FIRESTORE_EMULATOR_HOST is set."""

    def __init__(self, project: str = PROJECT):
        emulator = os.environ.get("FIRESTORE_EMULATOR_HOST")
        root = f"http://{emulator}" if emulator else "https://firestore.googleapis.com"
        self.base = f"{root}/v1/projects/{project}/databases/(default)/documents"
        self.project = project
        self.emulator = bool(emulator)
        self._token = None

    def _headers(self) -> dict:
        if self.emulator:
            return {"Authorization": "Bearer owner", "Content-Type": "application/json"}
        if self._token is None:
            if not shutil.which("gcloud"):
                raise SystemExit("`gcloud` isn't installed or isn't on the PATH (and needs `gcloud auth login`).")
            self._token = subprocess.run(["gcloud", "auth", "print-access-token"], capture_output=True, text=True,
                                         check=True).stdout.strip()
        return {"Authorization": f"Bearer {self._token}", "x-goog-user-project": self.project,
                "Content-Type": "application/json"}

    def _call(self, method: str, url: str, body: dict | None = None):
        request = urllib.request.Request(url, method=method, headers=self._headers(),
                                         data=json.dumps(body).encode() if body is not None else None)
        # certifi's roots: a python.org Python on macOS has none of its own.
        context = None if self.emulator else ssl.create_default_context(cafile=certifi.where())
        try:
            with urllib.request.urlopen(request, timeout=30, context=context) as response:
                return json.loads(response.read() or b"null")
        except urllib.error.HTTPError as e:
            raise SystemExit(f"Firestore said {e.code}: {e.read().decode(errors='replace')[:300]}") from None
        except urllib.error.URLError as e:
            raise SystemExit(f"Couldn't reach Firestore: {e.reason}") from None

    def pending(self) -> list[Correction]:
        query = {"structuredQuery": {"from": [{"collectionId": COLLECTION}], "where": {"fieldFilter": {
            "field": {"fieldPath": "status"}, "op": "EQUAL", "value": {"stringValue": "pending"}}}}}
        rows = self._call("POST", f"{self.base}:runQuery", query) or []
        found = [from_document(row["document"]) for row in rows if "document" in row]
        return sorted(found, key=lambda c: c.created)

    def mark(self, correction_id: str, status: str) -> None:
        now = datetime.now(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")
        url = (f"{self.base}/{COLLECTION}/{correction_id}?updateMask.fieldPaths=status&updateMask.fieldPaths=resolved"
               "&currentDocument.exists=true")
        self._call("PATCH", url, {"fields": {"status": {"stringValue": status}, "resolved": {"timestampValue": now}}})


# The command -----------------------------------------------------------------------------------------------------------

def _chosen(pending: list[Correction], ids: list[str]) -> list[Correction]:
    if not ids:
        return pending
    unknown = [i for i in ids if i not in {c.id for c in pending}]
    if unknown:
        raise SystemExit(f"Not pending: {', '.join(unknown)} (`uv run story corrections` lists the pending ones)")
    return [c for c in pending if c.id in ids]


def run(action: str, ids: list[str], dry_run: bool = False, store: Firestore | None = None,
        stories: Path = STORIES) -> int:
    store = store or Firestore()
    pending = store.pending()
    if action == "list":
        if not pending:
            print("No pending corrections.")
        for c in pending:
            print("\n".join(describe(c)) + "\n")
        return 0
    if action == "reject":
        if not ids:
            raise SystemExit("Name the corrections to reject: `uv run story corrections reject <id>…`")
        for c in _chosen(pending, ids):
            if not dry_run:
                store.mark(c.id, "rejected")
            print(f"{'Would reject' if dry_run else 'Rejected'} {c.id} ({c.story} · {c.lang} · {c.node})")
        return 0
    chosen = _chosen(pending, ids)
    if not chosen:
        print("No pending corrections.")
        return 0
    if not dry_run:
        for sid in sorted({c.story for c in chosen}):
            recorded.sync(stories / sid)  # what each clip says before the words change
    outcomes = apply(chosen, stories=stories, write=not dry_run)
    for o in outcomes:
        c = o.correction
        head = {"approved": "Would approve" if dry_run else "Approved", "already": "Already in the text",
                "conflict": "Left pending"}[o.status]
        print(f"{head}: {c.id} ({c.story} · {c.lang} · {c.node}){f': {o.why}' if o.why else ''}")
        if o.status == "approved":
            for line in describe(c)[1:]:
                print(line)
        for w in o.warnings:
            print(f"  ! {w}")
        if not dry_run and o.status in ("approved", "already"):
            store.mark(c.id, "approved")
    touched = sorted({o.correction.story for o in outcomes if o.status == "approved"})
    if touched and not dry_run:
        for sid in touched:
            issues = [i for i in check_folder(stories / sid) if i.level == ERROR]
            print(f"story check {sid}: " + (f"{len(issues)} errors" if issues else "no errors"))
            for issue in issues:
                print(f"  {issue}")
        batch = again(stories, touched)
        if batch:
            print("\n".join(batch))
        print("Next: " + ("record those clips again (ask Claude: it confirms the batch and its credits, then records them "
                          "with ElevenLabs and runs `uv run story originals push`), " if batch else "")
              + "look at `git diff content/stories`, then `uv run story studio publish` so the website shows it.")
    return 1 if any(o.status == "conflict" for o in outcomes) else 0


def again(stories: Path, story_ids: list[str]) -> list[str]:
    """The clips to record again in these stories (they say the old words), and the credits a take of each costs: one
    per character sent, tags included (docs/audio.md)."""
    lines = []
    count = total = 0
    for sid in story_ids:
        story = load_story(stories / sid) or {}
        for lang, clips in recorded.out_of_date(stories / sid).items():
            credits = sum(len(TAG) + (len(QUESTION_TAG) if clip.endswith("-q") else 0)
                          + len(recorded.script(story[lang], clip)) for clip in clips)
            count += len(clips)
            total += credits
            lines.append(f"  {sid} · {lang}: {', '.join(clips)} ({credits:,} credits)")
    return [f"To record again: {count} {'clip' if count == 1 else 'clips'}, about {total:,} credits", *lines] if lines else []
