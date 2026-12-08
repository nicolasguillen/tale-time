"""The `story` command. Run it from tools/: `uv run story <command> ...`.

It never calls a model and needs no API key. The writing steps (bible, outline, text, editor pass, shots) are done
in Claude Code by the /new-story skill, following tools/prompts/. This CLI does the deterministic parts.
"""
import argparse
import subprocess
import sys

from pathlib import Path

from . import (approvals, assets, audio, briefs, corrections, drafts, graph, icons, notes, originals, package, publish, recorded,
               screenshots, stages, studio, walkthrough)
from .check import (ERROR, REQUEST, STAGES, WARNING, Issue, check_app_assets, check_app_narration, check_catalog,
                    check_folder, check_places, check_style, check_voice)
from .repo import (APP, APP_ASSETS, APP_NARRATION, APP_STYLE, CATALOG, CHARACTERS, PRODUCTION, ROOT, STORIES, VOICE,
                   has_story, load_json, load_story, places_file, story_dir, story_file, story_ids, style_dir,
                   translation_file)


def _repo_issues(strict: bool = False):
    """The catalog (the shelf: free stories and subscription stories), the narrators, the app's own images and the lines at the end of every
    story."""
    found = []
    narrators = {}
    if VOICE.is_file():
        voice = load_json(VOICE)
        found += [("style/voice.json", i) for i in check_voice(voice)]
        narrators = voice.get("narrators") or {}
    else:
        found.append(("style/voice.json", Issue(ERROR, "voice-missing", "content/style/voice.json is missing: the "
                                                                        "narrators")))
    if CATALOG.is_file():
        stories = {p.name: load_story(p) for p in STORIES.iterdir() if p.is_dir()}
        translations = {p.name: {lang: load_json(translation_file(p, lang)).get("status")
                                 for lang in list(stories[p.name] or {})[1:] if translation_file(p, lang).is_file()}
                        for p in STORIES.iterdir() if p.is_dir()}
        found += [("catalog.json", i) for i in check_catalog(load_json(CATALOG), stories, translations)]
    else:
        found.append(("catalog.json", Issue(ERROR, "catalog-missing", "content/catalog.json is missing")))
    if APP_ASSETS.is_file():
        found += [("app/assets.json", i) for i in check_app_assets(load_json(APP_ASSETS))]
        if APP_STYLE.is_file():
            found += [("app/style.json", i) for i in check_style(load_json(APP_STYLE), anchor=False)]
        else:
            found.append(("app/style.json", Issue(ERROR, "app-style", "content/app/style.json is missing: the app icon "
                                                                      "has its own style")))
    if APP_NARRATION.is_file():
        found += [("app/narration.json", i) for i in check_app_narration(load_json(APP_NARRATION), narrators, APP,
                                                                         strict=strict)]
    else:
        found.append(("app/narration.json", Issue(ERROR, "app-narration", "content/app/narration.json is missing: the "
                                                                          "lines at the end of every story")))
    for folder in sorted(p for p in CHARACTERS.iterdir() if p.is_dir()) if CHARACTERS.is_dir() else []:
        if places_file(folder).is_file():
            found += [(f"characters/{folder.name}/places.json", i)
                      for i in check_places(load_json(places_file(folder)), folder)]
    missing, unpushed = originals.quick_check()
    if missing:
        found.append(("originals.json", Issue(WARNING, "originals-missing", f"{len(missing)} delivered originals aren't "
                                              "here: run `uv run story originals pull`")))
    if unpushed:
        found.append(("originals.json", Issue(WARNING, "originals-unpushed", f"{len(unpushed)} delivered files aren't "
                                              "kept in Firebase Storage yet (they're not in git): run `uv run story "
                                              "originals push`")))
    return found


