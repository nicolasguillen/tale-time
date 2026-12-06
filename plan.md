# Tale Time — Launch Plan

> Living document, written 2026-11-29. It replaces the first plan, now archived in [docs/archive/plan-v1.md](docs/archive/plan-v1.md). The old plan still explains the reasoning behind what's built (the reader, the page turn, the story format, the pipeline steps, distribution, privacy). This one changes **what we make** and **how the shelf sells it**. Where the two disagree, this one wins.
>
> Companion documents: [docs/audio.md](docs/audio.md) (narration, made with ElevenLabs) and [docs/assets.md](docs/assets.md) (pictures, made with ChatGPT).

## 1. In short

- **Recurring characters.** Two are planned to start, more later. We don't know them yet: designing the first one is the first piece of content work (§3).
- **Three categories**, named for now **Principiante**, **Avanzado** and **Muy avanzado**, for ages about 2–3, 4–5 and 6–8 (§4). Each story is written for one category.
- **The launch is the first character only**: its **intro story** (very short, one choice, **free**, **shipped inside the app**, introducing the character and teaching how the app works, §5) and its **first story in each category**, opened by a **monthly subscription** (4.99) or **lifetime** (29.99, paid once), either of which opens every story but the free intros (decided 2026-12-04, instead of a one-time purchase per story: [docs/purchases.md](docs/purchases.md)). Four books.
- **The first release sells nothing** (decided 2026-12-05): every story on the shelf is free, there are no in-app purchases, and the app goes in **Apple's Kids category**. The subscription is built and stays in the code, off; a later version turns it on, still in the Kids category ([docs/purchases.md](docs/purchases.md), "Off in v1").
- **Three languages.** **Spanish** (Latin American) is the core: every story is written in it first, and the launch needs it. **English** (American) and **German** are translated from it, German in two versions (decided 2026-12-06): as Germany writes it (`de`, with *ß*) and **Swiss Standard German** (`de-CH`: *ss*, Swiss words, and a narrator with a Swiss accent). All are planned for every story from the start, and each ships as soon as it's approved and narrated. The launch doesn't wait for them (§8).
- **The shelf gets a new look**, organized by character and category (§6).
- **Narration** is made with the ElevenLabs connector ([docs/audio.md](docs/audio.md)). **Pictures**, now called **assets**, are made with Codex’s image tool or in ChatGPT ([docs/assets.md](docs/assets.md)). Both are made outside the repo, and only when you ask. Nothing in the repo generates either.

The launch shelf, 4 books (all free in the first release; which ones the subscription opens later is decided then: a story free in the first release stays open on the devices that have it):

| | Intro (free, in the app) | Principiante | Avanzado | Muy avanzado |
|---|---|---|---|---|
| **First character** | 1 | 1 | 1 | 1 |

**After the launch:** the second character (its intro story and a story in each category), then more stories per category for each character, then more characters.

## 2. What changes, and what stays

| | First plan | Launch plan |
|---|---|---|
| Who's in a story | Each story has its own cast and its own art style | **Recurring characters.** Every story of a character shares its look, art style, reference sheets, friends and world. Side characters can still be one story's own |
| Age bands | 3–5, 4–7, 7–10 (4–7 by default) | **Principiante (2–3), Avanzado (4–5), Muy avanzado (6–8)** |
| Languages | Written in English, translated to Spanish | **Written in Spanish**, translated into **English and German** |
| The launch shelf | *The Fox and the Lantern* free, *Noelia* paid, nothing inside the app | **The first character: 1 free intro story inside the app, 3 stories** to download, free in the first release |
| Selling | Each paid story bought once, on its own | **Nothing in the first release** (2026-12-05); after it, **a monthly subscription or lifetime** opens every story but the free intros (2026-12-04) |
| Narration | English with Gemini, Spanish with ElevenLabs | **ElevenLabs for every language**, through the connector |
| Pictures | ChatGPT or the GPT Image API | **ChatGPT**, and they're called **assets** |
| The shelf | One wooden bookshelf, every book in catalog order (two tabs, My Books and Store, until 2026-12-04) | **By character and category** |
| The website | English | **Spanish, English and German** |

