import json
import re
import shutil

from storytool import studio
from storytool.repo import ROOT, sha256
from test_package import FakeEncoder, content, deliver_clips, deliver_images  # noqa: F401 (content is a fixture)

BIBLE = {
    "title": {"en": "Tiny", "es": "Chiquito"},
    "pitch": "Pip picks a door.",
    "craft": {"value": "curiosity"},
    "cast": [
        {"id": "pip", "name": "Pip", "role": "hero", "age": "4", "personality": "Curious.", "refrain": "Let's look!",
         "look": "A small round mouse.", "sheet": True},
        {"id": "owl", "name": "Owl", "role": "friend", "look": "A grey owl.", "sheet": False},
    ],
    "props": [{"id": "key", "name": "The key", "look": "A gold key.", "sheet": True}],
    "extras": [{"id": "bees", "name": "The bees", "look": "Round bees."}],
}
SHEET = {"status": "draft", "pitch": "Pip elige una puerta.",
         "cast": {"pip": {"name": "Pip", "personality": "Curioso.", "refrain": "¡A ver!"}, "owl": {"name": "Búho"}}}


def stage(content):
    """The tiny story with a bible, a translation sheet, a delivered sheet, character notes and the placeholders."""
    story = content / "stories" / "tiny"
    (story / "bible.json").write_text(json.dumps(BIBLE))
    (story / "translations" / "es.json").write_text(json.dumps(SHEET))
    (story / "characters").mkdir()
    (story / "characters" / "pip.png").write_bytes(b"pip's sheet")
    notes = content / "characters"
    (notes / "pip").mkdir(parents=True)
    (notes / "pip" / "pip.md").write_text("# Pip\n\nA mouse.")
    (notes / "zora").mkdir()
    (notes / "zora" / "zora.md").write_text("# Zora\n\nTo come.")
    (content / "placeholders").mkdir()
    for name in studio.PLACEHOLDERS:
        (content / "placeholders" / f"{name}.svg").write_text(f"<svg>{name}</svg>")


def build(content, tmp_path):
    result = studio.Studio(content=content, out=tmp_path / "studio", cache=tmp_path / "cache",
                           encoder=FakeEncoder()).build()
    return result, json.loads(result.data.read_text())


def test_a_story_comes_with_its_text_cover_narration_and_details(content, tmp_path):
    stage(content)
    deliver_images(content, ["cover", "p1"])
    deliver_clips(content, "es", ["p1"])
    result, data = build(content, tmp_path)
    (story,) = data["stories"]
    assert story["shelf"] == {"access": "free", "approved": ["en"]}
    assert story["languages"] == ["en", "es"] and story["translations"] == {"es": "draft"}
    assert story["pitch"] == {"en": "Pip picks a door.", "es": "Pip elige una puerta."}
    assert set(story["text"]) == {"en", "es"} and story["text"]["es"]["nodes"]["p1"]["text"] == "Pip se despertó."
    assert set(story["audio"]["es"]) == {"p1"} and story["audio"]["en"] == {}
    assert story["stats"]["endings"] == 2 and story["stats"]["paths"] == 2
    assert story["assets"]["audio"]["es"][0] == 1 and story["assets"]["audio"]["en"][0] == 0
    assert "firstPage" not in story
    for path in [story["cover"], story["pictures"][1]["file"], story["audio"]["es"]["p1"],
                 *data["placeholders"].values()]:
        assert (result.root / path).is_file()
        assert re.search(r"-[0-9a-f]{10}\.(webp|m4a|svg)$", path)


def test_a_page_not_delivered_has_no_picture_and_shows_the_placeholder(content, tmp_path):
    stage(content)
    _, data = build(content, tmp_path)
    (story,) = data["stories"]
    assert story["cover"] is None and all(p["file"] is None for p in story["pictures"]) and story["audio"]["es"] == {}
    assert set(data["placeholders"]) == {"cover", "page", "card", "sheet"}


