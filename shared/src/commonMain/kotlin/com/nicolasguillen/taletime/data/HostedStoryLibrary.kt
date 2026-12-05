package com.nicolasguillen.taletime.data

import com.nicolasguillen.taletime.domain.Catalog
import com.nicolasguillen.taletime.domain.CatalogEntry
import com.nicolasguillen.taletime.domain.CatalogParser
import com.nicolasguillen.taletime.domain.Download
import com.nicolasguillen.taletime.domain.HostedFile
import com.nicolasguillen.taletime.domain.Installed
import com.nicolasguillen.taletime.domain.Library
import com.nicolasguillen.taletime.domain.StoryBundle
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.story.StoryFormatException
import com.nicolasguillen.taletime.story.StoryGraph
import com.nicolasguillen.taletime.story.StoryParser
import com.nicolasguillen.taletime.story.WordTime
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.Path
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** The catalog's path in a channel's folder. */
const val CATALOG_PATH = "catalog.json"

/**
 * Where the stories are downloaded from: one channel's folder on the content host (`catalog.json`, `<id>/<file>`). The
 * files are written by `story package` and uploaded by `story publish <channel>` (tools/storytool/package.py,
 * publish.py).
 *
 * @property channel [DRAFT] or [PRODUCTION].
 */
class ContentSource(
    val channel: String,
    private val urlOf: (path: String) -> String,
) {
    /** A path in the channel's folder → its URL. */
    fun url(path: String): String = urlOf(path)

    companion object {
        const val BUCKET = "tale-time-b537d.firebasestorage.app"
        const val DRAFT = "draft"
        const val PRODUCTION = "production"

        /** The finished stories, for release builds: `stories/production/`. */
        val Production = firebase(PRODUCTION)

        /**
         * Every story as it is, for debug builds: `stories/draft/`, with draft translations and whatever pictures and
         * clips are delivered so far.
         */
        val Draft = firebase(DRAFT)

        /**
         * A channel's folder on Firebase Storage: plain HTTPS, no Firebase SDK. backend/storage.rules lets anyone read
         * single files under stories/. Paths are `[a-z0-9-./]`, so only the slashes need escaping.
         */
        private fun firebase(channel: String) =
            ContentSource(channel) { path ->
                "https://firebasestorage.googleapis.com/v0/b/$BUCKET/o/${"stories/$channel/$path".replace("/", "%2F")}?alt=media"
            }
    }
}

/**
 * The intro stories inside the app (`files/intro/catalog.json`, plan.md §5): their entries in the catalog of the
 * [channel] the build fetched them from, and the clips every story shares. Their files are next to it, in
 * `files/intro/stories/<id>/` and `files/intro/app/` (shared/build.gradle.kts, FetchIntroStories).
 */
@Serializable
internal data class IntroInsideTheApp(
    val channel: String,
    val stories: List<CatalogEntry> = emptyList(),
    val narration: Map<String, Map<String, HostedFile>> = emptyMap(),
)

/** `stories/<id>/manifest-<hash>.json` (schema/manifest.schema.json): every file of one version of a story. */
@Serializable
internal data class Manifest(
    val id: String,
    val images: Map<String, String>,
    val languages: Map<String, Language>,
    val files: Map<String, FileInfo>,
) {
    /** @property timings when each word of its narrated pages is said ([Timings]), once a page's clip is here. */
    @Serializable
    data class Language(
        val story: String,
        val audio: Map<String, String> = emptyMap(),
        val timings: String? = null,
    )

    @Serializable
    data class FileInfo(
        val bytes: Long,
        val sha256: String,
    )

    /** The files to read it in [languages]: the pictures, and each language's text, clips and timings. */
    fun filesFor(languages: Collection<String>): List<String> =
        (
            images.values +
                languages.flatMap { lang ->
                    this.languages[lang]?.let { listOfNotNull(it.story, it.timings) + it.audio.values }.orEmpty()
                }
        ).distinct()
}

