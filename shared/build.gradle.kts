import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.work.DisableCachingByDefault
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

/**
 * Builds the app's resources folder: the static resources in `src/commonMain/appResources/` (fonts, licenses), the
 * static placeholders from `content/placeholders/`, `files/shelf.json`, the shelf the app shows until it has been
 * online once: every story in `content/catalog.json`, in order, with its access, its age band, how many endings it has
 * and its title in each language approved for production (the catalog's `approved`, what the production channel has:
 * the app offers a language only once a book has it, domain/Book.kt `languagesOffered`); and `files/intro/`, the intro
 * stories the app installs at its first launch ([FetchIntroStories]). Every other story is downloaded
 * (data/HostedStoryLibrary.kt), and the catalog fetched at launch replaces the shelf.
 */
abstract class BundleContent : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val staticResources: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val content: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val introStories: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun bundle() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        staticResources.get().asFile.copyRecursively(out)
        val files = File(out, "files")
        val root = content.get().asFile

        @Suppress("UNCHECKED_CAST")
        fun read(file: File) = JsonSlurper().parse(file) as Map<String, Any?>

        @Suppress("UNCHECKED_CAST")
        val entries = read(File(root, "catalog.json"))["stories"] as List<Map<String, Any?>>
        val shelf =
            entries.map { entry ->
                val folder = File(root, "stories/${entry["id"]}")
                val texts =
                    File(folder, "story")
                        .listFiles { f -> f.extension == "json" }
                        .orEmpty()
                        .sortedBy { it.name }
                        .map { read(it) }
                val forProduction = (entry["approved"] as List<*>?).orEmpty()
                val approved =
                    texts.filter { text ->
                        val translation = File(folder, "translations/${text["language"]}.json")
                        val nativeRead = text["translatedFrom"] == null || (translation.isFile && read(translation)["status"] == "approved")
                        text["language"] in forProduction && nativeRead
                    }
                // The first language first, as in the published catalog.
                val ordered = approved.sortedBy { if (it["translatedFrom"] == null) 0 else 1 }

                @Suppress("UNCHECKED_CAST")
                val nodes = (ordered.firstOrNull()?.get("nodes") as Map<String, Map<String, Any?>>?).orEmpty()
                entry.filterKeys { it in listOf("id", "access") } +
                    mapOf(
                        "ageBand" to ordered.firstOrNull()?.get("ageBand"),
                        "endings" to nodes.values.count { it["ending"] != null },
                        "title" to ordered.associate { it["language"] to it["title"] },
                    )
            }
        files.mkdirs()
        File(files, "shelf.json").writeText(JsonOutput.prettyPrint(JsonOutput.toJson(mapOf("format" to 1, "stories" to shelf))))
        File(root, "placeholders")
            .listFiles { f -> f.extension == "svg" }
            .orEmpty()
            .forEach { it.copyTo(File(files, "placeholders/${it.name}")) }
        introStories
            .get()
            .asFile
            .takeIf { File(it, "catalog.json").isFile }
            ?.copyRecursively(File(files, "intro"))
    }
}

/**
 * Fetches the intro stories (plan.md §5: the free stories of the intro band, `2-5`) from one channel of the content
 * host, for the app to install at its first launch (data/HostedStoryLibrary.kt): the very files `story publish` put
 * there, so the first launch online has nothing new to download. Writes `catalog.json` (the channel, the intro stories'
 * entries in its catalog, and the clips every story shares), `stories/<id>/<file>` (each one's manifest, cover and every
 * file of its manifest, in every language) and `app/<file>` (those clips).
 *
 * The catalog is fetched at every build; the files are named after their contents, so each one is fetched once into
 * [cache]. Offline, the copy last fetched from the same channel stays; with none, nothing is bundled and the build goes
 * on (a debug build downloads its intro story like any other).
 */
@DisableCachingByDefault(because = "It reads the content host")
abstract class FetchIntroStories : DefaultTask() {
    @get:Input
    abstract val channel: Property<String>

