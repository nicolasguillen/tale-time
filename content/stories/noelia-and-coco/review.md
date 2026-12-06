# Review: Noelia y Coco

**Status:** v1, in Spanish (`story/es.json`, the first language). **Read through and approved by the user on 2026-12-01**, with the judgment calls below as decided. Translated into German and Swiss Standard German on 2026-12-06, drafts waiting for a native read-through (the last two sections); English still to come. Images aren't requested yet (step 5, the shot list); placeholders are in use.

Noelia's **intro story** (plan.md §5): free, inside the app from the first launch, introducing Noelia and Coco. One choice, two endings, no one else in it.

| | |
|---|---|
| Age band | 2–5, the intro budget (10–30 words a page, 4–6 pages a play-through, one fork, two endings) |
| Pages | 9: 6 plain pages, 1 fork and 2 endings. The two-page mud sequence requested on December 4 exceeds the intro limit of 8 pages. |
| Play-throughs | 2, each with 1 fork. The doghouse path has 6 pages. The mud path has 7, one above the intro limit. |
| Endings | *El tesoro debajo de la casita* (happy), *Un baño de burbujas* (silly) |
| Images | 12 (the cover, 9 pages, 2 choice cards), plus the reference sheets of Noelia and Coco |
| Narration | 13 clips per language: the title, 9 pages, the question and 2 labels |
| To read every page and choice | 2 paths: `cd tools && uv run story paths noelia-and-coco` |

## Editor pass

### No merges; the fork heard again after each ending
The story splits once and never merges, so there's no merge page to check. Instead, `p04-fetch` is read again after either ending (the "?" badge goes back to it). It stands on its own: "El mejor truco de Coco es traer la pelota. Noelia levanta la pelota naranja…" says who's there and what's at stake, and its question offers both throws fresh.

### Read-aloud qualities
- Short sentences, one beat a page. Sound words to say along: *¡ñam, ñam!*, *¡Guau, guau!*, *¡plaf!*, *frota, frota, splash, splash*.
- **Say-alongs:** "¡Muy bien, Coco!" after each trick (three times on the doghouse path, twice on the mud path), and Noelia's refrain "¿Qué será? ¡Vamos a ver!" (twice on the doghouse path, once on the mud path).
- **The rule of three:** sit, lie down, then the third trick goes *¡uy!*. The commands are the ones families say to a dog: "¡Coco, sentado!", "¡Coco, acostado!".
- **One step ahead of Noelia:** her big guesses ("¿Se la comió la casita?", "¿un perrito de chocolate?") let the child shout the answer first.

Edited in this pass: on `p01-coco`, a 13-word sentence split in two, and the refrain is now Noelia's own line ("…", dice Noelia), so a child meets it as hers on the first page.

### Choices
- One fork, `p04-fetch`: *Rodando por el pasto* or *Bien alto, hacia arriba*. Two concrete things a card can show (a ball rolling on the grass, a ball high in the sky), so a child who can't read yet can pick by the picture.
- Neither throw is the wrong one: each ends in a small *¡uy!* that Noelia puts right, and both endings are happy. The consequence lands on the very next page.

### Endings
- **El tesoro debajo de la casita** (happy, a celebration): Noelia sweeps out the ball and Coco's secret treasure, a slipper; Coco brings the ball, and the last line is a hug and the third "¡Muy bien, Coco!", so the trick that went *¡uy!* gets its praise.
- **Un baño de burbujas** (silly, a celebration): a bubble bath, Coco snow-white again, then he shakes himself dry all over Noelia. Last line: "Los dos se ríen, mojados y felices."
- Both last lines are warm and final before "Fin.", never a question.

## Heart and shape
- **Value:** responsibility, with friendship along. Shown, never said: whichever way the ball goes, Noelia puts it right herself (the broom, the bath). No ending's last line is a lesson.
- **Shape:** rule of three. Two tricks work; the third goes *¡uy!*.
- **Arc:** impact. Every ending shows what Noelia did: the ball out from under the doghouse, Coco white again.
- **The child picks how:** both throws lead to Noelia helping Coco, in two different ways.

## Safety rubric
It passes: no peril, nobody scolded, no copyable risk (no climbing, nothing thrown indoors, nothing breaks), Coco never in danger, only dog biscuits for him. The bible's "never" list holds. Your call on these:

