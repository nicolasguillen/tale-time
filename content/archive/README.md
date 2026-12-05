# Archived stories

Stories we won't publish any more. Each folder is laid out like a story in `content/stories/`, but nothing reads it:
it isn't on the shelf (`content/catalog.json`), and `story check`, `status`, `paths`, `assets`, `package`, `publish`,
`studio` and the app's build only look in `content/stories/`. Its generated request files (`REQUESTED_ASSETS.md`,
`audio/<lang>/REQUESTED_AUDIO.md`) were removed, since nothing is requested for it any more.

Its delivered pictures and clips are still originals: `content/originals.json` lists them under `archive/<id>/`,
they're kept in Firebase Storage (`originals/archive/<id>/`), and `story originals pull` brings them back after a
clone. Its old files under `originals/stories/<id>/` stay in the bucket too: nothing there is ever deleted.

| Story | Archived | Why |
|---|---|---|
| `fox-and-the-lantern`: *The Fox and the Lantern* (*El zorro y el farolito*) | 2026-12-01 | Made under the first plan (its own cast and art style, band 4–7, English first; Muy avanzado, 6–8, since the categories replaced the bands on 2026-12-05). We won't use it: it's off the shelf (it was the free first story). It stays the worked example in `tools/prompts/` and a test fixture for the pipeline and the app (plan.md §9) |

**Bringing one back:** move its folder to `content/stories/`, rename its entries in `content/originals.json` from
`archive/<id>/` to `stories/<id>/` (or run `story originals push`, which keeps them again under the new path), add it to
`content/catalog.json`, then run `story assets` and `story check`.
