import json

import pytest

from storytool import corrections
from storytool.corrections import Correction, apply, from_document, word_diff
from test_package import content, deliver_clips  # noqa: F401 (content is a fixture)


def fix(node="p1", lang="es", created="2026-11-29T10:00:00Z", cid="c1", **changes):
    return Correction(id=cid, story="tiny", lang=lang, node=node, changes=changes, author="mom@example.com",
                      created=created)


def text(content, lang="es"):
    return json.loads((content / "stories" / "tiny" / "story" / f"{lang}.json").read_text())


def test_a_correction_changes_its_words_and_nothing_else(content):
    before = text(content)
    (outcome,) = apply([fix(text={"before": "Pip se despertó.", "after": "Pip se despertó temprano."})],
                       stories=content / "stories")
    assert outcome.status == "approved"
    after = text(content)
    assert after["nodes"]["p1"]["text"] == "Pip se despertó temprano."
    after["nodes"]["p1"]["text"] = before["nodes"]["p1"]["text"]
    assert after == before
    raw = (content / "stories" / "tiny" / "story" / "es.json").read_text()
    assert raw == json.dumps(json.loads(raw), ensure_ascii=False, indent=2) + "\n"


def test_questions_choices_and_ending_titles_can_be_corrected(content):
    outcomes = apply([
        fix(node="f1", cid="a", question={"before": "¿La puerta roja o la puerta azul?", "after": "¿Roja o azul?"},
            optionA={"before": "Puerta roja", "after": "La roja"}),
        fix(node="e1", cid="b", endingTitle={"before": "Pastel", "after": "¡Pastel!"}),
    ], stories=content / "stories")
    assert [o.status for o in outcomes] == ["approved", "approved"]
    nodes = text(content)["nodes"]
    assert nodes["f1"]["question"] == "¿Roja o azul?" and nodes["f1"]["options"][0]["label"] == "La roja"
    assert nodes["e1"]["ending"]["title"] == "¡Pastel!"


def test_a_page_that_changed_since_is_left_alone(content):
    (outcome,) = apply([fix(text={"before": "Something else.", "after": "New."})], stories=content / "stories")
    assert outcome.status == "conflict" and "changed since" in outcome.why
    assert text(content)["nodes"]["p1"]["text"] == "Pip se despertó."


def test_a_correction_already_in_the_text_is_recognized(content):
    change = {"before": "Pip se despertó.", "after": "Pip despertó."}
    apply([fix(text=change)], stories=content / "stories")
    (again,) = apply([fix(text=change)], stories=content / "stories")
    assert again.status == "already"


def test_corrections_to_one_page_apply_in_the_order_they_were_made(content):
    first = fix(cid="1", created="2026-11-29T10:00:00Z", text={"before": "Pip se despertó.", "after": "Pip despertó."})
    second = fix(cid="2", created="2026-11-29T11:00:00Z", text={"before": "Pip despertó.", "after": "Pip abrió los ojos."})
    outcomes = apply([second, first], stories=content / "stories")
    assert [(o.correction.id, o.status) for o in outcomes] == [("1", "approved"), ("2", "approved")]
    assert text(content)["nodes"]["p1"]["text"] == "Pip abrió los ojos."


def test_unknown_pages_languages_and_fields_are_conflicts(content):
    outcomes = apply([fix(node="nope", text={"before": "a", "after": "b"}),
                      fix(lang="de", text={"before": "a", "after": "b"}),
                      fix(image={"before": "p1", "after": "p2"})], stories=content / "stories")
    assert [o.status for o in outcomes] == ["conflict"] * 3


def test_it_warns_when_the_story_s_first_language_changes(content):
    (en,) = apply([fix(lang="en", text={"before": "Pip woke up.", "after": "Pip woke up early."})],
                  stories=content / "stories")
    assert any("first language" in w and "es" in w for w in en.warnings)
    (es,) = apply([fix(text={"before": "Pip se despertó.", "after": "Pip despertó."})], stories=content / "stories")
    assert es.warnings == []


def test_a_dry_run_writes_nothing(content):
    (outcome,) = apply([fix(text={"before": "Pip se despertó.", "after": "Pip despertó."})],
                       stories=content / "stories", write=False)
    assert outcome.status == "approved" and text(content)["nodes"]["p1"]["text"] == "Pip se despertó."


def test_firestore_documents_are_read_as_corrections():
    doc = {"name": "projects/p/databases/(default)/documents/corrections/abc123", "fields": {
        "story": {"stringValue": "tiny"}, "lang": {"stringValue": "es"}, "node": {"stringValue": "p1"},
        "author": {"stringValue": "mom@example.com"}, "created": {"timestampValue": "2026-11-29T10:00:00Z"},
        "changes": {"mapValue": {"fields": {"text": {"mapValue": {"fields": {
            "before": {"stringValue": "a"}, "after": {"stringValue": "b"}}}}}}}}}
    c = from_document(doc)
    assert (c.id, c.story, c.lang, c.node, c.changes) == ("abc123", "tiny", "es", "p1",
                                                          {"text": {"before": "a", "after": "b"}})


def test_word_diff_marks_what_was_removed_and_added():
    assert word_diff("Pip woke up.", "Pip woke up early.") == "Pip woke [-up.-] {+up early.+}"
    assert word_diff("a b c", "a c") == "a [-b-] c"
    long = " ".join(f"w{i}" for i in range(40))
    assert word_diff(long, long.replace("w20", "x"), context=2) == "… w18 w19 [-w20-] {+x+} w21 w22 …"


class FakeStore:
    def __init__(self, pending):
        self._pending = pending
        self.marked = []

    def pending(self):
        return list(self._pending)

    def mark(self, cid, status):
        self.marked.append((cid, status))


def test_approving_marks_what_went_in_and_leaves_conflicts_pending(content, capsys):
    store = FakeStore([fix(cid="good", text={"before": "Pip se despertó.", "after": "Pip despertó."}),
                       fix(cid="stale", node="p2", text={"before": "Old words.", "after": "New words."})])
    assert corrections.run("approve", [], store=store, stories=content / "stories") == 1
    assert store.marked == [("good", "approved")]
    assert "Left pending: stale" in capsys.readouterr().out


def test_approving_lists_the_clips_that_now_say_the_old_words_with_their_credits(content, capsys):
    deliver_clips(content, "es", ["p1", "f1", "f1-q"])  # delivered before the corrections, not recorded yet
    store = FakeStore([fix(cid="a", text={"before": "Pip se despertó.", "after": "Pip despertó."}),
                       fix(cid="b", node="f1", question={"before": "¿La puerta roja o la puerta azul?",
                                                        "after": "¿Roja o azul?"})])
    corrections.run("approve", [], store=store, stories=content / "stories")
    out = capsys.readouterr().out
    credits = (len("[warmly] ") + len("Pip despertó.")) + (len("[warmly] [curious] ") + len("¿Roja o azul?"))
    assert f"To record again: 2 clips, about {credits:,} credits" in out
    assert "tiny · es: p1, f1-q" in out  # f1's text didn't change, so its clip still says the right words


def test_rejecting_needs_ids_and_marks_them(content):
    store = FakeStore([fix(cid="x", text={"before": "a", "after": "b"})])
    with pytest.raises(SystemExit):
        corrections.run("reject", [], store=store, stories=content / "stories")
    corrections.run("reject", ["x"], store=store, stories=content / "stories")
    assert store.marked == [("x", "rejected")]
