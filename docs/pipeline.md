# The content pipeline

The folders the stories live in, the `story` CLI that checks them and writes their requests, and the delivered pictures and narration, which aren't in git. Writing a story is in [writing.md](writing.md); making its pictures in [assets.md](assets.md) and its narration in [audio.md](audio.md); what the app downloads in [distribution.md](distribution.md); every file's format in [story-format.md](story-format.md).

## Folders

```
schema/            story.schema.json (the format, shared with the app), catalog, published-catalog and manifest (what the app downloads), app-assets, app-narration, bible/outline/shots/translation/voice schemas, fixtures
tools/             the `story` CLI (Python, uv): storytool/, tests/, prompts/ (one per writing step, plus craft/ guides)
.claude/skills/new-story/  the skill that runs the writing steps, with review gates
content/catalog.json   the shelf: order, free or subscription, which stories ship in the app
content/style/     voice.json: one narrator per language (written in that language), each proposed until the user approves it
content/app/       assets.json and style.json: the app icon and Play feature graphic requests and the app's own look;
                   delivered files go here
                   (`story icons` puts them into androidApp/src/main/res/mipmap-*/ and iosApp's AppIcon set).
                   narration.json: the lines said at the end of every story, per language; audio/<lang>/ (their delivered
                   clips, and REQUESTED_AUDIO.md, generated, written in that language)
content/placeholders/  static placeholder SVGs (the app shows them too)
content/characters/<id>/  a recurring character: notes (<id>.md), places.json (the places planned for each of their stories),
                       places/ (the delivered place plates, `<place id>.png`; kept in the bucket under
                       originals/characters/<id>/places/, listed by story in the notes; Noelia's 19 are delivered),
                       provenance.json (who made the plates), REQUESTED_ASSETS.md (generated: the plates still needed)
content/production.json  written by `story publish production`: what's live (each story's languages, with or without their
                       narration, and its manifest's hash), for the stages (docs/studio.md, "Stages")
content/originals.json  written by `story originals push`: every delivered picture and clip under content/ (not in git) with its
                       size and SHA-256; the files are in Firebase Storage, originals/ (private)
content/stories/<id>/  bible.json, style/ (style.json: the story's own art style, proposed until approved; the delivered style anchor),
                       characters/ (the story's delivered reference sheets), outline.json, story/<lang>.json (the whole story
                       in one language, one file per language), review.md, shots.json, translations/<lang>.json (one per
                       language after the first), provenance.json (every step, the approvals, and the studio idea it came
                       from), images/,
                       REQUESTED_ASSETS.md (generated: this story's images still needed), audio/<lang>/ (delivered clips, and
                       REQUESTED_AUDIO.md, generated: the clips still needed in that language, written in it)
content/archive/<id>/  stories we won't publish any more, laid out the same, with no generated requests (archive/README.md):
                       off the shelf, and only `story originals` reads them (their originals stay listed and kept), not the
                       other `story` commands, the studio or the app's build. *The Fox and the Lantern* (2026-12-01) is
                       still the prompts' worked example and a test fixture
content/.build/    (ignored) what `story package` builds: stories/draft/ and stories/production/, laid out like the bucket, and cache/;
                   studio/, what `story studio` builds for the family's website
REQUESTED_ASSETS.md    generated: the index of image requests (status, method, app icon), linking each story's own file
REQUESTED_AUDIO.md     generated: the index of narration requests (status per story and language, the narrators), linking each
                       story's audio/<lang>/REQUESTED_AUDIO.md and content/app/audio/<lang>/REQUESTED_AUDIO.md
```

## Commands (from `tools/`)

```
uv run story check [<id>…] [--strict] [-v]   validate the catalog, the app images and every stage of the stories (--strict = publishing)
uv run story status [<id>…]                  which steps are done, what's next, and the stages in each language with
                                             what's left to do and by whom (docs/studio.md, "Stages")
uv run story paths <id> [--all] [--lang es]  print play-throughs as Markdown (from the outline until story/ exists)
uv run story assets [--check]                regenerate every REQUESTED_ASSETS.md and REQUESTED_AUDIO.md (root, per story, per language), then publish the studio
uv run story icons [--check]                 put the delivered app icon into both apps (Android launcher layers as WebP per density, iOS AppIcon)
uv run story package [draft] [production]    build what the app downloads into content/.build/stories/<channel>/ (WebP, AAC, word timings, manifests, catalog)
uv run story publish <draft|production> [--dry-run]  upload a channel to Firebase Storage (stories/<channel>/), only when the user asks
uv run story originals [push|pull] [--dry-run]  the delivered pictures and clips (not in git): status, upload new ones to Firebase
                                             Storage (originals/) after a delivery, then publish the studio; download
                                             missing ones after a clone (package and publish pull what's missing first;
                                             publish also pushes)
uv run story studio [publish] [--dry-run]    build what the family's website shows (content/.build/studio/), or upload it to
                                             studio/ in the bucket (docs/studio.md). assets, originals push, publish,
                                             approvals apply and corrections approve end with it (--no-studio skips it)
uv run story corrections [list|approve|reject] [<id>…]  the text corrections suggested on the website: approve writes them
                                             into story/<lang>.json (the master text) and lists the narration clips to
                                             record again with their credits; look at git diff
uv run story notes [<id>…]                   the notes left on the website's pages (anything to change in a picture, a
                                             choice or the words), per story and page: Claude acts on them when asked
uv run story notes delete <note or story id>…  delete notes once they're applied (a story id: all of its notes);
                                             --dry-run shows first
uv run story briefs [apply] [<id>…]          the family's own descriptions of pictures, written on the website: list the
                                             pending ones; apply records each in its shot (`brief`, word for word) once
                                             the shot follows it, asks again for a picture delivered before it
                                             (`remakeOf`, 🔁), writes the requests and publishes the studio
                                             (docs/studio.md, "Picture briefs")
uv run story drafts [show <idea>]            the ideas started on the website (+ Nueva idea): list them, or print one as
                                             Markdown (by its code or title): its proposals and its tree, for /new-story
uv run story drafts propose <idea> --file <f>  check two or three proposed trees (tools/prompts/trees.md) and put them on
                                             the idea, for the family to pick one
uv run story approvals [list|apply|reject] [<id>…] [--dry-run]  the approvals given on the website (a text, publishing):
                                             apply records them (provenance, translation sheet, the shelf); look at git
                                             diff
uv run pytest -q                             tests (they also fail if either requests file or the apps' icons are stale, or an original isn't here)
```

