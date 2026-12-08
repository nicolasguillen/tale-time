# Review: Esperando a Papá Noel

**Status:** v1 draft, in Spanish (`story/es.json`, the first language). **Waiting for your read-through**, the one gate that's never skipped. It's in Tale Time Studio too. No translation yet: English and German come after your approval (step 6). No image is made yet.

**Revised on 2026-12-08 from Sandra's review on the studio.** The text of every page is hers: three corrections approved (p02, p04, p06; her earlier p02 correction was rejected in favour of her later one), and her notes for p01, p03a, p03b, p04, p05 and both endings applied as written. Only the mechanics were touched: the opening ¡ and ¿, quotation marks, spaces, "…", "a lo lejos" (written "a los lejos") and "las galletas" on p06 (there are several cookies now). The title is now **Esperando a Papá Noel** (it was *Una galleta para Papá Noel*), and the story is **Avanzado**: its text is too long for Principiante. A category follows the length of the text, not its shape, so the story keeps its 9 pages and 2 endings; `story check` now only warns when a story has less than its category's range (`docs/story-format.md`, "Budgets per category").

| | |
|---|---|
| Category | Avanzado, `4-5` (20–50 words a page). Its shape is smaller than Avanzado's usual (10–20 pages, 3–4 endings): warnings only |
| Pages | 9: 5 plain pages, 2 forks and 2 endings, 15–37 words each, 243 words in all, 111 different words |
| Play-throughs | 4, each 7 pages with 2 forks: 173–194 words, under two minutes of narration |
| Endings | *Huellas en la nieve* (happy), *La campanita* (best) |
| Images | 14 (the cover, 9 pages, 4 choice cards), plus the place plate of the Christmas corner; Noelia's and Coco's sheets already exist |
| Narration | 16 clips per language: the title, 9 pages, 2 questions and 4 labels. None recorded yet |
| To read every page and choice | 2 paths: `cd tools && uv run story paths noelia-leaves-a-cookie-for-santa` |

## Editor pass

### Merge page

| Merge page | Reached from | What was checked |
|---|---|---|
| `p04-asleep` | `p03a-carrot`, `p03b-apple` | Both branches end on "¡No, Coco! Son para los renos", and p04 never says which treat. The picture leaves the table out (`mustNot`), so neither carrots nor apples can show on the wrong path. |

`p05-crumbs` has one way in. Only crumbs are left on the plate, and the treat is gone, whatever it was, so the morning is the same on all four play-throughs.

### The forks heard again after an ending
- `p06-look` stands on its own: the giant rabbit, the missing cookies, and both places to look.
- `p02-reindeer` ("Noelia le pregunta a Coco. ¿Y para los renos?…") leans a little on page 1's cookies for Santa when it's heard again after an ending. Your call (point 6).

### Read-aloud qualities
- Sound words to say along: *snif, snif* (twice), *tilín, tilín* (in the night and again in the best ending), *¡Nooo!*
- **The running joke:** "¡No, Coco!" on p01 and on both p03 pages: Coco wants everything, and gets told no with a smile.
- **Noelia's refrain** is now "¡Vamos a ver, Coco!" (p05), and again on p06 ("Coco, ¡vamos a ver!").
- **One step ahead of Noelia:** every child knows who ate the cookies. Noelia guesses a giant rabbit, and the window ending answers it: "¿Son de conejo? ¡¡Nooo!!"
- The little bell heard far away on p04 is found under the tree in the best ending.

### Choices
- `p02-reindeer`: *Zanahorias* or *Manzanas*. Two things the cards show plainly (three carrots, two apples). Both are a treat for someone else; neither is wrong.
- `p06-look`: *Por la ventana* or *Debajo del árbol*. Both find a sign that Santa came, on the very next page.
- Never two forks in a row: three plain pages come between them on every path.

