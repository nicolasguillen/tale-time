import json

from storytool import stages
from storytool.approvals import record_step
from test_package import EN, approve, content, deliver_clips, deliver_images  # noqa: F401 (content is a fixture)

from storytool.check import audio_clips, image_ids
from storytool.repo import sha256


def setup(content, narrators=("en", "es")):
    """The tiny story (written in English, a draft Spanish translation, on the shelf approved in English) with its
    editor pass done, and the app's narrators. Most tests take English as its first row, to follow one language
    through every stage."""
    (content / "style").mkdir(exist_ok=True)
    (content / "style" / "voice.json").write_text(json.dumps({"narrators": {lang: {} for lang in narrators}}))
    (content / "stories" / "tiny" / "review.md").write_text("# Review")
    return content / "stories" / "tiny"


def of(content, first="en"):
    (found,) = stages.every(content=content, first=first)
    return found


def todo(found):
    return [(t.lang, t.who, t.what, t.count) for t in found.tasks]


def approve_text(folder, lang="en"):
    record_step(folder, {"step": stages.APPROVAL, "what": "text", "lang": lang, "via": "studio", "date": "2026-12-05"})


def go_live(content, languages):
    (content / "production.json").write_text(json.dumps({"stories": {"tiny": {"languages": languages}}}))


def test_a_story_waits_for_its_editor_pass_then_for_the_family_to_read_it(content):
    folder = setup(content)
    (folder / "review.md").unlink()
    found = of(content)
    (first, translation) = found.tracks
    assert (first.lang, first.first, first.current) == ("en", True, "story")
    assert first.steps["story"].note == "editing" and todo(found)[0] == ("en", "claude", "edit", None)
    (folder / "review.md").write_text("# Review")
    found = of(content)
    assert found.tracks[0].steps["story"].note == "read"
    assert ("en", "you", "read", None) in todo(found)
    assert not [t for t in found.tasks if t.stage in ("images", "audio")]  # nothing else before the read-through


def test_once_the_text_is_approved_the_pictures_and_the_narration_are_asked_for(content):
    folder = setup(content)
    approve_text(folder)
    found = of(content)
    assert found.tracks[0].steps["story"].state == "done"
    assert found.tracks[0].current == "images"
    assert ("en", "claude", "shots", None) in todo(found)
    clips = len(audio_clips(EN))
    assert ("en", "claude", "record", clips) in todo(found)
    (folder / "shots.json").write_text(json.dumps({"images": []}))
    deliver_images(content, ["cover", "p1"])
    found = of(content)
    images = found.tracks[0].steps["images"]
    total = len(set(image_ids(EN)))
    assert (images.state, images.done, images.total, images.note) == ("doing", 2, total, "requested")
    assert ("en", "codex", "images", total - 2) in todo(found)
    # A picture the family described after it was made is to make again, until a new one is delivered.
    p1 = folder / "images" / "p1.png"
    (folder / "shots.json").write_text(json.dumps({"images": [{"id": "p1", "scene": "x", "remakeOf": sha256(p1)}]}))
    assert of(content).tracks[0].steps["images"].done == 1
    p1.write_bytes(b"the new p1")
    assert of(content).tracks[0].steps["images"].done == 2


def test_a_finished_story_approved_for_production_is_published_then_done(content):
    folder = setup(content)
    approve_text(folder)
    (folder / "shots.json").write_text(json.dumps({"images": []}))
    deliver_images(content)
    deliver_clips(content, "en")
    found = of(content)
    assert found.tracks[0].current == "publish"
    assert ("en", "claude", "publish", None) in todo(found)
    approve(content, [])  # on the shelf, not approved for production: the family approves it on the studio
    assert ("en", "you", "approve-publish", None) in todo(of(content))
    approve(content, ["en"])
    go_live(content, {"en": {"narration": True}})
    first = of(content).tracks[0]
    assert first.current == "done" and first.steps["publish"].state == "done"


def test_live_without_its_narration_it_is_published_again_once_the_narration_is_done(content):
    folder = setup(content)
    approve_text(folder)
    (folder / "shots.json").write_text(json.dumps({"images": []}))
    deliver_images(content)
    go_live(content, {"en": {"narration": False}})
    first = of(content).tracks[0]
    assert first.current == "audio" and first.steps["publish"].note == "live"
    deliver_clips(content, "en")
    found = of(content)
    assert found.tracks[0].steps["publish"].note == "republish"
    assert ("en", "claude", "republish", None) in todo(found)


def test_a_translation_goes_through_story_audio_and_publish(content):
    folder = setup(content)
    approve_text(folder)
    found = of(content)
    es = found.tracks[1]
    assert (es.lang, es.first, list(es.steps)) == ("es", False, ["story", "audio", "publish"])
    assert es.current == "story" and ("es", "you", "read", None) in todo(found)
    sheet = folder / "translations" / "es.json"
    sheet.write_text(json.dumps({"status": "approved"}))
    found = of(content)
    assert found.tracks[1].current == "audio"
    assert ("es", "claude", "record", len(audio_clips(EN))) in todo(found)


def test_other_languages_are_asked_for_only_once_the_first_is_live(content):
    folder = setup(content, narrators=("en", "es", "de"))
    go_live(content, {"en": {"narration": False}})
    assert [t.lang for t in of(content).tracks] == ["en", "es"]  # German: not before English's text is approved…
    approve_text(folder)
    (content / "production.json").unlink()
    assert [t.lang for t in of(content).tracks] == ["en", "es"]  # …and published
    go_live(content, {"en": {"narration": False}})
    found = of(content)
    assert [t.lang for t in found.tracks] == ["en", "es", "de"]
    assert found.tracks[2].steps["story"].note == "translate" and ("de", "claude", "translate", None) in todo(found)


def test_spanish_is_the_first_row_even_for_a_story_written_in_english(content):
    folder = setup(content)
    approve_text(folder)  # the English text, approved in the provenance: it was written in English
    found = of(content, first="es")
    (es, en) = found.tracks
    assert (es.lang, es.first, list(es.steps)) == ("es", True, list(stages.STAGES))
    assert (en.lang, en.first, list(en.steps)) == ("en", False, ["story", "audio", "publish"])
    assert en.steps["story"].state == "done"
    assert es.current == "story" and ("es", "you", "read", None) in todo(found)  # its translation sheet is a draft
    (folder / "translations" / "es.json").write_text(json.dumps({"status": "approved"}))
    found = of(content, first="es")
    assert found.tracks[0].current == "images" and ("es", "claude", "shots", None) in todo(found)


def test_the_idea_it_came_from_and_the_json_for_the_website(content):
    folder = setup(content)
    (folder / "provenance.json").write_text(json.dumps({"draft": "AbCdEf123", "steps": []}))
    found = of(content)
    assert found.idea == "AbCdEf123"
    doc = found.as_json()
    assert doc["tracks"]["en"]["current"] == "story" and doc["tracks"]["en"]["steps"]["idea"] == {"state": "done"}
    assert {"lang": "en", "stage": "story", "who": "you", "what": "read"} in doc["tasks"]
    assert all("story" not in task for task in doc["tasks"])


def test_status_lines(content):
    setup(content)
    lines = stages.describe(of(content))
    assert lines[0].startswith("  en (first): at 2 story · ✓ idea · ◐ story (read) · · images")
    assert "  to do (en): you: read every path and approve the text on the studio" in lines
