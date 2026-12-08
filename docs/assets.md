# Assets: pictures made with ChatGPT

> 2026-11-29. Every picture in the app is an **asset**: story pages, choice cards, covers, each character's style anchor, reference sheets and store art, and the app's own icon. You can ask Codex to create or correct an asset with its built-in image tool, or make it yourself in ChatGPT. Both workflows use the pipeline’s asset requests and references. See [plan.md](../plan.md) for why each one is needed.

## Where the requests are

Every asset is requested in a generated `REQUESTED_ASSETS.md`, with its file name, size, the images to attach, and a ready-to-paste prompt. `cd tools && uv run story assets` writes them all from the sources; change the sources, never the generated files.

| Requests | File | Written from |
|---|---|---|
| A character's place plates: every place planned for their stories, drawn once with nobody in it | `content/characters/<id>/REQUESTED_ASSETS.md` | `places.json`, and the style it names |
| A character's anchor, sheets and store art (to build, [plan.md](../plan.md) §3) | the same file | `character.json`, `style/style.json` |
| A story's cover, pages, endings, cards and its own side characters' sheets | `content/stories/<id>/REQUESTED_ASSETS.md` | `bible.json`, `shots.json` |
| The app icon, Android icon layers, Play feature graphic | the root [REQUESTED_ASSETS.md](../REQUESTED_ASSETS.md) | `content/app/assets.json`, `content/app/style.json` |
| A character's art outside the stories: the paywall's picture | `content/characters/<id>/art/REQUESTED_ASSETS.md` | `art/art.json` (its look and sheet come word for word from the story bible it names), and the character's style |

The root file is also the index: the status of everything, with a link to each file.

## The kinds

| Kind | Aspect | Minimum | Ideal | Rules |
|---|---|---|---|---|
| Style anchor | 4:3 landscape | 1600×1200 | 2400×1800 | One picture of the character's world and light, with no characters in it. Made first; attached to every prompt of that character as the style reference |
| Place plate | 4:3 landscape | 1600×1200 | 2400×1800 | One place of one story with nobody in it, in the story's main light, its landmarks in the middle 80%. Made before the story's pictures; attached to every picture set there as the location reference |
| Reference sheet | 3:2 landscape | 2400×1600 | 3000×2000 | Front, side and back views plus expressions, on a plain, light background with flat, even light, all at the same scale, none overlapping. No labels |
| Store portrait (new) | 1:1 square | 1024×1024 | 2048×2048 | The character alone, friendly and facing us, on a simple background in their palette. Reads at the size of a thumbnail. Proposed: final once the Store mockup is picked |
| Store banner (new) | 2:1 landscape | 2400×1200 | 3000×1500 | The character in their world, in the middle third; calm sides, so it crops on narrow phones. Proposed: final once the Store mockup is picked |
| Cover | 3:4 portrait | 1200×1600 | 1500×2000 | The cover screen draws the title over the bottom quarter (the shelf shows the picture alone): keep it calm (grass, water, sky). The character in the upper two thirds |
| Page | 4:3 landscape | 1600×1200 | 2400×1800 | Full bleed, no border. The main action inside the middle 80%: the edges get cropped on some screens |
| Ending | 4:3 landscape | 1600×1200 | 2400×1800 | Like a page, with the key moment in the very center: a circle cut from the middle becomes the ending's badge |
| Choice card | 1:1 square | 768×768 | 1024×1024 | One clear subject on a simple background, readable at about 160 pt wide. The two cards of a fork must be easy to tell apart |
| Paywall picture | 1:1 square | 1024×1024 | 2048×2048 | The top half of RevenueCat's paywall, cropped to the screen: the character in the middle 60%, a calm bottom eighth the paywall fades into its background. Not shipped in the app: uploaded in RevenueCat's paywall editor ([purchases.md](purchases.md), "The paywall") |

Every asset: sRGB, opaque (the Android icon foreground is the one transparent picture), no watermark, and **no text of any kind**: no letters, numbers, signs or labels, not even on a book or a shop in the scene. The app draws every title and name.

