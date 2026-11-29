import json
import re

from storytool import studio
from storytool.repo import ROOT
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


def test_a_story_comes_with_its_text_cover_first_page_and_details(content, tmp_path):
    stage(content)
    deliver_images(content, ["cover", "p1"])
    deliver_clips(content, "es", ["p1"])
    result, data = build(content, tmp_path)
    (story,) = data["stories"]
    assert story["shelf"] == {"access": "free", "product": None, "approved": ["en"]}
    assert story["languages"] == ["en", "es"] and story["translations"] == {"es": "draft"}
    assert story["pitch"] == {"en": "Pip picks a door.", "es": "Pip elige una puerta."}
    assert set(story["text"]) == {"en", "es"} and story["text"]["es"]["nodes"]["p1"]["text"] == "Pip se despertó."
    assert story["firstPage"]["node"] == "p1" and set(story["firstPage"]["audio"]) == {"es"}
    assert set(story["audio"]["es"]) == {"p1"} and story["audio"]["en"] == {}
    assert story["firstPage"]["audio"]["es"] == story["audio"]["es"]["p1"]
    assert story["stats"]["endings"] == 2 and story["stats"]["paths"] == 2
    assert story["assets"]["audio"]["es"][0] == 1 and story["assets"]["audio"]["en"][0] == 0
    for path in [story["cover"], story["firstPage"]["image"], story["firstPage"]["audio"]["es"],
                 *data["placeholders"].values()]:
        assert (result.root / path).is_file()
        assert re.search(r"-[0-9a-f]{10}\.(webp|m4a|svg)$", path)


def test_a_page_not_delivered_has_no_picture_and_shows_the_placeholder(content, tmp_path):
    stage(content)
    _, data = build(content, tmp_path)
    (story,) = data["stories"]
    assert story["cover"] is None and story["firstPage"]["image"] is None and story["firstPage"]["audio"] == {}
    assert set(data["placeholders"]) == {"cover", "page", "card", "sheet"}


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
