# Tale Time

A picture-book choose-your-own-adventure app for kids (Android + iOS, Kotlin/Compose Multiplatform like Nim), plus the content pipeline that makes its stories. The pipeline is the real product. [plan.md](plan.md) is the living plan (the launch plan since 2026-11-29: recurring characters, three categories (Principiante, Avanzado, Muy avanzado, for ages about 2–3, 4–5 and 6–8), written in Spanish and translated into American English, German (`de`, as Germany writes it; Swiss Standard German was tried and dropped on 2026-12-06), a free intro story per character inside the app; the launch is the first character, its intro story and one story per category opened by the subscription; the first plan is archived in `docs/archive/plan-v1.md`).

This file holds what every session needs: the rules, the layout and how to check your work. Everything else is in `docs/`. **Before you start, read the doc for your task:**

| Working on | Read |
|---|---|
| Writing, translating or revising a story (`/new-story`), the studio's ideas, approvals and notes | [docs/writing.md](docs/writing.md) |
| The story, catalog and published formats, budgets, `story check` | [docs/story-format.md](docs/story-format.md) |
| The content folders, the `story` CLI, image and narration requests, delivering files, originals | [docs/pipeline.md](docs/pipeline.md) |
| Making, reviewing and delivering pictures | [docs/assets.md](docs/assets.md) |
| Recording narration (ElevenLabs) | [docs/audio.md](docs/audio.md) |
| App code: the stack, packages, conventions, building and running on devices | [docs/app.md](docs/app.md) |
| The reader's page turn and the end of a story | [docs/page-turn.md](docs/page-turn.md) |
| The subscription, the paywall, RevenueCat, the stores' privacy answers | [docs/purchases.md](docs/purchases.md) |
| The shelf, what the app downloads, the channels, packaging, publishing | [docs/distribution.md](docs/distribution.md) |
| Firebase, the website and its privacy policy, deploys, "approve the corrections" | [docs/firebase.md](docs/firebase.md) |
| Tale Time Studio, the family's private website: the stages, the tasks, ideas and approvals | [docs/studio.md](docs/studio.md) |
| Store releases (fastlane) | [docs/releases.md](docs/releases.md) |

A rule every session needs goes here; anything else goes in the doc for its area.

## Images and narration

- **Codex may generate and edit images with its built-in image tool when the user asks for artwork or an image correction.** Use the asset request and its references. Review requests alone authorize inspection. Keep image generation out of the app and the deterministic pipeline. Use the image tool for illustrations, character art, covers and cards. Plain UI chrome can be drawn in code. The user may also make images in ChatGPT from the same requests ([docs/assets.md](docs/assets.md)).
- **Don't generate any audio either**: no text-to-speech, voice models, voice cloning or synthesized narration, in the repo, the pipeline or the app. **Narration clips are made outside the repo only when the user asks**, with **ElevenLabs through its connector, in every language** (2026-11-29; Spanish: voice Lily, `eleven_v4`, one take per clip; English with Gemini is retired). Confirm each batch and its credits before generating. The recipe, credits and checks are in [docs/audio.md](docs/audio.md).
- **Every image and clip is requested in a generated file**: images in a `REQUESTED_ASSETS.md`, narration in a `REQUESTED_AUDIO.md`, all written by `cd tools && uv run story assets`. Never edit them: change their sources ([docs/pipeline.md](docs/pipeline.md), "Requests").
- **Use the static placeholders** in `content/placeholders/` wherever an image is missing. Don't add new placeholder art. A story without narration simply shows its text.
- **No text inside images.** The app draws all titles and labels.
- **Delivered files aren't in git.** After every delivery run `cd tools && uv run story originals push`: until then the file exists only on this computer. It's a private backup, not publishing, so it needs no extra ask ([docs/pipeline.md](docs/pipeline.md), "Originals").

## No API keys

- The writing steps (seeds, bible, outline, text, editor pass, shots) are done **by Claude in Claude Code**, through the `/new-story` skill (`.claude/skills/new-story/`), following `tools/prompts/<step>.md`. Don't add code that calls a model API, and don't ask for `ANTHROPIC_API_KEY`. Narration goes through the ElevenLabs connector, with no key in the repo or the shell.
- The `story` CLI is deterministic: checks, status, paths, asset and audio requests. No network.