## Requests: images and narration

- **Request every image in a `REQUESTED_ASSETS.md`** and **every narration clip in a `REQUESTED_AUDIO.md`**, with their specs, descriptions and ready-to-paste prompts. **Each story's images are requested in its folder** (`content/stories/<id>/REQUESTED_ASSETS.md`, next to `images/`; the pictures are the same in every language). **Its narration is requested once per language, inside the folder those clips go into** (`content/stories/<id>/audio/<lang>/REQUESTED_AUDIO.md`), written in that language for that language's narrator: `audio/en/` in English, `audio/es/` in Latin American Spanish. **The lines said at the end of every story are requested once per language, not per story**, the same way (`content/app/audio/<lang>/REQUESTED_AUDIO.md`). The files at the root are only indexes: the status of each story (and language) with a link to its files, how to make and deliver, the narrators, and the app icon.
- **All of them are generated by `cd tools && uv run story assets`: change the sources instead** (a shot in the story's `shots.json`, a cast member, prop or `pronounce` hint in `bible.json`, the words in `story/<lang>.json`, names, refrains and moods in another language in `translations/<lang>.json`, the story's art style in its `style/style.json`, a recurring character's places in `content/characters/<id>/places.json`, the narrator of each language in `content/style/voice.json`, the app icon in `content/app/assets.json` and `content/app/style.json`, the lines at the end of every story in `content/app/narration.json`).
- **A picture the family described on the website** has their words in its shot (`brief`, recorded by `story briefs apply`), shown in its request next to the prompt; the shot follows them. A picture delivered before its description is asked for again (🔁) until a different file is delivered ([studio.md](studio.md), "Picture briefs").
- **What each clip says** is kept in `audio/<lang>/recorded.json` (in git; `story originals push` records each new take). A clip whose words the text has changed since says the old words: `story check` warns, its REQUESTED_AUDIO.md asks for it again (🔁), and `story publish production` waits until it's recorded again ([audio.md](audio.md), "When the words change"). A new take of such a clip replaces its file.
- **Use the static placeholders** in `content/placeholders/` (`page.svg`, `card.svg`, `cover.svg`, `sheet.svg`) wherever an image is missing. Don't add new placeholder art. A new kind of image gets one plain placeholder in the same style only if the user agrees. A story without narration simply shows its text.

## Delivery

- Deliver assets into the folders named in their requests. For a requested image correction, stage a new take, inspect it, and deliver it as a replacement. Treat originals as read-only during packaging. Packaging may resize and convert images to WebP, and convert audio to AAC and even out its loudness, nothing else.
- **After every delivery run `cd tools && uv run story originals push`**: until then the file exists only on this computer. It's a private backup, not publishing, so it needs no extra ask. It ends by publishing the studio, so the family sees the new files.

## Originals: the delivered files, outside git

- **Delivered pictures and narration aren't in git.** `.gitignore` leaves out every image and audio file under `content/` (one line per extension in `IMAGE_EXTENSIONS` and `AUDIO_EXTENSIONS`; a test keeps them in step). They're kept in the bucket under `originals/`, private, named after their contents (`<path under content/>` with `-<hash>` before the extension), so a redelivered file never replaces the old original. `content/originals.json` is committed: it lists each original with its hash, so every commit says which originals it used. `story originals push` uploads (never overwrites or deletes in the bucket) and rewrites the list; `story originals pull` downloads what's missing, after a clone or a checkout, and never overwrites a file that's different here. `story package` and `story publish` pull what's missing before they build (and stop if they can't, so a story never ships without its pictures), and `story publish` pushes what isn't kept yet. `story check` warns when an original isn't pushed or isn't here.
- The app's own icon files that `story icons` writes (`androidApp/…/mipmap-*/`, iosApp's AppIcon set) stay in git: the apps build from them.