    @get:Internal
    abstract val cache: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    init {
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun fetch() {
        val channel = channel.get()
        val out = outputDir.get().asFile
        val cache = cache.get().asFile

        fun get(path: String): ByteArray {
            val escaped = "stories/$channel/$path".replace("/", "%2F")
            val url = "https://firebasestorage.googleapis.com/v0/b/tale-time-b537d.firebasestorage.app/o/$escaped?alt=media"
            val connection = URI(url).toURL().openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Cache-Control", "no-cache")
            try {
                if (connection.responseCode != 200) throw NoSuchFileException(File(path), reason = "HTTP ${connection.responseCode}")
                return connection.inputStream.use { it.readBytes() }
            } finally {
                connection.disconnect()
            }
        }

        fun sha256(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

        @Suppress("UNCHECKED_CAST")
        fun parse(data: ByteArray) = JsonSlurper().parse(data) as Map<String, Any?>

        val catalog =
            try {
                parse(get("catalog.json"))
            } catch (e: Exception) {
                val previous = File(out, "catalog.json").takeIf { it.isFile }?.let { parse(it.readBytes()) }
                if (previous?.get("channel") == channel) {
                    logger.warn(
                        "Intro stories: the $channel catalog can't be fetched (${e.message}); the copy fetched before goes in the app.",
                    )
                } else {
                    logger.warn("Intro stories: the $channel catalog can't be fetched (${e.message}); none goes in the app.")
                    out.deleteRecursively()
                    out.mkdirs()
                }
                return
            }

        /** A hosted file ({file, bytes, sha256}) at [path] in the channel, from the cache or the host, checked. */
        fun file(
            path: String,
            info: Map<*, *>,
        ): ByteArray {
            val cached = File(cache, path)
            val expected = info["sha256"].toString().lowercase()
            cached
                .takeIf { it.isFile }
                ?.readBytes()
                ?.takeIf { sha256(it) == expected }
                ?.let { return it }
            val data = get(path)
            check(data.size.toLong() == (info["bytes"] as Number).toLong() && sha256(data) == expected) {
                "Intro stories: $channel/$path doesn't match its checksum"
            }
            cached.parentFile.mkdirs()
            cached.writeBytes(data)
            return data
        }

        fun put(
            path: String,
            data: ByteArray,
        ) = File(out, path).apply { parentFile.mkdirs() }.writeBytes(data)

        @Suppress("UNCHECKED_CAST")
        val intro =
            (catalog["stories"] as List<Map<String, Any?>>).filter {
                it["ageBand"] == "2-5" && it["access"] == "free" && it["manifest"] != null
            }

        @Suppress("UNCHECKED_CAST")
        val narration = (catalog["narration"] as Map<String, Map<String, Map<String, Any?>>>?).orEmpty()
        out.deleteRecursively()
        for (entry in intro) {
            val id = entry["id"]
            val manifestInfo = entry["manifest"] as Map<*, *>
            val manifestBytes = file("$id/${manifestInfo["file"]}", manifestInfo)
            put("stories/$id/${manifestInfo["file"]}", manifestBytes)
            (entry["cover"] as Map<*, *>?)?.let { put("stories/$id/${it["file"]}", file("$id/${it["file"]}", it)) }
            @Suppress("UNCHECKED_CAST")
            val files = parse(manifestBytes)["files"] as Map<String, Map<String, Any?>>
            for ((name, info) in files) put("stories/$id/$name", file("$id/$name", info + ("file" to name)))
            logger.lifecycle(
                "Intro stories: '$id' from $channel goes in the app (${files.values.sumOf { (it["bytes"] as Number).toLong() } / 1024} KB)",
            )
        }
        for (clip in narration.values.flatMap { it.values }) put("app/${clip["file"]}", file("app/${clip["file"]}", clip))
        put(
            "catalog.json",
            JsonOutput
                .prettyPrint(
                    JsonOutput.toJson(mapOf("format" to 1, "channel" to channel, "stories" to intro, "narration" to narration)),
                ).encodeToByteArray(),
        )
        if (intro.isEmpty()) logger.lifecycle("Intro stories: the $channel catalog has none yet")
    }
}

/**
 * Writes the story format's shared fixtures into a Kotlin file for commonTest: `schema/fixtures/<name>/story/<lang>.json`,
 * every `content/stories/<id>/story/<lang>.json`, every archived `content/archive/<id>/story/<lang>.json` (kept apart:
 * they're off the shelf) and `content/catalog.json`. The app's tests then read the very files the pipeline's tests read
 * (docs/archive/plan-v1.md §10), on the JVM and on iOS alike.
 */
abstract class GenerateFixtures : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val schemaFixtures: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val stories: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val archived: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val catalog: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        fun literal(text: String) =
            buildString {
                append('"')
                for (c in text) {
                    when (c) {
                        '\\' -> append("\\\\")
                        '"' -> append("\\\"")
                        '$' -> append("\\$")
                        '\n' -> append("\\n")
                        '\r' -> append("\\r")
                        '\t' -> append("\\t")
                        else -> append(c)
                    }
                }
                append('"')
            }

        // story id -> its files, one per language: <id>/story/<lang>.json
        fun entries(files: Set<File>) =
            files
                .groupBy { it.parentFile.parentFile.name }
                .toSortedMap()
                .entries
                .joinToString("") { (id, languages) ->
                    val texts =
                        languages.sortedBy { it.name }.joinToString("") {
                            "                ${literal(it.nameWithoutExtension)} to ${literal(it.readText())},\n"
                        }
                    "        ${literal(id)} to\n            mapOf(\n$texts            ),\n"
                }

        val fixtures = schemaFixtures.files
        val content = stories.files
        val source =
            """
            |// Generated by the generateFixtures task in shared/build.gradle.kts. Don't edit.
            |package com.nicolasguillen.taletime.fixtures
            |
            |/** `schema/fixtures/<name>/story/<lang>.json`: name → language → the file. */
            |val SCHEMA_FIXTURES: Map<String, Map<String, String>> =
            |    mapOf(
            |${entries(fixtures)}    )
            |
            |/** Every `content/stories/<id>/story/<lang>.json`: story id → language → the file. */
            |val CONTENT_STORIES: Map<String, Map<String, String>> =
            |    mapOf(
            |${entries(content)}    )
            |
            |/** Every `content/archive/<id>/story/<lang>.json`, off the shelf: story id → language → the file. */
            |val ARCHIVED_STORIES: Map<String, Map<String, String>> =
            |    mapOf(
            |${entries(archived.files)}    )
            |
            |/** `content/catalog.json`. */
            |val CONTENT_CATALOG: String = ${literal(catalog.get().asFile.readText())}
            |
            """.trimMargin()
        val file = File(outputDir.get().asFile, "com/nicolasguillen/taletime/fixtures/Fixtures.kt")
        file.parentFile.mkdirs()
        file.writeText(source)
    }
}

