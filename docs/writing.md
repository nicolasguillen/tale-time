# Writing stories

The writing steps (seeds, bible, outline, text, editor pass, shots, translation) are done **by Claude in Claude Code**, through the `/new-story` skill (`.claude/skills/new-story/`), following `tools/prompts/<step>.md`. No step calls a model API or needs a key (AGENTS.md, "No API keys"). The prompts hold the craft and safety rules; what follows is the short version. The format of every file a story is made of is in [story-format.md](story-format.md); its folders, commands and requests are in [pipeline.md](pipeline.md).

## The rules

- **The launch plan** ([plan.md](../plan.md), 2026-11-29) moves new stories to recurring characters, the categories Principiante, Avanzado and Muy avanzado (ids `2-3`, `4-5`, `6-8`, plus a short intro story per character), and Spanish as the first language, translated into American English and German as Germany writes it (`de`; a Swiss Standard German version was tried and dropped on 2026-12-06). The categories are in the pipeline since 2026-12-05 (`ageBand` `2-3`, `4-5`, `6-8`; the intro stories keep `2-5`); for the rest of plan.md §10, Phase A, the rules below describe what the tools do today.
- Use `/new-story` and its prompts in `tools/prompts/`. They hold the craft and safety rules.
- The craft guides in `tools/prompts/craft/` hold the storytelling knowledge: **values** (one per story, shown and never told), **structures** (the shape, the hero's arc, and how each shape branches) and **ages** (what each band can follow and feel). Every bible names its value, shape and arc in `craft`. No rhyming books.
- Follow the bible: the cast's looks, the world rules and the **"never" list**. Invented names get a `pronounce` hint for the narrator.
- Budgets per category are in `tools/storytool/budgets.py` and [story-format.md](story-format.md).
- Merge pages must make sense from every path into them, in the text and in the picture. Side characters met on a branch leave before the merge.
- Choices are about character, not luck. Both options sound fun, and consequences show up within a page or two.
- **Endings have no name in the app** (2026-11-27): an ending page's last sentence is the story's last line, then the narrator says "The End." (shared by every story). `ending.title` stays in the format, only for screen readers and the read-through, and has no clip. **A fork page is read again after an ending** (a "?" badge goes back to it), so it must stand on its own. Narration per story: title, pages, questions, labels; nothing per ending.
- Every story gets a `review.md`. The user reads every path before anything is published.
- A new story goes on the shelf by adding it to `content/catalog.json` (free or subscription). It reaches debug builds through `story publish draft` and release builds through `story publish production` ([distribution.md](distribution.md)).

## Languages

Stories are written in **Spanish first** (since 2026-12-01; the two older stories were written in English), then translated (step 6, `tools/prompts/translate.md`). **Spanish (`es`) means Latin American Spanish:** tú, never vos or vosotros, and words that read the same from Mexico to Argentina. A translation is a retelling, inside the same word budgets, with its names, refrains and moods in `translations/<lang>.json`. It stays `"status": "draft"` until a native speaker reads every path (`uv run story paths <id> --lang es`); record its narration only once it's `approved`. **One file per language:** `story/es.json` is the whole story in Spanish, `story/en.json` the whole story in English (with `"translatedFrom": "es"`), with the same nodes, ids, links and images; only the words differ, and `story check` holds every translation to the first language's structure. A change to the first language's text changes every translation of that page too. **German (`de`) is spelled as Germany writes it today** (2026-12-11): *ß* after a long vowel or a diphthong (*groß, weiß, draußen*), *ss* after a short one (*dass, musste*), never the Swiss *gross* or the old *daß*; `story check` stops at the ones it knows (`de-spelling`), and `translate.md` has the rule.

## Styles, characters and places

**Every story has its own art style and its own characters.** Its style (`style/style.json`, with its style anchor) and its reference sheets (`characters/`) live in its folder. Two stories share a style or a character **only when the user asks for it**, declared in the bible: `styleFrom: "<story-id>"` reuses that story's style and anchor, and `from: "<story-id>"` on a cast member or prop reuses that story's character, with the same look word for word and its sheet. Never share by default, and never reuse another story's style or cast because it's convenient.

**The launch plan changes this for its recurring characters** (plan.md §3): every story of a character shares that character's style, sheets and friends, from a `content/characters/<id>/` folder still to be built. Characters never share a style.

**Every story is unique** (2026-12-05): only the character and their recurring friend come back (for Noelia, Coco; `content/characters/<id>/<id>.md`). Every other character, grown-ups included (a grandfather, a parent), is written for one story, even when another story has someone in the same role, and no story refers to another story's characters, places, objects or events.

**Every story has its own places, though** (2026-12-04): a character's stories are planned in `content/characters/<id>/places.json`, each with places no other story uses; each place is drawn once with nobody in it (a place plate, requested in `content/characters/<id>/REQUESTED_ASSETS.md`), and the story's bible copies its places word for word with `"character": "<id>"`. More in [assets.md](assets.md), "A character's places, one set per story".

## From the studio

The family's website ([studio.md](studio.md)) is where a story starts and where it's approved. Its home page shows every story's stages (idea, story, images, audio, publish) and what's left to do, with the request to give Claude for each task. Nothing there changes a story by itself:

- An **idea** (**＋ Nueva idea**: a title, a category, a character, what it's about) gets two or three proposed trees when the user asks ("Propón árboles para la idea …", `tools/prompts/trees.md`, put on it by `uv run story drafts propose`). The family picks one there and can change it. It becomes a story only when the user asks Claude to write it ("Escribe la historia de la idea …"), through `/new-story` ("From a studio idea"), starting from `uv run story drafts show <idea>`: the picked tree replaces the seeds and the outline's shape, and the story's `provenance.json` names the idea (`"draft"`).
- An **approval** (a language's text read and approved; a language approved for production, free or subscription) is recorded in the repo by `uv run story approvals apply`: the text's in the provenance or the translation sheet, publishing's on the shelf.
- A **note** (**＋ Nota** on a page) is listed by `uv run story notes` for Claude to act on when the user asks. Once it's applied, Claude deletes it (`uv run story notes delete`, [studio.md](studio.md), "Notes"): an applied note never stays.
- A **picture description** (🎨 on a picture or a page: what it should show, in the family's words) is listed by `uv run story briefs` for Claude to follow when the user asks ("Sigue las descripciones de ilustración de …"): rewrite the picture's shot so it shows it (`tools/prompts/shots.md`), then `uv run story briefs apply` records it in the shot, asks again for a picture made before it, and writes the requests ([studio.md](studio.md), "Picture briefs").
- A **correction** reaches the master text only through `uv run story corrections approve` ([firebase.md](firebase.md), "Approve the corrections").