/**
 * `timings-<lang>-<hash>.json`: page id → `[start, end]` of each of its words in its clip, in milliseconds (measured by
 * `story package`, tools/storytool/timings.py).
 */
@Serializable
internal data class Timings(
    val clips: Map<String, List<List<Long>>> = emptyMap(),
) {
    fun words(): Map<String, List<WordTime>> =
        clips.mapValues { (_, words) -> words.filter { it.size == 2 }.map { (start, end) -> WordTime(start, end) } }
}

/**
 * The stories from the content host ([source]), kept in [directory] to read offline:
 *
 * ```
 * catalog.json            the last catalog fetched (the shelf inside the app stands in until then)
 * installed.json          story id → its manifest, the languages downloaded and the one it's read in
 * stories/<id>/<file>     its files, named after their contents: cover, manifests, texts, pictures, clips
 * app/<file>              the clips every story shares (the end of a story), named after their contents
 * ```
 *
 * A file only counts once its size and SHA-256 match its manifest, and it's written next to its final name and then
 * renamed, so a half-written file is never taken for a whole one. A story switches to a new version only once every
 * file of that version is on the device; the files of the old one are deleted at the next launch, so a story being
 * read is never pulled from under the reader. A story is downloaded whole, in every language it's published in, so it
 * can switch language offline. One download, update or delete runs at a time.
 *
 * The intro stories come inside the app ([IntroInsideTheApp]): each launch puts on the device the ones it doesn't have
 * that are on the shelf, so they're there from the first launch, offline, and come back after the parents area
 * deletes every story. From then on they're like any other: the catalog brings their new versions.
 *
 * @param readInsideTheApp a file in the app's `files/` folder: `shelf.json`, the shelf until the first launch online
 *   (only titles), and the intro stories in `intro/`. Throws when there's no such file.
 * @param preferredLanguage the language to read an intro story in, when it has it: the app's.
 * @param scope where downloads run: they outlive the screen that started them.
 * @param refreshEvery how often [refresh] goes online: once per launch, not again when the app comes back to the
 *   front a moment later.
 */
