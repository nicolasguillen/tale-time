package com.nicolasguillen.taletime.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Period
import com.nicolasguillen.taletime.domain.PeriodUnit

/**
 * Every word the app itself shows or reads to a screen reader, in one language. The stories bring their own words
 * (`story/<lang>.json`); these are the app's. Each language is one complete [Strings], so the compiler catches a missing one.
 * Kid-facing screens use as few words as possible: pictures carry them.
 */
data class Strings(
    // Shelf and covers
    val myBooks: String,
    val store: String,
    val noBooksYet: String,
    val everyBookIsYours: String,
    val free: String,
    val locked: String,
    /** A book's price on its cover: open with a subscription. */
    val withSubscription: String,
    // A book's caption on its cover: "Ages: 4–7", "Endings: 5", "Languages: …", "Price: Free"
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
    val tryAnotherPath: String,
    /** A "?" badge on the ending screen, to a screen reader: it takes the book back toward that ending. */
    val findEnding: String,
    /** The gold arrow on the card that shows the way to the ending a "?" badge asked for, to a screen reader. */
    val wayToEnding: String,
    // The subscription: the button on a locked book's cover (before the parental gate), then its sheet
    val subscribeToRead: String,
    val subscribeTitle: String,
    val subscribeExplained: (title: String) -> String,
    /** "Monthly", "Lifetime": a plan's name, from how often it renews (null: lifetime, paid once). */
    val planName: (period: Period?) -> String,
    /** "$4.99 a month", "$29.99, once". */
    val planPrice: (price: String, period: Period?) -> String,
    /** "First 7 days free". */
    val freeTrial: (trial: Period) -> String,
    val subscribe: String,
    val startFreeTrial: String,
    /** The button when lifetime is picked. */
    val buyLifetime: String,
    /** How the subscription renews and how to cancel it, under the button (both stores ask for it). */
    val subscriptionTerms: String,
    /** With a free trial, when the first payment comes. */
    val trialTerms: String,
    /** Lifetime: one payment, nothing renews. */
    val lifetimeTerms: String,
    val termsOfUse: String,
    val privacyPolicy: String,
    val restorePurchases: String,
    val notNow: String,
    val storeUnavailable: String,
    /** The subscription waits for a grown-up's approval (Ask to Buy) or for its payment to clear. */
    val purchasePending: String,
    /** Purchases are turned off on the device (Screen Time, Google Play's parental controls). */
    val purchasesNotAllowed: String,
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
    val version: (version: String) -> String,
)

/** The numbers the parental gate writes out, 3 to 9. */
private fun numberWords(vararg words: String): (Int) -> String = { n -> words.getOrNull(n - 3) ?: n.toString() }

/** "1.3 MB", "12 MB", with the language's decimal mark: at least 0.1 MB, whole megabytes from 10 MB. */
private fun megabytes(decimal: Char): (Long) -> String =
    { bytes ->
        val tenths = ((bytes + 50_000) / 100_000).coerceAtLeast(1)
        if (tenths >= 100) "${(tenths + 5) / 10} MB" else "${tenths / 10}$decimal${tenths % 10} MB"
    }

/** Picks the word for [period]'s unit, singular or plural by its count. */
private fun Period.unitWord(
    day: Pair<String, String>,
    week: Pair<String, String>,
    month: Pair<String, String>,
    year: Pair<String, String>,
): String {
    val (one, many) =
        when (unit) {
            PeriodUnit.DAY -> day
            PeriodUnit.WEEK -> week
            PeriodUnit.MONTH -> month
            PeriodUnit.YEAR -> year
        }
    return if (count == 1) one else many
}

private fun Period.english(): String = unitWord("day" to "days", "week" to "weeks", "month" to "months", "year" to "years")

private fun Period.spanish(): String = unitWord("día" to "días", "semana" to "semanas", "mes" to "meses", "año" to "años")

private val englishNumber = numberWords("three", "four", "five", "six", "seven", "eight", "nine")
private val spanishNumber = numberWords("tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve")

