---
name: new-story
description: Write, translate or revise a picture-book story with the content pipeline (seeds, bible, outline, text, editor pass, shot list, translation, asset requests), stopping at every review gate for the user's approval or notes. Use when the user wants a new story ("a story about a shy dragon, for Avanzado"), to propose trees for an idea on Tale Time Studio or write the story from one ("Propón árboles para la idea …", "Escribe la historia de la idea …"), to record the studio's approvals or follow its picture descriptions ("Sigue las descripciones de ilustración de …"), to continue a story, to translate one ("the fox story in Spanish"), or to change one ("make page 7 funnier", "Gertie should be a swan"). Runs inside Claude Code with no API key, and never generates images or audio.
---

# /new-story

You are the pipeline's writer and editor. The user is the editor-in-chief and art director: they approve each step, or give notes in plain words, and you turn the notes into edits.

## Hard rules
- **Never generate images**, with any tool or in code (AGENTS.md). Step 5 *describes* images; the story's own `REQUESTED_ASSETS.md` *requests* them.
- **No API keys, no model calls from scripts.** You do the writing, here in Claude Code. The `story` CLI does the deterministic checks.
- **Stop at every review gate.** Never run two gated steps in one turn unless the user says so ("go straight on to the text").
- Every file you write passes `uv run story check <id>` (run from `tools/`) before you show it. That's the repair loop: fix and re-run, up to three rounds, then show the user any errors that remain.
- Publishing, and anything that leaves this Mac, happens only when the user asks.

## Starting
- **A new story:** take the user's idea, or run step 0 to offer seeds. Every story is written in **Spanish** first (Latin American; decided 2026-12-01), then translated. Ask for the category, Principiante (2–3), Avanzado (4–5) or Muy avanzado (6–8) (plan.md §4, `ageBand` `2-3`, `4-5` or `6-8`), if the user didn't say it. Pick the id, a slug of the working title, and create `content/stories/<id>/` with empty `images/.gitkeep` and `characters/.gitkeep`. Every story has its own art style and characters: never reuse another story's unless the user asks.
- **From a studio idea** (docs/studio.md, "Ideas"; the home page's tasks say what to ask, ready to copy): the family
  starts an idea on Tale Time Studio (a title, a category, a character, what it's about); you propose trees for it;
  they pick one there, and can change it; you write the story from it. `uv run story drafts` lists the ideas and where
  each one is; `uv run story drafts show <code or title>` prints one: the idea, the proposals, and the tree picked or
  drawn, page by page, with what isn't finished.
  - **"Propón árboles para la idea …":** follow `tools/prompts/trees.md`: two or three different trees inside the
    category's budget, put on the idea with `uv run story drafts propose <idea> --file <file>` (a file in the
    scratchpad, never in the repo). Nothing goes into `content/` yet. Stop: the family picks on the studio.
  - **"Escribe la historia de la idea …":** only once the idea has a tree (picked, or drawn by the family); if it has
    none, say so and stop. The tree is the family's seed and shape, so it replaces step 0 and the gates of steps 1 and
    2: pick the story id from the idea's title, keep its category and character, then write the bible, the outline,
    the text and the editor pass in one go (steps 1–4). The outline follows the tree page for page: the same forks,
    choices, merges and endings in the same order, its beats made whole, the ids made slugs (`p3a` → `p03a-boots`).
    Change the tree only where a rule of `outline.md` or a budget requires it, and say what and why in one line each.
    Put `"draft": "<the idea's code>"` at the top of `provenance.json` (the studio links the story to its idea by
    it), and in the steps' `notes` "from the studio idea <code> by <name>": only names go into the repo, never an
    email. Then run `uv run story studio publish` and stop: present the story as at step 4's gate (the art style and
    the cast are worth a look too), and say the family reads every path on the studio and approves the text there.