class HostedStoryLibrary(
    private val http: HttpClient,
    private val fileSystem: FileSystem,
    private val directory: Path,
    private val source: ContentSource,
    private val readInsideTheApp: suspend (path: String) -> ByteArray,
    private val scope: CoroutineScope,
    private val preferredLanguage: suspend () -> String? = { null },
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val refreshEvery: Duration = 1.minutes,
    private val clock: TimeSource = TimeSource.Monotonic,
) : StoryLibrary {
    private val json = Json { ignoreUnknownKeys = true }
    private val catalogFile = directory / "catalog.json"
    private val installedFile = directory / "installed.json"
    private val storiesDir = directory / "stories"
    private val sharedDir = directory / "app"

    /** The clips every story shares, as the last catalog read lists them. */
    private var sharedClips: Map<String, Map<String, HostedFile>> = emptyMap()

    private val mutableState = MutableStateFlow(Library())
    override val state: StateFlow<Library> = mutableState.asStateFlow()

    /** One refresh, download or delete at a time. */
    private val jobs = Mutex()

    /** When the catalog was last fetched in this run. */
    private var fetchedAt: TimeMark? = null

    /** The files the last run left behind (an old version, a half download) were deleted. */
    private var cleaned = false

    private val bundleLock = Mutex()
    private val bundles = mutableMapOf<String, Pair<Installed, StoryBundle>>()

    init {
        scope.launch { jobs.withLock { if (!state.value.ready) readSaved() } }
    }

    override suspend fun refresh() {
        jobs.withLock {
            if (!state.value.ready) readSaved()
            if (!cleaned) {
                cleaned = true
                withContext(io) { cleanUp() }
            }
            if (fetchedAt?.let { it.elapsedNow() < refreshEvery } == true) return
            val stories = fetchCatalog() ?: return
            fetchSharedClips()
            for (entry in stories) {
                val cover = entry.cover ?: continue
                runCatching {
                    ensure(
                        entry.id,
                        cover.file,
                        cover.bytes,
                        cover.sha256,
                    )
                }.onFailure { if (it is CancellationException) throw it }
            }
            val covers = withContext(io) { covers(stories) }
            mutableState.update { it.copy(covers = covers) }
            val shelf = stories.associateBy { it.id }
            for ((id, installed) in state.value.installed) {
                val entry = shelf[id]
                when {
                    // Off the shelf: it goes from the device too.
                    entry == null -> {
                        forget(id)
                    }

                    // A new version, or a language it doesn't have yet (a new translation, or a story downloaded in
                    // one language only by an older version of the app).
                    entry.manifest != null &&
                        (entry.manifest.file != installed.manifest || !installed.languages.containsAll(entry.languages.keys)) -> {
                        try {
                            install(entry, installed.reading) {}
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // The old version stays; the next launch tries again.
                        }
                    }
                }
            }
        }
    }

    override fun download(
        storyId: String,
        language: String,
    ) {
        if (state.value.downloads[storyId] is Download.Running) return
        // A language on the device already is only switched to: nothing to show.
        if (state.value.installed[storyId]
                ?.languages
                ?.contains(language) == true
        ) {
            scope.launch { jobs.withLock { switch(storyId, language) } }
            return
        }
        setDownload(storyId, Download.Running(language))
        scope.launch {
            val done =
                try {
                    jobs.withLock { downloadOrSwitch(storyId, language) }
                    true
                } catch (e: CancellationException) {
                    setDownload(storyId, null)
                    throw e
                } catch (_: Exception) {
                    false
                }
            setDownload(storyId, if (done) null else Download.Failed(language))
        }
    }

    override suspend fun load(storyId: String): StoryBundle {
        val installed = state.first { it.ready }.installed[storyId] ?: throw IllegalStateException("'$storyId' isn't downloaded")
        return bundleLock.withLock {
            bundles[storyId]?.takeIf { it.first == installed }?.second
                ?: withContext(io) { readBundle(storyId, installed) }.also { bundles[storyId] = installed to it }
        }
    }

    /** Every file of the downloaded stories; the covers, which the shelf keeps, don't count. */
    override suspend fun bytesOnDevice(): Long =
        withContext(io) {
            val covers =
                state.value.stories
                    .mapNotNull { entry -> entry.cover?.let { storiesDir / entry.id / it.file } }
                    .toSet()
            fileSystem
                .listRecursivelyOrEmpty(storiesDir)
                .filter { it !in covers }
                .sumOf { fileSystem.metadataOrNull(it)?.takeIf { m -> m.isRegularFile }?.size ?: 0L }
        }

    override suspend fun deleteDownloadedStories() {
        jobs.withLock {
            for (id in state.value.deletable) forget(id)
        }
    }

    // Catalog ---------------------------------------------------------------------------------------------------------

    /** The catalog and what's downloaded, as saved on the device, with the intro stories inside the app. */
    private suspend fun readSaved() {
        val saved =
            withContext(io) {
                val intro = introInsideTheApp()
                val catalog =
                    readText(catalogFile)?.let { runCatching { CatalogParser.parseCatalog(it) }.getOrNull() }
                        ?: shelfInsideTheApp(intro)
                val stories = catalog.stories
                sharedClips = catalog.narration
                val installed =
                    readText(installedFile)
                        ?.let { runCatching { json.decodeFromString<Map<String, Installed>>(it) }.getOrNull() }
                        .orEmpty()
                        .filter { (id, story) -> fileSystem.exists(storiesDir / id / story.manifest) }
                        .let { if (intro != null) installIntro(intro, stories, it) else it }
                Library(
                    ready = true,
                    stories = stories,
                    covers = covers(stories),
                    installed = installed,
                    narration = sharedOnDevice(),
                    insideTheApp =
                        intro
                            ?.stories
                            .orEmpty()
                            .map { it.id }
                            .toSet(),
                )
            }
        mutableState.update { saved.copy(downloads = it.downloads) }
    }

    // Inside the app --------------------------------------------------------------------------------------------------

    /** The intro stories inside the app, unless a release build finds them as they are in the draft channel. */
    private suspend fun introInsideTheApp(): IntroInsideTheApp? =
        runCatching { json.decodeFromString<IntroInsideTheApp>(readInsideTheApp(INTRO_CATALOG).decodeToString()) }
            .getOrNull()
            ?.takeIf { it.channel == source.channel || it.channel == ContentSource.PRODUCTION }

    /** The shelf inside the app, with the intro stories' own entries (their cover and their manifest). */
    private suspend fun shelfInsideTheApp(intro: IntroInsideTheApp?): Catalog {
        val shelf = runCatching { CatalogParser.parseCatalog(readInsideTheApp(SHELF).decodeToString()) }.getOrDefault(Catalog())
        val entries = intro?.stories.orEmpty().associateBy { it.id }
        return Catalog(
            stories = shelf.stories.map { entries[it.id] ?: it },
            narration = shelf.narration.ifEmpty { intro?.narration.orEmpty() },
        )
    }

    /**
     * Puts on the device the intro stories inside the app that it doesn't have and that are on [shelf] (one taken off
     * the shelf isn't put back), and the clips every story shares that the app has. Returns what's on the device then.
     */
    private suspend fun installIntro(
        intro: IntroInsideTheApp,
        shelf: List<CatalogEntry>,
        installed: Map<String, Installed>,
    ): Map<String, Installed> {
        val onShelf = shelf.map { it.id }.toSet()
        val added =
            intro.stories
                .filter { it.id !in installed && it.id in onShelf }
                .mapNotNull { entry ->
                    runCatching { entry.id to copyIntro(entry) }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrNull()
                }.toMap()
        val shared =
            intro.narration.values
                .flatMap { it.values }
                .map { it.file }
                .toSet()
        for (clip in sharedClips.values.flatMap { it.values }.filter { it.file in shared }) {
            runCatching { copyInsideTheApp("$INTRO/$SHARED_FOLDER/${clip.file}", sharedDir / clip.file, clip.bytes, clip.sha256) }
                .onFailure { if (it is CancellationException) throw it }
        }
        if (added.isEmpty()) return installed
        val all = installed + added
        write(installedFile, json.encodeToString(all).encodeToByteArray())
        return all
    }

    /** Copies an intro story from inside the app: its manifest, its cover and every file of every language. */
    private suspend fun copyIntro(entry: CatalogEntry): Installed {
        val ref = entry.manifest ?: throw IllegalStateException("'${entry.id}' has no manifest")
        val folder = storiesDir / entry.id

        suspend fun copy(file: HostedFile) =
            copyInsideTheApp("$INTRO/stories/${entry.id}/${file.file}", folder / file.file, file.bytes, file.sha256)

        copy(ref)
        entry.cover?.let { copy(it) }
        val manifest = readManifest(entry.id, ref.file)
        val langs = manifest.languages.keys.toList()
        for (name in manifest.filesFor(langs)) {
            val info = manifest.files[name] ?: throw StoryFormatException("The manifest doesn't describe '$name'")
            copy(HostedFile(name, info.bytes, info.sha256))
        }
        val preferred = preferredLanguage()
        return Installed(ref.file, langs, preferred?.takeIf { it in langs } ?: langs.first())
    }

    /** Copies a file from inside the app to [to], unless it's on the device already, and checks its size and SHA-256. */
    private suspend fun copyInsideTheApp(
        path: String,
        to: Path,
        bytes: Long,
        sha256: String,
    ) {
        if (fileSystem.metadataOrNull(to)?.size == bytes) return
        val data = readInsideTheApp(path)
        check(
            data.size.toLong() == bytes && data.toByteString().sha256().hex() == sha256.lowercase(),
        ) { "$path doesn't match its checksum" }
        write(to, data)
    }

    /** The catalog from the host, saved for offline launches, or null when it can't be fetched. */
    private suspend fun fetchCatalog(): List<CatalogEntry>? {
        val bytes =
            try {
                get(CATALOG_PATH, fresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return null
            }
        val catalog = runCatching { CatalogParser.parseCatalog(bytes.decodeToString()) }.getOrNull() ?: return null
        withContext(io) { write(catalogFile, bytes) }
        fetchedAt = clock.markNow()
        sharedClips = catalog.narration
        mutableState.update { it.copy(stories = catalog.stories) }
        return catalog.stories
    }

    /**
     * The clips every story shares, in every language, from the catalog just fetched: a few small files. One that
     * can't be fetched is tried again at the next launch; until then the end of a story reads without it.
     */
    private suspend fun fetchSharedClips() {
        for (file in sharedClips.values.flatMap { it.values }) {
            runCatching { fetch("$SHARED_FOLDER/${file.file}", sharedDir / file.file, file.bytes, file.sha256) }
                .onFailure { if (it is CancellationException) throw it }
        }
        val narration = withContext(io) { sharedOnDevice() }
        mutableState.update { it.copy(narration = narration) }
    }

    /** The shared clips the catalog lists that are on the device: language → clip id → path. */
    private fun sharedOnDevice(): Map<String, Map<String, String>> =
        sharedClips
            .mapValues { (_, clips) ->
                clips
                    .filterValues { fileSystem.metadataOrNull(sharedDir / it.file)?.size == it.bytes }
                    .mapValues { (_, file) -> (sharedDir / file.file).toString() }
            }.filterValues { it.isNotEmpty() }

    private fun covers(stories: List<CatalogEntry>): Map<String, String> =
        stories
            .mapNotNull { entry ->
                entry.cover?.takeIf { has(entry.id, it.file, it.bytes) }?.let { entry.id to (storiesDir / entry.id / it.file).toString() }
            }.toMap()

    // Downloads -------------------------------------------------------------------------------------------------------

    private suspend fun downloadOrSwitch(
        storyId: String,
        language: String,
    ) {
        if (!state.value.ready) readSaved()
        if (switch(storyId, language)) return
        // The catalog inside the app can't download anything, and a story must come from this run's catalog.
        if (fetchedAt == null) fetchCatalog() ?: throw IllegalStateException("Offline")
        val entry = state.value.stories.firstOrNull { it.id == storyId } ?: throw IllegalStateException("'$storyId' isn't on the shelf")
        install(entry, language) { fraction ->
            setDownload(storyId, Download.Running(language, fraction))
        }
    }

    /** Reads [storyId] in [language] from now on, if it's on the device in that language. */
    private suspend fun switch(
        storyId: String,
        language: String,
    ): Boolean {
        val installed = state.value.installed[storyId]?.takeIf { language in it.languages } ?: return false
        if (installed.reading != language) saveInstalled(storyId, installed.copy(reading = language))
        return true
    }

    /**
     * Brings [entry] to its current manifest, in every language it's published in: fetches the files the device
     * doesn't have, a few at a time, then switches to it, read in [reading] (or its first language, if it's not
     * published in that one any more).
     */
    private suspend fun install(
        entry: CatalogEntry,
        reading: String,
        progress: (Float) -> Unit,
    ) {
        val ref = entry.manifest ?: throw IllegalStateException("'${entry.id}' can't be downloaded yet")
        ensure(entry.id, ref.file, ref.bytes, ref.sha256)
        val manifest = withContext(io) { readManifest(entry.id, ref.file) }
        val langs = manifest.languages.keys.toList()
        val missing =
            withContext(io) {
                manifest.filesFor(langs).filter { name ->
                    val info = manifest.files[name] ?: throw StoryFormatException("The manifest doesn't describe '$name'")
                    !has(entry.id, name, info.bytes)
                }
            }
        val total = missing.sumOf { manifest.files.getValue(it).bytes }.coerceAtLeast(1)
        val done = MutableStateFlow(0L)
        val permits = Semaphore(PARALLEL_DOWNLOADS)
        progress(0f)
        coroutineScope {
            missing
                .map { name ->
                    async {
                        permits.withPermit {
                            val info = manifest.files.getValue(name)
                            ensure(entry.id, name, info.bytes, info.sha256)
                            progress(done.updateAndGet { it + info.bytes }.toFloat() / total)
                        }
                    }
                }.awaitAll()
        }
        saveInstalled(entry.id, Installed(ref.file, langs, reading.takeIf { it in langs } ?: langs.first()))
    }

    /** Downloads one file of a story unless it's on the device already, and checks its size and SHA-256. */
    private suspend fun ensure(
        storyId: String,
        name: String,
        bytes: Long,
        sha256: String,
    ) = fetch("$storyId/$name", storiesDir / storyId / name, bytes, sha256)

    /**
     * Downloads the file at [path] in the channel's folder to [to], unless it's on the device already, and checks its
     * size and SHA-256.
     */
    private suspend fun fetch(
        path: String,
        to: Path,
        bytes: Long,
        sha256: String,
    ) {
        if (withContext(io) { fileSystem.metadataOrNull(to)?.size == bytes }) return
        // A dropped connection or a garbled file is tried again a couple of times before the whole download gives up.
        var attempt = 1
        while (true) {
            try {
                val data = get(path)
                if (data.size.toLong() != bytes || data.toByteString().sha256().hex() != sha256.lowercase()) {
                    throw IllegalStateException("$path doesn't match its checksum")
                }
                withContext(io) { write(to, data) }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt == ATTEMPTS) throw e
                delay(RETRY_AFTER * attempt++)
            }
        }
    }

    private suspend fun get(
        path: String,
        fresh: Boolean = false,
    ): ByteArray {
        val response = http.get(source.url(path)) { if (fresh) header(HttpHeaders.CacheControl, "no-cache") }
        check(response.status.isSuccess()) { "$path: HTTP ${response.status}" }
        return response.bodyAsBytes()
    }

    private fun setDownload(
        storyId: String,
        download: Download?,
    ) = mutableState.update { it.copy(downloads = if (download == null) it.downloads - storyId else it.downloads + (storyId to download)) }

    // On the device ---------------------------------------------------------------------------------------------------

    private suspend fun saveInstalled(
        storyId: String,
        installed: Installed?,
    ) {
        val all = state.value.installed.let { if (installed == null) it - storyId else it + (storyId to installed) }
        withContext(io) { write(installedFile, json.encodeToString(all).encodeToByteArray()) }
        mutableState.update { it.copy(installed = all) }
    }

    /** Takes a story off the device. Its cover stays, for the shelf. */
    private suspend fun forget(storyId: String) {
        saveInstalled(storyId, null)
        withContext(io) {
            val cover =
                state.value.stories
                    .firstOrNull { it.id == storyId }
                    ?.cover
                    ?.file
            fileSystem
                .listOrNull(storiesDir / storyId)
                .orEmpty()
                .filter { it.name != cover }
                .forEach { fileSystem.delete(it) }
        }
        bundleLock.withLock { bundles.remove(storyId) }
    }

    /**
     * Deletes what no downloaded story, no cover on the shelf and no shared clip uses: old versions, half downloads,
     * old stories, old clips.
     */
    private fun cleanUp() {
        val shared = sharedClips.values.flatMap { clips -> clips.values.map { it.file } }.toSet()
        fileSystem
            .listOrNull(sharedDir)
            .orEmpty()
            .filter { it.name !in shared }
            .forEach { fileSystem.delete(it) }
        val shelf = state.value.stories.associateBy { it.id }
        val installed = state.value.installed
        for (folder in fileSystem.listOrNull(storiesDir).orEmpty()) {
            val id = folder.name
            val keep = mutableSetOf<String>()
            shelf[id]?.cover?.let { keep += it.file }
            installed[id]?.let { story ->
                keep += story.manifest
                runCatching { readManifest(id, story.manifest) }.getOrNull()?.let { keep += it.filesFor(story.languages) }
            }
            if (keep.isEmpty()) {
                fileSystem.deleteRecursively(folder)
            } else {
                fileSystem
                    .listOrNull(folder)
                    .orEmpty()
                    .filter { it.name !in keep }
                    .forEach { fileSystem.delete(it) }
            }
        }
    }

    private fun readBundle(
        storyId: String,
        installed: Installed,
    ): StoryBundle {
        val folder = storiesDir / storyId
        val manifest = readManifest(storyId, installed.manifest)
        val texts =
            installed.languages.associateWith { lang ->
                val name = manifest.languages[lang]?.story ?: throw StoryFormatException("'$storyId' has no '$lang'")
                readText(folder / name) ?: throw StoryFormatException("'$storyId' is missing $name")
            }
        val story = StoryParser.parse(texts)
        val problems = StoryGraph.problems(story)
        if (story.id != storyId || problems.isNotEmpty()) {
            throw StoryFormatException("Story '$storyId' can't be read: ${problems.ifEmpty { listOf("its id is '${story.id}'") }}")
        }
        return StoryBundle(
            story = story,
            images = manifest.images.mapValues { (_, name) -> (folder / name).toString() },
            audio =
                installed.languages.associateWith { lang ->
                    manifest.languages[lang]
                        ?.audio
                        .orEmpty()
                        .mapValues { (_, name) -> (folder / name).toString() }
                },
            // Without its timings, a narrated page still plays: its words come at the narrator's pace.
            timings =
                installed.languages.associateWith { lang ->
                    manifest.languages[lang]
                        ?.timings
                        ?.let { name -> readText(folder / name) }
                        ?.let { text -> runCatching { json.decodeFromString<Timings>(text).words() }.getOrNull() }
                        .orEmpty()
                },
            reading = story.languageFor(installed.reading),
        )
    }

    private fun readManifest(
        storyId: String,
        name: String,
    ): Manifest =
        json.decodeFromString(
            readText(storiesDir / storyId / name) ?: throw StoryFormatException("'$storyId' is missing its manifest $name"),
        )

    private fun has(
        storyId: String,
        name: String,
        bytes: Long,
    ): Boolean = fileSystem.metadataOrNull(storiesDir / storyId / name)?.size == bytes

    private fun readText(path: Path): String? = runCatching { fileSystem.read(path) { readUtf8() } }.getOrNull()

    /** Writes next to [path], then renames, so a reader never sees half a file. */
    private fun write(
        path: Path,
        data: ByteArray,
    ) {
        path.parent?.let { fileSystem.createDirectories(it) }
        val partial = path.parent!! / "${path.name}.part"
        fileSystem.write(partial) { write(data) }
        fileSystem.atomicMove(partial, path)
    }

    private fun FileSystem.listRecursivelyOrEmpty(dir: Path): List<Path> = if (exists(dir)) listRecursively(dir).toList() else emptyList()

    private companion object {
        /** The folder of the clips every story shares, in a channel's folder on the host and on the device. */
        const val SHARED_FOLDER = "app"

        /** The shelf inside the app, and the intro stories' folder and catalog. */
        const val SHELF = "shelf.json"
        const val INTRO = "intro"
        const val INTRO_CATALOG = "$INTRO/catalog.json"

        /** Files downloaded at the same time. */
        const val PARALLEL_DOWNLOADS = 4

        /** Tries per file, and the wait before the next one (longer each time). */
        const val ATTEMPTS = 3
        val RETRY_AFTER = 1.seconds
    }
}