def cmd_check(args) -> int:
    failed = False
    if not args.ids:
        repo = _repo_issues(strict=args.strict)
        errors = [(n, i) for n, i in repo if i.level == ERROR]
        warnings = [(n, i) for n, i in repo if i.level == WARNING]
        requests = [(n, i) for n, i in repo if i.level == REQUEST]
        print(f"catalog, narrators, app images and app narration: {len(errors)} errors, {len(warnings)} warnings, "
              f"{len(requests)} assets requested")
        for name, issue in errors + warnings + (requests if args.verbose else []):
            print(f"  {name}: {issue}")
        if requests and not args.verbose:
            print("  (the lines at the end of every story not delivered yet are requested in "
                  "content/app/audio/<lang>/REQUESTED_AUDIO.md; -v lists them here)")
        failed |= bool(errors)
    for sid in args.ids or story_ids():
        folder = story_dir(sid)
        issues = check_folder(folder, strict=args.strict)
        errors = [i for i in issues if i.level == ERROR]
        warnings = [i for i in issues if i.level == WARNING]
        requests = [i for i in issues if i.level == REQUEST]
        print(f"{sid}: {len(errors)} errors, {len(warnings)} warnings, {len(requests)} assets requested")
        for issue in errors + warnings:
            print(f"  {issue}")
        if requests and args.verbose:
            for issue in requests:
                print(f"  {issue}")
        elif requests:
            print(f"  (images and narration not delivered yet are requested in content/stories/{sid}/REQUESTED_ASSETS.md "
                  "and audio/<lang>/REQUESTED_AUDIO.md; -v lists them here)")
        doc = _graph_doc(folder)
        if doc and not errors:
            s = graph.stats(doc)
            print(f"  {len(doc['nodes'])} pages, {s.paths} play-throughs of {s.min_pages}–{s.max_pages} pages "
                  f"with {s.min_forks}–{s.max_forks} forks, {len(graph.covering_paths(doc))} paths cover every "
                  "page and choice")
        failed |= bool(errors)
    return 1 if failed else 0


def _graph_doc(folder):
    """The story in its first language if it has its text, else outline.json, else None."""
    story = load_story(folder)
    if story:
        return next(iter(story.values()))
    return load_json(folder / "outline.json") if (folder / "outline.json").is_file() else None


def cmd_paths(args) -> int:
    folder = story_dir(args.id)
    story = load_story(folder)
    if story:
        lang = args.lang or next(iter(story))
        if lang not in story:
            raise SystemExit(f"{args.id} has no story/{lang}.json. Its languages: {', '.join(story)}")
        doc = story[lang]
        title = doc["title"]
    elif (folder / "outline.json").is_file():
        doc = load_json(folder / "outline.json")
        title = load_json(folder / "bible.json")["title"]
        title = title.get(args.lang) or next(iter(title.values()))
    else:
        raise SystemExit(f"{args.id} has no outline.json or story/ yet.")
    paths = graph.all_paths(doc) if args.all else graph.covering_paths(doc)
    nodes = doc["nodes"]
    what = "every play-through" if args.all else "paths that together cover every page and every choice"
    source = "" if story else " (from the outline: beats, not text yet)"
    print(f"# {title}: {len(paths)} {what}{source}\n")
    for n, path in enumerate(paths, 1):
        end = nodes[path[-1][0]]["ending"]
        print(f"## Path {n}: {end['title']} ({end['kind']})\n")
        print(" → ".join(nid for nid, _ in path) + "\n")
        for nid, choice in path:
            node = nodes[nid]
            body = node["text"] if story else node["beat"]
            print(f"**{nid}**  \n{body}\n")
            if choice is not None:
                labels = [o["label"] for o in node["options"]]
                print(f"> *{node['question']}*  \n> **→ {labels[choice]}** (not: {labels[1 - choice]})\n")
        print()
    return 0


NEXT_STEP = {
    "bible.json": "step 1, bible (tools/prompts/bible.md)",
    "outline.json": "step 2, outline (tools/prompts/outline.md)",
    "story/": "step 3, text (tools/prompts/text.md)",
    "review.md": "step 4, editor pass (tools/prompts/edit.md)",
    "shots.json": "step 5, shots (tools/prompts/shots.md)",
}


