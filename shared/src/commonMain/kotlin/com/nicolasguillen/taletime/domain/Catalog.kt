package com.nicolasguillen.taletime.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A file in a story's folder on the content host (or the `app/` folder, for the clips every story shares), named after
 * its contents, with its size and SHA-256.
 */
@Serializable
data class HostedFile(
    val file: String,
    val bytes: Long,
    val sha256: String,
)

/**
 * A language a story is published in.
 *
 * @property bytes the story in this language alone: the pictures, the text and the narration.
 * @property narration the pages are read aloud in this language.
 */
@Serializable
data class LanguageOffer(
    val bytes: Long,
    val narration: Boolean = false,
)

/**
 * One book on the shelf, from the published catalog (`stories/<channel>/catalog.json`, schema/published-catalog.schema.json),
 * in shelf order.
 *
 * @property product the store's one-time purchase that unlocks a [Access.PAID] story, the same id on the App Store
 *   and Google Play. Null for free stories.
 * @property endings how many endings the story has, or 0 when the catalog doesn't say (an older one).
 * @property title the title in every language the story is published in, its first language first.
 * @property languages the languages it's published in, its first language first: a download brings them all. Empty in
 *   the shelf that ships inside the app (`files/shelf.json`), which knows only the titles until the app has been online
 *   once.
 * @property cover the cover picture, shown before the story is downloaded. Null while it isn't delivered.
 * @property manifest the story's current manifest: every file of this version. A new name means the story changed.
 */
@Serializable
data class CatalogEntry(
    val id: String,
    val access: Access,
    val product: String? = null,
    val ageBand: String = "",
    val endings: Int = 0,
    val title: Map<String, String> = emptyMap(),
    val languages: Map<String, LanguageOffer> = emptyMap(),
    val cover: HostedFile? = null,
    val manifest: HostedFile? = null,
) {
    /** The title in [language], else in the story's first language. */
    fun title(language: String): String = title[language] ?: title.values.firstOrNull() ?: id

    /** The language to read it in first: [preferred] when the story is published in it, else its first language. */
    fun firstChoice(preferred: String): String? = preferred.takeIf { it in languages } ?: languages.keys.firstOrNull()

    /** The languages it's published in, its first language first, from the titles until the catalog lists them. */
    val published: List<String> get() = languages.keys.ifEmpty { title.keys }.toList()

    /** It can be downloaded: the catalog it comes from was fetched from the host. */
    val downloadable: Boolean get() = manifest != null && languages.isNotEmpty()
}

@Serializable
enum class Access {
    @SerialName("free")
    FREE,

    @SerialName("paid")
    PAID,
}

/**
 * The published catalog: the shelf, and the clips every story shares.
 *
 * @property narration language → clip id → its file in the channel's `app/` folder: what the narrator says at the end
 *   of every story ([SharedClip]), recorded once per language. A language has only the clips delivered so far.
 */
@Serializable
data class Catalog(
    val stories: List<CatalogEntry> = emptyList(),
    val narration: Map<String, Map<String, HostedFile>> = emptyMap(),
)

/** The clips every story shares (content/app/narration.json), by their ids. */
object SharedClip {
    /** "The End.", before the ending's own title. */
    const val THE_END = "the-end"

    /** The story has endings still to find: tap a question mark; and there are more stories to discover. */
    const val MORE_ENDINGS = "more-endings"

    /** Every ending of the story is found: well done, and the narrator hopes they loved them. */
    const val ALL_ENDINGS = "all-endings"
}

object CatalogParser {
    private val json = Json { ignoreUnknownKeys = true }

    /** Unknown fields are skipped, so an older app can read a newer catalog. */
    fun parse(text: String): List<CatalogEntry> = parseCatalog(text).stories

    /** The whole catalog: the shelf (without a paid story that has no product) and the shared clips. */
    fun parseCatalog(text: String): Catalog =
        json.decodeFromString<Catalog>(text).let { catalog ->
            catalog.copy(stories = catalog.stories.filter { it.access == Access.FREE || it.product != null })
        }
}

/**
 * Whether a child can open this book now: free, or bought on this store account ([owned] holds the stories owned, by
 * id: each paid story's entitlement in RevenueCat is named after it).
 */
fun CatalogEntry.isOpen(owned: Set<String>): Boolean = access == Access.FREE || id in owned
