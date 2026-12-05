"""`story approvals`: what the family approved on Tale Time Studio (docs/studio.md, "Approvals"), recorded in the repo.

On a story's page, the studio asks for the approvals its stages wait for (stages.py):

- **text**, in one language: the family read every path and the words are right. For the story's first language it's
  recorded in its provenance; for a translation, its sheet's status becomes `approved` (translations/<lang>.json).
- **publish**, in one language: it's ready for production. The story goes on the shelf (content/catalog.json) as free
  or subscription if it isn't there yet, and the language joins its `approved` list. Publishing it is still
  `story publish production`, when the user says so.

An approval waits in Firestore (`approvals`) until this command records it, like a correction:

    uv run story approvals                  the pending ones
    uv run story approvals apply [<id>…]    record them in the repo and mark them recorded (--dry-run: show only)
    uv run story approvals reject <id>…     mark them rejected

Only names go into the repo, never an email.
"""
import json
from dataclasses import dataclass
from datetime import date, datetime, timezone
from pathlib import Path

from . import firestore
from .repo import CONTENT, load_json, load_story, translation_file
from .stages import APPROVAL, approved_text

COLLECTION = "approvals"
KINDS = ("text", "publish")
ACCESS = ("free", "subscription")


@dataclass
class Approval:
    id: str
    story: str
    what: str
    lang: str
    access: str = ""  # publish: how it goes on the shelf, if it isn't there yet
    by: str = ""  # the name of who approved it
    created: str = ""


@dataclass
class Outcome:
    approval: Approval
    status: str  # recorded, already, conflict
    why: str = ""