def cmd_status(args) -> int:
    """Each story's files, then its stages and what's left to do (stages.py: the same as the studio's home page)."""
    on_shelf, is_live, languages = stages.shelf(CATALOG), stages.live(PRODUCTION), stages.target_languages(VOICE)
    for sid in args.ids or story_ids():
        folder = story_dir(sid)
        story = load_story(folder)
        print(f"{sid}:")
        missing = []
        for name in STAGES:
            if name == "story/":  # the text in the story's first language; the others are step 6, below
                present = has_story(folder)
                label = story_file(folder, next(iter(story))).relative_to(folder).as_posix() if story else name
            else:
                present, label = (folder / name).is_file(), name
            print(f"  {'✓' if present else '·'} {label}")
            if not present:
                missing.append(name)
            if name == "bible.json" and present:
                bible = load_json(folder / "bible.json")
                own = (style_dir(folder) / "style.json").is_file()
                if bible.get("styleFrom"):
                    print(f"    art style: shared from {bible['styleFrom']} (styleFrom)")
                else:
                    print(f"  {'✓' if own else '·'} style/style.json (this story's own art style)")
        if story:
            for lang in list(story)[1:]:
                sheet = translation_file(folder, lang)
                state = load_json(sheet).get("status", "draft") if sheet.is_file() else None
                print(f"  {'✓' if state == 'approved' else '·'} story/{lang}.json and translations/{lang}.json "
                      f"({state + ', ' if state else 'no sheet yet, '}step 6, tools/prompts/translate.md)")
        issues = check_folder(folder)
        errors = [i for i in issues if i.level == ERROR]
        if errors:
            print(f"  {len(errors)} errors: run `uv run story check {sid}`")
        if missing:
            print(f"  next step: {NEXT_STEP[missing[0]]}")
        found = stages.of(folder, on_shelf.get(sid), is_live.get(sid), languages)
        if found.idea:
            print(f"  from the studio idea {found.idea}")
        for line in stages.describe(found):
            print(line)
    return 0


def cmd_assets(args) -> int:
    stale = False
    for label, module in (("Image requests (REQUESTED_ASSETS.md)", assets), ("Narration requests (REQUESTED_AUDIO.md)", audio)):
        changed = module.sync(check_only=args.check)
        stale |= bool(changed)
        names = ", ".join(p.relative_to(ROOT).as_posix() for p in changed)
        if not changed:
            print(f"{label}: up to date." if args.check else f"{label}: already up to date.")
        elif args.check:
            print(f"{label}: out of date, run `story assets`: {names}")
        else:
            print(f"{label}: wrote {names}")
    if args.check:
        return 1 if stale else 0
    return _publish_studio(args, "after `story assets`")


def cmd_screenshots(args) -> int:
    captions = screenshots.load_captions()
    missing = screenshots.missing(args.captures, captions)
    if missing:
        print(f"{len(missing)} captures missing, such as {missing[0]}: `fastlane ios screenshots` takes them "
              "(docs/releases.md, \"Store screenshots\")")
        return 1
    written = screenshots.make(args.captures, captions)
    print(f"Store screenshots: wrote {len(written)}, the App Store's in fastlane/screenshots/<locale>/ and Google "
          "Play's in fastlane/metadata/android/<locale>/images/")
    return 0


def cmd_walkthrough(args) -> int:
    if not (args.folder / "recording.mp4").is_file():
        print(f"No recording in {args.folder}: `fastlane ios walkthrough` makes it (docs/releases.md, \"The App Review "
              "walkthrough\")")
        return 1
    out = walkthrough.make(args.folder)
    print(f"App Review walkthrough: wrote {out}")
    return 0


def cmd_icons(args) -> int:
    result = icons.sync(check_only=args.check)
    names = ", ".join(p.relative_to(ROOT).as_posix() for p in result.changed)
    if result.missing:
        print(f"Not delivered yet (requested in REQUESTED_ASSETS.md): {', '.join(result.missing)}")
    if not result.changed:
        print("App icons (Android and iOS): up to date." if args.check else
              "App icons (Android and iOS): already up to date.")
    elif args.check:
        print(f"App icons (Android and iOS): out of date, run `story icons`: {names}")
    else:
        print(f"App icons (Android and iOS): wrote {names}")
    return 1 if args.check and result.changed else 0


