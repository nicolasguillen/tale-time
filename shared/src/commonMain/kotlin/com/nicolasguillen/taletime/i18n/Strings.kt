package com.nicolasguillen.taletime.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.nicolasguillen.taletime.domain.Language

/**
 * Every word the app itself shows or reads to a screen reader, in one language. The stories bring their own words
 * (`story/<lang>.json`); these are the app's. Each language is one complete [Strings], so the compiler catches a missing one.
 * Kid-facing screens use as few words as possible: pictures carry them.
 */
data class Strings(
    // Shelf and covers
    val free: String,
    val locked: String,
    /** A book's price on its cover: open with a subscription. */
    val withSubscription: String,
    // A book's caption on its cover: "Ages: 4–5", "Endings: 5", "Languages: …", "Price: Free"
    val agesKey: String,
    val ageRange: (band: String) -> String,
    val endingsKey: String,
    val languagesKey: String,
    val priceKey: String,
    val read: String,
    val continueReading: String,
    val startOver: String,
    val endingsFoundOf: (found: Int, total: Int) -> String,
    val storyMissing: String,
    val backToShelf: String,
    /** The shelf when no story can be read in the app's language yet, and where a grown-up picks another. */
    val noStoriesInLanguage: String,
    // Downloads
    val download: String,
    val downloading: String,
    val downloadFailed: String,
    val needsInternet: String,
    val tryAgain: String,
    val megabytes: (bytes: Long) -> String,
    // Reader
    val storyCantOpen: String,
    val nextPage: String,
    val theEnd: String,
    val newEnding: String,
    val endingsFound: (found: Int, total: Int) -> String,
    /** A "?" badge on the ending screen, to a screen reader: it takes the book back toward that ending. */
    val findEnding: String,
    /** The gold arrow on the card that shows the way to the ending a "?" badge asked for, to a screen reader. */
    val wayToEnding: String,
    // The subscription: the button on a locked book's cover (before the parental gate and RevenueCat's paywall), and
    // what the parents area says
    val subscribeToRead: String,
    val restorePurchases: String,
    val storeUnavailable: String,
    val nothingToRestore: String,
    // Parental gate
    val forGrownUps: String,
    val close: String,
    val gateAsk: String,
    val gateRetry: String,
    val times: (a: Int, b: Int) -> String,
    val erase: String,
    // Languages
    val storyLanguage: String,
    /** The first launch's question, over a flag for each language (feature/welcome). */
    val welcomeAsk: String,
    /** Under it: where a grown-up changes the language later. */
    val welcomeLater: String,
    // Parents area
    val language: String,
    val languageExplained: String,
    val textSize: String,
    val progress: String,
    val progressExplained: String,
    val forgetEverything: String,
    val yesForget: String,
    val keep: String,
    val resetProgress: String,
    val resetDone: String,
    val downloads: String,
    val downloadsExplained: (size: String) -> String,
    val deleteDownloadsAsk: String,
    val yesDelete: String,
    val deleteDownloads: String,
    val downloadsDeleted: String,
    val subscription: String,
    val subscribed: String,
    val lifetimeOwned: String,
    val notSubscribed: String,
    val restoreExplained: String,
    val manageSubscription: String,
    val subscriptionRestored: String,
    val aboutTaleTime: String,
    val aboutStories: String,
    val aboutPrivacy: String,
    /** The button that opens the privacy policy on the website, in the app's language (behind the gate). */
    val privacyPolicy: String,
    /** Only while the app sells the subscription (docs/purchases.md, "Off in v1"). */
    val aboutPurchases: String,
    val version: (version: String) -> String,
)

/** The numbers the parental gate writes out, 3 to 9. */
internal fun numberWords(vararg words: String): (Int) -> String = { n -> words.getOrNull(n - 3) ?: n.toString() }

/** "1.3 MB", "12 MB", with the language's decimal mark: at least 0.1 MB, whole megabytes from 10 MB. */
internal fun megabytes(decimal: Char): (Long) -> String =
    { bytes ->
        val tenths = ((bytes + 50_000) / 100_000).coerceAtLeast(1)
        if (tenths >= 100) "${(tenths + 5) / 10} MB" else "${tenths / 10}$decimal${tenths % 10} MB"
    }

private val englishNumber = numberWords("three", "four", "five", "six", "seven", "eight", "nine")
private val spanishNumber = numberWords("tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve")

