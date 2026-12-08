"""The image requests: locked descriptions word for word, the right images attached, edits and layers, one requests
file per story with its own style and characters, and sharing only when a bible declares it."""
import json
import shutil

from storytool.assets import Story, outputs, render, render_story
from storytool.check import check_folder
from storytool.repo import ARCHIVE, REQUESTED_ASSETS, STORIES, find_image, load_json, sha256

# The archived fox story is the richest shot list (layers, edits, places), so it stays the fixture here.
FOX = Story("fox-and-the-lantern", stories=ARCHIVE)
STYLE_DOC = FOX.style.doc
ANCHOR = f"content/archive/fox-and-the-lantern/style/{STYLE_DOC['anchor']['id']}.png"


def text(image_id):
    return "\n".join(FOX.prompt(image_id))


def attached(image_id):
    return [r.path.rsplit("/", 1)[-1] for r in FOX.refs(image_id)]


def test_every_prompt_pastes_the_style_block_and_each_look_word_for_word():
    for image_id in FOX.ordered_images():
        prompt = text(image_id)
        assert f"Style: {STYLE_DOC['prompt']}" in prompt
        for cast_id in FOX.cast_ids(FOX.shot[image_id]):
            assert f"{FOX.name(cast_id)}: {FOX.who[cast_id]['look']}" in prompt, (image_id, cast_id)
        place = FOX.shot[image_id].get("place")
        if place:
            assert f"Place: {FOX.places[place]}" in prompt


def test_each_attached_image_gets_its_role_in_order():
    prompt = text("p05b-bramble")
    refs = FOX.refs("p05b-bramble")
    assert refs[0].path == ANCHOR
    for n, ref in enumerate(refs, 1):
        assert f"Image {n} is {ref.role}." in prompt
    # Bramble has no sheet: described in words only.
    assert attached("p05b-bramble") == ["style-anchor.png", "mia.png", "tuck.png", "lantern.png", "glim.png",
                                        "p04b-garden.png"]


def test_the_first_picture_of_a_place_is_the_location_reference_for_the_rest():
    assert FOX.place_ref("p06-brook") is None
    assert FOX.place_ref("p07a-stones") == "p06-brook"
    assert FOX.place_ref("cover") == "p01-meadow"  # the cover is made last
    assert FOX.ordered_images()[-1] == "cover"
    assert "p06-brook.png" not in attached("p06-brook-a")  # cards keep a plain background


def test_an_edit_attaches_the_picture_to_edit_first_instead_of_the_style_anchor():
    assert attached("p08b-goose")[0] == "p07b-bridge.png"
    assert ANCHOR not in [r.path for r in FOX.refs("p08b-goose")]
    assert FOX.crowded("p08b-goose") == 0


def test_crowded_scenes_are_built_in_layers_with_held_props_alongside():
    assert FOX.crowded("p03-tuck") == 0  # Mia, Tuck and Glim
    assert FOX.crowded("p07b-bridge") == 4
    steps = FOX.layers("p07b-bridge")
    assert [title for title, _, _ in steps] == ["The place", "Add Gertie", "Add Tuck", "Add Mia and the lantern",
                                                "Add Glim"]
    place, base, lines = steps[0]
    assert [r.kind for r in base] == ["style", "place"]
    assert any(line.startswith("Paint only the place and its light for now, with no characters") for line in lines)
    _, sheets, lines = steps[3]
    assert [r.path.rsplit("/", 1)[-1] for r in sheets] == ["mia.png", "lantern.png"]
    assert lines[-1] == "Keep everything else exactly the same."


def test_extras_stay_in_the_background_layer():
    _, _, lines = FOX.layers("e2-sky-parade")[0]
    assert any("Paint only the place, its light and the frogs and the fireflies for now" in line for line in lines)


def test_the_index_links_each_story_and_holds_no_story_style_or_character():
    doc = render()
    noelia = Story("noelia-and-the-baby-squirrel")
    assert "[Noelia and the Baby Squirrel](content/stories/noelia-and-the-baby-squirrel/REQUESTED_ASSETS.md)" in doc
    assert "fox-and-the-lantern" not in doc  # archived: nothing is requested for it
    assert "style-anchor" not in doc  # each story's anchor is in its own file
    assert noelia.style.doc["prompt"] not in doc
    assert "Abuelo: " not in doc


