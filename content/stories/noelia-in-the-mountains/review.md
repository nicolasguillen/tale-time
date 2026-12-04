# Review: En la montaña con Noelia

**Status:** v1, Spanish (Latin American), the first language. **Approved by you on 2026-12-04** after your read-through (revised on your notes: no two choices in a row, no "primero", and a page-by-page check that every line makes sense). All 18 pictures are delivered (made by Codex from the story's [REQUESTED_ASSETS.md](REQUESTED_ASSETS.md), reviewed by Claude), and remade after your notes on the first ones: each page now has its own spot and view as they climb, the lake is seen from above, and Papá is a head taller than Lucía. Next: your look at the pictures on Tale Time Studio. The Spanish narration can be recorded whenever you ask (`audio/es/REQUESTED_AUDIO.md`).

It's on the shelf as a **subscription** story (`content/catalog.json`), approved in Spanish (`"approved": ["es"]`): it can go to production once every picture is delivered, and only when you ask for `story publish production`. It reaches debug builds at the next `story publish draft`.

| | |
|---|---|
| Category | Avanzado (ages 4–5), written in band `3-5` until the pipeline has the categories |
| Pages | 11 (5 pages, 3 forks, 3 endings), 34–40 words each, 423 words in all |
| Words | 192 different words, short sentences. New words, each made clear by the page: *guardaparques* (the picture's uniform), *zigzag* (the trail in the picture), *marmota*, *lupa*, *binoculares* |
| Play-throughs | 6: the watermelon ending in 6 pages with 2 forks, the other two in 8 pages with 3 forks |
| Endings | best (Desde arriba), cozy (Un mar de nubes), silly (La sandía de la cima) |
| Images | 18 (cover, 11 pages, 6 choice cards), all delivered. Papá's and Lucía's sheets are this story's; Noelia and Coco come from *Noelia y Coco*; the three place plates (alpine-meadow, mountain-lake, summit) are references for the look only, each page with its own view |
| To read every page and choice | 3 paths |

## The shape

```
p01 → p02 ◆ ─┬─ Seguir el tolón ── p03a ─┬─ p04 zigzag → p05 ◆ ─┬─ Merendar con Papá ──────────────────── e1 (silly)
             └─ Buscar el silbido ─ p03b ─┘   (low point)  cima  └─ Explorar con la lupa ─ p06 → p07 ◆ ─┬─ Usar los binoculares ─ e3 (best)
                                                                                   flores  ratito └─ Mirar las nubes ─────── e2 (cozy)
```

- **Every two forks have a page between them.** The first fork at the top leads either straight to the snack ending, or to a page (the flowers) and then the last fork.
- **The stone is on every path.** Noelia adds her stone on `p05-top`, before the choice, so the question promises nothing it can't keep: "¿Qué hace Noelia ahora: explorar la cima con su lupa, o merendar con Papá?"
- **The only eating in the story is Papá's watermelon,** after *Merendar con Papá*. There's no picnic: on the way up they pass a lake (`p04`, "Más arriba, junto a un lago…"), and that's all. The lesson that you don't leave trash on a mountain is in the watermelon ending ("¿Y las cáscaras? ¡A la mochila!").
- **Labels start differently** at every fork: *Seguir el tolón / Buscar el silbido*, *Explorar con la lupa / Merendar con Papá*, *Usar los binoculares / Mirar las nubes*.

## Editor pass

### Sense check, page by page (your note: the picnic that never happened)
I read every path from p01 the way a child hears it, and checked what each page refers back to. Fixed:
- **p04:** "Después del pícnic en el lago" referred to a picnic no page showed. Now: "Más arriba, junto a un lago, el sendero sube en zigzag, porque la cuesta es empinada."
- **p03b:** a marmot whistled and nothing happened, then Papá whistled and they all hid. Now the marmot sees them and whistles, and the others dive into their burrows. Papá whistles back "to say hello", and the last one dives too: "¡Uy! Perdón." So Noelia sees the same thing twice before she works it out: "¡El silbido quiere decir cuidado!"
- **p03a:** "the farmer *knows* where each cow is" skipped the reason. Now he *hears* where each one is ("oye"), and Noelia asks "¿*Son* para bailar?" instead of just "¿Para bailar?".
- **e2:** Papá said "Ahora sí… ¡llegamos!" right after Lucía's "Pronto bajamos", long after they'd reached the top. Now he finishes his joke of the day proudly: "¿Ves? ¡Te dije que ya casi llegábamos!"
- **e3:** the clouds "opened" so Noelia could see the lake and the meadow. That would mean they'd walked up through the clouds, on a sunny day. Now the clouds are far below, around the foot of the mountain. Through the binoculars she sees the lake and the meadow down the slope, "¡y hasta las vacas!" (binoculars bring far things closer). Then "¡Ahí empezamos!".
- The bible's day no longer has a picnic at the lake. Papá's backpack holds "their water and snacks" (and the watermelon).

### Merge pages

| Merge page | Reached from | What was checked |
|---|---|---|
| `p04-zigzag` | `p03a-bells`, `p03b-whistle` | The cows and the marmots stay in the meadow, and neither is in the zigzag's picture (`mustNot`). "Más arriba, junto a un lago" follows both. The magnifying glass is back in Noelia's pocket on both paths. |

### Also fixed earlier (still true)
- **p01:** Noelia wonders ("¿Habrá un castillo?"). Papá puts on his *mochila enorme*, which sets up the watermelon.
- **p03a, p03b:** each follows the sound from the choice. The discovery line is Noelia's by name, because Lucía never just tells.
- **p04 (the low point)** turns: "Noelia se ríe y sigue."
- **e2:** golden afternoon, not a pink sunset, so they're home before dark.
- **The forks** (p02, p05, p07) each say who's there and where, so they make sense heard again after an ending. Papá is standing on p07, so he can sit down in e2.

### Read-aloud qualities
- One beat per page. Page-turn questions: "¿Qué será?" on p02 leads to the cows or the marmots, and "¡Un ratito más!" on p07 leads to the last choice.
- Sound words: *tolón, tolón; ¡fiiiu!; ¡FIIIU!; ¡pop, pop, pop!*
- **Noelia's refrain**, "¿Qué será? ¡Vamos a ver!", is on p01 and p02, and turns into "¡Vamos a ver… otro día!" at the end of the best ending.
- **Papá's running joke**, "¡Ya casi llegamos!", comes before they've started (p01) and puffed out on the zigzag (p04). It pays off with the watermelon that made him puff (e1) and with "¿Ves? ¡Te dije que ya casi llegábamos!" (e2).
- **Lucía's refrain**, "¡Ojos abiertos, oídos atentos!", is on p02, and "¡Ojos abiertos!" comes back in e3.

### Choices
- **p02** *Seguir el tolón / Buscar el silbido*: curiosity about something you can nearly see, or something hidden. Each leads to a true fact Noelia works out.
- **p05** *Explorar con la lupa / Merendar con Papá*: look closer, or celebrate with Papá. The snack ends the story funnily, after the stone, with no penalty.
- **p07** *Usar los binoculares / Mirar las nubes*: look farther, or rest and wonder.
- The **best ending** takes two choices after the last merge: *Explorar con la lupa*, then *Usar los binoculares*.

## Heart and shape
- **Value:** curiosity, with caring for nature along. It's shown, never stated: Noelia asks, guesses and works things out, and nobody praises her for being curious. No ending's last line is a moral.
- **Shape:** a quest, to see what's at the top. The question (a castle?) is on page 1 and the answer on p05. Each stop gives a true fact Noelia works out herself:
  - the bells let the farmer hear where each cow is;
  - the marmot's whistle means "careful!";
  - the trail zigzags because the slope is steep;
  - the tower is built by walkers, one stone each.
  - Then, depending on the path: nothing gets thrown away on a mountain (e1), or flowers up high grow low, out of the wind (p06), and you start down in time to be home with daylight (p07).
- **Low point on the trunk:** `p04-zigzag`, "Ya no puedo…", the last merge, which every path reaches. Lucía gives a tip, not a rescue.
- **Realization arc:** the castle she guessed turns out to be "un castillo de todos", with her own stone on it on every path. In the best ending she sees from above where she started.

## Safety rubric
It passes, and the bible's "never" list holds:
- Nobody leaves the trail, climbs, touches or feeds an animal, picks a flower or goes into the water.
- Coco is always on his leash, and nothing is left behind.
- There are no edges or drops and no dark: p07 says out loud that they start down in time.
- Papá's mistakes are funny and harmless.

I'd like your call on these:

1. **Papá whistles at the marmots (p03b).** After the first warning, he whistles back "to say hello" and sends the last one under too. He says sorry, and they wait quietly until the marmots come back. Keep it, or should he only *nearly* whistle?
2. **The stone on the tower (p05).** Noelia adds a stone from the summit to the cairn, from the ground, on every path. It's an old Alpine walkers' custom, but some parks ask people not to move stones.
3. **The trash lesson is only in the watermelon ending.** The other paths get the flowers and "home with daylight" instead. Fine, or should "todo lo que sube, baja" come back on the trunk?
4. **The flowers on p06 aren't in the summit's place plate.** The plate is short grass, flat stones and the tower. The picture will be a close-up near the ground with a few tiny pink flowers added (the lake's plate already has the same pink cushion flowers). I'll ask for that in the shots.
5. **Lucía tells one fact herself** (p05: each walker adds a stone). Everywhere else Noelia works it out, and Lucía only adds a second fact (p06: "Y así no pasan frío").
6. **Coco's leash is in Noelia's hand**, even on the steep zigzag. The pictures show it, and the text never mentions it.
7. **Words chosen to read the same across Latin America:** *granjero*, *guardaparques*, *merendar*, *lupa*, and "¿Y las cáscaras? ¡A la mochila!" instead of naming a trash can (*basurero*, *bote*, *tacho* and *caneca* differ by country).
8. **Pages at the top of the budget.** Six of the eleven are at 40 words, the maximum for this band.

## What this story taught us
- **Read every path in order and check it makes sense**, again after any change to the structure: nothing refers to a page that isn't there, nobody contradicts the page before, and causes work as they do in the world. Added to the editor's checklist in `tools/prompts/edit.md` (version 5), with this story's mistakes as examples.
- **Never two forks in a row**, so the child sees what a choice did before the next one. In `tools/prompts/outline.md` since version 6. *Noelia y la ardillita* does have one (p10 leads straight to the p11a/p11b forks). It's published, so I've left it alone.
- **A question never promises both options** ("primero…") when one of them ends the story. Anything every ending needs goes on a page before the fork. In `outline.md` since version 6.
- **An ending's light must let everyone get home safely:** a sunset on a mountaintop means walking down in the dark. In `outline.md` since version 5.
- **Every page shows somewhere new, and a journey shows progress.** The first pictures copied the place plates, so a walk up a mountain looked like standing still; a calm lake mirrored the peaks but not the people at its edge; and Papá shrank next to Lucía. Each shot now names its own spot and view, the prompts say a plate is only a reference for the look, and the bible gives the heights. In `tools/prompts/shots.md` (version 3), `docs/assets.md`'s checks and `story assets`' prompts.
- **In a story that teaches, the hero's discovery line needs her name.** After "Lucía señala:", an unattributed "¡Ah! …" reads as the guide's answer.

## Your read-through
- [ ] Read the 3 covering paths on [Tale Time Studio](https://tale-time-studio.web.app), or with `uv run story paths noelia-in-the-mountains` from `tools/`
- [ ] Read p03b aloud (the two whistles) and the top of the mountain (p05, p06, p07) for rhythm
- [ ] Decide the eight points above
- [ ] Approve, or give notes in plain words