def test_every_picture_comes_in_reading_order_at_the_apps_sizes_with_what_was_asked(content, tmp_path):
    stage(content)
    story = content / "stories" / "tiny"
    (story / "shots.json").write_text(json.dumps({"images": [
        {"id": "p1", "scene": "Pip wakes up.", "mustShow": ["Pip yawning"], "avoid": ["the owl"]},
        {"id": "f1-a", "subject": "A red door.", "mustShow": ["the door"]},
    ]}))
    deliver_images(content, ["cover", "p1", "f1-a"])
    result, data = build(content, tmp_path)
    (doc,) = data["stories"]
    pictures = {p["id"]: p for p in doc["pictures"]}
    assert [p["id"] for p in doc["pictures"]] == ["cover", "p1", "f1", "f1-a", "f1-b", "p2", "e1", "e2"]
    assert [pictures[i]["kind"] for i in ("cover", "p1", "f1", "f1-a", "e1")] == ["cover", "page", "fork", "card", "ending"]
    assert "node" not in pictures["cover"] and pictures["f1-a"]["node"] == "f1" and pictures["e1"]["node"] == "e1"
    assert pictures["p1"]["asked"] == {"scene": "Pip wakes up.", "mustShow": ["Pip yawning"], "avoid": ["the owl"]}
    assert pictures["f1-a"]["asked"] == {"scene": "A red door.", "mustShow": ["the door"]} and "asked" not in pictures["p2"]
    # Each delivered at the size the app shows it (the cover, the same file as the story's); the rest to come.
    assert pictures["cover"]["file"] == doc["cover"]
    sizes = {i: (result.root / pictures[i]["file"]).read_bytes().split(b" ")[1] for i in ("cover", "p1", "f1-a")}
    assert sizes == {"cover": b"900x1200", "p1": b"1600x1200", "f1-a": b"768x768"}
    assert pictures["f1"]["file"] is None and pictures["f1-b"]["file"] is None
    assert "brief" not in pictures["p1"] and "remake" not in pictures["p1"]


def test_a_picture_comes_with_the_familys_brief_and_whether_it_is_made_again(content, tmp_path):
    stage(content)
    story = content / "stories" / "tiny"
    deliver_images(content, ["cover", "p1"])
    (story / "shots.json").write_text(json.dumps({"images": [
        {"id": "p1", "scene": "Pip wakes up.", "brief": "Pip bajo la cama.", "remakeOf": sha256(story / "images" / "p1.png")},
        {"id": "f1-a", "subject": "A red door.", "brief": "Una puerta roja."},
    ]}))
    _, data = build(content, tmp_path)
    (doc,) = data["stories"]
    pictures = {p["id"]: p for p in doc["pictures"]}
    assert (pictures["p1"]["brief"], pictures["p1"]["remake"]) == ("Pip bajo la cama.", True)
    assert pictures["p1"]["file"]  # the old picture still shows until the new one comes
    assert pictures["f1-a"]["brief"] == "Una puerta roja." and "remake" not in pictures["f1-a"]
    assert doc["assets"]["images"][0] == 1  # the cover; p1 is to make again


def test_the_references_are_the_style_anchor_and_the_sheets_another_story_lends_too(content, tmp_path):
    stage(content)
    tiny = content / "stories" / "tiny"
    (tiny / "style").mkdir()
    (tiny / "style" / "style.json").write_text(json.dumps({"name": "Paper", "anchor": {"id": "style-anchor",
                                                                                       "subject": "A meadow."}}))
    (tiny / "style" / "style-anchor.png").write_bytes(b"the anchor")
    other = content / "stories" / "second"
    other.mkdir()
    (other / "bible.json").write_text(json.dumps({"title": {"en": "Second"}, "styleFrom": "tiny", "cast": [
        {"id": "pip", "from": "tiny", "sheet": True}, {"id": "moth", "name": "Moth", "sheet": True}]}))
    shutil.copytree(tiny / "story", other / "story")
    _, data = build(content, tmp_path)
    tiny_doc, second = data["stories"]
    assert [(r["kind"], r["id"], r["story"]) for r in second["references"]] == [
        ("anchor", "style-anchor", "tiny"), ("sheet", "pip", "tiny"), ("sheet", "moth", "second")]
    anchor, pip, moth = second["references"]
    assert anchor["asked"] == {"scene": "A meadow."} and anchor["file"] == tiny_doc["references"][0]["file"]
    assert pip["key"] == "tiny/pip" and pip["file"] == next(c for c in data["characters"] if c["id"] == "pip")["sheet"]
    assert moth["file"] is None  # wanted, not delivered yet
    assert [r["id"] for r in tiny_doc["references"]] == ["style-anchor", "pip", "key"]  # the owl has no sheet


def test_characters_come_from_the_bible_in_every_language_with_their_sheets_and_notes(content, tmp_path):
    stage(content)
    _, data = build(content, tmp_path)
    by_key = {c["key"]: c for c in data["characters"]}
    pip = by_key["tiny/pip"]
    assert pip["kind"] == "character" and pip["stories"] == ["tiny"]
    assert pip["name"] == {"en": "Pip", "es": "Pip"} and pip["refrain"] == {"en": "Let's look!", "es": "¡A ver!"}
    assert pip["sheet"].startswith("media/tiny-pip-sheet-") and pip["notes"][0]["markdown"].startswith("# Pip")
    assert by_key["tiny/owl"]["name"] == {"en": "Owl", "es": "Búho"} and "sheet" not in by_key["tiny/owl"]
    assert by_key["tiny/key"]["kind"] == "prop" and by_key["tiny/key"]["sheetWanted"]
    assert by_key["tiny/bees"]["kind"] == "extra"
    assert by_key["characters/zora"]["notes"][0]["file"] == "zora.md"  # notes before any story has her
    assert [c["key"] for c in data["characters"] if c.get("recurring")] == ["tiny/pip", "characters/zora"]