def cmd_package(args) -> int:
    originals.ensure_here()
    for channel in args.channels or ["draft"]:
        for line in package.describe(package.package(channel)):
            print(line)
    return 0


def _record_what_clips_say() -> None:
    """After a delivery: each new take is recorded with the words the text has now (recorded.py)."""
    for sid in story_ids():
        for path in recorded.sync(STORIES / sid):
            print(f"Recorded what the clips say: {path.relative_to(ROOT).as_posix()}")


def cmd_publish(args) -> int:
    originals.ensure_here()
    if originals.push(dry_run=args.dry_run) != 0:
        return 1
    if not args.dry_run:
        _record_what_clips_say()
    done = publish.publish(args.channel, dry_run=args.dry_run)
    if done != 0 or args.dry_run:
        return done
    return _publish_studio(args, f"after `story publish {args.channel}`")


def _publish_studio(args, after: str) -> int:
    """The end of every command that changes content/ or uploads to Firebase: the studio shows content/ as it is here,
    so it's published again, and the family's website is never behind (docs/studio.md, "When it's published").
    --no-studio skips it (offline, say); a failure is reported, and the command fails, so it isn't missed."""
    if args.no_studio:
        print("The studio wasn't published (--no-studio): run `uv run story studio publish` when you can.")
        return 0
    print(f"Publishing the studio {after}:", flush=True)
    try:
        originals.ensure_here()
        return studio.publish()
    except (SystemExit, subprocess.CalledProcessError, OSError) as e:
        print(f"The studio wasn't published: {e}\nOnce that's fixed, run `uv run story studio publish`.",
              file=sys.stderr)
        return 1


def _no_studio(p) -> None:
    p.add_argument("--no-studio", action="store_true", help="don't publish the studio afterwards (it does by default, "
                   "so the family's website shows what changed)")


def cmd_studio(args) -> int:
    originals.ensure_here()
    if args.action == "publish":
        return studio.publish(dry_run=args.dry_run)
    for line in studio.describe(studio.build()):
        print(line)
    return 0


def cmd_corrections(args) -> int:
    done = corrections.run(args.action, args.ids, dry_run=args.dry_run)
    if args.dry_run or args.action != "approve":
        return done
    return max(done, _publish_studio(args, "after `story corrections approve`"))  # a conflict still applies the rest


def cmd_drafts(args) -> int:
    return drafts.run(args.action, " ".join(args.draft), file=Path(args.file) if args.file else None)


def cmd_approvals(args) -> int:
    done = approvals.run(args.action, args.ids, dry_run=args.dry_run)
    if args.dry_run or args.action != "apply":
        return done
    return max(done, _publish_studio(args, "after `story approvals apply`"))  # a conflict still records the rest


def cmd_briefs(args) -> int:
    words = list(args.words)
    action = words.pop(0) if words[:1] in (["list"], ["apply"]) else "list"
    if args.dry_run and action != "apply":
        raise SystemExit("--dry-run goes with `story briefs apply`.")
    done, changed = briefs.run(action, words, dry_run=args.dry_run)
    if not changed:
        return done
    # A shot changed: its request (and the studio) follow.
    return max(done, cmd_assets(argparse.Namespace(check=False, no_studio=args.no_studio)))


def cmd_notes(args) -> int:
    words = list(args.words)
    if words[:1] == ["delete"]:
        return notes.delete(words[1:], dry_run=args.dry_run)
    if args.dry_run:
        raise SystemExit("--dry-run goes with `story notes delete`.")
    return notes.run(words[1:] if words[:1] == ["list"] else words)


