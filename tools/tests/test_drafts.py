import pytest

from storytool import drafts
from storytool.drafts import Draft, find, from_document, loose_ends, markdown, paths, reading_order, unreached


def tree() -> Draft:
    """p1 → p2 (a choice: A → p3, an ending; B → p4, which goes nowhere yet), p5 unreached, p6 a choice with B open."""
    return Draft(id="AbCdEf123", title="El paraguas de Noelia", idea="Noelia pierde su paraguas.", category="4-5",
                 character="noelia", start="p1", by="Sandra", edited_by="Nico", created="2026-11-30T09:00:00.1Z",
                 updated="2026-11-30T10:00:00.2Z", nodes={
                     "p1": {"text": "Llueve.", "next": "p2"},
                     "p2": {"text": "¿Dónde está?", "question": "¿Busca adentro o afuera?",
                            "options": [{"label": "Adentro", "target": "p3"}, {"label": "Afuera", "target": "p4"}]},
                     "p3": {"text": "Lo encuentra.", "ending": {"kind": "happy", "title": ""}},
                     "p4": {"text": ""},
                     "p5": {"text": "Suelta."},
                     "p6": {"text": "", "question": "", "options": [{"label": "", "target": "p3"}, {"label": "", "target": ""}]},
                 })


def test_reading_order_follows_choice_a_first_then_what_no_path_reaches():
    assert reading_order(tree()) == ["p1", "p2", "p3", "p4", "p5", "p6"]
    d = tree()
    d.nodes["p2"]["options"].reverse()
    assert reading_order(d)[:4] == ["p1", "p2", "p4", "p3"]


def test_what_isnt_finished_is_listed():
    d = tree()
    assert unreached(d) == ["p5", "p6"]
    assert loose_ends(d) == ["p4 doesn't go on yet", "p5 doesn't go on yet", "p6: choice B leads nowhere yet"]


def test_paths_count_only_the_complete_ones():
    assert paths(tree()) == (1, 3, 3)
    d = tree()
    d.nodes["p4"]["next"] = "p3"
    assert paths(d) == (2, 3, 4)
    d.nodes["p3"] = {"text": "", "next": "p1"}  # a loop goes nowhere
    assert paths(d) == (0, 0, 0)


def test_markdown_shows_the_idea_every_page_and_what_isnt_finished_with_names_only():
    out = markdown(tree())
    assert out.startswith("# El paraguas de Noelia\n")
    assert "category: Avanzado (4–5) · character: noelia · language: es" in out
    assert "Started by Sandra on 2026-11-30; last changed by Nico on 2026-11-30" in out
    assert "6 pages (2 choices, 1 ending), 1 complete path of 3 pages." in out
    assert "### p1 · page · first page\n\nLlueve.\n\n→ p2" in out
    assert "**¿Busca adentro o afuera?**\n- A: Adentro → p3\n- B: Afuera → p4" in out
    assert "### p3 · ending (happy)\n\nLo encuentra." in out
    assert "### p4 · page\n\n(empty)\n\n→ (doesn’t go on yet)" in out
    assert "- p6: choice B leads nowhere yet.\n- p5 isn't reached from the first page." in out
    assert "@" not in out


def test_firestore_documents_are_read_as_drafts():
    doc = {"name": "projects/p/databases/(default)/documents/drafts/xyz789", "fields": {
        "title": {"stringValue": "T"}, "start": {"stringValue": "p1"}, "lang": {"stringValue": "es"},
        "authorName": {"stringValue": "Sandra"}, "author": {"stringValue": "someone@example.com"},
        "updated": {"timestampValue": "2026-11-30T10:00:00Z"},
        "nodes": {"mapValue": {"fields": {"p1": {"mapValue": {"fields": {
            "text": {"stringValue": "Hola"},
            "options": {"arrayValue": {"values": [
                {"mapValue": {"fields": {"label": {"stringValue": "a"}, "target": {"stringValue": "p2"}}}},
                {"mapValue": {"fields": {"label": {"stringValue": "b"}, "target": {"stringValue": ""}}}}]}}}}}}}}}}
    d = from_document(doc)
    assert (d.id, d.title, d.by, d.start) == ("xyz789", "T", "Sandra", "p1")
    assert d.nodes["p1"]["options"][0] == {"label": "a", "target": "p2"}


def test_a_draft_is_found_by_its_code_its_start_or_its_title():
    a, b = tree(), Draft(id="AbXyZ", title="Otra historia de Noelia")
    assert find([a, b], "AbCdEf123") is a
    assert find([a, b], "AbCd") is a
    assert find([a, b], "«el paraguas de noelia»") is a
    assert find([a, b], "otra") is b
    with pytest.raises(SystemExit, match="matches 2 drafts"):
        find([a, b], "noelia")
    with pytest.raises(SystemExit, match="No draft"):
        find([a, b], "Ab")  # too short for a code


class FakeStore:
    def __init__(self, found):
        self.found = found

    def drafts(self):
        return self.found


def test_the_command_lists_and_shows(capsys):
    assert drafts.run("list", store=FakeStore([tree()])) == 0
    out = capsys.readouterr().out
    assert "AbCdEf123  El paraguas de Noelia" in out
    assert "Avanzado (4–5) · character: noelia · 6 pages (2 choices, 1 ending), 1 complete path of 3 pages, 5 things not finished" in out
    assert "changed 2026-11-30 by Nico" in out
    assert drafts.run("show", "paraguas", store=FakeStore([tree()])) == 0
    assert capsys.readouterr().out == markdown(tree())
    drafts.run("list", store=FakeStore([]))
    assert "No drafts" in capsys.readouterr().out