val EnglishStrings =
    Strings(
        myBooks = "My Books",
        store = "Store",
        noBooksYet = "No books here yet. Pick one in the Store!",
        everyBookIsYours = "You have every book!",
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
        tryAnotherPath = "Try another path",
        findEnding = "Find another ending",
        wayToEnding = "This way to a new ending",
        subscribeToRead = "Subscribe to read",
        subscribeTitle = "Every story",
        subscribeExplained = { title ->
            "“$title” and every other story in the Store, and each new one as it comes. On every device signed in to " +
                "this store account."
        },
        planName = { period ->
            when {
                period == null -> "Lifetime"
                period.count > 1 -> "Every ${period.count} ${period.english()}"
                period.unit == PeriodUnit.DAY -> "Daily"
                period.unit == PeriodUnit.WEEK -> "Weekly"
                period.unit == PeriodUnit.MONTH -> "Monthly"
                else -> "Yearly"
            }
        },
        planPrice = { price, period ->
            when {
                period == null -> "$price, once"
                period.count == 1 -> "$price a ${period.english()}"
                else -> "$price every ${period.count} ${period.english()}"
            }
        },
        freeTrial = { trial -> if (trial.count == 1) "First ${trial.english()} free" else "First ${trial.count} ${trial.english()} free" },
        subscribe = "Subscribe",
        startFreeTrial = "Start the free trial",
        buyLifetime = "Buy",
        subscriptionTerms =
            "It renews automatically at the price shown until it's cancelled. Cancel any time, at least a day before " +
                "it renews, in the store's subscription settings.",
        trialTerms = "If it isn't cancelled before the free trial ends, the first payment is charged then.",
        lifetimeTerms = "One payment, no subscription: nothing renews, and every story stays open for good, new ones included.",
        termsOfUse = "Terms of Use",
        privacyPolicy = "Privacy Policy",
        restorePurchases = "Restore purchases",
        notNow = "Not now",
        storeUnavailable = "The store isn't available right now.",
        purchasePending = "Waiting for approval. The stories unlock by themselves once the purchase goes through.",
        purchasesNotAllowed = "Purchases are turned off on this device, in its parental controls.",
        nothingToRestore = "There's nothing to restore on this store account.",
        forGrownUps = "For grown-ups",
        close = "Close",
        gateAsk = "To continue, type the answer:",
        gateRetry = "Not quite. Try this one:",
        times = { a, b -> "${englishNumber(a)} times ${englishNumber(b)}" },
        erase = "Erase",
        storyLanguage = "Story language",
        language = "Language",
        languageExplained =
            "The app's words, and the language a new story is read in first. Each story can switch to another of its " +
                "languages with the cog on its cover.",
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
            "Delete the subscription stories on this device? The free stories stay, and so do progress and endings " +
                "found. A story downloads again when it's opened.",
        yesDelete = "Yes, delete",
        deleteDownloads = "Delete downloaded subscription stories",
        downloadsDeleted = "Done: each story downloads again when it's opened.",
        subscription = "Subscription",
        subscribed = "Subscribed: every story opens, on every device signed in to this store account.",
        lifetimeOwned = "Lifetime: every story opens, for good, on every device signed in to this store account.",
        notSubscribed =
            "No subscription. The free stories are open to everyone; the others open with a subscription or the " +
                "lifetime purchase, from their cover in the Store.",
        restoreExplained = "On a new device or after reinstalling the app, restore the subscription or lifetime here.",
        manageSubscription = "Manage subscription",
        subscriptionRestored = "Purchases restored.",
        aboutTaleTime = "About Tale Time",
        aboutStories =
            "Every story is written ahead of time with the help of AI tools, then read and reviewed by a person, " +
                "path by path, before it's published. Nothing is generated while your child reads.",
        aboutPrivacy =
            "Tale Time collects nothing about your child: no accounts, no ads, no analytics, no tracking. Progress " +
                "and settings never leave this device. Purchases, and the welcome a grown-up sees on the first launch, " +
                "go through RevenueCat under a random ID.",
        version = { version -> "Version $version" },
    )

