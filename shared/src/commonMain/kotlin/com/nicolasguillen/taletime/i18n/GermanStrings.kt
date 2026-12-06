package com.nicolasguillen.taletime.i18n

private val germanNumber = numberWords("drei", "vier", "fünf", "sechs", "sieben", "acht", "neun")

/** German as Germany writes it (`de`): *ß*, and *du* to the grown-up, as the Spanish says *tú* (plan.md §8). */
val GermanStrings =
    Strings(
        free = "Kostenlos",
        locked = "Gesperrt",
        withSubscription = "Mit Abo",
        agesKey = "Alter",
        ageRange = { band -> "${band.replace("-", "–")} Jahre" },
        endingsKey = "Enden",
        languagesKey = "Sprachen",
        priceKey = "Preis",
        read = "Lesen",
        continueReading = "Weiterlesen",
        startOver = "Neu anfangen",
        endingsFoundOf = { found, total -> "Gefundene Enden: $found von $total" },
        storyMissing = "Diese Geschichte gibt es hier nicht.",
        backToShelf = "Zurück zum Regal",
        download = "Herunterladen",
        downloading = "Wird heruntergeladen",
        downloadFailed =
            "Die Geschichte wurde nicht heruntergeladen. Prüfe die Internetverbindung und versuche es noch einmal.",
        needsInternet = "Verbinde dich mit dem Internet, um diese Geschichte herunterzuladen.",
        tryAgain = "Noch einmal versuchen",
        megabytes = megabytes(','),
        storyCantOpen = "Diese Geschichte lässt sich nicht öffnen.",
        nextPage = "Weiter",
        theEnd = "Ende",
        newEnding = "Neu!",
        endingsFound = { found, total -> "$found von $total Enden gefunden" },
        findEnding = "Ein anderes Ende finden",
        wayToEnding = "Hier entlang zu einem neuen Ende",
        subscribeToRead = "Abonnieren und lesen",
        restorePurchases = "Käufe wiederherstellen",
        storeUnavailable = "Der Store ist gerade nicht erreichbar.",
        nothingToRestore = "Mit diesem Store-Konto gibt es nichts wiederherzustellen.",
        forGrownUps = "Für Erwachsene",
        close = "Schließen",
        gateAsk = "Um weiterzumachen, gib die Antwort ein:",
        gateRetry = "Nicht ganz. Versuch diese hier:",
        times = { a, b -> "${germanNumber(a)} mal ${germanNumber(b)}" },
        erase = "Löschen",
        storyLanguage = "Sprache der Geschichte",
        welcomeAsk = "In welcher Sprache lesen wir?",
        welcomeLater = "Du kannst sie später unter „Für Erwachsene“ ändern.",
        language = "Sprache",
        languageExplained =
            "Die Wörter der App und die Sprache, in der eine neue Geschichte zuerst gelesen wird. Jede Geschichte kann " +
                "mit dem Zahnrad auf ihrem Cover in eine andere ihrer Sprachen wechseln.",
        textSize = "Schriftgröße",
        progress = "Fortschritt",
        progressExplained = "Gespeicherte Seiten und die Enden, die dein Kind gefunden hat, bleiben nur auf diesem Gerät.",
        forgetEverything = "Den Fortschritt und die gefundenen Enden aller Geschichten vergessen?",
        yesForget = "Ja, vergessen",
        keep = "Behalten",
        resetProgress = "Gesamten Fortschritt zurücksetzen",
        resetDone = "Erledigt: Jede Geschichte beginnt von vorn.",
        downloads = "Heruntergeladene Geschichten",
        downloadsExplained = { size ->
            "Sie belegen $size auf diesem Gerät und lassen sich ohne Internet lesen. Wenn die App mit Internet geöffnet " +
                "wird, laden sich Änderungen an einer Geschichte von selbst herunter."
        },
        deleteDownloadsAsk =
            "Die heruntergeladenen Geschichten auf diesem Gerät löschen? Die Geschichten, die mit der App kommen, " +
                "bleiben, ebenso der Fortschritt und die gefundenen Enden. Eine Geschichte lädt sich wieder herunter, " +
                "wenn sie geöffnet wird.",
        yesDelete = "Ja, löschen",
        deleteDownloads = "Heruntergeladene Geschichten löschen",
        downloadsDeleted = "Erledigt: Jede Geschichte lädt sich wieder herunter, wenn sie geöffnet wird.",
        subscription = "Abo",
        subscribed = "Abonniert: Jede Geschichte ist offen, auf jedem Gerät mit diesem Store-Konto.",
        lifetimeOwned = "Dauerhaft: Jede Geschichte ist offen, für immer, auf jedem Gerät mit diesem Store-Konto.",
        notSubscribed =
            "Kein Abo. Die kostenlosen Geschichten sind für alle offen; die anderen öffnen sich mit einem Abo oder dem " +
                "dauerhaften Kauf: Tippe im Regal auf ein gesperrtes Buch.",
        restoreExplained =
            "Auf einem neuen Gerät oder nach einer Neuinstallation der App stellst du hier das Abo oder den dauerhaften " +
                "Kauf wieder her.",
        manageSubscription = "Abo verwalten",
        subscriptionRestored = "Käufe wiederhergestellt.",
        aboutTaleTime = "Über Tale Time",
        aboutStories =
            "Jede Geschichte wird vorab mit Hilfe von KI-Werkzeugen geschrieben und dann von einem Menschen gelesen und " +
                "geprüft, Weg für Weg, bevor sie erscheint. Während dein Kind liest, wird nichts erzeugt.",
        aboutPrivacy =
            "Tale Time sammelt nichts über dein Kind: keine Konten, keine Werbung, keine Analysen, kein Tracking. " +
                "Fortschritt und Einstellungen verlassen dieses Gerät nie.",
        aboutPurchases =
            "Käufe und die Abo-Seiten, die ein Erwachsener über ein gesperrtes Buch öffnet, laufen über RevenueCat mit " +
                "einer zufälligen ID.",
        version = { version -> "Version $version" },
    )

/**
 * Swiss Standard German (`de-CH`): the German with *ss*, never *ß*, the Swiss decimal point and «» quotes. Only what
 * differs is written here; a test checks that no *ß* comes through from [GermanStrings].
 */
val SwissGermanStrings =
    GermanStrings.copy(
        megabytes = megabytes('.'),
        close = "Schliessen",
        welcomeLater = "Du kannst sie später unter «Für Erwachsene» ändern.",
        textSize = "Schriftgrösse",
    )
