@AGENTS.md

## Claude-specific notes

- `AGENTS.md` (imported above) holds the shared instructions for every coding agent: the rules for every session, and which doc in `docs/` to read for each task. Put project knowledge **there or in those docs**, not here: a rule every session needs in AGENTS.md, anything else in the doc for its area.
- Claude prepares image requests for the user or Codex and reviews delivered illustrations. Follow the shared image and narration rules in AGENTS.md, and docs/pipeline.md, docs/assets.md and docs/audio.md.
- Build and test output is long. Redirect it to a log file in the scratchpad and grep for `BUILD`, `e: `, `error:` or `FAILED` instead of dumping it into the context. Allow up to 10 minutes for Gradle and Xcode builds.
- After visual changes, take a screenshot on the Pixel or an iOS simulator and actually look at it before reporting done. Never use an Android emulator (docs/app.md). Shut down any simulator you booted, and leave Tale Time open in front on the Pixel.