/** Latin American Spanish: tú, and words that read the same from Mexico to Argentina (tools/prompts/translate.md). */
val SpanishStrings =
    Strings(
        myBooks = "Mis libros",
        store = "Tienda",
        noBooksYet = "Todavía no hay libros aquí. ¡Elige uno en la tienda!",
        everyBookIsYours = "¡Ya tienes todos los libros!",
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
        tryAnotherPath = "Probar otro camino",
        findEnding = "Buscar otro final",
        wayToEnding = "Por aquí hay un final nuevo",
        subscribeToRead = "Suscribirse para leer",
        subscribeTitle = "Todos los cuentos",
        subscribeExplained = { title ->
            "“$title” y todos los demás cuentos de la tienda, y cada cuento nuevo que llegue. En todos los " +
                "dispositivos con esta misma cuenta de la tienda."
        },
        planName = { period ->
            when {
                period == null -> "De por vida"
                period.count > 1 -> "Cada ${period.count} ${period.spanish()}"
                period.unit == PeriodUnit.DAY -> "Diaria"
                period.unit == PeriodUnit.WEEK -> "Semanal"
                period.unit == PeriodUnit.MONTH -> "Mensual"
                else -> "Anual"
            }
        },
        planPrice = { price, period ->
            when {
                period == null -> "$price, un solo pago"
                period.count > 1 -> "$price cada ${period.count} ${period.spanish()}"
                period.unit == PeriodUnit.WEEK -> "$price a la semana"
                else -> "$price al ${period.spanish()}"
            }
        },
        freeTrial = { trial ->
            when {
                trial.count > 1 && trial.unit == PeriodUnit.WEEK -> "Las primeras ${trial.count} semanas gratis"
                trial.count > 1 -> "Los primeros ${trial.count} ${trial.spanish()} gratis"
                trial.unit == PeriodUnit.WEEK -> "La primera semana gratis"
                else -> "El primer ${trial.spanish()} gratis"
            }
        },
        subscribe = "Suscribirse",
        startFreeTrial = "Empezar la prueba gratis",
        buyLifetime = "Comprar",
        subscriptionTerms =
            "Se renueva automáticamente al precio indicado hasta que se cancele. Puedes cancelarla cuando quieras, al " +
                "menos un día antes de que se renueve, en los ajustes de suscripciones de la tienda.",
        trialTerms = "Si no se cancela antes de que termine la prueba gratis, el primer pago se cobra en ese momento.",
        lifetimeTerms =
            "Un solo pago, sin suscripción: nada se renueva, y todos los cuentos quedan abiertos para siempre, también " +
                "los nuevos.",
        termsOfUse = "Términos de uso",
        privacyPolicy = "Política de privacidad",
        restorePurchases = "Restaurar compras",
        notNow = "Ahora no",
        storeUnavailable = "La tienda no está disponible en este momento.",
        purchasePending = "Esperando la aprobación. Los cuentos se desbloquean solos cuando se complete la compra.",
        purchasesNotAllowed = "Las compras están desactivadas en este dispositivo, en sus controles parentales.",
        nothingToRestore = "No hay nada que restaurar en esta cuenta de la tienda.",
        forGrownUps = "Para adultos",
        close = "Cerrar",
        gateAsk = "Para seguir, escribe la respuesta:",
        gateRetry = "Casi. Prueba con esta:",
        times = { a, b -> "${spanishNumber(a)} por ${spanishNumber(b)}" },
        erase = "Borrar",
        storyLanguage = "Idioma del cuento",
        language = "Idioma",
        languageExplained =
            "Las palabras de la app y el idioma en que se lee primero un cuento nuevo. Cada cuento puede cambiar a " +
                "otro de sus idiomas con el engranaje de su portada.",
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
            "¿Borrar los cuentos de la suscripción de este dispositivo? Los cuentos gratis se quedan, y también el " +
                "progreso y los finales encontrados. Cada cuento se vuelve a descargar al abrirlo.",
        yesDelete = "Sí, borrar",
        deleteDownloads = "Borrar los cuentos de la suscripción",
        downloadsDeleted = "Listo: cada cuento se vuelve a descargar al abrirlo.",
        subscription = "Suscripción",
        subscribed = "Con suscripción: todos los cuentos se abren, en todos los dispositivos con esta misma cuenta de la tienda.",
        lifetimeOwned =
            "De por vida: todos los cuentos se abren, para siempre, en todos los dispositivos con esta misma cuenta de " +
                "la tienda.",
        notSubscribed =
            "Sin suscripción. Los cuentos gratis están abiertos para todos; los demás se abren con una suscripción o " +
                "con la compra de por vida, desde su portada en la tienda.",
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
                "progreso y los ajustes nunca salen de este dispositivo. Las compras, y la bienvenida que ve un adulto " +
                "la primera vez que se abre la app, pasan por RevenueCat con un identificador aleatorio.",
        version = { version -> "Versión $version" },
    )

fun stringsFor(language: Language): Strings =
    when (language) {
        Language.ENGLISH -> EnglishStrings
        Language.SPANISH -> SpanishStrings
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
