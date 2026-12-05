import json

import pytest

from storytool import drafts
from storytool.drafts import (Draft, find, forks, from_document, loose_ends, markdown, paths, problems, propose,
                              reading_order, unreached, where)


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
        self.proposed = []

    def drafts(self):
        return self.found

    def propose(self, draft_id, proposals):
        self.proposed.append((draft_id, proposals))


def test_the_command_lists_and_shows(capsys):
    assert drafts.run("list", store=FakeStore([tree()])) == 0
    out = capsys.readouterr().out
    assert "AbCdEf123  El paraguas de Noelia" in out
    assert "Avanzado (4–5) · character: noelia · 6 pages (2 choices, 1 ending), 1 complete path of 3 pages, 5 things not finished" in out
    assert "changed 2026-11-30 by Nico" in out
    assert drafts.run("show", "paraguas", store=FakeStore([tree()])) == 0
    assert capsys.readouterr().out == markdown(tree())
    drafts.run("list", store=FakeStore([]))
    assert "No ideas" in capsys.readouterr().out


def principiante() -> dict:
    """A Principiante tree: 8 pages (two forks with a page between them, two endings, every path 6 pages), and p6,
    which no path reaches."""
    page = lambda text, nxt: {"text": text, "next": nxt}  # noqa: E731
    fork = lambda text, a, b: {"text": text, "question": "¿Cuál?",  # noqa: E731
                               "options": [{"label": "Esta", "target": a}, {"label": "Esa", "target": b}]}
    return {"name": "La campanita", "summary": "Noelia deja una galleta.", "start": "p1", "nodes": {
        "p1": page("Nochebuena.", "p2"), "p2": fork("¿Qué le dejamos?", "p3a", "p3b"), "p3a": page("Zanahoria.", "p4"),
        "p3b": page("Manzana.", "p4"), "p4": page("A dormir.", "p5"), "p5": fork("¿Dónde miramos?", "e1", "e2"),
        "e1": {"text": "Huellas.", "ending": {"kind": "happy", "title": ""}},
        "e2": {"text": "La campanita.", "ending": {"kind": "best", "title": ""}},
        "p6": page("Suelta.", "p1")}}


def idea(**kw) -> Draft:
    return Draft(id="IdEa12345", title="Una galleta", idea="Noelia y Papá Noel.", category="2-3", **kw)


def test_a_proposal_must_be_a_whole_tree_inside_its_category():
    from storytool.drafts import as_draft
    tree = as_draft(principiante(), idea())
    assert problems(tree) == ["p6 isn't reached from the first page."]
    del tree.nodes["p6"]
    assert problems(tree) == [] and paths(tree) == (4, 6, 6) and forks(tree) == (2, 2)
    tree.nodes["p3a"]["next"] = ""
    tree.nodes["e2"]["ending"]["kind"] = "sad"
    assert problems(tree) == ["p3a doesn't go on yet.", "e2: an ending is happy, cozy, silly, best."]
    big = as_draft(principiante(), Draft(id="x", category="6-8"))
    del big.nodes["p6"]
    assert "pages on a path: 6, the category's budget is 8–14." in problems(big)


def test_proposals_are_checked_then_put_on_the_idea(tmp_path, capsys):
    good = principiante()
    del good["nodes"]["p6"]
    bad = {"name": "", "summary": "", "start": "p1", "nodes": {"p1": {"text": "Sola."}}}
    store = FakeStore([idea()])
    file = tmp_path / "proposals.json"
    file.write_text(json.dumps({"proposals": [good, bad]}))
    assert drafts.run("propose", "galleta", store=store, file=file) == 1
    out = capsys.readouterr().out
    assert "proposal B: it has no name." in out and "proposal B: p1 doesn't go on yet." in out
    assert store.proposed == []
    file.write_text(json.dumps({"proposals": [good]}))
    assert drafts.run("propose", "galleta", store=store, file=file) == 0
    assert store.proposed == [("IdEa12345", [good])]
    assert propose(idea(), [good] * 5)[0] == "propose 1 to 4 trees, not 5."


def test_an_idea_shows_where_it_is_and_its_proposals():
    good = principiante()
    del good["nodes"]["p6"]
    assert where(idea(), {}) == "an idea: Claude proposes trees for it"
    proposed = idea(proposals=[good, good])
    assert where(proposed, {}) == "2 proposed trees: the family picks one on the studio"
    out = markdown(proposed)
    assert "## Proposal A: La campanita\n\nNoelia deja una galleta.\n\n8 pages (2 choices, 2 endings)" in out
    assert "#### p2 · choice" in out and "## The tree" not in out
    picked = idea(proposals=[good], chosen=0, start="p1", nodes=json.loads(json.dumps(good["nodes"])))
    assert where(picked, {}).startswith("tree A picked")
    assert "## The tree (proposal A, as proposed)" in markdown(picked) and "#### p2" not in markdown(picked)
    picked.nodes["p1"]["text"] = "Es Nochebuena."
    assert "## The tree (proposal A, changed on the studio since)" in markdown(picked)
    assert where(picked, {"IdEa12345": "noelia-leaves-a-cookie-for-santa"}) == \
        "written: content/stories/noelia-leaves-a-cookie-for-santa/"