def test_each_story_has_its_own_style_anchor_and_sheets_in_its_folder():
    doc = render_story(FOX)
    assert "`content/archive/fox-and-the-lantern/style/style-anchor." in doc  # requested or delivered
    assert "`content/archive/fox-and-the-lantern/characters/mia." in doc
    assert STYLE_DOC["prompt"] in doc
    noelia = render_story(Story("noelia-and-the-baby-squirrel"))
    assert STYLE_DOC["prompt"] not in noelia  # a different book, a different style
    assert "content/stories/noelia-and-the-baby-squirrel/style/style-anchor." in noelia  # requested or delivered
    assert "fox-and-the-lantern" not in noelia


def _copy(tmp_path, source, as_id):
    folder = tmp_path / as_id
    shutil.copytree(source, folder, ignore=shutil.ignore_patterns("images", "audio", "*.md"))
    return folder


def test_a_story_shares_a_style_or_a_character_only_when_its_bible_declares_it(tmp_path):
    _copy(tmp_path, FOX.folder, "fox")
    pup = _copy(tmp_path, FOX.folder, "pup")
    shutil.rmtree(pup / "style")
    bible = load_json(pup / "bible.json")
    bible["styleFrom"] = "fox"
    mia = next(c for c in bible["cast"] if c["id"] == "mia")
    mia["from"] = "fox"
    (pup / "bible.json").write_text(json.dumps(bible))
    story = Story("pup", stories=tmp_path)
    assert story.refs("p01-meadow")[0].path.endswith("fox/style/style-anchor.png")
    assert [c["id"] for c in story.shared_sheets()] == ["mia"]
    assert "mia" not in [c["id"] for c in story.sheets()]  # made in its home story, not requested again
    assert any(r.path.endswith("fox/characters/mia.png") for r in story.refs("p01-meadow"))
    assert not [str(i) for i in check_folder(pup) if i.level == "error"]
    # A shared character must keep its look word for word.
    mia["look"] = "A different girl with short red hair, a green dress and blue rain boots."
    (pup / "bible.json").write_text(json.dumps(bible))
    assert "shared-look" in [i.code for i in check_folder(pup)]


def test_a_story_without_its_own_style_or_a_declared_one_fails_once_it_has_shots(tmp_path):
    folder = _copy(tmp_path, FOX.folder, "fox")
    shutil.rmtree(folder / "style")
    issues = check_folder(folder)
    assert [i.level for i in issues if i.code == "style-missing"] == ["error"]


def test_each_story_has_its_own_file_with_a_prompt_per_image():
    files = outputs()
    assert REQUESTED_ASSETS in files
    assert STORIES / "noelia-and-the-baby-squirrel" / "REQUESTED_ASSETS.md" in files
    assert FOX.folder / "REQUESTED_ASSETS.md" not in files  # archived
    doc = render_story(FOX)
    assert doc.count("```text") >= len(FOX.ordered_images()) + len(FOX.sheets())
    assert "(../../../REQUESTED_ASSETS.md)" in doc  # back to the shared file for the style anchor
    delivered = find_image(FOX.folder / "images", "p01-meadow") is not None
    assert f"### {'✅' if delivered else '⬜'} `p01-meadow`: Page illustration" in doc


def test_the_familys_brief_shows_next_to_its_prompt_and_a_picture_it_came_after_is_asked_for_again(tmp_path):
    folder = _copy(tmp_path, FOX.folder, "fox")
    doc = load_json(folder / "shots.json")
    shot = next(s for s in doc["images"] if s["id"] == "p01-meadow")
    shot["brief"] = "El zorro mirando las luciérnagas, de noche."
    (folder / "images").mkdir()
    (folder / "images" / "p01-meadow.png").write_bytes(b"the first meadow")
    shot["remakeOf"] = sha256(folder / "images" / "p01-meadow.png")
    (folder / "shots.json").write_text(json.dumps(doc))
    story = Story("fox", stories=tmp_path)
    out = render_story(story)
    assert "### 🔁 `p01-meadow`: Page illustration" in out and "- **Make it again:**" in out
    assert "check the picture against it): El zorro mirando las luciérnagas, de noche." in out
    assert "luciérnagas" not in "\n".join(story.prompt("p01-meadow"))  # the shot follows it; the prompt stays the shot's
    assert not story.done("p01-meadow")
    (folder / "images" / "p01-meadow.png").write_bytes(b"the new meadow")
    assert story.done("p01-meadow") and "### ✅ `p01-meadow`" in render_story(story)


# A recurring character's places -----------------------------------------------------------------------------------------

