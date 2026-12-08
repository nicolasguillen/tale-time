"""The family's own descriptions of pictures, written on the studio (`story briefs`): listed with their page and shot,
recorded word for word in shots.json, a delivered picture asked for again, and nothing recorded without a shot."""
import json
import shutil

from storytool import briefs
from storytool.repo import ROOT, sha256, to_remake

TINY = ROOT / "schema" / "fixtures" / "tiny"


def document(brief_id: str, **fields) -> dict:
    """A brief as Firestore's REST API returns it."""
    kinds = {"created": "timestampValue"}
    return {"name": f"projects/p/databases/(default)/documents/briefs/{brief_id}", "updateTime": "2026-12-08T10:00:00Z",
            "fields": {k: {kinds.get(k, "stringValue"): v} for k, v in fields.items()}}


class FakeStore:
    def __init__(self, found, changed=()):
        self.found = found
        self.changed = set(changed)  # briefs changed on the website after they were read
        self.removed = []

    def briefs(self):
        return self.found

    def remove(self, brief):
        if brief.id in self.changed:
            return "left on the website: it changed there meanwhile"
        self.removed.append(brief.id)
        return None


def tiny(tmp_path, shots=True):
    stories = tmp_path / "stories"
    shutil.copytree(TINY, stories / "tiny")
    if shots:
        (stories / "tiny" / "shots.json").write_text(json.dumps({"story": "tiny", "images": [
            {"id": "cover", "scene": "Pip at the door."},
            {"id": "p1", "scene": "Pip wakes up.", "mustShow": ["Pip yawning"]},
            {"id": "f1-a", "subject": "A red door.", "background": "A calm wall."},
            {"id": "e1", "scene": "Pip hugs the owl.", "brief": "Pip y el búho bajo la luna."},
        ]}, indent=2, ensure_ascii=False) + "\n")
    return stories


def brief(image, text, story="tiny", **kw):
    return briefs.Brief(id=f"{story}~{image}", story=story, image=image, text=text, **kw)


def shots(stories):
    return {s["id"]: s for s in json.loads((stories / "tiny" / "shots.json").read_text())["images"]}


def test_a_firestore_document_is_read_as_a_brief_with_its_writers_name_only():
    found = briefs.from_document(document("tiny~p1", story="tiny", image="p1", node="p1", text="Pip under the bed.",
                                          lang="es", author="someone@example.com", authorName="Nico",
                                          created="2026-12-08T09:00:00Z"))
    assert found == briefs.Brief(id="tiny~p1", story="tiny", image="p1", text="Pip under the bed.", node="p1", lang="es",
                                 by="Nico", created="2026-12-08T09:00:00Z", updated="2026-12-08T10:00:00Z")


def test_the_pending_briefs_are_listed_in_reading_order_with_their_words_and_shot(tmp_path, capsys):
    stories = tiny(tmp_path)
    (stories / "tiny" / "images").mkdir()
    (stories / "tiny" / "images" / "p1.png").write_bytes(b"the first p1")
    found = [brief("f1-a", "Una puerta roja enorme.", by="Ana", created="2026-12-08T09:00:00Z", lang="es"),
             brief("p1", "Pip debajo de la cama."), brief("e1", "")]
    assert briefs.run("list", ["tiny"], store=FakeStore(found), stories=stories) == (0, False)
    out = capsys.readouterr().out.splitlines()
    assert out[0] == "## tiny: 3 briefs"
    heads = [line for line in out if line.startswith("### ")]
    assert heads == ["### p1 `tiny~p1`", "### f1-a (Ana, 2026-12-08, es) `tiny~f1-a`", "### e1 `tiny~e1`"]
    assert "- **Brief:** Pip debajo de la cama." in out and "- Shot now: Pip wakes up." in out
    assert "- Delivered: recording the brief asks for the picture again (🔁)." in out
    assert any(line.startswith("- Card A of f1, for") for line in out)
    assert "- **Brief:** (empty: take the shot's brief away)" in out and "- Its brief now: Pip y el búho bajo la luna." in out


