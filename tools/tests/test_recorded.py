import json

from storytool import audio, publish, recorded
from storytool.check import check_folder
from test_package import content, deliver_clips  # noqa: F401 (content is a fixture)


def story(content):
    return content / "stories" / "tiny"


def change_text(content, lang, node, words):
    path = story(content) / "story" / f"{lang}.json"
    doc = json.loads(path.read_text())
    doc["nodes"][node]["text"] = words
    path.write_text(json.dumps(doc, ensure_ascii=False, indent=2) + "\n")


def test_each_clip_s_words_are_recorded_and_a_changed_text_makes_it_out_of_date(content):
    deliver_clips(content, "es", ["title", "p1", "f1-q", "f1-a"])
    assert recorded.unrecorded(story(content)) == {"es": ["title", "p1", "f1-q", "f1-a"]}
    recorded.sync(story(content))
    records = recorded.read(story(content) / "audio" / "es")
    assert records["p1"]["words"] == "Pip se despertó." and records["f1-a"]["words"] == "Puerta roja"
    assert recorded.out_of_date(story(content)) == {}
    change_text(content, "es", "p1", "Pip despertó.")
    assert recorded.out_of_date(story(content)) == {"es": ["p1"]}
    recorded.sync(story(content))  # the same take: it still says the old words
    assert recorded.out_of_date(story(content)) == {"es": ["p1"]}


def test_a_new_take_is_recorded_with_the_new_words(content):
    deliver_clips(content, "es", ["p1"])
    recorded.sync(story(content))
    change_text(content, "es", "p1", "Pip despertó.")
    (story(content) / "audio" / "es" / "p1.wav").write_bytes(b"a new take")
    recorded.sync(story(content))
    assert recorded.out_of_date(story(content)) == {}
    assert recorded.read(story(content) / "audio" / "es")["p1"]["words"] == "Pip despertó."


def test_a_clip_no_longer_delivered_is_forgotten(content):
    deliver_clips(content, "es", ["p1"])
    recorded.sync(story(content))
    (story(content) / "audio" / "es" / "p1.wav").unlink()
    recorded.sync(story(content))
    assert not (story(content) / "audio" / "es" / recorded.FILE).exists()


def test_story_check_warns_and_the_requests_ask_for_the_clip_again(content):
    deliver_clips(content, "es", ["p1"])
    recorded.sync(story(content))
    change_text(content, "es", "p1", "Pip despertó.")
    codes = {i.code for i in check_folder(story(content))}
    assert "audio-old-words" in codes
    s = audio.Story.__new__(audio.Story)
    s.folder = story(content)
    assert s.again("es", "p1") and not s.again("es", "f1")


def test_production_waits_for_the_clips_that_say_the_old_words(content):
    deliver_clips(content, "en", ["p1"])
    recorded.sync(story(content))
    assert publish.old_words(content / "stories", content / "catalog.json") == []
    change_text(content, "en", "p1", "Pip woke up early.")
    assert publish.old_words(content / "stories", content / "catalog.json") == ["tiny (en): p1"]
    change_text(content, "es", "p1", "Pip despertó.")  # es isn't approved for production in the fixture
    deliver_clips(content, "es", ["p1"])
    assert publish.old_words(content / "stories", content / "catalog.json") == ["tiny (en): p1"]


def test_scripts_are_the_words_of_each_clip():
    doc = {"title": "T", "nodes": {"f1": {"text": "x", "question": "q?", "options": [{"label": "A"}, {"label": "B"}]}}}
    assert [recorded.script(doc, c) for c in ("title", "f1", "f1-q", "f1-a", "f1-b", "f1-c", "e1-end")] == \
        ["T", "x", "q?", "A", "B", None, None]