def test_a_characters_places_are_requested_in_its_own_file_word_for_word():
    from storytool.assets import character_places, render_places
    from storytool.check import check_places
    from storytool.repo import CHARACTERS, places_file

    noelia = next(p for p in character_places() if p.folder.name == "noelia")
    assert not check_places(load_json(places_file(noelia.folder)), noelia.folder)
    assert noelia.folder / "REQUESTED_ASSETS.md" in outputs()
    doc = render_places(noelia)
    anchor = "content/stories/noelia-and-the-baby-squirrel/style/style-anchor.png"
    for story, place in noelia.all():
        prompt = "\n".join(noelia.prompt(story, place))
        assert f"Place: {place['look']}" in prompt
        assert f"Style: {noelia.style.doc['prompt']}" in prompt
        assert "no people, animals or characters" in prompt
        assert f"`content/characters/noelia/places/{place['id']}." in doc
    assert f"1. `{anchor}` (style anchor)" in doc
    index = render()
    assert f"[Noelia's places]({(noelia.folder / 'REQUESTED_ASSETS.md').relative_to(CHARACTERS.parent.parent)})" in index


def test_a_characters_art_borrows_its_look_word_for_word_from_a_bible_and_attaches_its_sheet():
    from storytool.assets import character_places, render_character_art

    noelia = next(p for p in character_places() if p.folder.name == "noelia")
    art = noelia.folder / "art"
    entries = load_json(art / "art.json")
    assert art / "REQUESTED_ASSETS.md" in outputs()
    doc = render_character_art(entries, art, noelia.style)
    bible = load_json(STORIES / "noelia-and-coco" / "bible.json")
    look = next(c["look"] for c in bible["cast"] if c["id"] == "noelia")
    assert f"Noelia: {look}" in doc
    assert f"Style: {noelia.style.doc['prompt']}" in doc
    assert "1. `content/stories/noelia-and-the-baby-squirrel/style/style-anchor.png` (style anchor)" in doc
    assert "2. `content/stories/noelia-and-coco/characters/noelia.png` (Noelia)" in doc
    assert "Image 2 is the character reference for Noelia" in doc
    assert "`content/characters/noelia/art/paywall." in doc
    assert "Format: 1:1 square." in doc
    assert "[Noelia's art](content/characters/noelia/art/REQUESTED_ASSETS.md)" in render()


def _plan(tmp_path, story_id, place_id, look):
    folder = tmp_path / "characters" / "pip"
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "places.json").write_text(json.dumps({
        "character": "pip", "name": "Pip", "status": "proposed", "styleFrom": "fox",
        "stories": [{"id": story_id, "title": {"en": "Pip"}, "setting": "A sunny day in a meadow, for a test.",
                     "places": [{"id": place_id, "name": "The meadow", "look": look, "light": "sun", "mood": "glad"}]}],
    }))


def test_a_place_a_character_planned_attaches_its_plate_and_keeps_its_look(tmp_path):
    fox = _copy(tmp_path / "stories", FOX.folder, "fox")
    bible = load_json(fox / "bible.json")
    meadow = next(p for p in bible["places"] if p["id"] == "meadow")
    meadow["character"] = "pip"
    (fox / "bible.json").write_text(json.dumps(bible))
    _plan(tmp_path, "fox", "meadow", meadow["look"])
    story = Story("fox", stories=tmp_path / "stories")
    refs = story.refs("p01-meadow")
    assert refs[-1].kind == "place" and refs[-1].path.endswith("characters/pip/places/meadow.png")
    assert story.refs("cover")[-1].path.endswith("characters/pip/places/meadow.png")  # not the first page's
    assert not [str(i) for i in check_folder(fox) if i.level == "error"]
    # Its look is word for word the one planned.
    _plan(tmp_path, "fox", "meadow", "A different meadow, all purple heather and gray stones under a stormy sky.")
    assert "place-look" in [i.code for i in check_folder(fox)]
    # And it's planned for this story: every story has its own places.
    _plan(tmp_path, "another-story", "meadow", meadow["look"])
    assert "place-taken" in [i.code for i in check_folder(fox)]


def test_a_place_belongs_to_one_story():
    from storytool.check import check_places
    from storytool.repo import CHARACTERS, places_file

    folder = CHARACTERS / "noelia"
    doc = load_json(places_file(folder))
    doc["stories"][1]["places"].append(dict(doc["stories"][0]["places"][0]))
    assert "places-duplicate" in [i.code for i in check_places(doc, folder)]