def cmd_originals(args) -> int:
    if args.action == "push":
        done = originals.push(dry_run=args.dry_run, forget=args.forget)
        if done != 0 or args.dry_run:
            return done
        _record_what_clips_say()
        return _publish_studio(args, "after `story originals push`")
    if args.action == "pull":
        return originals.pull(dry_run=args.dry_run)
    return originals.status(verbose=args.verbose)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="story", description="The Tale Time content pipeline (no model calls).")
    sub = parser.add_subparsers(dest="command", required=True)

    p = sub.add_parser("check", help="validate every pipeline file of the stories (bible, outline, story, shots)")
    p.add_argument("ids", nargs="*", help="story ids (default: all)")
    p.add_argument("--strict", action="store_true", help="publishing mode: every image and clip must be delivered")
    p.add_argument("-v", "--verbose", action="store_true", help="also list each asset that isn't delivered yet")
    p.set_defaults(func=cmd_check)

    p = sub.add_parser("status", help="which pipeline steps are done, each language's stage and what's left to do")
    p.add_argument("ids", nargs="*", help="story ids (default: all)")
    p.set_defaults(func=cmd_status)

    p = sub.add_parser("paths", help="print play-throughs as Markdown (from story/<lang>.json, or the outline before "
                       "that)")
    p.add_argument("id")
    p.add_argument("--all", action="store_true", help="every play-through, not just a covering set")
    p.add_argument("--lang", help="language (default: the story's first)")
    p.set_defaults(func=cmd_paths)

    p = sub.add_parser("assets", help="write the REQUESTED_ASSETS.md and REQUESTED_AUDIO.md files, at the root, in each story folder and in its audio/<lang>/ folders (every image and narration clip to make, "
                       "with its spec and description)")
    p.add_argument("--check", action="store_true", help="only report whether the file is up to date")
    _no_studio(p)
    p.set_defaults(func=cmd_assets)

    p = sub.add_parser("icons", help="put the delivered app icon (content/app/) into the Android and iOS apps, "
                       "scaled down and converted only")
    p.add_argument("--check", action="store_true", help="only report whether the apps' icon files are up to date")
    p.set_defaults(func=cmd_icons)

    p = sub.add_parser("screenshots", help="lay out the store screenshots from the app's captures, which `fastlane "
                       "ios screenshots` takes before it runs this: the App Store's in fastlane/screenshots/, Google "
                       "Play's in fastlane/metadata/android/*/images/")
    p.add_argument("--captures", type=Path, default=screenshots.CAPTURES,
                   help="where the captures are, <device>/<lang>/<shot>.png (default: iosApp/build/screenshots)")
    p.set_defaults(func=cmd_screenshots)

    p = sub.add_parser("walkthrough", help="lay out the App Review walkthrough video from the recording `fastlane ios "
                       "walkthrough` takes before it runs this: captions, taps, title and end cards, narration")
    p.add_argument("--folder", type=Path, default=walkthrough.FOLDER,
                   help="where the recording is (default: iosApp/build/walkthrough)")
    p.set_defaults(func=cmd_walkthrough)

    p = sub.add_parser("package", help="build what the app downloads (the catalog, and per story its manifest, pictures "
                       "as WebP, texts and clips as AAC) into content/.build/stories/<channel>/")
    p.add_argument("channels", nargs="*", choices=package.CHANNELS,
                   help="draft (content as it is, for debug builds; the default) or production (finished stories, for "
                   "release builds)")
    p.set_defaults(func=cmd_package)

    p = sub.add_parser("publish", help="upload a channel to Firebase Storage, stories/<channel>/ (only when the user "
                       "asks)")
    p.add_argument("channel", choices=package.CHANNELS,
                   help="draft (every story as it is, for debug builds) or production (finished stories, for release "
                   "builds)")
    p.add_argument("--dry-run", action="store_true", help="package and show what would be uploaded, upload nothing")
    _no_studio(p)
    p.set_defaults(func=cmd_publish)

    p = sub.add_parser("studio", help="the family's private website (studio/): build what it shows into "
                       "content/.build/studio/, or publish it to Firebase Storage, studio/ (assets, originals push, "
                       "publish, approvals apply and corrections approve publish it too)")
    p.add_argument("action", nargs="?", choices=("build", "publish"), default="build",
                   help="build (the default) or publish (build, then upload to studio/ and delete what it doesn't use)")
    p.add_argument("--dry-run", action="store_true", help="publish: build and show what would be uploaded, upload "
                   "nothing")
    p.set_defaults(func=cmd_studio)

    p = sub.add_parser("corrections", help="the text corrections suggested on the studio website: list them, approve "
                       "them into story/<lang>.json (the master text) or reject them")
    p.add_argument("action", nargs="?", choices=("list", "approve", "reject"), default="list",
                   help="list (the default: the pending ones, word by word), approve (into the story files, then list "
                   "the narration clips to record again) or reject")
    p.add_argument("ids", nargs="*", help="approve or reject only these (default for approve: every pending one)")
    p.add_argument("--dry-run", action="store_true", help="show what would change, change nothing")
    _no_studio(p)
    p.set_defaults(func=cmd_corrections)

    p = sub.add_parser("drafts", help="the ideas on the studio website (+ Nueva idea): list them, show one as Markdown "
                       "to start it in the pipeline, or put Claude's proposed trees on it")
    p.add_argument("action", nargs="?", choices=("list", "show", "propose"), default="list",
                   help="list (the default: each idea and where it is), show (one idea: what it's about, the proposed "
                   "trees, the tree picked) or propose (put proposed trees on an idea, checked against its category)")
    p.add_argument("draft", nargs="*", help="show, propose: the idea's code (or its first characters) or its title")
    p.add_argument("--file", help="propose: a JSON file, {\"proposals\": [{\"name\", \"summary\", \"start\", "
                   "\"nodes\"}, …]}")
    p.set_defaults(func=cmd_drafts)

    p = sub.add_parser("approvals", help="what the family approved on the studio website (a story's text, publishing "
                       "it): list them, record them in the repo, or reject them")
    p.add_argument("action", nargs="?", choices=("list", "apply", "reject"), default="list",
                   help="list (the default: the pending ones), apply (record them: the provenance, a translation's "
                   "status, the shelf) or reject")
    p.add_argument("ids", nargs="*", help="apply or reject only these (default for apply: every pending one)")
    p.add_argument("--dry-run", action="store_true", help="show what would change, change nothing")
    _no_studio(p)
    p.set_defaults(func=cmd_approvals)

    p = sub.add_parser("briefs", help="the family's own descriptions of pictures, written on the studio website: list "
                       "the pending ones, or record them in shots.json (after the shots follow them) and write the "
                       "requests again")
    p.add_argument("words", nargs="*", metavar="[list] <story id>… | apply [<story or brief id>…]",
                   help="list (the default): the pending briefs, of these stories only if given; apply: record them "
                   "(every pending one, or these stories' or briefs')")
    p.add_argument("--dry-run", action="store_true", help="with apply: show what would be recorded, change nothing")
    _no_studio(p)
    p.set_defaults(func=cmd_briefs)

    p = sub.add_parser("notes", help="the notes left on the studio website's pages (anything to change in a picture, a "
                       "choice or the words), per story and page; `notes delete` deletes them once applied")
    p.add_argument("words", nargs="*", metavar="[list] <story id>… | delete <note or story id>…",
                   help="list (the default): only these stories' notes (default: every one); delete: these notes, or "
                   "every note on these stories")
    p.add_argument("--dry-run", action="store_true", help="with delete: show what would be deleted, delete nothing")
    p.set_defaults(func=cmd_notes)

    p = sub.add_parser("originals", help="the delivered pictures and narration, which aren't in git: kept in Firebase "
                       "Storage (originals/, private) and listed in content/originals.json")
    p.add_argument("action", nargs="?", choices=("status", "push", "pull"), default="status",
                   help="status (the default: what isn't pushed or isn't here), push (upload what the bucket doesn't "
                   "have, after a delivery) or pull (download what's missing here, after a clone)")
    p.add_argument("--dry-run", action="store_true", help="show what would be uploaded or downloaded, move nothing")
    p.add_argument("--forget", action="store_true", help="push: drop the listed originals that aren't here any more "
                   "(they stay in the bucket)")
    p.add_argument("-v", "--verbose", action="store_true", help="status: list every file, not a count per folder")
    _no_studio(p)
    p.set_defaults(func=cmd_originals)

    args = parser.parse_args(argv)
    return args.func(args)


if __name__ == "__main__":
    sys.exit(main())
