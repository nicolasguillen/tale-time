import shutil

from storytool import notes
from storytool.repo import ROOT

TINY = ROOT / "schema" / "fixtures" / "tiny"


def document(note_id: str, **fields) -> dict:
    """A note as Firestore's REST API returns it."""
    kinds = {"created": "timestampValue"}
    return {"name": f"projects/p/databases/(default)/documents/notes/{note_id}",
            "fields": {k: {kinds.get(k, "stringValue"): v} for k, v in fields.items()}}


class FakeStore:
    def __init__(self, found):
        self.found = found
        self.removed = []

    def notes(self):
        return self.found

    def remove(self, note_id):
        self.removed.append(note_id)


def test_a_firestore_document_is_read_as_a_note_with_its_writers_name_only():
    note = notes.from_document(document("n1", story="tiny", node="p1", text="A brighter sky.", lang="es",
                                        author="someone@example.com", authorName="Nico",
                                        created="2026-12-04T08:00:00Z"))
    assert note == notes.Note(id="n1", story="tiny", node="p1", text="A brighter sky.", lang="es", by="Nico",
                              created="2026-12-04T08:00:00Z")


def test_the_notes_are_listed_per_story_page_by_page_in_reading_order(tmp_path, capsys):
    stories = tmp_path / "stories"
    shutil.copytree(TINY, stories / "tiny")
    found = [
        notes.Note("n1", "tiny", "e1", "The owl looks too big.", "es", "Nico", "2026-12-04T09:00:00Z"),
        notes.Note("n2", "tiny", "p1", "A brighter sky.\nAnd one cloud.", "en", "Ana", "2026-12-04T10:00:00Z"),
        notes.Note("n3", "tiny", "p1", "Pip yawns wider.", "", "", "2026-12-04T08:00:00Z"),
        notes.Note("n4", "other", "p9", "Elsewhere."),
    ]
    assert notes.run(["tiny"], store=FakeStore(found), stories=stories) == 0
    out = capsys.readouterr().out
    assert out.splitlines() == [
        "## tiny: 3 notes",
        "",
        "- **p1** (2026-12-04) `n3`: Pip yawns wider.",
        "- **p1** (Ana, 2026-12-04, en) `n2`: A brighter sky.",
        "  And one cloud.",
        "- **e1** (Nico, 2026-12-04, es) `n1`: The owl looks too big.",
    ]
    assert notes.run([], store=FakeStore(found), stories=stories) == 0
    assert "## other: 1 note" in capsys.readouterr().out  # a story not here keeps its notes, in the order written
    notes.run(["tiny"], store=FakeStore([]), stories=stories)
    assert capsys.readouterr().out == "No notes on tiny.\n"


FOUND = [notes.Note("n1", "tiny", "e1", "The owl.", "es", "Nico"), notes.Note("n2", "tiny", "p1", "Sky."),
         notes.Note("n3", "other", "p9", "Elsewhere.", "", "Ana")]


def test_applied_notes_are_deleted_by_note_id_or_by_story(capsys):
    store = FakeStore(FOUND)
    assert notes.delete(["n3"], store=store) == 0
    assert store.removed == ["n3"] and capsys.readouterr().out == "Deleted: n3 (other · p9, Ana)\n"
    store = FakeStore(FOUND)
    assert notes.delete(["tiny"], store=store) == 0
    assert store.removed == ["n1", "n2"]


def test_deleting_nothing_unknown_or_on_a_dry_run(capsys):
    store = FakeStore(FOUND)
    assert notes.delete(["n1", "nope"], store=store) == 1
    assert store.removed == [] and "nope" in capsys.readouterr().out  # one unknown id: nothing is deleted
    assert notes.delete(["n1"], dry_run=True, store=store) == 0
    assert store.removed == [] and capsys.readouterr().out == "Would delete: n1 (tiny · e1, Nico)\n"
    assert notes.delete([], store=store) == 1 and store.removed == []
