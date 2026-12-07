package com.nicolasguillen.taletime.platform

import okio.Path
import org.koin.core.module.Module

/**
 * Facts about the running build, bound in [platformModule].
 *
 * @property debug a debug build: a debuggable APK on Android, a debug Kotlin framework (Xcode's Debug configuration)
 *   on iOS.
 * @property version the version parents see, with the build number: "1.0 (6)".
 * @property revenueCat RevenueCat is in this build: always on Android; on iOS only when the host links it
 *   (`TALETIME_PURCHASES=YES xcodegen generate`, docs/purchases.md, "Off in v1"). Without it nothing is sold.
 */
class BuildInfo(
    val debug: Boolean,
    val version: String,
    val revenueCat: Boolean = true,
)

/**
 * Switches for an agent testing a debug build, given when it launches the app; a release build, or an app opened from
 * its icon, never has any. Bound in [platformModule]. On iOS they're launch arguments (`-skipReading`, `-openStory
 * <id>`), on Android intent extras (`--ez skipReading true`, `--es openStory <id>`). For trying and measuring the page
 * turn without a UI test, whose accessibility queries cost the app frames (docs/page-turn.md §11), for trying an
 * ending without reading the whole story, for reaching the paywall or the parents area without solving the gate, and
 * for working on the subscription while the app doesn't sell it.
 *
 * @property skipReading every page shows all its words at once and nothing is read aloud, so a plain page's corner
 *   folds up about a second after the page is shown, and a fork's cards rise right away.
 * @property openStory the app opens this downloaded story's reader from its first page, over the shelf and its cover.
 * @property openEnding with [openStory], the reader opens on this page instead (an ending's id, or any page's), along
 *   the first path that leads there: the ending's text, then its closing, at once.
 * @property autoTurn the reader turns its pages by itself: a plain page from its corner (the tap turn) a moment after
 *   the corner is up, a fork by picking a card (the one that shows the way, else each one in turn), an ending by
 *   tapping its first "?" badge, or flipping back to the last fork once every ending is found. It never stops, and the
 *   screen stays on ([KeepScreenOn]).
 * @property autoOpen with [openStory], the app opens that book's cover instead of its reader, and the book opens by
 *   itself a moment after the cover is still, closes back to its cover a moment after it's open, and so on: for trying
 *   and measuring the camera into the book (feature/BookMotion). It never stops, and the screen stays on.
 * @property skipGate the parental gate lets the agent through at once, without its question: a locked book opens
 *   RevenueCat's paywall, the grown-ups' button the parents area. The gate's own UI test still answers it.
 * @property purchases the app sells the subscription, through RevenueCat's Test Store, although this version doesn't
 *   ([com.nicolasguillen.taletime.domain.SELLS_SUBSCRIPTION], docs/purchases.md, "Off in v1"). On iOS RevenueCat must
 *   be in the build too ([BuildInfo.revenueCat]).
 * @property holdReading a page's words stop coming once this share of them (0 to 1) has come, the next one half faded
 *   in, and the page stays like that: for the store screenshots (docs/releases.md, "Store screenshots").
 * @property holdFold once a plain page is read, a finger holds its corner this far (0 to 1) along a turn's arc instead
 *   of letting it fold up, and the page stays mid-turn: for the store screenshots.
 * @property production the debug build reads the production channel, as the stores' builds do, instead of the draft:
 *   the store screenshots show what's published.
 */
class AgentFlags(
    val skipReading: Boolean = false,
    val openStory: String? = null,
    val autoTurn: Boolean = false,
    val autoOpen: Boolean = false,
    val openEnding: String? = null,
    val skipGate: Boolean = false,
    val purchases: Boolean = false,
    val holdReading: Float? = null,
    val holdFold: Float? = null,
    val production: Boolean = false,
)

/**
 * Where downloaded stories are kept (data/HostedStoryLibrary.kt): private to the app, never emptied by the system
 * (not a cache folder), and left out of device backups, since they download again.
 */
class LibraryDirectory(
    val path: Path,
)

/**
 * Koin bindings that need the platform: where the settings file, the database and the downloaded stories
 * ([LibraryDirectory]) live, the HTTP client for downloads, the [BuildInfo], and a [NarrationPlayer] for each screen
 * that reads aloud. Everything else here is a process-wide singleton (DataStore and Room both require one instance per
 * file).
 */
expect val platformModule: Module