val EnglishStrings =
    Strings(
        free = "Free",
        locked = "Locked",
        withSubscription = "With a subscription",
        agesKey = "Ages",
        ageRange = { band -> band.replace("-", "–") },
        endingsKey = "Endings",
        languagesKey = "Languages",
        priceKey = "Price",
        read = "Read",
        continueReading = "Continue",
        startOver = "Start over",
        endingsFoundOf = { found, total -> "Endings found: $found of $total" },
        storyMissing = "This story isn't here.",
        backToShelf = "Back to the shelf",
        noStoriesInLanguage = "There are no stories in English yet. You can pick another language in “For grown-ups”.",
        download = "Download",
        downloading = "Downloading",
        downloadFailed = "The story didn't download. Check the internet connection and try again.",
        needsInternet = "Connect to the internet to download this story.",
        tryAgain = "Try again",
        megabytes = megabytes('.'),
        storyCantOpen = "This story can't be opened.",
        nextPage = "Next",
        theEnd = "The End",
        newEnding = "New!",
        endingsFound = { found, total -> "$found of $total endings found" },
        findEnding = "Find another ending",
        wayToEnding = "This way to a new ending",
        subscribeToRead = "Subscribe to read",
        restorePurchases = "Restore purchases",
        storeUnavailable = "The store isn't available right now.",
        nothingToRestore = "There's nothing to restore on this store account.",
        forGrownUps = "For grown-ups",
        close = "Close",
        gateAsk = "To continue, type the answer:",
        gateRetry = "Not quite. Try this one:",
        times = { a, b -> "${englishNumber(a)} times ${englishNumber(b)}" },
        erase = "Erase",
        storyLanguage = "Story language",
        welcomeAsk = "Which language shall we read in?",
        welcomeLater = "You can change it later, in “For grown-ups”.",
        language = "Language",
        languageExplained =
            "The app's words and the stories: the shelf shows only those in this language, and they're read in it. " +
                "Each story can switch to another of its languages with the cog on its cover.",
        textSize = "Text size",
        progress = "Progress",
        progressExplained = "Saved pages and the endings your child has found stay on this device only.",
        forgetEverything = "Forget every story's progress and endings found?",
        yesForget = "Yes, forget",
        keep = "Keep",
        resetProgress = "Reset all progress",
        resetDone = "Done: every story starts fresh.",
        downloads = "Downloaded stories",
        downloadsExplained = { size ->
            "They take $size on this device and read without the internet. When the app opens online, changes to " +
                "a story download by themselves."
        },
        deleteDownloadsAsk =
            "Delete the downloaded stories on this device? The stories that come with the app stay, and so do " +
                "progress and endings found. A story downloads again when it's opened.",
        yesDelete = "Yes, delete",
        deleteDownloads = "Delete downloaded stories",
        downloadsDeleted = "Done: each story downloads again when it's opened.",
        subscription = "Subscription",
        subscribed = "Subscribed: every story opens, on every device signed in to this store account.",
        lifetimeOwned = "Lifetime: every story opens, for good, on every device signed in to this store account.",
        notSubscribed =
            "No subscription. The free stories are open to everyone; the others open with a subscription or the " +
                "lifetime purchase: tap a locked book on the shelf.",
        restoreExplained = "On a new device or after reinstalling the app, restore the subscription or lifetime here.",
        manageSubscription = "Manage subscription",
        subscriptionRestored = "Purchases restored.",
        aboutTaleTime = "About Tale Time",
        aboutStories =
            "Every story is written ahead of time with the help of AI tools, then read and reviewed by a person, " +
                "path by path, before it's published. Nothing is generated while your child reads.",
        aboutPrivacy =
            "Tale Time collects nothing about your child: no accounts, no ads, no analytics, no tracking. Progress " +
                "and settings never leave this device.",
        privacyPolicy = "Privacy policy",
        aboutPurchases =
            "Purchases, and the subscription pages a grown-up opens from a locked book, go through RevenueCat under a " +
                "random ID.",
        version = { version -> "Version $version" },
    )

