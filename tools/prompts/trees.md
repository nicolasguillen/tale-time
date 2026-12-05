# Step 0 (from the studio): Trees for an idea

version: 1

The family started an idea on Tale Time Studio (docs/studio.md, "Ideas"): a title, a category, a character and a few lines on what it's about. Propose **two or three decision trees** for it. They go on the idea, on the studio, where the family reads them, picks one and can change it. The story is then written from the tree they picked (the skill, "From a studio idea"). Write nothing in `content/`.

## Input
- The idea: `uv run story drafts show <code or title>` (its title, category, character and what it's about).
- The category's budget: `docs/story-format.md` ("Budgets per category"). `uv run story drafts propose` checks the pages, endings, path lengths and forks per path against it.
- `craft/structures.md` (the arc on every path, the shapes and how each one branches, endings), `craft/values.md` (the values and their fork pairs) and `craft/ages.md` (what the band can follow).
- `outline.md`: its **Shape** and **Choices** rules hold for every tree here, because the outline is written from the tree picked.
- The character's file, if it has one (`content/characters/<id>/`), and `content/stories/*/bible.json`, so a tree doesn't repeat a story that exists.

## Output
A JSON file in the scratchpad (never in the repo):

```json
{ "proposals": [
  { "name": "El charco más grande",
    "summary": "Noelia se viste para la lluvia y busca dónde saltar: dos charcos, dos finales.",
    "start": "p1",
    "nodes": {
      "p1": { "text": "Llueve. Noelia abre su paraguas rojo.", "next": "p2" },
      "p2": { "text": "¿Qué se pone para salir?", "question": "¿Se pone las botas, o el chubasquero?",
              "options": [{ "label": "Las botas", "target": "p3a" }, { "label": "El chubasquero", "target": "p3b" }] },
      "e1": { "text": "¡Splash! Mamá también salta.", "ending": { "kind": "silly", "title": "" } }
    } }
] }
```

- `name`: what sets this tree apart, in a few words (not the story's title, which stays the idea's).
- `summary`: one or two sentences: the problem, the choices and how the endings differ. The family picks from these.
- `nodes`: as the studio's tree has them. A page has `text` and `next`. A fork has `text`, `question` and two `options` (`label`, `target`). An ending has `text` and `ending` (`kind`: happy, cozy, silly or best; `title` empty). Ids are short: `p1`, `p3a`, `e1`. The outline gives them their real slugs later.
- `text` is the page's **beat**: one line, in the idea's language (Spanish), that a grown-up reads in a breath. Not the page's finished words.

## How the trees differ
Each tree is a real alternative, not the same story with other labels:
- A different **shape** or **arc** from `craft/structures.md` (where it splits, where it merges, what the trunk carries), or a different **value** at the forks (`craft/values.md`), as long as the idea allows it.
- Different **choices**: what the child decides, and why both options are fun.
- Different **endings**, each with its kind and its technique from `craft/structures.md`.

Keep the idea's title, category and character, and what the family wrote it's about. If the idea names something (a place, a friend, an object), every tree has it. Only the character and their recurring friend come back from other stories (for Noelia, Coco): every other character and place is new (`seeds.md`, "Seeds for a recurring character").

## Rules
- **Inside the category's budget** on every path: pages, forks per path, endings (`docs/story-format.md`).
- **Every rule of `outline.md`'s Shape and Choices sections:** the first fork by page 3 or 4, never two forks in a row, split then merge back, the choices that lead to the best ending after the last merge, the whole arc on every path, the hero solving the problem, both options fun and never punished, a question that never promises both options, labels of 2–4 words that start differently.
- **Every page leads somewhere and every page is reached** from the first one.
- Nothing scary, no lost child, no real danger (`craft/ages.md`). Original: no existing characters, brands or retellings.

## Putting them on the idea
Run `uv run story drafts propose <code or title> --file <the file>`. It checks every tree (loose ends, pages no path reaches, beats, questions, labels, ending kinds, the budget) and, when all pass, puts them on the idea, replacing any earlier proposals. If it lists problems, fix the trees and run it again, up to three rounds.

Then tell the user in a few lines: each tree's name and how it differs, and that the family picks one on the studio (and can change it there). Stop.
