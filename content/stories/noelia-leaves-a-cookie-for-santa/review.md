# Review: Una galleta para Papá Noel

**Status:** v1 draft, in Spanish (`story/es.json`, the first language). **Waiting for your read-through**, the one gate that's never skipped. It's in Tale Time Studio too. No translation yet: English and German come after your approval (step 6). The shot list is written (step 5) so you can check the image requests at the same time; no image is made yet.

The first **Principiante** story (ages 2–3): a short circle by the Christmas tree. Only Noelia and Coco; Santa and his reindeer are never seen, only their signs.

| | |
|---|---|
| Category | Principiante, `2-3` (5–20 words a page, 5–7 pages a play-through, 1–2 forks, 2 endings) |
| Pages | 9: 5 plain pages, 2 forks and 2 endings, 17–19 words each, 161 words in all |
| Play-throughs | 4, each 7 pages with 2 forks: about 125 words, a little over a minute of narration at 110 words a minute |
| Endings | *Huellas en la nieve* (happy), *La campanita* (best) |
| Images | 14 (the cover, 9 pages, 4 choice cards), plus the place plate of the Christmas corner; Noelia's and Coco's sheets already exist |
| Narration | 16 clips per language: the title, 9 pages, 2 questions and 4 labels |
| To read every page and choice | 2 paths: `cd tools && uv run story paths noelia-leaves-a-cookie-for-santa` |

## Editor pass

### Merge page

| Merge page | Reached from | What was checked |
|---|---|---|
| `p04-asleep` | `p03a-carrot`, `p03b-apple` | Both branches end with the treat on the plate ("Es para los renos", "¡Al plato otra vez!"), and p04 never says which treat. The picture leaves the plate out (`mustNot`), so neither a carrot nor an apple can show on the wrong path. Coco's tinsel isn't there yet: it comes in the night. |

`p05-crumbs` has one way in. Its plate is empty but for crumbs, whatever was on it, so the morning is the same on all four play-throughs.

### The forks heard again after an ending
- `p06-look` stands on its own: "¿Un conejo gigante se comió la galleta?" says who's there and what's missing, and its last two lines set up both places fresh.
- `p02-reindeer` too: "Noelia pone la galleta para Papá Noel en un platito. ¿Y para los renos?"

### Read-aloud qualities
- One or two short sentences a beat, in a toddler's everyday words: *galleta, plato, zanahoria, manzana, sofá, árbol, ventana, nieve*. No new word to learn.
- Sound words to say along: *¡Mmm!*, *snif, snif*, *¡Guau!*, *¡Uy!*, *tilín, tilín*.
- **Noelia's refrain** grows across the night: whispered half asleep on p04 ("¿Qué será…?"), whole on p05 ("¿Qué será? ¡Vamos a ver!").
- **One step ahead of Noelia:** every child knows who ate the cookie. Noelia guesses a giant rabbit, and the ending pays it off: "¿De conejo? ¡De reno!".
- **Tilín, tilín** is heard in the night and found in the morning (the best ending).
- Edited in this pass: none of the text. In the outline, p06's picture asked for Noelia "imagining a big friendly rabbit" while its `mustNot` kept the rabbit out; she now just grins at her own big idea, finger on her chin.

### Choices
- `p02-reindeer`: *Una zanahoria* or *Una manzana*. Two things a card shows plainly, so a child who doesn't talk yet can still pick. Both are a treat for someone else; the carrot brings Coco's sniff, the apple rolls and Coco stops it with his nose. Neither is wrong.
- `p06-look`: *Por la ventana* or *Debajo del árbol*. Both find a sign that Santa came. The consequence is on the very next page.
- Never two forks in a row: three plain pages come between them on every path.
- **One choice after the last merge.** The craft rule asks for two "right" choices before the best ending, but Principiante has room for one. *La campanita* is the best ending because it pays off the trunk's *tilín, tilín*; both endings are happy. (Now in `outline.md`.)

