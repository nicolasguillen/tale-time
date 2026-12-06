from PIL import Image, ImageDraw

from storytool import screenshots


def fake_captures(root, captions):
    """A phone capture in portrait and an iPad's as the simulator gives it: its landscape page in a portrait frame."""
    for lang in captions["languages"]:
        for shot in captions["shots"]:
            for device, size in (("iphone", (1320, 2868)), ("ipad", (2064, 2752))):
                folder = root / device / lang
                folder.mkdir(parents=True, exist_ok=True)
                image = Image.new("RGB", size, (243, 234, 216))
                ImageDraw.Draw(image).rectangle((0, 0, size[0], size[1] // 3), fill=(120, 180, 90))
                image.save(folder / f"{shot['id']}.png")


def test_every_shot_has_its_headline_in_every_language():
    captions = screenshots.load_captions()
    for shot in captions["shots"]:
        assert set(shot["stores"]) <= {"appStore", "play"}
        for lang in captions["languages"]:
            assert shot[lang]["text"], f"{shot['id']} has no headline in {lang}"
            assert shot[lang]["mark"] in shot[lang]["text"], f"{shot['id']}'s marked words aren't in its {lang} headline"


def test_every_store_gets_its_sizes(tmp_path):
    captions = screenshots.load_captions()
    # One language is enough here, and much faster.
    captions["languages"] = {"es": captions["languages"]["es"]}
    fake_captures(tmp_path / "captures", captions)
    assert screenshots.missing(tmp_path / "captures", captions) == []
    stale = tmp_path / "play" / "es-419" / "images" / "phoneScreenshots" / "06-shelf.png"
    stale.parent.mkdir(parents=True)
    Image.new("RGB", (10, 10)).save(stale)

    written = screenshots.make(tmp_path / "captures", captions, tmp_path / "appstore", tmp_path / "play")

    assert not stale.exists(), "an older set's screenshot stays out of the store"
    shots = captions["shots"]
    for lang, stores in captions["languages"].items():
        app_store = sorted((tmp_path / "appstore" / stores["appStore"]).glob("*.png"))
        on_app_store = [s["id"] for s in shots if "appStore" in s["stores"]]
        assert [p.name for p in app_store] == sorted([f"iPad-{i}.png" for i in on_app_store] +
                                                     [f"iPhone-{i}.png" for i in on_app_store])
        on_play = [f"{s['id']}.png" for s in shots if "play" in s["stores"]]
        for canvas in screenshots.PLAY_CANVASES:
            folder = tmp_path / "play" / stores["play"] / "images" / canvas.name
            assert sorted(p.name for p in folder.glob("*.png")) == on_play
        for path in app_store:
            canvas = next(c for c in screenshots.APP_STORE_CANVASES if path.name.startswith(c.name))
            with Image.open(path) as image:
                # Opaque, at the size the store takes for that device.
                assert (image.size, image.mode) == ((canvas.width, canvas.height), "RGB")
    assert len(written) == len(captions["languages"]) * (2 * len(on_app_store) + 2 * len(on_play))


def test_the_ipads_capture_comes_upright(tmp_path):
    folder = tmp_path / "ipad" / "es"
    folder.mkdir(parents=True)
    # The page's top, turned a quarter clockwise into the portrait frame, is on the right.
    frame = Image.new("RGB", (2064, 2752), (0, 0, 0))
    ImageDraw.Draw(frame).rectangle((2000, 0, 2064, 2752), fill=(255, 0, 0))
    frame.save(folder / "1-reader.png")
    upright = screenshots.capture(tmp_path, "ipad", "es", "1-reader")
    assert upright.size == (2752, 2064)
    assert upright.getpixel((1376, 10)) == (255, 0, 0)


def test_headlines_wrap_into_balanced_lines():
    font = screenshots.ImageFont.truetype(str(screenshots.FONT), 100)
    lines = screenshots.wrap("Elige cómo sigue la historia", font, 900, 2)
    assert len(lines) == 2 and " ".join(lines) == "Elige cómo sigue la historia"
    assert screenshots.wrap("Elige cómo sigue la historia", font, 100, 2) is None
