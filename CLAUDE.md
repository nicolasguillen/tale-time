@AGENTS.md

## Claude-specific notes

- `AGENTS.md` (imported above) holds the shared instructions for every coding agent. Put project knowledge **there**, not here.
- Claude prepares image requests for the user or Codex and reviews delivered illustrations. Follow the shared image and narration instructions in AGENTS.md.
- Build and test output is long. Redirect it to a log file in the scratchpad and grep for `BUILD`, `e: `, `error:` or `FAILED` instead of dumping it into the context. Allow up to 10 minutes for Gradle and Xcode builds.
- After visual changes, take an emulator or simulator screenshot and actually look at it before reporting done. Shut down any emulator or simulator you booted.