## Other rules

- **No runtime AI in the app.** Every story is made ahead of time and reviewed by a person.
- **Collect nothing about the child.** No accounts, ads, analytics or crash SDKs, no Firebase SDK. Permissions: INTERNET (the catalog and the stories), plus BILLING and ACCESS_NETWORK_STATE from RevenueCat; `AD_ID` is removed in the manifest. **The first version sells nothing** (2026-12-05, docs/purchases.md, "Off in v1"): every story is free, RevenueCat never starts (`SELLS_SUBSCRIPTION` is false), it isn't in the iOS build and the Android release build drops BILLING, so nothing leaves the device but the downloads, and the app goes in Apple's Kids category. Don't turn it on without the user. **Once it sells, the one exception is RevenueCat, for the subscription** ([docs/purchases.md](docs/purchases.md)): an anonymous ID and the subscription's records, plus, from its paywall (opened from a locked book, behind the gate), how a grown-up uses its pages (RevenueCatUI's paywall events). Device identifier collection stays off (`MANUAL_ONLY`, `.manualOnly`), and never `logIn`, attributes, integrations or `collectDeviceIdentifiers`. Anything that changes what RevenueCat or anyone else receives changes `web/privacy.html` and the stores' privacy answers first.
- **Anything that buys, restores or leaves the app goes behind the parental gate.** `content/catalog.json` is the shelf: each story is `free` or `subscription` ([docs/distribution.md](docs/distribution.md)).
- **Node ids never change** once a story version is published.
- **Ask first.** Publishing content (`story publish`, draft or production), deploying Firebase changes, store uploads (every fastlane lane but `build`) and recording narration happen only when the user asks. The user's physical Android phone may be plugged in: installing the debug build is fine; ask before uninstalling or clearing data on it. Never run the app on an Android emulator, and leave it open on the phone when you're done ([docs/app.md](docs/app.md)).
- **Git:** commit only when the user asks. **Commit and push to `main` by default:** no feature branch or pull request unless the user asks for one.

## Layout

```
shared/            the one KMP module: every layer of the app and its Compose UI (docs/app.md)
androidApp/        Android host (MainActivity calls App()). Keep it thin.
iosApp/            iOS host (SwiftUI, and RevenueCat in Swift). project.yml is the source of truth (XcodeGen).
content/           the stories and what they need: catalog.json (the shelf), stories/<id>/, characters/<id>/, app/ (icon,
                   closing lines), style/ (the narrators), placeholders/, archive/, originals.json (docs/pipeline.md)
schema/            the JSON schemas of the content and of what the app downloads, and test fixtures
tools/             the `story` CLI (Python, uv): storytool/, tests/, prompts/ (one per writing step, plus craft/ guides)
.claude/skills/new-story/  the skill that runs the writing steps, with review gates
backend/           Firebase Storage and Firestore rules, the bucket's CORS (docs/firebase.md)
studio/            Tale Time Studio, the family's private website (docs/studio.md)
web/               the public website on Firebase Hosting: the privacy policy and the support page, in en, es/ and de/ (docs/firebase.md)
fastlane/          the App Store and Google Play release lanes, and the Play listing in metadata/android/ (docs/releases.md)
detekt/            detekt's config and baselines, and the project's own rules (the :detekt-rules module) (docs/app.md)
docs/              one doc per area (the table above); archive/ holds the first plan
REQUESTED_ASSETS.md, REQUESTED_AUDIO.md   generated: the indexes of the images and narration still needed
```

## Check your work

```
./gradlew ktlintCheck                      # lint (ktlintFormat fixes most)
./gradlew detekt                           # detekt, and a Kotlin file over 600 lines (aim under 400: docs/app.md, "File size")
./gradlew :shared:testAndroidHostTest      # the app's shared tests on the JVM (fast)
cd tools && uv run pytest -q               # the pipeline's tests (they also fail if a requests file or the apps' icons are stale)
cd tools && uv run story check             # the catalog and every story
```

Building, running on devices and the iOS side are in [docs/app.md](docs/app.md); every `story` command is in [docs/pipeline.md](docs/pipeline.md).
