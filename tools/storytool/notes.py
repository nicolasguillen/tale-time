"""`story notes`: the notes left on Tale Time Studio's pages, the family's private website (docs/studio.md, "Notes").

On a story's full text, "+ Nota" leaves a note on a page, whenever: anything to change in its picture, its choice or
its words. Notes live in Firestore (`notes`) until they're deleted: on the website, or here once they've been applied
(the user, 2026-12-08: an applied note never stays). This command lists them, per story and page in reading order,
each with its id, so they can be acted on (a shot in shots.json and a new picture, the outline, the text):

    uv run story notes [<story id>…]
    uv run story notes delete <note id or story id>… [--dry-run]   a story id deletes every note on it

Only names are printed, never an email: what's printed may end up in the repo, which is public.
"""
from dataclasses import dataclass
from pathlib import Path

from . import firestore
from .repo import STORIES, load_story

COLLECTION = "notes"


@dataclass
class Note:
    id: str
    story: str
    node: str
    text: str
    lang: str = ""  # the language being read when it was written
    by: str = ""  # the name of who wrote it
    created: str = ""


def from_document(doc: dict) -> Note:
    d = firestore.fields(doc)
    return Note(id=d["id"], story=d.get("story") or "", node=d.get("node") or "", text=d.get("text") or "",
                lang=d.get("lang") or "", by=d.get("authorName") or "", created=d.get("created") or "")


class Firestore(firestore.Firestore):
    """The `notes` collection."""

    def notes(self) -> list[Note]:
        return [from_document(doc) for doc in self.query(COLLECTION)]

    def remove(self, note_id: str) -> None:
        self.delete(COLLECTION, note_id)


def _pages(stories: Path, story_id: str) -> list[str]:
    """The story's page ids in the order its file has them, or none for a story that isn't here."""
    folder = stories / story_id
    story = load_story(folder) if folder.is_dir() else None
    return list(next(iter(story.values()))["nodes"]) if story else []


def describe(notes: list[Note], stories: Path = STORIES) -> list[str]:
    """Markdown: per story, its notes page by page, the oldest first on a page."""
    lines = []
    by_story: dict[str, list[Note]] = {}
    for note in notes:
        by_story.setdefault(note.story, []).append(note)
    for story_id in sorted(by_story):
        pages = _pages(stories, story_id)
        found = sorted(by_story[story_id], key=lambda n: (pages.index(n.node) if n.node in pages else len(pages),
                                                          n.node, n.created))
        lines += [f"## {story_id}: {len(found)} {'note' if len(found) == 1 else 'notes'}", ""]
        for n in found:
            about = ", ".join(x for x in (n.by, n.created[:10], n.lang) if x)
            text = n.text.strip().replace("\n", "\n  ")
            lines.append(f"- **{n.node}**{f' ({about})' if about else ''} `{n.id}`: {text}")
        lines.append("")
    return lines


def run(story_ids: list[str], store: Firestore | None = None, stories: Path = STORIES) -> int:
    notes = (store or Firestore()).notes()
    if story_ids:
        notes = [n for n in notes if n.story in story_ids]
    if not notes:
        print("No notes" + (f" on {', '.join(story_ids)}" if story_ids else "") + ".")
        return 0
    print("\n".join(describe(notes, stories)).rstrip())
    return 0


def delete(ids: list[str], dry_run: bool = False, store: Firestore | None = None) -> int:
    """Deletes these notes, by note id, or every note on a story by its id. Nothing is deleted if an id matches
    neither."""
    if not ids:
        print("Which notes? Give note ids, or a story id for all of its notes (`uv run story notes` lists them).")
        return 1
    store = store or Firestore()
    found = store.notes()
    unknown = [x for x in ids if not any(x in (n.id, n.story) for n in found)]
    if unknown:
        print(f"No note and no story with notes called: {', '.join(unknown)}. Nothing deleted.")
        return 1
    chosen = [n for n in found if n.id in ids or n.story in ids]
    for n in chosen:
        if not dry_run:
            store.remove(n.id)
        print(f"{'Would delete' if dry_run else 'Deleted'}: {n.id} ({n.story} · {n.node}{f', {n.by}' if n.by else ''})")
    return 0