### Endings
- **Huellas en la nieve** (happy, full circle): hoof prints in the snow under the window, of reindeer, not of a rabbit.
- **La campanita** (best, full circle): a little golden bell under the tree, the *tilín, tilín* of the night.
- Both end on Noelia's "¡Feliz Navidad, Coco!": settled and warm before "Fin.", never a question.

## Heart and shape
- **Value:** sharing, with kindness along. Noelia prepares the cookies for Papá Noel, says no to Coco, and fetches a treat for the reindeer. Nothing says that giving is good.
- **Shape:** a circle, by the tree from Christmas Eve to Christmas morning.
- **Arc:** impact. Every ending shows that Papá Noel came for the cookies.
- **The low point, on the trunk:** `p04-asleep`, the merge: she waits and waits, and falls asleep before he comes.

## Safety rubric
It passes: no peril, nobody hurt or cross, nothing scary at night, no copyable risk (nobody goes out, opens the window, climbs, or touches the lights), and no grown-up is needed. The bible's "never" list holds. The earlier points still stand (snow at Christmas, Santa real and never seen, the reindeer's treat, the bell as a sign and not a present, Coco's tinsel, the giant rabbit, *Papá Noel*). New with this text, all kept as Sandra wrote them:

1. **Chocolate and Coco.** Coco wants a chocolate cookie and Noelia says no. Chocolate is bad for dogs, so that "¡No, Coco!" is just right.
2. **"de la nevera" (p03a).** The story's Spanish is meant to read the same from Mexico to Argentina, where a fridge is mostly a *refri* or a *heladera*. "de la cocina" would avoid it.
3. **"Sólo" (p05).** The accent is optional and no longer recommended by the RAE ("Solo hay migas"). It reads aloud the same either way.
4. **"dice Noelia feliz"** right after "¡Feliz Navidad!" (p05), and "exclama Noelia feliz" on p03a: the same word close together.
5. **"¡¡Nooo!! ¡¡¡Son de renos!!!"** (e1): Sandra's doubled and tripled marks are kept, with their opening ¡.
6. **p02 is 15 words,** under Avanzado's 20 (a warning only), and leans on page 1 when it's heard again after an ending (above).
7. **The magnifying glass** is no longer in the text. It stays in Noelia's hoodie pocket in the pictures, as in her other stories.

## What this story taught us
Added to `outline.md` (version 8), and to `story check`:
- **A category follows the length of the text, not the shape.** Never add a page, a fork or an ending only to reach a category's minimum: being under its range is a warning, being over it an error.

## Your read-through
- [ ] `cd tools && uv run story paths noelia-leaves-a-cookie-for-santa`, or in Tale Time Studio: read both paths aloud, and the apple page too.
- [ ] Read `p04-asleep` after the carrot page and after the apple page: does it fit both?
- [ ] Read `p02-reindeer` and `p06-look` again right after each ending: do they still work?
- [ ] Decide the seven points above.
- [ ] Look at the image requests (`content/stories/noelia-leaves-a-cookie-for-santa/REQUESTED_ASSETS.md`): chocolate cookies, three carrots, two apples.
- [ ] Then approve on the studio, and I'll translate it into English and German (step 6).

## Translation: American English (en)

**Status:** draft, translated from the approved Spanish on 2026-12-08 (`translate@4`). Waiting for a native speaker to read every path in English. Its narration waits for that.

**The numbers:** 16–39 words per page, 256 in all (Spanish: 15–37, 243). p02 is 16 words, under Avanzado's 20, like the Spanish (a warning only).