def test_apply_records_each_brief_word_for_word_and_asks_again_for_a_delivered_picture(tmp_path, capsys):
    stories = tiny(tmp_path)
    images = stories / "tiny" / "images"
    images.mkdir()
    (images / "p1.png").write_bytes(b"the first p1")
    store = FakeStore([brief("p1", "  Pip debajo de la cama, buscando su calcetín.  "), brief("f1-a", "Una puerta roja."),
                       brief("e1", "")])
    assert briefs.run("apply", ["tiny"], store=store, stories=stories) == (0, True)
    found = shots(stories)
    assert found["p1"]["brief"] == "Pip debajo de la cama, buscando su calcetín."
    assert found["p1"]["remakeOf"] == sha256(images / "p1.png")
    assert found["f1-a"]["brief"] == "Una puerta roja." and "remakeOf" not in found["f1-a"]  # not made yet
    assert "brief" not in found["e1"]  # an empty brief takes it away
    assert found["p1"]["scene"] == "Pip wakes up."  # the shot itself is Claude's to rewrite, before apply
    assert store.removed == ["tiny~p1", "tiny~f1-a", "tiny~e1"]
    out = capsys.readouterr().out
    assert "Recorded: tiny · p1 (the delivered picture is asked for again (🔁))" in out
    assert "Took away: tiny · e1" in out
    # The picture is asked for again until a new one is delivered.
    assert to_remake(images, "p1", found["p1"])
    (images / "p1.png").write_bytes(b"the new p1")
    assert not to_remake(images, "p1", found["p1"])


def test_a_brief_waits_for_its_shot_and_one_changed_meanwhile_stays_on_the_website(tmp_path, capsys):
    stories = tiny(tmp_path, shots=False)
    store = FakeStore([brief("p1", "Pip debajo de la cama.")])
    assert briefs.run("apply", [], store=store, stories=stories) == (0, False)
    assert store.removed == [] and "Left pending: tiny · p1 (no shots.json yet" in capsys.readouterr().out
    stories = tiny(tmp_path / "again")
    store = FakeStore([brief("p2", "Pip en el jardín."), brief("p1", "Pip en la cama.")], changed=["tiny~p1"])
    assert briefs.run("apply", ["tiny~p1", "tiny~p2"], store=store, stories=stories) == (0, True)
    out = capsys.readouterr().out
    assert "Left pending: tiny · p2 (shots.json has no shot `p2`)" in out
    assert "tiny~p1: left on the website" in out and store.removed == []
    assert shots(stories)["p1"]["brief"] == "Pip en la cama."  # recorded; the newer one waits for the next apply


def test_dry_run_and_already_recorded_change_nothing(tmp_path, capsys):
    stories = tiny(tmp_path)
    before = (stories / "tiny" / "shots.json").read_text()
    store = FakeStore([brief("p1", "Pip en la cama."), brief("e1", "Pip y el búho bajo la luna.")])
    assert briefs.run("apply", [], dry_run=True, store=store, stories=stories) == (0, False)
    assert (stories / "tiny" / "shots.json").read_text() == before and store.removed == []
    assert "Would record: tiny · p1" in capsys.readouterr().out
    store = FakeStore([brief("e1", "Pip y el búho bajo la luna.")])
    assert briefs.run("apply", [], store=store, stories=stories) == (0, False)
    assert "Already recorded: tiny · e1" in capsys.readouterr().out and store.removed == ["tiny~e1"]


def test_an_unknown_story_or_brief_is_refused(tmp_path):
    stories = tiny(tmp_path)
    try:
        briefs.run("apply", ["nope"], store=FakeStore([brief("p1", "x")]), stories=stories)
    except SystemExit as e:
        assert "nope" in str(e)
    else:
        raise AssertionError("an unknown id was accepted")


def test_shots_keep_the_layout_they_were_written_in(tmp_path):
    compact = ('{\n  "story": "tiny",\n  "firstBatch": ["cover", "p1"],\n  "images": [\n    {\n      "id": "p1",\n'
               '      "cast": [\n        { "id": "pip", "state": "yawning" }\n      ],\n      "avoid": ["the owl"]\n    }\n  ]\n}\n')
    path = tmp_path / "shots.json"
    path.write_text(compact)
    doc = json.loads(compact)
    briefs.write_shots(path, doc)
    assert path.read_text() == compact
    doc["images"][0]["brief"] = "Pip bosteza."
    briefs.write_shots(path, doc)
    assert path.read_text() == compact.replace('["the owl"]\n', '["the owl"],\n      "brief": "Pip bosteza."\n')
    indented = json.dumps(doc, ensure_ascii=False, indent=2) + "\n"
    path.write_text(indented)
    briefs.write_shots(path, doc)
    assert path.read_text() == indented