**One set of pictures for every language.** Because no picture has text, Spanish, English and German share every asset: a new language adds no pictures. Titles are longer in some languages (German most of all), so a cover's calm bottom quarter has to hold a title on two lines.

## A character's places, one set per story

Every story of a recurring character has **its own places**, never another story's (not even in another light). They're planned before the stories are written, in `content/characters/<id>/places.json`: each story's setting, its palette accents and its places, each with a look written once. Each place is drawn once with nobody in it, as a **place plate**, in the character's style. When the story is written, its bible copies the places word for word with `"character": "<id>"` (`story check` holds it to that, and refuses a place planned for another story), and every page set there attaches the plate as its location reference. The places already used by written stories are listed in `taken`.

**Where the plates are:** `content/characters/<id>/places/<place id>.png` on this computer, and, like every original, privately in Firebase Storage under `gs://tale-time-b537d.firebasestorage.app/originals/characters/<id>/places/`, named `<place id>-<hash>.png` (`story originals pull` downloads the missing ones). The character's notes (`content/characters/<id>/<id>.md`, "Her world") list them by story.

## A character's look, in every story

- **Each character has one art style**, written once in their `style/style.json` and pasted word for word into every prompt as the style block, with their style anchor attached as the style reference.
- **Their reference sheets** (the character, each recurring friend, key props) are attached to every picture they appear in. The character's look is word for word the same in every prompt of every story.
- **The same style in every category.** What changes with the category is the composition:
  - **Principiante (2–3):** one or two subjects, big and close; plain, uncluttered backgrounds; strong contrast and clear colors from the palette; faces easy to read. No small detail carries the story. Cards show one object filling the card.
  - **Avanzado (4–5):** like today's stories: one beat per picture, medium and wide shots, a readable background.
  - **Muy avanzado (6–8):** richer scenes, wider shots, more of the world, still with the main action in the middle 80%.
- **Characters look different** from each other at a glance: different style, palette and silhouette.

## Making them in ChatGPT

**Set up, once per character:**

1. A **ChatGPT project** named after the character (e.g. "Tale Time · <name>"), so all its conversations stay together. Keep its delivered anchor and sheets at hand to attach.
2. **Attach the listed images to every prompt anyway.** Don't count on a project's files being used as image references: attach them each time, in the order the entry lists.

**Order:**

