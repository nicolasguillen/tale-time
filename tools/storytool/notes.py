"""`story notes`: the notes left on Tale Time Studio's pages, the family's private website (docs/studio.md, "Notes").

On a story's full text, "+ Nota" leaves a note on a page, whenever: anything to change in its picture, its choice or
its words. Notes live in Firestore (`notes`) until someone deletes them on the website. This command lists them, per
story and page in reading order, so they can be acted on (a shot in shots.json and a new picture, the outline, the
text):

    uv run story notes [<story id>…]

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
            lines.append(f"- **{n.node}**{f' ({about})' if about else ''}: {text}")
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