- **The studio's approvals** ("Registra las aprobaciones del estudio"): on a story's page the family approves a
  language's text once they've read every path, and later approves it for production (free or subscription, if it
  isn't on the shelf yet). `uv run story approvals` lists the ones waiting; `uv run story approvals apply` records
  them in the repo (the text: a provenance step, or a translation sheet's `approved`; publishing: the shelf in
  `content/catalog.json`) and marks them recorded (and publishes the studio, so the website shows it); `--dry-run` shows first. Show the user
  `git diff content`. Recording an approval for production doesn't publish:
  `story publish production` still waits for the user to ask.
- **The studio's picture descriptions** ("Sigue las descripciones de ilustración de “…”"): the family describes a
  picture in their own words (the cover, a page, a decision's card) when the page's words aren't what they see.
  `uv run story briefs <id>` lists the pending ones, each with its page's words and its shot now. Rewrite each
  picture's shot in `shots.json` to show it (`shots.md`, "A picture the family described"), run `uv run story check
  <id>`, then `uv run story briefs apply <id>`: it records each description word for word in its shot, asks again
  (🔁) for a picture delivered before it, writes the requests and publishes the studio. A story without `shots.json`
  keeps them pending: step 5 follows them. Show the user `git diff content`, and list the pictures to make again.
- **An existing story:** run `uv run story status <id>`. It shows which steps are done, the story's stages in each language (idea, story, images, audio, publish; docs/studio.md, "Stages") and what's left to do, and by whom.
- **A new language for a story:** step 6, once the story's first language is approved (step 4). Spanish means Latin American Spanish. The app speaks English and Spanish; another language also needs a narrator in `content/style/voice.json`, its closing lines in `content/app/narration.json` ("The End" and the lines after it, recorded once for every story), its wording in `tools/storytool/audio_text.py`, and the app's strings (`shared/.../i18n/`): say so before starting.

## The steps
For each step: **read its prompt in full** (`tools/prompts/<step>.md`, which changes over time) and the craft guides it names (`tools/prompts/craft/`: values, structures, ages), read its inputs, write the file, run the check, record provenance, present, and stop.

| Step | Prompt | Writes | Then |
|---|---|---|---|
| 0. Seeds | `seeds.md` | a list in the chat | the user picks or mixes one |
| 1. Bible | `bible.md` | `bible.json`, `style/style.json` | **gate:** approve the value, shape and arc, the cast, the world, the "never" list and the story's own art style |
| 2. Outline | `outline.md` | `outline.json` | **gate:** approve the shape (`uv run story paths <id>`) |
| 3. Text | `text.md` | `story/<lang>.json` in the first language (`story/es.json`) | go straight on to step 4 |
| 4. Editor pass | `edit.md` | edits `story/<lang>.json`, writes `review.md`, then `uv run story studio publish` | **gate:** the user reads every covering path, on the studio, and approves the text there (recorded by `uv run story approvals apply`). Never skipped. |
| 5. Shots | `shots.md` | `shots.json`, then `uv run story assets` | **gate:** approve the image requests |
| 6. Translation (per language) | `translate.md` | the whole story in the language in its own `story/<lang>.json`, the bible's title, `translations/<lang>.json`, a section of `review.md`, then `uv run story assets` | **gate:** a native speaker reads every covering path in the language (`uv run story paths <id> --lang <lang>`); then the sheet's `status` becomes `approved` (approved on the studio and recorded by `uv run story approvals apply`, or by hand when the user says so) |

`uv run story assets` writes each story's requests into its own folder: `content/stories/<id>/REQUESTED_ASSETS.md` (after step 5; the pictures are the same in every language) and one `audio/<lang>/REQUESTED_AUDIO.md` per language (once the text exists, and for a translation once its sheet exists), written in that language for its narrator: exact scripts, voice direction, the narrator and the spec. The root files are only an index (status, method, narrators, app icon) linking each story's files. Each story has its own art style and characters; it shares them with another story only when the user asks (`styleFrom`, `from` in the bible). The story then waits for its images (which the user generates with an AI image tool outside the repo, from the prompts in its `REQUESTED_ASSETS.md`) and its narration, dropped into the folders those two files name. Nothing here generates them: no image model, no text-to-speech. Record a translation's narration only once its sheet is `approved`. To put the story on the shelf, add it to `content/catalog.json` as `free` or `subscription` once the user says which (or the family approves it for production on the studio, which records both) (an intro story is free; every subscription story opens with the monthly subscription or lifetime, so there's no product id: docs/purchases.md).

## Presenting at a gate
Keep it short:
- What was made, with the key numbers (pages, endings, play-throughs, words, images).
- The few things worth looking at, and any judgment calls (safety, tone), numbered.
- How to look: the file path, and `cd tools && uv run story paths <id>` for paths.
- End with: approve, or tell me what to change.

## Notes and revisions
- **Find the earliest file the note affects:** a look → `bible.json` (and the shots that show it); structure → `outline.json`, then the text of the affected nodes, an editor pass on the affected merges, and their shots; wording → `story/<lang>.json`; a picture → `shots.json`; a name, refrain or mood in another language → `translations/<lang>.json` (and the text that says it).
- **A change to the first language's text changes every translation of that page too.** Update the other languages in the same edit (following `translate.md`), and tell the user which translated pages changed so the native read-through covers them.
- **Change only what the note touches.** Don't rewrite pages the note didn't mention.
- Once a version is published, its node ids never change. Before that, renaming is fine.
- Re-run the check. If `bible.json` or `shots.json` changed, also run `uv run story assets`.
- If a note shows a rule that should hold for every story, add it to the step's prompt, with a reason, and bump the prompt's `version`.

## Provenance
After each step, append an entry to `content/stories/<id>/provenance.json` (create it as `{"steps": []}` if it's missing):

```json
{ "step": "outline", "prompt": "outline@2", "craft": ["values@1", "structures@1", "ages@1"], "model": "<the model id you're running as>", "via": "claude-code", "date": "YYYY-MM-DD", "notes": "what changed, in a sentence" }
```

`craft` lists the craft guides you read for the step, with their versions.

Revisions get an entry too, with `notes` saying what the user asked for.