### Endings
- **Huellas en la nieve** (happy, full circle): hoof prints in the fresh snow under the window. "¿De conejo? ¡De reno! ¡Vino Papá Noel!"
- **La campanita** (best, full circle): a little golden sleigh bell under the tree, the *tilín, tilín* of the night.
- Both close the circle: on page 1 the cookie was Noelia's and she wanted it; now it's "su galleta", Papá Noel's, and he came for it. The last line is Noelia's "¡Feliz Navidad, Coco!": settled and warm before "Fin.", never a question.
- Changed at your note (2026-12-05): both used to end "Noelia ya no tiene galleta… ¡y está feliz!", which sounded weird: it summed up the value instead of ending on a moment.

## Heart and shape
- **Value:** sharing, with kindness along. Shown, never said: Noelia wants the cookie ("Noelia también…") and gives it anyway, and picks a treat for the reindeer. No line says that giving is good: the cookie simply became "su galleta", Papá Noel's, and the story ends on "¡Feliz Navidad, Coco!".
- **Shape:** a circle. It starts and ends by the tree, with the cookie: had it, gave it, happy.
- **Arc:** impact. Every ending shows what the gift did: Santa came and ate it, and left a sign.
- **The low point, on the trunk:** `p04-asleep`, the merge. She waited and waited and fell asleep before he came; then in the morning the cookie's gone. Gentle, as Principiante needs: nothing is lost.
- **The child picks the value:** at p02, two treats for someone else; at p06, two ways to find the answer.

## Safety rubric
It passes: no peril, nobody hurt or cross, nothing scary at night (the lights glow, both sleep smiling, the jingle is soft), no copyable risk (nobody goes out, opens the window, climbs, or touches the lights or a candle), Coco only sniffs, and no grown-up is needed. The bible's "never" list holds. Your call on these:

1. **Snow.** The garden is snowy, seen through the glass. Christmas is in summer in much of Latin America; the snow suits your family and the North, and nothing in the text but *nieve* depends on it.
2. **Santa is real and never seen.** Only signs: the empty plate, the *tilín, tilín*, the hoof prints, the bell. Nobody explains him, and nothing hints he isn't real. No chimney: how he came in is never asked.
3. **The reindeer's treat**, the one exception to Noelia never feeding animals: she leaves it on Santa's plate and never sees, touches or feeds a reindeer.
4. **The bell is a sign, not a present.** No box, no wrapping; its red ribbon is a loop from a harness. A sleigh bell under the tree on Christmas morning also recalls a famous picture book; ours has no box, train or journey, and it answers this story's own *tilín, tilín*. Say if you'd rather have another sign.
5. **Coco's gold tinsel**, from the morning on, is a picture-only joke: the tree has no tinsel, so something passed by in the night. It's never in the text, and nothing depends on it.
6. **"¿Un conejo gigante?"** A big guess for a small child, meant funny and never drawn. The ending answers it at once.
7. **"¡No, Coco! Es para los renos."** What families say to a dog, said with a smile; Coco only sniffs.
8. **Words to check:** *Papá Noel* (your title; Mexico mostly says *Santa Claus*, Chile *el Viejito Pascuero*), *platito*, *migas*.

## What this story taught us
Added to `text.md` (version 9):
- **An ending's last line is a moment, not a summary.** It never sums up the value, even as a feeling ("Noelia ya no tiene galleta… ¡y está feliz!" sounded weird to you): it ends on something that happens or is said (a hug, a greeting, the refrain).

Added to `outline.md` (version 7):
- **Only what the picture can show:** a guess or a wish is never in `visual.present`; say how the character looks while thinking it, and keep the thing out with `mustNot`.
- **The best ending in Principiante:** with one choice after the last merge, the best ending is the one that pays off something the trunk set up, and both endings stay happy or cozy.

## Your read-through
- [ ] `cd tools && uv run story paths noelia-leaves-a-cookie-for-santa`, or in Tale Time Studio: read both paths aloud, from the start to each ending, and the apple page too.
- [ ] Read `p04-asleep` after the carrot page and after the apple page: does it fit both?
- [ ] Read `p06-look` again right after each ending: does it still work?
- [ ] Do the last lines land before "Fin."?
- [ ] Decide the eight points above.
- [ ] Look at the image requests (`content/stories/noelia-leaves-a-cookie-for-santa/REQUESTED_ASSETS.md`).
- [ ] Then approve, and I'll translate it into English and German (step 6).