def _write_json(path: Path, doc) -> None:
    path.write_text(json.dumps(doc, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def write_catalog(path: Path, catalog: dict) -> None:
    """content/catalog.json as it's written by hand: one line per story."""
    lines = ["    { " + json.dumps(e, ensure_ascii=False, separators=(", ", ": "))[1:-1] + " }" for e in catalog["stories"]]
    path.write_text('{\n  "stories": [\n' + ",\n".join(lines) + "\n  ]\n}\n", encoding="utf-8")


def record_step(folder: Path, step: dict) -> None:
    """Appends a step to the story's provenance (created if it's missing)."""
    path = folder / "provenance.json"
    doc = load_json(path) if path.is_file() else {"steps": []}
    doc.setdefault("steps", []).append(step)
    _write_json(path, doc)


def _step(a: Approval, notes: str, day: str) -> dict:
    step = {"step": APPROVAL, "what": a.what, "lang": a.lang, **({"by": a.by} if a.by else {})}
    return {**step, "via": "studio", "date": day, "notes": notes}


def apply(approvals: list[Approval], content: Path = CONTENT, write: bool = True, day: str | None = None) -> list[Outcome]:
    """Records each approval, oldest first: a text before a publish, so both can come in one go."""
    day = day or date.today().isoformat()
    catalog_path = content / "catalog.json"
    outcomes = []
    for a in sorted(approvals, key=lambda x: (x.created, KINDS.index(x.what) if x.what in KINDS else 9)):
        folder = content / "stories" / a.story
        story = load_story(folder) if folder.is_dir() else None
        if not story:
            outcomes.append(Outcome(a, "conflict", f"there's no story {a.story} with its text"))
            continue
        if a.lang not in story:
            outcomes.append(Outcome(a, "conflict", f"{a.story} isn't written in {a.lang}"))
            continue
        first = next(iter(story))
        who = f" by {a.by}" if a.by else ""
        if a.what == "text":
            if approved_text(folder, a.lang, first):
                outcomes.append(Outcome(a, "already"))
                continue
            if a.lang != first:
                sheet_path = translation_file(folder, a.lang)
                if not sheet_path.is_file():
                    outcomes.append(Outcome(a, "conflict", f"translations/{a.lang}.json is missing"))
                    continue
                if write:
                    sheet = load_json(sheet_path)
                    sheet["status"] = "approved"
                    _write_json(sheet_path, sheet)
            if write:
                record_step(folder, _step(a, f"Every path read and the text approved in {a.lang}{who}, on the studio.",
                                          day))
            outcomes.append(Outcome(a, "recorded"))
        elif a.what == "publish":
            if not approved_text(folder, a.lang, first) and not any(
                    o.status == "recorded" and o.approval.what == "text" and o.approval.story == a.story
                    and o.approval.lang == a.lang for o in outcomes):
                outcomes.append(Outcome(a, "conflict", f"the text in {a.lang} isn't approved yet"))
                continue
            catalog = load_json(catalog_path) if catalog_path.is_file() else {"stories": []}
            entry = next((e for e in catalog["stories"] if e["id"] == a.story), None)
            if entry is None and a.access not in ACCESS:
                outcomes.append(Outcome(a, "conflict", "it isn't on the shelf yet: free or subscription?"))
                continue
            if entry is not None and a.lang in entry.get("approved", []):
                outcomes.append(Outcome(a, "already"))
                continue
            if entry is None:
                entry = {"id": a.story, "access": a.access, "approved": []}
                catalog["stories"].append(entry)
            entry.setdefault("approved", []).append(a.lang)
            if write:
                write_catalog(catalog_path, catalog)
                shelf = f" ({entry['access']})"
                record_step(folder, _step(a, f"Approved for production in {a.lang}{who}, on the studio{shelf}.", day))
            outcomes.append(Outcome(a, "recorded"))
        else:
            outcomes.append(Outcome(a, "conflict", f"unknown kind of approval: {a.what}"))
    return outcomes


def describe(a: Approval) -> str:
    what = {"text": "the text", "publish": "publishing"}.get(a.what, a.what)
    shelf = f", {a.access}" if a.access else ""
    return f"{a.id}  {a.story} · {a.lang} · {what}{shelf}{f' · {a.by}' if a.by else ''} · {a.created[:10]}"


# Firestore -----------------------------------------------------------------------------------------------------------

def from_document(doc: dict) -> Approval:
    d = firestore.fields(doc)
    return Approval(id=d["id"], story=d.get("story") or "", what=d.get("what") or "", lang=d.get("lang") or "",
                    access=d.get("access") or "", by=d.get("authorName") or "", created=d.get("created") or "")


class Firestore(firestore.Firestore):
    """The `approvals` collection."""

    def pending(self) -> list[Approval]:
        found = [from_document(doc) for doc in self.query(COLLECTION, equals=("status", "pending"))]
        return sorted(found, key=lambda a: a.created)

    def mark(self, approval_id: str, status: str) -> None:
        now = datetime.now(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")
        url = (f"{self.base}/{COLLECTION}/{approval_id}?updateMask.fieldPaths=status&updateMask.fieldPaths=resolved"
               "&currentDocument.exists=true")
        self._call("PATCH", url, {"fields": {"status": {"stringValue": status}, "resolved": {"timestampValue": now}}})


# The command ---------------------------------------------------------------------------------------------------------

def run(action: str, ids: list[str], dry_run: bool = False, store: Firestore | None = None,
        content: Path = CONTENT) -> int:
    store = store or Firestore()
    pending = store.pending()
    if ids:
        unknown = [i for i in ids if i not in {a.id for a in pending}]
        if unknown:
            raise SystemExit(f"Not pending: {', '.join(unknown)} (`uv run story approvals` lists the pending ones)")
    chosen = [a for a in pending if not ids or a.id in ids]
    if action == "list":
        print("\n".join(describe(a) for a in pending) if pending else "No pending approvals.")
        return 0
    if action == "reject":
        if not ids:
            raise SystemExit("Name the approvals to reject: `uv run story approvals reject <id>…`")
        for a in chosen:
            if not dry_run:
                store.mark(a.id, "rejected")
            print(f"{'Would reject' if dry_run else 'Rejected'}: {describe(a)}")
        return 0
    if not chosen:
        print("No pending approvals.")
        return 0
    outcomes = apply(chosen, content=content, write=not dry_run)
    for o in outcomes:
        head = {"recorded": "Would record" if dry_run else "Recorded", "already": "Already recorded",
                "conflict": "Left pending"}[o.status]
        print(f"{head}: {describe(o.approval)}{f' ({o.why})' if o.why else ''}")
        if not dry_run and o.status in ("recorded", "already"):
            store.mark(o.approval.id, "recorded")
    ready = sorted({o.approval.story for o in outcomes if o.status == "recorded" and o.approval.what == "publish"})
    if ready and not dry_run:
        print(f"Approved for production: {', '.join(ready)}. Publish when the user says so: "
              "`uv run story publish production --dry-run`, then without --dry-run.")
    if any(o.status == "recorded" for o in outcomes) and not dry_run:
        print("Next: look at `git diff content`, then `uv run story studio publish` so the website shows it.")
    return 1 if any(o.status == "conflict" for o in outcomes) else 0
