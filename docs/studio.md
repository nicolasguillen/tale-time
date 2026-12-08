# Tale Time Studio

The family's private website: **https://tale-time-studio.web.app**. It shows `content/` as it is, to two Google
accounts only: where every story is in the making and what's left to do, the stories themselves, and the ideas for
new ones. The family suggests corrections there, starts ideas, picks one of the trees Claude proposes for each, and
approves a story's text and its publishing. It's never part of what the app downloads, and it changes nothing the app
does.

## What it shows

- **Inicio / Home** (the first page): the five **stages** (below) as columns, with a card in the column each idea is
  at, and each story in each of its languages (its cover, where it is, a bar of the pictures or clips delivered, "ya
  en la app" when it's live without its narration). Under them, **Pendiente**: every task left, grouped by who does
  it: **Tú** (the family, here on the website), **Claude** (in Claude Code) and **Codex** (the pictures). Each of
  Claude's and Codex's tasks has the request to give them, ready to copy ("Propón árboles para la idea “…”"). The
  approvals given here and the corrections waiting to be applied are Claude's tasks too, and so are the notes and the
  pictures' descriptions.
  **＋ Nueva idea** starts an idea. **Idioma** above the columns shows one language (Spanish when the page opens), or
  **Todos**; the counts, the cards and the tasks follow it.
- **Historias / Stories:** the ideas not written yet (below), then every story that has started the pipeline, the
  shelf's first, each with its cover, its title, its category (Intro, Principiante, Avanzado or Muy avanzado) and its
  stages in every language, Spanish first: five numbered steps, the one it's at ringed, the done ones
  green, and a line on where it is. Each story has:
  - its cover, its title in every language, and its pitch;
  - its **stages** in each language, and the approvals they wait for: **Aprobar el texto en …** once every path has
    been read in that language, and **Aprobar la publicación en …** once the pictures and the narration are there
    (with gratis or suscripción, while it isn't on the shelf). An approval waits for Claude to record it (below);
    whoever gave it can withdraw it until then;
  - a ▶ next to every text that has its clip (the title, each page, each question and each choice), in the language
    being read, to hear it while reading or correcting;
  - the **tree of choices**: every page, top to bottom. Tapping one reads it in a panel, with its picture and its
    choice cards, and marks every path through it;
  - the **full text**: every page with its picture and its notes, in every language the story has (a switch on the
    story);
  - its **pictures** (Ilustraciones), to review them together: the cover, then every page, ending and choice card in
    reading order, each with its words and what its request asked for (the shot's scene, what it must show and what to
    avoid, in English), "Pendiente" while it isn't delivered, and the family's own **description** of it (🎨, below,
    "Picture briefs"; "Por rehacer" 🔁 while a picture made before its description is made again); then the
    **references** every prompt attaches, the style anchor and the reference sheets. Tapping a picture opens it full screen over the page (a tap or Escape closes it), at the size the app shows it. Pictures are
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
| What they show: `data.json` and `media/` (every delivered picture as WebP at the app's sizes, style anchors and sheets too, every delivered clip as AAC, the placeholders) | built by `uv run story studio` into `content/.build/studio/`, uploaded by `uv run story studio publish` to `studio/` in the bucket (below, "When it's published") |
| Who can read it | `backend/storage.rules` (`studio/`) |
| The corrections, the notes, the pictures' descriptions, the ideas and the approvals | Firestore, collections `corrections`, `notes`, `briefs`, `drafts` (the ideas) and `approvals`; `backend/firestore.rules` |
| Where each story is, and its tasks | `tools/storytool/stages.py`, from the repo, into `data.json` (each story's `tracks` and `tasks`); `studio/stages.js` adds what only Firestore knows (the ideas, the approvals not recorded yet, the corrections, the notes, the pictures' descriptions) |
| An idea's tree (pure functions: adding, joining, deleting pages, the measures, the ＋ nodes, picking a proposal) | `studio/draft.js`; drawn by `studio/tree.js`, like a story's |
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
yes, delivers the clips, runs `story originals push` and `story assets` (each publishes the studio), and shows you
`git diff` to commit.

## Notes

**＋ Nota**, on any page of a story's **Texto completo** (or in the tree's panel), leaves a note on that page, whenever,
with or without a correction: anything to change in its picture, its choice or its words. A page's notes show to the
right of its picture, each with who wrote it, when, and the language being read; the page has a 📝 in the tree, and
the story a count. Both accounts can delete any note (🗑, once it's confirmed), when it's been dealt with. Notes are
never applied by themselves: ask Claude to look at them. `uv run story notes [<story id>…]` lists them, story by story
and page by page, with names only and each note's id. **Once Claude has applied a note, it deletes it** (the user,
2026-12-08: an applied note never stays on the website): `uv run story notes delete <note id>…`, or a story id for all
of its notes, with `--dry-run` first. A note left out on purpose stays, and Claude says why.

## Picture briefs

A picture is asked for from its page's words (the shot list, step 5, `tools/prompts/shots.md`). When the family sees
it differently, they **describe it in their own words**: every picture of a story has a **🎨 Describir la
ilustración** in **Ilustraciones** (the cover, each page and ending, and each decision's two cards, **Describir la
tarjeta**), and each page has a 🎨 in **Texto completo** and in the tree's panel that goes there. A description says
what the picture should show: who's there, where, doing what, what we see. Saving it leaves it **Por aplicar** (in
Firestore, `briefs`, one per picture, `<story>~<image>`); either account can change it or withdraw it until then.
Saving it empty asks for the recorded one to go, and the picture follows the page's words again. The story shows a
🎨 count, and Claude gets a task on Inicio ("Sigue las descripciones de ilustración de “…”").

Claude follows them, from `tools/`:

```
uv run story briefs [<story id>…]                 the pending ones, per story in reading order: each with its page's
                                                  words, its shot as it is, and whether its picture is delivered
uv run story briefs apply [<story or brief id>…]  record them (--dry-run: show only)
```

1. **Rewrite the shot** so it shows what the description asks (`shots.json`: the scene, or a card's subject and
   background; the setting, the cast's states, `mustShow`, `avoid`), following `tools/prompts/shots.md`. The
   description is the family's, and wins over the page's words. It can't change a character's or a place's look,
   though: those are the bible's, the same in every picture; when it asks for that, say so and ask the user.
2. **`story briefs apply`** records each description word for word in its shot (`brief`), deletes it from Firestore
   (only if it hasn't changed on the website meanwhile), writes the requests again and publishes the studio. The
   picture's entry in `REQUESTED_ASSETS.md` shows the description next to its prompt, to check the picture against.
3. **A picture made before its description is made again.** `apply` keeps the delivered file's SHA-256 in the shot
   (`remakeOf`): its request turns 🔁, it counts as not delivered (Codex gets the task), and the app keeps showing the
   old picture until the new one is delivered under the same name. When the delivered picture already shows what the
   description says, take `remakeOf` out by hand. The old picture stays in the bucket's originals, and a live story
   gets the new one when it's published again, only when the user asks.

A description for a story without its shot list waits: step 5 follows it, then `apply` records it. Like the notes,
nothing on the website changes the requests by itself, and only names reach the repo, never an email.

## Stages

Every story goes through five stages in Spanish, its first language (since 2026-12-01; a story written in English
before then still has Spanish as its first row, its Spanish being the translation):

| # | Stage | Done when | Who |
|---|---|---|---|
| 1 | **Idea** | the idea is on the website, Claude proposed trees for it and the family picked one (or drew their own) | the family, then Claude |
| 2 | **Historia** | Claude wrote it from the tree (bible, outline, text, editor pass), and the family read every path and approved the text here | Claude, then the family |
| 3 | **Ilustraciones** | the shot list and its requests (`REQUESTED_ASSETS.md`), then every picture made and delivered | Claude, then Codex |
| 4 | **Narración** | every clip recorded with ElevenLabs and delivered, none saying old words | Claude |
| 5 | **Publicación** | the family approved it for production here, and Claude published it, with its narration | the family, then Claude |

Once Spanish is live with its text approved, every other language the app reads stories in (a narrator in
`content/style/voice.json`) goes through **2, 4 and 5** (sooner if it's already written): the translation, read and approved by a native speaker; its
narration; its publishing. The pictures are the same in every language. A story live without its narration is
published again once its narration is there.

Everything here comes from the repo (`tools/storytool/stages.py`): the story's files, its `provenance.json` (where the
approvals are recorded, and the idea it was written from), the shelf (`content/catalog.json`) and what's live
(`content/production.json`, written by `story publish production`). `uv run story status <id>` prints the same.

## Ideas

**＋ Nueva idea** (on Inicio or Historias) starts an idea: a story imagined before the pipeline. It's only for the
family: it's never published and never reaches the app. Both accounts can open, change and delete every idea:
**🗑 Borrar la idea**, at the top of an idea or on its card, deletes it for good once it's confirmed.

An idea has a title, a category (Intro, Principiante, Avanzado or Muy avanzado, with the plan's budgets: plan.md §4), a
character (a recurring one, or another) and what it's about. Then:

1. **Claude proposes trees.** Ask Claude in Claude Code ("Propón árboles para la idea “…”", ready to copy on the
   idea): it writes two or three different trees for it (`tools/prompts/trees.md`), inside the category's budget, and
   puts them on the idea (`uv run story drafts propose`). Each shows as a tab under **Propuestas de Claude**: its
   name, what sets it apart, its measures, and its tree, a beat per page; tapping a page reads it.
2. **The family picks one** (**Elegir esta**). It becomes the idea's own tree, under **Tu árbol**, to change at will
   (below). Picking another later replaces it, after a warning if it was changed. Without the proposals, **O dibuja el
   árbol tú** starts a tree by hand.
3. **Claude writes the story from it** ("Escribe la historia de la idea “…”"): the `/new-story` skill takes the idea's
   category, character and tree as the seed and the shape of the outline, writes the bible, the outline, the text and
   the editor pass, and puts the story on the website, linked to its idea. The idea's card then leads to the story,
   and the family reads it there.

**Tu árbol** is drawn like a story's tree. Tapping a page opens it next to the tree, to write its words (with its word
count against the category's budget) and to shape the story:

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
transaction on the idea as it is at that moment, so two people working on different pages don't undo each other's
work (two people typing on the same page: the last one wins). The page reads the idea again when it comes back to the
front.

## Approvals

On a story's page, the stages box asks for the approvals the story waits for, in each language:

- **Aprobar el texto en …**: every path has been read in that language and the words are right. For the story's first
  language it's recorded as a step of its `provenance.json` (`{"step": "approval", "what": "text", "lang": …}`); for
  a translation, its sheet's `status` becomes `approved` (`translations/<lang>.json`).
- **Aprobar la publicación en …**: the pictures and the narration are there, and it can go to production. The story
  goes on the shelf (`content/catalog.json`), gratis or suscripción as picked, if it isn't there yet, and the language
  joins its `approved` list. Publishing it is still `story publish production`, when the user asks.

An approval waits in Firestore, pending, until Claude records it in the repo ("Registra las aprobaciones del
estudio"), like a correction:

```
uv run story approvals                  the pending ones
uv run story approvals apply [<id>…]    record them in the repo and mark them recorded (--dry-run: show only)
uv run story approvals reject <id>…     mark them rejected
```

`apply` publishes the studio last, so the website shows it; then look at `git diff content`. Only names go into the
repo, never an email.

## When it's published

The website shows `content/` as it is on this computer, and only what's uploaded to `studio/`: it can't read the repo,
and the originals in the bucket are full-size and private. So **every `story` command that changes `content/` or
uploads to Firebase ends by publishing the studio** (since 2026-12-05, after the website showed Noelia y Coco with no
clips for hours): `story assets`, `story originals push`, `story publish`, `story approvals apply` and `story
corrections approve`, but never with `--dry-run` or `--check`. `--no-studio` skips it (offline, say). When it fails,
the command says so and fails too. It lists the bucket once and uploads only the media that isn't there yet, then
`data.json`, so it takes seconds. Publish it by hand (`story studio publish`) after a change none of those commands
follow, like the editor pass's text.

## Commands

From `tools/`:

```
uv run story studio                  build what the website shows (content/.build/studio/)
uv run story studio publish          build it and upload it (studio/ in the bucket), deleting what it no longer uses
uv run story corrections …           the corrections (above): list, approve, reject
uv run story notes [<story id>…]     the notes (above), per story and page; `notes delete` once they're applied
uv run story briefs …                the pictures' descriptions (above): list, apply
uv run story approvals …             the approvals (above): list, apply, reject
uv run story drafts                  the ideas, the last changed first, with where each one is
uv run story drafts show <idea>      one idea as Markdown (its code, the start of it, or its title): its proposals and its tree
uv run story drafts propose <idea> --file <file>   check proposed trees and put them on the idea (tools/prompts/trees.md)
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
with `Authorization: Bearer owner`; send `data.json` as `application/octet-stream`, since the emulator refuses JSON
bodies over 100 KB, and the placeholder SVGs with a multipart upload that names `image/svg+xml`, or they don't show),
then open http://127.0.0.1:5056/?emulators. The emulator's Google window takes any
email ("Add new account"); `studioTest.signInAs('<email>')` in the console does the same (the rules still let in only
the two accounts: to try it, start the emulators from a copy of `firebase.json` and the rules with a test email's
hash added). The corrections, drafts and approvals commands talk to the emulator with
`FIRESTORE_EMULATOR_HOST=127.0.0.1:8080`, and to a copy of the repo with `STORY_ROOT=<copy>`.
