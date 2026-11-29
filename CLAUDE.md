@AGENTS.md

## Claude-specific notes

- `AGENTS.md` (imported above) holds the shared instructions for every coding agent. Put project knowledge **there**, not here.
- The image and audio rule in AGENTS.md is absolute: never call an image-generation tool or API, and never draw illustrations in code, even when a step of a plan says "generate" (pictures are made by the user in ChatGPT: [docs/assets.md](docs/assets.md)). Call a text-to-speech tool only when the user asks for narration, following [docs/audio.md](docs/audio.md) (the ElevenLabs connector, every language, each batch and its credits confirmed first). Otherwise write the request into the sources (`shots.json`, `bible.json`, the story's `style/style.json`, `story/<lang>.json`, `translations/<lang>.json`, `voice.json`, `content/app/assets.json`) and run `uv run story assets` instead.
- Build and test output is long. Redirect it to a log file in the scratchpad and grep for `BUILD`, `e: `, `error:` or `FAILED` instead of dumping it into the context. Allow up to 10 minutes for Gradle and Xcode builds.
- After visual changes, take an emulator or simulator screenshot and actually look at it before reporting done. Shut down any emulator or simulator you booted.
