# Tale Time Studio

The family's private website: **https://tale-time-studio.web.app**. It shows `content/` as it is, to two Google
accounts only, lets them suggest corrections to the stories' words, and lets them draft new stories as a tree of
choices. It's never part of what the app downloads, and it changes nothing the app does.

## What it shows

- **Historias / Stories:** **＋ Nueva historia** (a new draft, below), the drafts, then every story that has started
  the pipeline, the shelf's first. Each story has:
  - its cover, its title in every language, and its pitch;
  - a ▶ next to every text that has its clip (the title, each page, each question and each choice), in the language
    being read, to hear it while reading or correcting;
  - the **tree of choices**: every page, top to bottom. Tapping one reads it in a panel, with its picture and its
    choice cards, and marks every path through it;
  - the **full text**: every page with its picture and its notes, in every language the story has (a switch on the
    story);
  - its **pictures** (Ilustraciones), to review them together: the cover, then every page, ending and choice card in
    reading order, each with its words and what its request asked for (the shot's scene, what it must show and what to
    avoid, in English), "Pendiente" while it isn't delivered; then the **references** every prompt attaches, the style
    anchor and the reference sheets. Tapping a picture opens it full screen over the page (a tap or Escape closes it), at the size the app shows it. Pictures are
    downloaded as they come near the screen;
  - its **details**: shelf (free or subscription), languages and approvals, structure, paths, words, pictures and narration delivered,
    craft, art style and palette, the bible's places, rules and "never" list, and how each step was made.
- **Personajes / Characters:** the recurring characters (plan.md §3: those with a folder in `content/characters/`, so
  far Noelia), as their intro story draws them (or else their first story), with the reference sheet, the names, personality and refrain in every language, the look and
  expressions, and the notes in `content/characters/<id>/*.md`. Every other character, prop and extra in the bibles is
  in a closed **Archivo** below them.

The page opens in Spanish; the button at the top switches to English and remembers it.

## How it's built

| Piece | Where |
|---|---|
| The pages (plain HTML, CSS and JavaScript modules, no build step; Firebase's SDK from gstatic) | `studio/` |
| What they show: `data.json` and `media/` (every delivered picture as WebP at the app's sizes, style anchors and sheets too, every delivered clip as AAC, the placeholders) | built by `uv run story studio` into `content/.build/studio/`, uploaded by `uv run story studio publish` to `studio/` in the bucket |
| Who can read it | `backend/storage.rules` (`studio/`) |
| The corrections, the notes and the drafts | Firestore, collections `corrections`, `notes` and `drafts`; `backend/firestore.rules` |
| A draft's tree (pure functions: adding, joining, deleting pages, the measures, the ＋ nodes) | `studio/draft.js`; drawn by `studio/tree.js`, like a story's |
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

## Notes

**＋ Nota**, on any page of a story's **Texto completo** (or in the tree's panel), leaves a note on that page, whenever,
with or without a correction: anything to change in its picture, its choice or its words. A page's notes show to the
right of its picture, each with who wrote it, when, and the language being read; the page has a 📝 in the tree, and
the story a count. Both accounts can delete any note (🗑, once it's confirmed), when it's been dealt with. Notes are
never applied by themselves: ask Claude to look at them. `uv run story notes [<story id>…]` lists them, story by story
and page by page, with names only.

## Drafts

**＋ Nueva historia** on **Historias** starts a draft: a story imagined by hand, before the pipeline. It's only for the
family: it's never published and never reaches the app. Both accounts can open, change and delete every draft:
**🗑 Borrar el borrador**, at the top of a draft or on its card, deletes it for good once it's confirmed.

A draft has a title, a category (Intro, Principiante, Avanzado or Muy avanzado, with the plan's budgets: plan.md §4), a
character (a recurring one, or another), what it's about, and its **tree of choices**, drawn like a story's. Tapping a
page opens it next to the tree, to write its words (with its word count against the category's budget) and to shape
the story:

- **Página / Decisión / Final:** a page goes on to one page; a choice asks a question and its two cards (A and B) lead
  to two pages; an ending ends a path (happy, cozy, silly or best; its name is optional, the app never shows it).
- Each **＋** in the tree is a path that doesn't go on yet: tapping it adds a page there. **Página en medio** puts a
  page between two.
- **Unir con otra página** makes a path lead to a page that's already there (a merge): tap it in the tree, or pick it
  from the list. A path never goes back to a page it came through, and a choice's two cards lead to two different pages.
- **Borrar** deletes a page (never the first). A plain page taken out of a chain leaves it joined; what led to a choice
  or an ending deleted goes nowhere. It can also delete the pages only that page leads to.

Above the tree, the measures: pages, choices, endings, complete paths and their length, words, and what isn't finished
(paths that don't go on, pages no path reaches), green or amber against the category's budget. **Texto completo** reads
every page in order.

Everything is saved a moment after the typing stops ("Guardado" at the top). Each change is made in a Firestore
transaction on the draft as it is at that moment, so two people working on different pages don't undo each other's
work (two people typing on the same page: the last one wins). The page reads the draft again when it comes back to the
front.

**From a draft to a story.** Ask Claude in Claude Code to write the story from the draft (by its title, or its code at
the bottom of its page). `uv run story drafts show <draft>` prints it as Markdown, and the `/new-story` skill takes its
idea, category, character and tree as the seed and the shape of the outline, through the usual steps and gates.

## Commands

From `tools/`:

```
uv run story studio                  build what the website shows (content/.build/studio/)
uv run story studio publish          build it and upload it (studio/ in the bucket), deleting what it no longer uses
uv run story corrections …           the corrections (above): list, approve, reject
uv run story notes [<story id>…]     the notes (above), per story and page
uv run story drafts                  the drafts, the last changed first
uv run story drafts show <draft>     one draft as Markdown (its code, the start of it, or its title)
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
email ("Add new account"); `studioTest.signInAs('<email>')` in the console does the same (the rules still let in only
the two accounts). The corrections and drafts commands talk to the emulator with
`FIRESTORE_EMULATOR_HOST=127.0.0.1:8080`, and to a copy of the repo with `STORY_ROOT=<copy>`.