**What stays:** no runtime AI in the app; collect nothing about the child; RevenueCat for what's sold (the subscription, once it's on sale), behind the parental gate; the reader, the page turn and the end of a story; the story format, with node ids that never change; the draft and production channels; delivered originals kept in Firebase, not in git; no text in pictures; and you read every path, look at every picture and hear every clip before a story is published.

## 3. The characters

We don't know them yet. Each one is designed once, before any of its stories, and approved at a review gate like a story's bible. The launch needs only the first; the second is designed after the launch, to differ from the first.

**What makes a good series character for ages 2 to 8:**

- A **simple, bold silhouette** and one signature color or item, so they read at the size of a book on the shelf and on a 2-year-old's tablet.
- A **want that comes back** in every story (to explore, to help, to make things), and a small, warm flaw that gives stories somewhere to go.
- A **refrain** a child can say along, the same in every story.
- **One or two recurring friends** and a **home world** with a few places that come back, big enough to hold a dozen stories.
- **Works across the categories**: simple enough for a toddler's two-page problem, with room for a real adventure in Muy avanzado.
- **Works in three languages**: a name, a refrain and jokes that read well in Spanish, English and German, or that can be re-made in each (the way Glim became *Chispita*), with a `pronounce` hint for each language's narrator.
- **Characters differ at a glance**: species, palette, art style and tone (for example one cozy and gentle, one curious and adventurous), so a child can find "their" character on the shelf.