def test_a_recurring_character_comes_from_its_intro_story(content, tmp_path):
    stage(content)
    intro = content / "stories" / "pip-intro"
    intro.mkdir()
    (intro / "bible.json").write_text(json.dumps({"title": {"en": "Meet Pip"}, "ageBand": "2-5",
                                                  "cast": [{"id": "pip", "name": "Pip", "look": "Pip, redrawn"}]}))
    _, data = build(content, tmp_path)
    recurring = [c for c in data["characters"] if c.get("recurring")]
    assert [c["key"] for c in recurring] == ["pip-intro/pip", "characters/zora"]
    assert recurring[0]["look"] == "Pip, redrawn" and recurring[0]["notes"][0]["markdown"].startswith("# Pip")


def test_a_character_taken_from_another_story_is_listed_once(content, tmp_path):
    stage(content)
    other = content / "stories" / "second"
    other.mkdir()
    (other / "bible.json").write_text(json.dumps({"title": {"en": "Second"}, "cast": [{"id": "pip", "from": "tiny"}]}))
    _, data = build(content, tmp_path)
    pips = [c for c in data["characters"] if c["id"] == "pip"]
    assert len(pips) == 1 and pips[0]["stories"] == ["tiny", "second"]
    assert [s["id"] for s in data["stories"]] == ["tiny", "second"]  # the shelf's first, then the others
    assert data["stories"][1]["shelf"] is None


def test_upload_sends_the_media_first_and_the_data_last(content, tmp_path, monkeypatch):
    stage(content)
    deliver_images(content, ["cover", "p1"])
    calls = []
    monkeypatch.setattr(studio, "_gcloud", lambda *args, dry_run: calls.append(args))
    result, _ = build(content, tmp_path)
    studio.upload(result)
    *media, data = calls
    assert data[-1] == f"gs://{studio.BUCKET}/studio/data.json" and "--cache-control=private, no-cache" in data
    assert all(args[-1] == f"gs://{studio.BUCKET}/studio/media/" and "--no-clobber" in args for args in media)


def test_upload_skips_the_media_the_host_has(content, tmp_path, monkeypatch):
    stage(content)
    deliver_images(content, ["cover", "p1"])
    result, _ = build(content, tmp_path)
    media = sorted(p.name for p in (result.root / "media").iterdir())
    base = f"gs://{studio.BUCKET}/studio/media/"

    def sent(have):
        calls = []
        monkeypatch.setattr(studio, "_gcloud", lambda *args, dry_run: calls.append(args))
        studio.upload(result, have=[base + name for name in have])
        *uploads, data = calls
        assert data[-1] == f"gs://{studio.BUCKET}/studio/data.json"
        return sorted(a.rsplit("/", 1)[-1] for args in uploads for a in args if a.startswith(str(result.root)))

    assert len(media) > 1
    assert sent([]) == media
    assert sent(media[1:]) == media[:1]
    assert sent(media) == []  # nothing new: only data.json


def test_only_what_the_build_no_longer_has_is_deleted(content, tmp_path):
    stage(content)
    result, data = build(content, tmp_path)
    base = f"gs://{studio.BUCKET}/studio/"
    kept = [base + "data.json", *(base + p for p in data["placeholders"].values())]
    old = [base + "media/tiny-cover-0123456789.webp"]
    elsewhere = [f"gs://{studio.BUCKET}/stories/draft/catalog.json"]
    assert studio.stale(kept + old + elsewhere, result) == old


def test_both_rules_files_let_in_the_same_readers():
    def readers(name):
        text = (ROOT / "backend" / name).read_text()
        return sorted(re.findall(r"'([0-9a-f]{64})'", text))

    assert readers("storage.rules") == readers("firestore.rules")
    assert len(readers("storage.rules")) == 2


def test_each_story_comes_with_its_stages_and_what_is_left_to_do(content, tmp_path):
    stage(content)
    (content / "style").mkdir()
    (content / "style" / "voice.json").write_text(json.dumps({"narrators": {"en": {}, "es": {}}}))
    (content / "stories" / "tiny" / "provenance.json").write_text(json.dumps({"draft": "AbCdEf123", "steps": []}))
    _, data = build(content, tmp_path)
    (story,) = data["stories"]
    assert data["languages"] == ["en", "es"]
    assert story["idea"] == "AbCdEf123"
    # Spanish is the first row, though the tiny story was written in English (its Spanish is a draft translation).
    assert list(story["tracks"]) == ["es", "en"] and story["tracks"]["es"]["first"]
    assert story["tracks"]["es"]["current"] == "story"
    assert {"lang": "en", "stage": "story", "who": "claude", "what": "edit"} in story["tasks"]