1. **No grown-up on the page.** Noelia is 6 and plays, sweeps and bathes Coco alone in the garden. The bible keeps Mamá and Papá in the house, in reach, and nothing that happens needs them. *Decided: fine for this intro (the user, 2026-12-01).*
2. **The trouble comes late.** *Decided: it stays on page 5; on the mud path the "¡Uy!" now comes right after Coco jumps into the mud (the user, 2026-12-01).* The craft guide asks for a problem by page 2; here pages 1–3 are a happy game and the *¡uy!* lands on page 5 of 6. For an intro read by two-year-olds, the rule of three builds the expectation instead. The low points (*No llega.*, *¡Uy!*) are on the branches, since a story with one fork and no merge has no shared page after the choice.
*Points 3–5 were left as they are when the user approved the text (2026-12-01).*

3. **The refrain on page 1.** Noelia says "¿Qué será? ¡Vamos a ver!" like someone presenting a show, though she knows Coco's tricks. It's her refrain from the first page, but it isn't a mystery there yet.
4. **"¿un perrito de chocolate?"** is the narrator's question, not Noelia's line, to stay inside the budget. The child gets to shout "¡Es Coco!".
5. **Words to check with readers from other countries:** *splash* (an English sound word, common in Latin American comics; *chap, chap* is the alternative), *marrón* (Mexico says *café*; it's your own word for her eyes), *pasto*, *pantufla*.

## What this story taught us
Added to the prompts (each one's version bumped):
- **`outline.md`:** every consequence happens where it could. A ball thrown in the garden stays in the garden (the ball rolling into the house and under the sofa read as odd).
- **`text.md`:** the words families really say, to a child or to a pet ("¡Sentado!", "¡Acostado!").
- **`craft/ages.md`:** an intro story has a tiny cast, the character and their friend, unless the user asks ("no more than Noelia and Coco").
- Earlier in this story: Spanish is every story's first language (`text.md`, `translate.md`, the `/new-story` skill, AGENTS.md), and the outline's beats are written in it (`outline.md`).

## Your read-through
- [ ] `cd tools && uv run story paths noelia-and-coco`: read both paths aloud, start to end.
- [ ] Read `p04-fetch` again right after each ending: does it still work?
- [ ] Do the last lines land before "Fin."?
- [ ] Decide the five points above.
- [ ] Then approve, and I'll write the shot list (step 5) and the image requests.

## Translation: German (de)

**Status:** draft, translated from Spanish (`story/es.json`) on 2026-12-06, as Germany writes it. A native speaker's read-through of every path is pending; narration in German waits for it. Translated together with Swiss Standard German (next section), which is this same text with *ss* and seven Swiss words.

**The numbers:** 12–37 words a page, 249 in all (Spanish: 11–35, 234). Inside the intro budget of 10–45 on every page.

**Names:** *Noelia* and *Coco* are kept, and **sound as they do in Spanish** (you asked): each has a `pronounce` hint in `translations/de.json`, and the narrator's accent in `content/style/voice.json` says it too.
- *Noelia*: three syllables, **no-E-lja**, stressed on the E. The risk in German is the *oe*, which a reader can take for an *ö* ("Nölia"); the hint says never. German names like *Cornelia* and *Amelia* are stressed the same way, so a German voice should land it.
- *Coco*: **KO-ko**, stressed on the first syllable, as German already reads it.
- The Spanish recording to compare by ear: `audio/es/p01-coco.wav` (Noelia twice, Coco twice). When we record, p01 goes first, and you listen to it before the rest of the batch.

No other names: the story has only Noelia and Coco.

**Refrains and sound words:**
- *¡Muy bien, Coco!* → **"Gut gemacht, Coco!"**, after each trick (three times on the doghouse path, twice on the mud path).
- Noelia's refrain, twisted as in Spanish: p01 **"Was macht er wohl? Los, Coco!"** (*¿Qué hará? ¡Vamos, Coco!*), p05a **"Wo ist er wohl? Komm, wir sehen nach!"** (*¿Dónde estará? ¡Vamos a ver!*). Her German refrain becomes *Was ist das wohl? Komm, wir sehen nach!* (updated in `content/characters/noelia/noelia.md`).
- Coco: **"Wau, wau!"** (*¡Guau, guau!*).
- The commands: **"Coco, Sitz!"**, **"Coco, Platz!"**, what German families say to a dog.
- Sound words: *¡Ñam, ñam!* → *Mjam, mjam!*; *¡plaf!* → *Platsch!*; *Frota, frota, splash, splash* → *Rubbel, rubbel, plitsch, platsch*; *¡Uy!* → *Hoppla!*; *¡Nooo!* → *Neeein!*

**Judgment calls:**
1. **The rule of three counted out:** *Erstes Kunststück*, *Zweites Kunststück*, *Cocos bestes Kunststück* (Spanish: *Primer truco*, *Segundo truco*, *El mejor truco*), and p01 sets it up: *Er kann viele Kunststücke!*
2. **p03 drops "le pide Noelia"** after "Coco, Platz!": the command is plainly hers, as on p02. It's the longest page (37 words).
3. **"den orangen Ball"** (p04) uses the everyday spoken form; *orangefarbenen* is the strict one, but stiff read aloud to a two-year-old. Say if your reader prefers it.
4. **The fork:** *Was macht Noelia mit dem Ball: übers Gras rollen oder ganz hoch werfen?* The labels are **Übers Gras rollen** and **Ganz hoch werfen**; the second one echoes the next page's "Ganz hoch!", as *Bien alto* does in Spanish.
5. **"Hat die Hütte ihn verschluckt?"** (p05a): *swallowed* rather than *eaten* (*¿Se la comió la casita?*), still a silly guess for the child to correct, without a house that eats.
6. **"ein kleiner Schokohund?"** (p06b): like the *Schokohase* every German-speaking child knows at Easter. *Schokoladenhund* is too long for the highlight.
7. **Coco's treat is a "Leckerli"**, the word German dog owners use (the picture shows a bone-shaped biscuit).
8. **The ending titles:** *Der Schatz unter der Hütte* and *Ein Schaumbad*.

**Your read-through:**
- [ ] `cd tools && uv run story paths noelia-and-coco --lang de`: read both paths aloud, start to end.
- [ ] Read `p04-fetch` again right after each ending: does it still work?
- [ ] Decide the judgment calls above.
- [ ] Then approve it on the studio (or tell me), and `"status": "approved"` goes into `translations/de.json`, then `cd tools && uv run story assets`. Narration waits for a German narrator (`docs/audio.md`, "The voices").

## Translation: Swiss Standard German (de-CH)

**Status:** draft, translated from Spanish on 2026-12-06, together with the German above: the same text, written the Swiss way. A native speaker's read-through of every path is pending; narration waits for it. **It's read by a narrator with a Swiss accent** (you asked): Hochdeutsch as someone from German-speaking Switzerland reads it aloud, never dialect (`content/style/voice.json`, `de-CH`).

**The numbers:** 12–37 words a page, 249 in all, the same as the German.

**Names:** as in the German: *Noelia* (no-E-lja, stressed on the E, never "Nölia") and *Coco* (KO-ko), with the same hints in `translations/de-CH.json`. A Swiss voice reads *oe* the same way, so the same p01 listen comes first.

**What's different from the German** (every other word is the same):

| Page | German (`de`) | Swiss (`de-CH`) |
|---|---|---|
| everywhere | *ß* (*großen*, *weiß*) | *ss* (*grossen*, *weiss*); `story check` now warns about any *ß* in a `de-CH` file |
| p02, p03 | ein *Leckerli* | ein *Guetzli* |
| p02, e1 | *fegt* (sweeps) | *wischt* |
| p05a | Komm, wir *sehen nach*! | Komm, wir *schauen nach*! |
| e1 | ein *Hausschuh* | ein *Finken* |
| p05b, p06b | der *Matsch* | der *Schlamm* |
| p06b | ein kleiner *Schokohund* | ein kleiner *Schoggihund* |

**Refrains and sound words:** as in the German, except Noelia's *"Wo ist er wohl? Komm, wir schauen nach!"* (her refrain: *Was ist das wohl? Komm, wir schauen nach!*).

**Judgment calls:**
1. **"Schoggihund"**: *Schoggi* is everyday Swiss Standard German, and the funniest word for a two-year-old; *Schokoladenhund* if your reader wants it plainer.
2. **"ein Finken"** for one slipper, as Swiss families say it (*der Finken*).
3. **"wischen"** for sweeping with the broom, the Swiss word; in Germany it means *to wipe*, which is why the German says *fegen*.
4. **Kept from the German** because Switzerland says them too: *Sitz!*, *Platz!*, *Gut gemacht!*, *Kunststück*, *Hundehütte*, *Schwänzchen*, *Wau, wau!*, *Hoppla!*. No dialect words (*Hündli*, *luege*): the rule in `translate.md` is Swiss Standard German, and the accent does the rest.
5. **The same judgment calls as the German** (1–8 above) hold here too.

**Your read-through:**
- [ ] `cd tools && uv run story paths noelia-and-coco --lang de-CH`: read both paths aloud, start to end, ideally by someone from German-speaking Switzerland.
- [ ] Decide the judgment calls above.
- [ ] Then approve it on the studio (or tell me), and `"status": "approved"` goes into `translations/de-CH.json`, then `cd tools && uv run story assets`. Narration waits for a Swiss narrator (`docs/audio.md`, "The voices").