/**
 * The channel whose intro stories go inside the app: production for a release build (Xcode's Release configuration, or
 * a Gradle task with "release" in its name, like fastlane's bundleRelease), draft for any other; `-PcontentChannel=…`
 * picks one instead. The app installs a draft copy only in a debug build (data/HostedStoryLibrary.kt).
 */
val contentChannel: String =
    providers.gradleProperty("contentChannel").orNull
        ?: if (
            providers.environmentVariable("CONFIGURATION").orNull?.startsWith("Release") == true ||
            gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
        ) {
            "production"
        } else {
            "draft"
        }

val fetchIntroStories =
    tasks.register<FetchIntroStories>("fetchIntroStories") {
        channel.set(contentChannel)
        cache.set(layout.buildDirectory.dir("introCache"))
        outputDir.set(layout.buildDirectory.dir("introStories"))
    }

val bundleContent =
    tasks.register<BundleContent>("bundleContent") {
        staticResources.set(layout.projectDirectory.dir("src/commonMain/appResources"))
        content.set(rootProject.layout.projectDirectory.dir("content"))
        introStories.set(fetchIntroStories.flatMap { it.outputDir })
        outputDir.set(layout.buildDirectory.dir("bundledContent"))
    }

val generateFixtures =
    tasks.register<GenerateFixtures>("generateFixtures") {
        val root = rootProject.layout.projectDirectory
        schemaFixtures.from(root.dir("schema/fixtures").asFileTree.matching { include("*/story/*.json") })
        stories.from(root.dir("content/stories").asFileTree.matching { include("*/story/*.json") })
        archived.from(root.dir("content/archive").asFileTree.matching { include("*/story/*.json") })
        catalog.set(root.file("content/catalog.json"))
        outputDir.set(layout.buildDirectory.dir("generated/fixtures/kotlin"))
    }

kotlin {
    compilerOptions {
        // Room's database constructor is an `expect object`.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.nicolasguillen.taletime.shared"
        compileSdk =
            libs.versions.android.compileSdk
                .get()
                .toInt()
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        androidResources.enable = true
        // Runs commonTest on the JVM too (fast feedback, no simulator needed).
        withHostTest {}
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.ui.tooling.preview)
            implementation(libs.compose.components.resources)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.navigation.compose)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.koin.compose.viewmodel.navigation)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.okio)
            implementation(libs.ktor.client.core)
            implementation(libs.room3.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.datastore.preferences.core)
            implementation(libs.coil.compose)
            implementation(libs.coil.svg)
        }
        commonTest {
            kotlin.srcDir(generateFixtures.flatMap { it.outputDir })
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.turbine)
                implementation(libs.ktor.client.mock)
                implementation(libs.okio.fakefilesystem)
            }
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.revenuecat.purchases)
            implementation(libs.revenuecat.purchases.ui)
            // BackHandler, for the paywall's sheet (data/PlayPaywall).
            implementation(libs.androidx.activity.compose)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}

dependencies {
    // Room's code generator runs per target (KSP has no commonMain pass for Room).
    listOf("kspAndroid", "kspIosArm64", "kspIosSimulatorArm64").forEach { add(it, libs.room3.compiler) }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

compose.resources {
    packageOfResClass = "com.nicolasguillen.taletime.resources"
    publicResClass = false
    customDirectory(sourceSetName = "commonMain", directoryProvider = bundleContent.flatMap { it.outputDir })
}