/** Latin American Spanish: tú, and words that read the same from Mexico to Argentina (tools/prompts/translate.md). */
val SpanishStrings =
    Strings(
        free = "Gratis",
        locked = "Bloqueado",
        withSubscription = "Con suscripción",
        agesKey = "Edad",
        ageRange = { band -> "de ${band.replace("-", " a ")} años" },
        endingsKey = "Finales",
        languagesKey = "Idiomas",
        priceKey = "Precio",
        read = "Leer",
        continueReading = "Seguir leyendo",
        startOver = "Empezar de nuevo",
        endingsFoundOf = { found, total -> "Finales encontrados: $found de $total" },
        storyMissing = "Este cuento no está aquí.",
        backToShelf = "Volver a los cuentos",
        noStoriesInLanguage = "Todavía no hay cuentos en español. Puedes elegir otro idioma en “Para adultos”.",
        download = "Descargar",
        downloading = "Descargando",
        downloadFailed = "El cuento no se descargó. Revisa la conexión a internet e inténtalo de nuevo.",
        needsInternet = "Conéctate a internet para descargar este cuento.",
        tryAgain = "Intentar de nuevo",
        megabytes = megabytes(','),
        storyCantOpen = "Este cuento no se puede abrir.",
        nextPage = "Siguiente",
        theEnd = "Fin",
        newEnding = "¡Nuevo!",
        endingsFound = { found, total -> "$found de $total finales encontrados" },
        findEnding = "Buscar otro final",
        wayToEnding = "Por aquí hay un final nuevo",
        subscribeToRead = "Suscribirse para leer",
        restorePurchases = "Restaurar compras",
        storeUnavailable = "La tienda no está disponible en este momento.",
        nothingToRestore = "No hay nada que restaurar en esta cuenta de la tienda.",
        forGrownUps = "Para adultos",
        close = "Cerrar",
        gateAsk = "Para seguir, escribe la respuesta:",
        gateRetry = "Casi. Prueba con esta:",
        times = { a, b -> "${spanishNumber(a)} por ${spanishNumber(b)}" },
        erase = "Borrar",
        storyLanguage = "Idioma del cuento",
        welcomeAsk = "¿En qué idioma leemos?",
        welcomeLater = "Puedes cambiarlo más tarde, en “Para adultos”.",
        language = "Idioma",
        languageExplained =
            "Las palabras de la app y los cuentos: el estante muestra solo los que están en este idioma, y se leen en " +
                "él. Cada cuento puede cambiar a otro de sus idiomas con el engranaje de su portada.",
        textSize = "Tamaño de la letra",
        progress = "Progreso",
        progressExplained =
            "Las páginas guardadas y los finales que encontró tu hijo o hija se quedan solo en este dispositivo.",
        forgetEverything = "¿Olvidar el progreso y los finales encontrados de todos los cuentos?",
        yesForget = "Sí, olvidar",
        keep = "Conservar",
        resetProgress = "Borrar todo el progreso",
        resetDone = "Listo: todos los cuentos empiezan de cero.",
        downloads = "Cuentos descargados",
        downloadsExplained = { size ->
            "Ocupan $size en este dispositivo y se leen sin internet. Cuando la app se abre con conexión, los " +
                "cambios de un cuento se descargan solos."
        },
        deleteDownloadsAsk =
            "¿Borrar los cuentos descargados de este dispositivo? Los cuentos que vienen con la app se quedan, y " +
                "también el progreso y los finales encontrados. Cada cuento se vuelve a descargar al abrirlo.",
        yesDelete = "Sí, borrar",
        deleteDownloads = "Borrar los cuentos descargados",
        downloadsDeleted = "Listo: cada cuento se vuelve a descargar al abrirlo.",
        subscription = "Suscripción",
        subscribed = "Con suscripción: todos los cuentos se abren, en todos los dispositivos con esta misma cuenta de la tienda.",
        lifetimeOwned =
            "De por vida: todos los cuentos se abren, para siempre, en todos los dispositivos con esta misma cuenta de " +
                "la tienda.",
        notSubscribed =
            "Sin suscripción. Los cuentos gratis están abiertos para todos; los demás se abren con una suscripción o " +
                "con la compra de por vida: toca un cuento con candado en el estante.",
        restoreExplained =
            "En un dispositivo nuevo o después de reinstalar la app, restaura aquí la suscripción o la compra de por vida.",
        manageSubscription = "Administrar la suscripción",
        subscriptionRestored = "Compras restauradas.",
        aboutTaleTime = "Sobre Tale Time",
        aboutStories =
            "Cada cuento se escribe con anticipación, con ayuda de herramientas de IA, y luego una persona lo lee y lo " +
                "revisa, camino por camino, antes de publicarlo. Nada se genera mientras tu hijo o hija lee.",
        aboutPrivacy =
            "Tale Time no recopila nada sobre tu hijo o hija: ni cuentas, ni anuncios, ni analíticas, ni rastreo. El " +
                "progreso y los ajustes nunca salen de este dispositivo.",
        privacyPolicy = "Política de privacidad",
        aboutPurchases =
            "Las compras, y las páginas de la suscripción que un adulto abre desde un cuento con candado, pasan por " +
                "RevenueCat con un identificador aleatorio.",
        version = { version -> "Versión $version" },
    )

fun stringsFor(language: Language): Strings =
    when (language) {
        Language.ENGLISH -> EnglishStrings
        Language.SPANISH -> SpanishStrings
        Language.GERMAN -> GermanStrings
    }

/** The app's words in the language Tale Time speaks right now. */
val LocalStrings = staticCompositionLocalOf { EnglishStrings }

/** The language Tale Time speaks right now: its words, and the language a story is offered in first. */
val LocalLanguage = staticCompositionLocalOf { Language.DEFAULT }

/** Everything inside speaks [language]. */
@Composable
fun ProvideLanguage(
    language: Language,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLanguage provides language, LocalStrings provides stringsFor(language), content = content)
}