**Names:**
- Kept: **Noelia** (noh-EH-lyah, never noh-eh-LEE-ah) and **Coco** (KOH-koh), with the same pronunciation hints as *Noelia and Coco*.
- Adapted: Papá Noel → **Santa**, the word American children use (a role takes the language's own word).
- Title: ***Waiting for Santa***. Ending titles: *Footprints in the Snow*, *The Little Bell*.

**Refrains and sound words:**
- Noelia: **"Let's find out, Coco!"** (p05), and on p06 "Coco," says Noelia, "let's find out!". It's how she says "¡Vamos a ver!" in *Noelia and Coco*'s English.
- The running joke: **"No, Coco!"** on p01, p03a and p03b, the same each time ("No, Coco! They're for the reindeer").
- tilín, tilín → ***jingle, jingle*** (p04, e2); snif, snif → *sniff, sniff*; ¡¡Nooo!! → *Nooo!!*, with Sandra's doubled and tripled marks kept.

**Judgment calls:**
1. **p02 puts Noelia's question in quotes.** The Spanish has none ("Noelia le pregunta a Coco. ¿Y para los renos?…"); in English it read like the narrator asking.
2. **"Who could have eaten the cookies?"** (p05). The Spanish "las" is clear, but "them" right after "only crumbs" sounded like the crumbs. p06 then asks "Did a giant rabbit eat the cookies?": the repeat is on purpose.
3. **"Footprints… rabbit prints… reindeer prints"** (e1) for "huellas… de conejo… de renos".
4. **"Noelia shouts happily"** (p03a) for "exclama Noelia feliz": "cries" could sound like crying.

**Your read-through (English):**
- [ ] Read the 2 covering paths in English (`uv run story paths noelia-leaves-a-cookie-for-santa --lang en`, from `tools/`), or on the studio
- [ ] Decide the points above
- [ ] Approve on the studio (recorded by `uv run story approvals apply`), or give notes in plain words

## Translation: German (de)

**Status:** draft, translated from the approved Spanish on 2026-12-08 (`translate@4`). Waiting for a native speaker to read every path in German. Its narration waits for that.

**The numbers:** 15–42 words per page, 258 in all (Spanish: 15–37, 243). p02 is 15 words, like the Spanish (a warning only). The longest words are *Weihnachtsmann* (14 letters) and *Heiligabend*; *Schokoladenkekse* became *Schokokekse*.

**Names:**
- Kept: **Noelia** (no-E-lja, never Nölia) and **Coco** (KO-ko), with the same pronunciation hints as *Noelia und Coco*.
- Adapted: Papá Noel → **der Weihnachtsmann**, the one with the reindeer and the sleigh.
- Title: ***Warten auf den Weihnachtsmann***. Ending titles: *Spuren im Schnee*, *Das Glöckchen*.

**Refrains and sound words:**
- Noelia: **"Komm, wir sehen nach, Coco!"** (p05), and on p06 "Coco", sagt Noelia, "komm, wir sehen nach!". It's her "Komm, wir sehen nach!" from *Noelia und Coco*.
- The running joke: **"Nein, Coco!"** on p01, p03a and p03b ("Nein, Coco! Die sind für die Rentiere").
- tilín, tilín → ***klingeling, klingeling*** (p04, e2); snif, snif → *schnüffel, schnüffel*; ¡¡Nooo!! → *Neeein!!*.

**Judgment calls:**
1. **Weihnachtsmann, not Christkind.** In many German families, the south above all, the Christkind brings the presents, but it has no reindeer and eats no cookies; the Weihnachtsmann is known all over Germany.
2. **Cookies left out for him** aren't a German custom. The story shows it plainly, so I kept it as it is.
3. **Christmas morning.** German children usually get their presents on Heiligabend evening (the Bescherung). Here everything happens overnight and is found on the morning of the 25th, "Frohe Weihnachten!" included, as in the Spanish.
4. **Riesenhase** (p06) and **Hase** (e1) for "conejo": what children say, rather than *Kaninchen*.
5. **Karotten**, not *Möhren*: both are understood everywhere, and *Karotten* is the more common word across Germany.
6. **p02 puts Noelia's question in quotes**, and **p05 names the cookies** ("Wer hat die Kekse wohl aufgegessen?"), as in English.

**Your read-through (German):**
- [ ] Read the 2 covering paths in German (`uv run story paths noelia-leaves-a-cookie-for-santa --lang de`, from `tools/`), or on the studio
- [ ] Decide the points above
- [ ] Approve on the studio (recorded by `uv run story approvals apply`), or give notes in plain words
