# Tale Time Studio

The family's private website: **https://tale-time-studio.web.app**. It shows `content/` as it is, to two Google
accounts only, and lets them suggest corrections to the stories' words. It's never part of what the app downloads, and
it changes nothing the app does.

## What it shows

- **Historias / Stories:** every story that has started the pipeline, the shelf's first. Each one has:
  - its cover, its title in every language, and its pitch;
  - the first page's picture and narration, in the language being read, and a ▶ next to every text that has its clip
    (the title, each page, each question and each choice), to hear it while reading or correcting;
  - the **tree of choices**: every page, top to bottom. Tapping one reads it in a panel and marks every path through it;
  - the **full text**: every page, in every language the story has (a switch on the story);
  - its **details**: shelf, product, languages and approvals, structure, paths, words, pictures and narration delivered,
    craft, art style and palette, the bible's places, rules and "never" list, and how each step was made.
- **Personajes / Characters:** the recurring characters (plan.md §3: those with a folder in `content/characters/`, so
  far Noelia), with the reference sheet, the names, personality and refrain in every language, the look and
  expressions, and the notes in `content/characters/<id>/*.md`. Every other character, prop and extra in the bibles is
  in a closed **Archivo** below them.

The page opens in Spanish; the button at the top switches to English and remembers it.

## How it's built

| Piece | Where |
|---|---|
| The pages (plain HTML, CSS and JavaScript modules, no build step; Firebase's SDK from gstatic) | `studio/` |
| What they show: `data.json` and `media/` (covers, first pages and sheets as WebP, every delivered clip as AAC, the placeholders) | built by `uv run story studio` into `content/.build/studio/`, uploaded by `uv run story studio publish` to `studio/` in the bucket |
| Who can read it | `backend/storage.rules` (`studio/`) |
| The corrections | Firestore, collection `corrections`; `backend/firestore.rules` |
| The site | Firebase Hosting, site `tale-time-studio` (target `studio` in `.firebaserc`), with its own Content-Security-Policy in `firebase.json` |
| Sign-in | Firebase Authentication, Google only; the web app "Tale Time Studio" (`studio/config.js`, not secret) |
| Reading from the bucket in the browser | the bucket's CORS (`backend/cors.json`) |

**Who can see it.** The pages themselves are public (they're only code). Everything they show is in Storage and
Firestore, and the rules let in only two Google accounts: they compare the SHA-256 of the signed-in email with the two
in the rules, so the emails aren't written in this public repo. Both rules files hold the same list (a test checks it).
To add someone: `printf %s 'name@gmail.com' | shasum -a 256`, add the hash to both files, and deploy both rules.

## Corrections

On a story's **Texto completo**, **Corregir** opens a page's words in the language being read: its text, its question
and choices, or its ending's title, with an optional note. Saving stores a **pending correction** in Firestore (the words
as they were and as they should be, who and when). It shows under the page with what changed, word by word, a pencil on
the tree, and a count on the story. Whoever wrote it can withdraw it while it's pending.

Corrections are collected until they're **approved**. Nothing reaches the master text
(`content/stories/<id>/story/<lang>.json`) before that, from `tools/`:

```
uv run story corrections                   the pending ones, word by word
uv run story corrections approve [<id>…]   write them into story/<lang>.json, mark them approved, list the clips to
                                           record again and their credits (--dry-run: show only)
uv run story corrections reject <id>…      mark them rejected
```

`approve` changes only the corrected words, and only while the page still says what it said when the correction was
made (otherwise it's left pending and reported). It runs `story check` on the stories it changed and warns when the
corrected language is the story's first (look at the same page in the other languages).

**The narration of the corrected words.** Every clip that said them now says the old words ([audio.md](audio.md), "When
the words change"): `approve` lists them as one batch with its credits, `REQUESTED_AUDIO.md` asks for them again (🔁),
the studio marks their ▶ with a **!**, and `story publish production` waits for them. Nothing in the repo makes audio,
so the batch is recorded with ElevenLabs like any narration: confirmed first, one take per clip. In practice, ask
Claude to "approve the corrections": it runs `approve`, shows you the batch and its credits, records it once you say
yes, delivers the clips, runs `story originals push`, `story assets` and `story studio publish`, and shows you
`git diff` to commit.

## Commands

From `tools/`:

```
uv run story studio                  build what the website shows (content/.build/studio/)
uv run story studio publish          build it and upload it (studio/ in the bucket), deleting what it no longer uses
uv run story corrections …           the corrections (above): list, approve, reject
```

From the repo root, only when asked:

```
firebase deploy --only hosting:studio --project tale-time-b537d                 the pages
firebase deploy --only storage,firestore:rules --project tale-time-b537d        the rules
gcloud storage buckets update gs://tale-time-b537d.firebasestorage.app --cors-file=backend/cors.json
```

## Trying it locally

With the Firebase emulators (`firebase.json` names their ports), nothing online is touched:

```
firebase emulators:start --only auth,storage,firestore --project tale-time-b537d
cd studio && python3 -m http.server 5056 --bind 127.0.0.1
```

Upload `content/.build/studio/` into the Storage emulator (`POST http://127.0.0.1:9199/v0/b/tale-time-b537d.firebasestorage.app/o?name=studio%2F<path>`
with `Authorization: Bearer owner`), then open http://127.0.0.1:5056/?emulators. The emulator's Google window takes any
email ("Add new account"); `studioTest.signInAs('<email>')` in the console does the same. The corrections command talks
to the emulator with `FIRESTORE_EMULATOR_HOST=127.0.0.1:8080`, and to a copy of the repo with `STORY_ROOT=<copy>`.