**What gets written for each character** (the character's bible):

- Name, species and a **look** precise enough to draw from, word for word the same in every prompt.
- Personality, want, flaw, refrain, and how they talk. The name and refrain in every language, so each story's translation sheet starts from them.
- The recurring friends (each with a look), the home world and its places, the world's rules, and a "never" list.
- **Their own art style** (a style guide and a style anchor) and palette. Each character keeps one style in every story and category; in Principiante the compositions get simpler, not the style (see [docs/assets.md](docs/assets.md)).
- A note for the narrators: the character's mood and energy. One narrator per language reads every story (§7).

**Pictures first.** The style anchor, the reference sheets (the character, each friend, any key prop) and the character's store art are made in ChatGPT and approved before the intro story's pictures. Every later picture of the character attaches them.

**In the pipeline** (to build, §10): characters become first-class, with their own folder:

```
content/characters/<id>/
  character.json          the character's bible (a new schema): look, personality, refrain, friends, world, never list, palette
  style/style.json        the character's art style; style/style-anchor.png, delivered
  sheets/<id>.png         the delivered reference sheets: the character, the friends, key props
  REQUESTED_ASSETS.md     generated: the anchor, the sheets and the store art still needed
```

A story's bible names its character (`"character": "<id>"`), and the hero, the friends and the style come from the character's folder, word for word (`story check` enforces it, as it does for `from` and `styleFrom` today). A story can still add its own side characters and places. The rule "every story has its own art style and characters" becomes "**every character has its own art style; its stories share it**". Two characters never share a style unless you ask.

## 4. Categories

Each story is written for one category, named in its bible and shown on its cover.

| Category (for now) | Ages, as a guide | Id in the files |
|---|---|---|
| **Principiante** | 2–3 | `2-3` |
| **Avanzado** | 4–5 | `4-5` |
| **Muy avanzado** | 6–8 | `6-8` |

- **The names are only words in the app.** The files keep the ages as ids (`ageBand` in the story, the budgets), so a name can change at any time with no change to a story. Each name lives in the app's `Strings`, in every language. Proposed: *Beginner, Advanced, Very advanced* in English, *Anfänger, Fortgeschritten, Sehr fortgeschritten* in German (a native speaker checks them).
- **Children don't read the names**, so each category gets a simple icon (one, two or three stars, say: plain UI chrome, drawn in code), the same on the shelf, the covers and the badges.
- The ages are shown small next to the name, as a guide for grown-ups (proposed, §12).

**Budgets.** In the pipeline since 2026-12-05 (`tools/storytool/budgets.py`), replacing the old bands' budgets; adjust them while writing the first stories of each category. Two minimums were lowered then so the stories already written fit: Avanzado's (6 pages per play-through, 10 in all) for *En la montaña con Noelia*, and Muy avanzado's (8 pages per play-through) for the archived fox. The intro's words per page were raised from 10–30 to 10–45 the same day, so *Noelia y Coco*'s corrected pages (up to 35 words) fit with room to spare. "Pages" counts every node (pages, forks, endings).

| Category | Words per page | Pages per play-through | Forks per play-through | Pages in total | Endings | Images at most | Narrator's pace |
|---|---|---|---|---|---|---|---|
| Intro | 10–45 | 4–7 | 1 | 5–9 | 2 | 12 | 120 wpm |
| Principiante | 5–20 | 5–7 | 1–2 | 8–12 | 2 | 20 | 110 wpm |
| Avanzado | 20–50 | 6–10 | 2–3 | 10–20 | 3–4 | 35 | 130 wpm |
| Muy avanzado | 50–100 | 8–14 | 3–5 | 18–28 | 4–6 | 50 | 145 wpm |

What each category can follow (the craft guide `tools/prompts/craft/ages.md` gets a section for each):

- **Principiante:** the everyday world (bath, snack, park, bedtime), one feeling per story, one or two short sentences per page, a refrain or sound on most pages, lots of repetition. Choices between **two concrete things the cards show** (the red boat or the yellow ball), so a child who doesn't talk much yet can still pick. No peril at all. Every ending is cozy or happy.
- **Avanzado:** a small problem to solve with a friend, mild surprises, choices about character (help or explore, ask or try), silly endings that are funny mishaps, never failures.
- **Muy avanzado:** a real adventure with a little mystery or mild peril, longer sentences, more forks, and a best ending to aim for.

The old bands (3–5, 4–7, 7–10) were retired on 2026-12-05: *En la montaña con Noelia* (3–5) became Avanzado, and *Noelia and the Baby Squirrel* (4–7) and the archived *The Fox and the Lantern* (4–7) Muy avanzado, the categories their sizes fit.

## 5. The intro stories

One per character, free, inside the app from the first launch. The launch has the first character's.

**What it's for:**

1. **Meet the character**: their look, name, refrain, a friend, their home.
2. **Learn the app by doing it**: listen while the words appear, turn a page by its folded corner, pick a card at the fork, reach an ending, then tap the "?" badge to go back and find the other one.

**Shape:** 5–9 pages, **one fork**, two endings, both happy. About two minutes. Written between Principiante and Avanzado, so it works for the youngest reader and doesn't bore an older one. The story's own words stay in its world ("¿Y ahora qué hacemos? ¡Elige tú!" is fine; "tap the corner" isn't).

**Teaching without words** (app work): the first time, a small animated hand shows the folded corner, the cards glow a little longer at the fork, and the "?" badge pulses at the end. The hints show in the first story a child reads, whichever it is, and never again once each one has been done. No text and no extra clip.

**Inside the app:** the intro stories are the one exception to "nothing ships inside the app". At build time, the app takes each intro story's production package (WebP pictures, and every approved language's text, AAC narration and word timings: the same files the host serves) and installs it into the library at the first launch. So the intro story is on the shelf from the first launch, offline, in every language it has, with nothing to download. About 3–4 MB each (10 or so pictures, and 11 or so clips per language). If an intro story changes later, or gains a language, the catalog brings the new version like any other story's: only the changed files are downloaded.

**A pilot for each character.** Each intro story is written, illustrated and narrated first. It tests the character's look, art style and the narrators' voices before the subscription stories depend on them.

**No sales pitch in the story.** The intro's last page doesn't advertise the subscription. The closing line every story already shares says there are more stories to discover, and the shelf shows the character's other books (§6). Whether the end screen of an intro story should link to the character's books is an open question (§12): both stores are strict about nudging children to buy.

## 6. The shelf: look and feel

Today (since 2026-12-04, decided with you) the home screen is **one wooden bookshelf with every book** in the catalog, downloaded or not: the My Books and Store tabs are gone. A book that needs the subscription has a lock, and a tap on it asks for a grown-up (the parental gate), then opens RevenueCat's paywall; no paywall shows at launch any more. An open book's cover has the ages, the number of endings, the language flags and one button (Download, or Read once it's downloaded). That works for a few books. With characters and categories, a family has to find **their child's category** and **their child's favorite character** at a glance, and a child who can't read has to recognize books by their pictures.

**The proposal** (to mock up and pick before building), designed for many characters and books:

- **The shelf** opens with the intro book already there (it ships inside the app), so the app never opens empty and the first thing a child sees is the character.
- **One shelf per character**: a banner with the character's portrait (its name drawn by the app, never inside the picture), then that character's books, from Principiante to Muy avanzado.
- **Every cover carries its category**: the icon and the name, and a ribbon in its character's color, so a character's books read as a set.
- **The cover screen** adds the character (a small portrait) and the category, big, with the ages as a guide.
- **A category filter** at the top of the shelf: Principiante, Avanzado, Muy avanzado (plus "all"), with their icons. The shelf remembers the last pick **on the device only**. It's a shelf setting, not data about the child, and it's never sent anywhere.
- **A character page**: tapping a character's banner opens their page: a big portrait, and their books in a row per category, the intro first.
- ~~**Bundles**~~: not needed since 2026-12-04: the subscription opens every story.

**For the launch**, with one character and four books, the home screen needs its character shelf and the category on every cover. The category filter and the character page earn their place once the second character arrives (proposed): they can be built then.

**What it needs:**

| | Work |
|---|---|
| Content | `content/catalog.json` gets `character` and `kind` (`intro` or `story`) per entry; the published catalog lists the characters (id, name per language, portrait, color). New schema fields, `story check` rules |
| Assets | Per character: a store portrait and a store banner, in the character's style, no text ([docs/assets.md](docs/assets.md)). Covers with a calm bottom quarter, as today |
| App | The character shelves, the category on covers (icon, name, ribbon), the cover screen's character and category, the intro book preinstalled on the shelf (done 2026-12-04), the first-run hints, new `Strings` in every language the app speaks, phone and tablet layouts in both orientations (with German's longer words). Later: the category filter, the character page (a new route) |
| Design first | Screenshots of today's shelf, two or three mockups of the new shelf on a phone and a tablet, pick one, then build. Visual tokens stay in `designsystem` |
| Stores | New App Store and Google Play screenshots showing the character, in each language, and the Play feature graphic redone with it if you want |

## 7. Production

Each story goes through the same steps as today, through the `/new-story` skill: bible, outline, text, editor pass, shot list, asset requests, then the pictures and the narration, each with its review gate. What changes: the bible names its character, the text is written in Spanish, and the category's budget applies.

**Rough counts per book** (estimates from the budgets; each story's `REQUESTED_ASSETS.md` and `REQUESTED_AUDIO.md` give the real numbers):

| Book | Pages | Cards | Pictures (with cover) | Clips per language | Characters to narrate (Spanish) |
|---|---|---|---|---|---|
| Intro | ~7 | 2 | ~10 | ~11 | ~1,000 |
| Principiante | ~10 | ~6 | ~17 | ~20 | ~1,000 |
| Avanzado | ~16 | ~8 | ~25 | ~29 | ~3,700 |
| Muy avanzado | ~24 | ~12 | ~37 | ~43 | ~11,300 |

**For the launch** (the first character, four books): about **100 pictures** (with the character's anchor, sheets and store art), and per language about **100 clips** and 17,000 characters of narration (Spanish; English runs about 15% shorter, German about 15% longer). All three languages: about **310 clips and 58,000 ElevenLabs credits** with retakes ([docs/audio.md](docs/audio.md), "Asking, batches and credits"). The second character takes about the same again.

**Order of work:** the first character, then its intro story (the pilot), then **Avanzado** (closest to what the pipeline already makes), then Principiante and Muy avanzado, which stretch it in each direction. Each story's cover comes with its first batch of pictures, so the shelf can be designed with real covers. The English and German translations follow each story as soon as its Spanish is approved.

**Narrators:** one per language, for every story of every character, at each category's pace: Lily in Spanish (the voice already used), and a native voice to pick for English and for German ([docs/audio.md](docs/audio.md)). A voice per character is a later option.

**The plans:** a monthly subscription (an auto-renewable subscription on the App Store, a subscription with a monthly base plan on Google Play) and lifetime (a non-consumable on the App Store, a one-time product on Google Play: neither store has a lifetime subscription), both on RevenueCat's one entitlement ([docs/purchases.md](docs/purchases.md), "The plans on the stores"). Their names and descriptions in Spanish, English and German. Set up once, approved with the first release; a new story then needs no product, only `"access": "subscription"` in `content/catalog.json`.

## 8. Languages

Three languages, planned for every story from the start. Spanish is the core; English and German are translations of it. German comes in two versions, Germany's and Switzerland's (decided 2026-12-06, replacing one German with Swiss spelling).

| Language | Code | Role | Variety | Narrator (ElevenLabs) |
|---|---|---|---|---|
| Spanish | `es` | **The core.** Every story is written in it first; the launch needs it | Latin American: *tú*, words that read the same from Mexico to Argentina | Lily, in use |
| English | `en` | Translated from Spanish | **American English**: spelling and words | to pick |
| German | `de` | Translated from Spanish | **As Germany writes it**: *ß*, *du*, words a child understands all over Germany (*Matsch*, *fegen*, *Hausschuh*, *Leckerli*) | to pick: neutral Standard German from Germany |
| Swiss Standard German | `de-CH` | Made from the German: the same text with *ss* and Swiss words | **Swiss Standard German**: *ss*, never *ß*; Swiss words where a Swiss family says another (*Guetzli*, *Finken*, *wischen*, *Schlamm*, *Schoggi*); never dialect | to pick: a **Swiss accent** reading Standard German (the user's call, 2026-12-06) |

**How a story becomes three languages:**

1. **Written in Spanish**, edited and read through (`story/es.json`, the first language, with no `translatedFrom`), so the rhythm, the refrains and the jokes are made for reading aloud in Spanish, not translated into it. The prompts and craft guides stay in English; the text step writes in Spanish.
2. **Translated** into English and German at step 6 (`tools/prompts/translate.md`, from Spanish now): each a retelling for reading aloud, inside the same budgets, with the same pages and pictures, and its own translation sheet (`translations/<lang>.json`: names, refrains, moods, `pronounce` hints for that language's narrator), starting from the character's names and refrains.
3. **Read through by a native speaker** of that language, every path (`story paths <id> --lang de`), who approves the sheet (`"status": "approved"`).
4. **Narrated** in that language with ElevenLabs ([docs/audio.md](docs/audio.md)).
5. **Published**: the language goes into the story's `approved` list in `content/catalog.json`, and the production channel ships it, with its narration once every clip is there. **No app update is needed** for a story to gain a language.

**Ready for three languages from the start:**

- **The characters' names, refrains and jokes** work in all three, or are re-made in each (§3).
- **No text in pictures**: one set of pictures serves every language (already a rule).
- **German runs longer.** The budgets count words, and German has fewer, longer ones, so they hold; but the reader's text window and the cover's title must fit long compound words on a narrow phone. Check both with the first German story (hyphenation).
- **Word timings** count syllables by groups of vowels (`tools/storytool/timings.py`), with ä, ö and ü included. Check them on the first German clips.
- **No *ß* in Swiss Standard German**: `story check` warns about any *ß* in a `de-CH` file (done 2026-12-06), so the Swiss spelling holds without a read for it.

**The app needs a release for a new language; the stories don't.** So the launch build speaks all three, and English and German stories can arrive afterwards with no app update:

- **German and Swiss Standard German**, done in the app on 2026-12-06: a `Language` entry for each ("Deutsch" with Germany's flag, "Deutsch (Schweiz)" with Switzerland's), a complete German `Strings` and its Swiss copy with *ss* (every word the app shows, and the parental gate's multiplication in words; a native speaker should read them), `de` and `de-CH` in `CFBundleLocalizations` (`iosApp/project.yml`), the device's region picking between them (a Swiss device `de-CH`, any other German one `de`), and a region code like `de-CH` in what the app downloads (`schema/published-catalog.schema.json` and `manifest.schema.json`, file names included). Done in the pipeline on 2026-12-06: their wording in `tools/storytool/audio_text.py`, their narrators in `content/style/voice.json` (proposed) and their end-of-story lines in `content/app/narration.json`, each recorded once.
- **English**, already in the app: its end-of-story lines are written but not recorded (Gemini is retired; ElevenLabs records them).
- **Which language the app starts in** (decided 2026-12-06): **the first launch asks**, with a flag for each language, since a child may listen in another language than the device's; the question itself is in the device's language when the app speaks it. A grown-up can change it in the parents area. A book that isn't in that language yet opens in its first language, and its cover shows the flags of the languages it has.

**At launch**, Spanish is required. English and German ship story by story, as each translation is approved and narrated: at launch if they're ready, after it if not. **The launch doesn't wait for them** (decided 2026-11-29).

**The stores:** store listings, subscription names and screenshots in each language with stories (App Store: Spanish (Mexico), English (U.S.), German; Google Play: es-419, en-US, de-DE, de-CH), the Swiss listing written with *ss*.

**The website** (decided 2026-11-29): the privacy policy and the support page in **Spanish, English and German**, each page in each language, linked from the store listing in that language, with the same content and the same date. A change to the policy changes all three before that version ships. Today they're English only (`web/`).

## 9. The stories we already have

*The Fox and the Lantern* and *Noelia and the Baby Squirrel* were made under the first plan: their own casts and art styles, band 4–7, English first, then Spanish. They don't fit the new shelf.

**Proposal:** take them **off the launch shelf** (out of `content/catalog.json` before the first production release), and keep them in the repo as the pipeline's worked examples and as test fixtures for the app (`generateFixtures` reads every story). Their delivered pictures and clips stay in Firebase (`originals/`). Noelia's old one-time product existed only in RevenueCat's Test Store, never on the App Store or Google Play, so nothing is lost there (since 2026-12-04 it's a subscription story). Open question (§12).

**The fox, decided 2026-12-01: archived.** We won't use *The Fox and the Lantern*. It's off the shelf and in `content/archive/fox-and-the-lantern/` ([content/archive/README.md](content/archive/README.md)), where no tool, the studio or the app's build sees it. It's still the prompts' worked example and a test fixture (`ARCHIVED_STORIES` for the app), and its originals are kept. The published channels still list it until the next `story publish` of each (`draft` then also deletes its files; `production` never deletes). *Noelia*, decided 2026-12-05: on the launch shelf, free like every story in the first release (§12.1).

Everything built in the app carries over: the reader, narration, the page turn, the end of a story, downloads, the subscription, the parental gate, the parents area.

## 10. Work to do

### Phase A: Plan and groundwork
- [x] This plan, [docs/audio.md](docs/audio.md) and [docs/assets.md](docs/assets.md); the first plan archived (2026-11-29)
- [ ] Answer the open questions that block the work (§12: 1, 2, 5)
- [ ] **Pipeline: characters.** `content/characters/<id>/`, `schema/character.schema.json`, `"character"` in the bible, `story check` rules, `story assets` writing each character's `REQUESTED_ASSETS.md` and the root index, a character step in `/new-story` (seeds, bible, style, gate)
- [x] **Pipeline: categories.** `2-3`, `4-5`, `6-8` and the intro's budget in the schemas, `budgets.py` and docs/story-format.md; a section per category in `craft/ages.md`; each category's pace in `voice.json` and the app (2026-12-05: the old bands retired, the existing stories moved into the categories)
- [ ] **Pipeline: Spanish first.** `/new-story` defaults to Spanish and asks for the category; `text.md` and `edit.md` write and edit in Spanish; `pronounce` hints in Spanish for the narrator
- [ ] **Pipeline: translations from Spanish.** `translate.md` translates from Spanish into American English and German, each with its own section of rules (German and Swiss Standard German done 2026-12-06, English to write); `story check` warns about *ß* in Swiss Standard German (done); `audio_text.py` gets German wording (done); German and Swiss Standard German in `voice.json` and `content/app/narration.json` (done)
- [ ] **App: German.** `Language.GERMAN` and a Swiss one, a complete German `Strings` and its Swiss copy, `CFBundleLocalizations`, the start language from the device (§8), `de-CH` in the published formats; check the reader and covers with long German words
- [ ] **Catalog:** `character` and `kind` per entry; the characters in the published catalog
- [ ] Update AGENTS.md (and the docs it links to: docs/writing.md, docs/pipeline.md, docs/app.md…), CLAUDE.md, README.md and docs/story-format.md as each piece lands

### Phase B: The first character
- [ ] Character seeds: a handful of proposals, each a one-line pitch with its look, want, refrain, world and art style
- [ ] Pick the first; write its bible and art style; your approval
- [ ] Its style anchor, reference sheets and store art, made in ChatGPT ([docs/assets.md](docs/assets.md)); your approval

### Phase C: The intro story (the pilot)
- [ ] Write it in Spanish; the read-through
- [ ] Translate it into English and German; a native read-through of each
- [ ] Pick the English and German narrators (ElevenLabs voice library, [docs/audio.md](docs/audio.md))
- [ ] Its pictures (ChatGPT) and narration in every approved language (ElevenLabs)
- [x] App: intro stories ship inside the app and are installed at the first launch; the shelf has it from the start (2026-12-04: the build fetches the free stories of the intro band from the channel it reads, production for release builds, draft for debug ones)
- [ ] App: the first-run hints (the hand on the corner, the cards, the "?")
- [ ] Try it on a phone and a tablet; a first playtest with kids of each category's age

### Phase D: The new shelf
- [ ] Mockups on a phone and a tablet; pick one
- [ ] Build for the launch: the character shelf, the category on covers (icon, name, ribbon), the cover screen's character and category, `Strings` in every language
- [ ] The character's store portrait and banner delivered

### Phase E: The three subscription stories
- [ ] Avanzado, Principiante, Muy avanzado: written in Spanish, read through, pictures, Spanish narration
- [ ] Each in English and German: translated, a native read-through, narrated (as each is ready; the launch doesn't wait)
- [x] The first release without purchases: every story free, RevenueCat off and out of the iOS build (2026-12-05, [docs/purchases.md](docs/purchases.md), "Off in v1")
- [ ] For the release that sells (after the launch): the free trial decided (§12.5); the monthly plan and lifetime on both stores and in RevenueCat, sandbox-tested
- [ ] Every story through the gate: `story check --strict`, every path read, every picture seen, every clip heard

### Phase F: Release
- [ ] The old stories off the shelf (if §12.1 says so); `story publish production`
- [ ] The website in Spanish, English and German: privacy policy and support page (`web/`), deployed with your OK
- [ ] Store listings and screenshots in Spanish, English and German (§8), the AI disclosure (subscription names come with the release that sells)
- [ ] Privacy answers ("Data Not Collected"; Data safety: no data collected), the Kids category and Play's Families program (§12.9); the plans left out of the App Store submission and deactivated on Play ([docs/purchases.md](docs/purchases.md), "Off in v1")
- [ ] TestFlight and Play internal testing, playtests with kids of each category's age, launch

### After the launch
- [ ] The subscription on sale ([docs/purchases.md](docs/purchases.md), "Turning it on"), still in the Kids category
- [ ] The second character: seeds that differ from the first, its bible, style and art; its intro story (inside the app, in an app update) and a story in each category
- [ ] The shelf's category filter and character page, once there are two characters (§6)
- [ ] More stories per category for each character
- [ ] Still open from the first plan: the story map, "I read myself" mode, bedtime mode, page-turn sounds and music, the rest of the parents area, a tablet and accessibility pass

## 11. Rules that change

Once the pieces above land, these rules in AGENTS.md and the docs it links to change with them:

- "Every story has its own art style and its own characters" → every **character** has its own art style and cast; its stories share them. Two characters share nothing unless you ask.
- "Nothing ships inside the app" → nothing but the intro stories.
- "Stories are written in English first" → in Spanish first, then translated into American English and German (Swiss spelling).
- "The app speaks English and Latin American Spanish", Spanish until a grown-up picks → three languages, starting in the device's language when the app speaks it.
- The age bands and their budgets → the three categories.
- "Hosting: English only" → the website in Spanish, English and German.

Already changed (2026-11-29): narration is made with ElevenLabs in every language ([docs/audio.md](docs/audio.md)), pictures with ChatGPT ([docs/assets.md](docs/assets.md)).

## 12. Open questions

1. ~~**The two existing stories:**~~ *The fox: decided 2026-12-01, archived (§9). Noelia: decided 2026-12-05, on the launch shelf, free.*
2. **The first character:** who is it? Phase B proposes seeds. (Each character gets its own art style, proposed.)
3. **The categories:** ~~names~~ *decided for now (2026-11-29): Principiante, Avanzado, Muy avanzado*. Still open: show the ages next to the names, as a guide for grown-ups (proposed), and the English and German names (proposed in §4).
4. **Narrator:** one narrator per language for everything (proposed), or a voice per character, at least for their refrain?
5. **Prices:** *decided 2026-12-04: a monthly subscription at 4.99 and lifetime at 29.99, instead of a price per story (no yearly plan). Decided 2026-12-05: the first release sells nothing and every story in it is free; the subscription comes in a later release.* Still open, for that release: a free trial for the monthly plan, or not (how long)? Apple wants a subscription to keep bringing something new (guideline 3.1.2): how often do new stories come after launch? A story can go from subscription to free, never from free to subscription after launch, so decide each story's access before launch.
6. **The end of an intro story:** a button to the character's books on the shelf, or nothing beyond the shared closing line (proposed, safest with both stores' kids policies)?
7. **Silly endings in Principiante:** none, only cozy and happy (proposed)?
8. **Where to sell at launch:** every storefront, or only where a language with stories is spoken (Latin America, Spain and the US for Spanish; more as English and German arrive)?
9. ~~**Apple Kids category** or a general family app?~~ *Decided 2026-12-05: the Kids category (and Play's Families program). Its rules hold for every later version, even out of the category; subscriptions behind the parental gate are allowed (guidelines 1.3, 3.1.2).*
10. **Spanish first** (proposed), or keep writing in English and translating?
11. ~~**Which German?**~~ *Decided 2026-11-29: Swiss spelling, with ss, never ß. Changed 2026-12-06: two, Germany's German (`de`) and Swiss Standard German (`de-CH`), the Swiss one read with a Swiss accent.*
12. ~~**English variety?**~~ *Decided 2026-11-29: American.*
13. **Native readers** for English and German (and Latin American Spanish): who reads every path in each before it's narrated?
14. ~~**Does the launch wait for English and German?**~~ *Decided 2026-11-29: no. Each language ships story by story once it's approved and narrated, with no app update.*
15. ~~**The website in other languages?**~~ *Decided 2026-11-29: yes, the privacy policy and the support page in Spanish, English and German.*
16. **German flags:** ~~words~~ *settled by the two Germans (2026-12-06): each takes its own country's words.* Germany's flag for `de` and Switzerland's for `de-CH` on the covers (proposed)?