1. **The character:** the style anchor, then the reference sheets (with the anchor attached), then the store portrait. You approve them before anything else: every later picture depends on them.
2. **The intro story** (the pilot): its cover and first batch, then the rest.
3. **Each subscription story:** its first batch (the cover, the first page, the first fork's two cards), then the rest, in the order listed.
4. **The store banner,** once the Store mockup is picked.

**For each picture:**

1. Open the entry in its `REQUESTED_ASSETS.md`. Attach the listed images, in the listed order. The prompt starts by saying what each one is for ("Image 2 is the character reference for <name>").
2. **Paste the prompt as it is.** The style, palette, character and place descriptions are the same in every prompt; only the scene at the end changes. Small rewordings shift colors and proportions. To change a description, change its source and run `story assets`, so every prompt changes together.
3. **Edit, don't start over,** where an entry says *Edit from*: it's the same place, light and framing as an earlier picture. Reply to that picture in its conversation (or select the area to change) and keep its background and light.
4. **Build crowded scenes in layers.** With 4 or more named characters in one picture, faces and clothes bleed into each other. Those entries give the steps: the place first, then one character at a time, each with its sheet attached.
5. **Fix drift with a narrow edit,** not a new picture: attach the sheet and say exactly what to change and what to keep ("Redraw only the scarf to match the attached reference. Keep everything else exactly the same.").
6. **Start a new conversation when it drifts.** Long conversations slowly lose the style. A fresh one, with the anchor and sheets attached again, brings it back. One conversation per story, or per batch of about ten, works well.
7. **Download the full-size picture** with ChatGPT's download button, never a screenshot.
8. **Check the size and the aspect.** If ChatGPT gives another aspect or a smaller size than the minimum, crop to the aspect first, then scale to at least the minimum (Preview: Tools → Adjust Size). Never stretch. The pictures delivered so far came at exactly the minimum size.

**Never name an artist, a studio or an existing book.** A style is described by its medium and technique only. No real brands, real people or existing characters.

## Checks before delivery

- The character matches their sheet: colors, proportions, the signature item.
- Everyone's height next to the others is what the bible says, the same in every picture.
- The picture shows what the family's brief says, when its entry has one ("The family's brief").
- The background is the shot's own spot and view ("Where exactly, and the view"), not a copy of the place plate or of the page before. On a journey, it shows how far they've come.
- Water reflects what stands over it (trees, people), or nothing.
- The right characters are there, nothing extra, nobody missing; no extra or missing fingers, limbs, ears or tails.
- No text anywhere, not even a squiggle that looks like writing.
- The main action is inside the middle 80%; a cover's bottom quarter is calm; an ending's key moment is in the center.
- A card reads at thumbnail size, and its partner card looks clearly different.
- Nothing scary for the category: no menacing faces, sharp teeth or dark, frightening light.
- Optionally, Claude can look at a delivered picture and compare it with its shot and the sheets. Codex can make requested corrections against those same references and inspect the result before delivery.

## Delivery

1. **Name** the file after its asset id, as `.png`, `.webp` or `.jpg`.
2. **Put it** in the folder its entry names: a character's anchor in `content/characters/<id>/style/`, its sheets in `sheets/`, its place plates in `places/`, its art (the paywall's picture) in `art/`, a story's pictures in `content/stories/<id>/images/`, the app's in `content/app/`.
3. Add an `images` step to the story's (or character's) `provenance.json`: `via` (`chatgpt` or `codex-imagegen`), the model name when provided, the date, the ids, and notes (edits, retries, layers).
4. Run `cd tools && uv run story assets` (the ⬜ entries turn ✅).
5. Run `uv run story originals push`: delivered pictures aren't in git, and until then the file exists only on this computer.
6. Only if you ask, `uv run story publish draft`, to see them in a debug build.

Keep delivered originals read-only during packaging. A requested correction is a new delivery under the same asset ID. So is a 🔁 entry: the family described the picture after it was made ([studio.md](studio.md), "Picture briefs"), and the entry turns ✅ once a different file is delivered. Packaging only scales them down and converts them to WebP (cover 900×1200, pages 1600×1200, cards 768×768 at most). The intro stories' pictures are packaged into the app too, so they must be final before the app build that ships them.

## Volume and time

For the launch ([plan.md](../plan.md) §7): the first character, its intro story and one story per category.

| | Pictures |
|---|---|
| Character: anchor, ~4 sheets, portrait, banner | ~7 |
| Intro story | ~10 |
| Principiante story | ~17 |
| Avanzado story | ~25 |
| Muy avanzado story | ~37 |
| One-off side characters' sheets | a few |
| **Total** | **~100** |

At three to five minutes a picture with retries, that's 5 to 8 hours of work in ChatGPT for the launch, and about the same again for the second character. ChatGPT limits how many pictures it makes in a given time, depending on the plan: pace the batches to it, and check the plan's current limits before a big session.

## Store and app art

- **The store portrait and banner** of each character are assets like any other (above). Their names are drawn by the app, never in the picture.
- **App Store and Google Play screenshots** are captured from the app with the real pictures in it, once per language (the app's words and the stories' text change; the pictures don't), never made in ChatGPT.
- **The Play feature graphic** (1024×500, no text) is delivered and in use. Redo it with the characters only if you ask: change its request in `content/app/assets.json` and run `story assets`.
- **The app icon** stays as it is unless you decide otherwise.

## Terms

- Keep OpenAI's terms for ChatGPT's images (commercial use in an app) on file, and note in each `provenance.json` what made each picture.
- Both store listings, and the parents area, say the pictures are made with AI image tools and reviewed by a person.
