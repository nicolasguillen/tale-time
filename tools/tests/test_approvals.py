import json

from storytool import approvals
from storytool.approvals import Approval, apply, from_document
from storytool.stages import approved_text
from test_package import content  # noqa: F401 (content is a fixture)

DAY = "2026-12-05"


def approval(what="text", lang="en", aid="a1", created="2026-12-05T10:00:00Z", access="", story="tiny"):
    return Approval(id=aid, story=story, what=what, lang=lang, access=access, by="Sandra", created=created)


def folder(content):
    return content / "stories" / "tiny"


def steps(content):
    path = folder(content) / "provenance.json"
    return json.loads(path.read_text())["steps"] if path.is_file() else []


def test_the_first_language_s_text_is_approved_in_the_provenance(content):
    (outcome,) = apply([approval()], content=content, day=DAY)
    assert outcome.status == "recorded"
    assert steps(content) == [{"step": "approval", "what": "text", "lang": "en", "by": "Sandra", "via": "studio",
                               "date": DAY, "notes": "Every path read and the text approved in en by Sandra, on the "
                                                     "studio."}]
    assert approved_text(folder(content), "en", "en")
    (again,) = apply([approval()], content=content, day=DAY)
    assert again.status == "already" and len(steps(content)) == 1


def test_a_translation_s_text_is_approved_in_its_sheet(content):
    (outcome,) = apply([approval(lang="es")], content=content, day=DAY)
    assert outcome.status == "recorded"
    sheet = folder(content) / "translations" / "es.json"
    assert json.loads(sheet.read_text())["status"] == "approved"
    assert sheet.read_text().endswith("\n") and steps(content)[0]["lang"] == "es"


def test_publishing_needs_the_text_approved_first(content):
    (outcome,) = apply([approval("publish", lang="es")], content=content, day=DAY)
    assert outcome.status == "conflict" and "isn't approved" in outcome.why


def test_a_story_off_the_shelf_goes_on_it_free_or_subscription_with_the_language_approved(content):
    (content / "catalog.json").write_text(json.dumps({"stories": []}))
    outcomes = apply([approval("publish", aid="p", created="2026-12-05T10:00:00Z"),
                      approval("text", aid="t", created="2026-12-05T10:00:00Z")], content=content, day=DAY)
    assert [(o.approval.id, o.status) for o in outcomes] == [("t", "recorded"), ("p", "conflict")]  # no shelf choice
    (outcome,) = apply([approval("publish", access="subscription")], content=content, day=DAY)
    assert outcome.status == "recorded"
    assert (content / "catalog.json").read_text() == (
        '{\n  "stories": [\n    { "id": "tiny", "access": "subscription", "approved": ["en"] }\n  ]\n}\n')


def test_a_story_on_the_shelf_gets_the_language_approved_once(content):
    apply([approval("text", lang="es")], content=content, day=DAY)
    (outcome,) = apply([approval("publish", lang="es")], content=content, day=DAY)
    assert outcome.status == "recorded"
    assert json.loads((content / "catalog.json").read_text())["stories"][0]["approved"] == ["en", "es"]
    (again,) = apply([approval("publish", lang="es")], content=content, day=DAY)
    assert again.status == "already"


def test_unknown_stories_and_languages_are_left_pending(content):
    outcomes = apply([approval(story="nope"), approval(lang="de"), approval(what="shelf")], content=content, day=DAY)
    assert [o.status for o in outcomes] == ["conflict"] * 3


def test_firestore_documents_are_read_as_approvals():
    doc = {"name": "projects/p/databases/(default)/documents/approvals/xyz", "fields": {
        "story": {"stringValue": "tiny"}, "what": {"stringValue": "publish"}, "lang": {"stringValue": "es"},
        "access": {"stringValue": "free"}, "author": {"stringValue": "someone@example.com"},
        "authorName": {"stringValue": "Sandra"}, "created": {"timestampValue": "2026-12-05T10:00:00Z"},
        "status": {"stringValue": "pending"}}}
    a = from_document(doc)
    assert (a.id, a.story, a.what, a.lang, a.access, a.by) == ("xyz", "tiny", "publish", "es", "free", "Sandra")


class FakeStore:
    def __init__(self, pending):
        self.found = pending
        self.marked = []

    def pending(self):
        return self.found

    def mark(self, approval_id, status):
        self.marked.append((approval_id, status))


def test_the_command_records_and_marks_them(content, capsys):
    store = FakeStore([approval()])
    assert approvals.run("apply", [], store=store, content=content) == 0
    assert store.marked == [("a1", "recorded")]
    out = capsys.readouterr().out
    assert "Recorded: a1  tiny · en · the text · Sandra · 2026-12-05" in out and "git diff content" in out
    assert "@" not in (folder(content) / "provenance.json").read_text()


def test_a_dry_run_changes_nothing(content):
    store = FakeStore([approval()])
    approvals.run("apply", [], dry_run=True, store=store, content=content)
    assert store.marked == [] and steps(content) == []


def test_rejecting_needs_ids_and_marks_them(content, capsys):
    store = FakeStore([approval()])
    approvals.run("reject", ["a1"], store=store, content=content)
    assert store.marked == [("a1", "rejected")] and steps(content) == []
