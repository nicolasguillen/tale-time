import XCTest

/// Walks the whole app the way a child and a grown-up would: the shelf, Noelia's cover (subscribed in the Test Store from
/// its locked tile if this simulator isn't yet, its download and its language cog), a play-through to an ending
/// (turning the device on the way), a "?" badge back toward another ending, the parental gate and the parents area, in Spanish
/// (picked at the first launch's question on a fresh install). It fails if the app crashes.
final class WalkthroughTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
        #if PURCHASES
        // RevenueCat is in this build: sell the subscription in its Test Store, although the app doesn't sell it yet
        // (docs/purchases.md, "Off in v1").
        app.launchArguments += ["-purchases"]
        #endif
        app.launch()
        answerTheFirstLaunch()
    }

    /// A fresh install asks which language to read in before the shelf (feature/welcome): these tests read in Spanish.
    private func answerTheFirstLaunch() {
        let spanish = element("Español")
        for _ in 0..<40 where !shelf.exists {
            if spanish.exists {
                spanish.tap()
                return
            }
            usleep(250_000)
        }
    }

    /// The tests that buy need RevenueCat in the build: `TALETIME_PURCHASES=YES xcodegen generate`.
    private func needsPurchases() throws {
        #if !PURCHASES
        throw XCTSkip("RevenueCat isn't in this build (docs/purchases.md, \"Off in v1\")")
        #endif
    }

    private func element(_ label: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label)).firstMatch
    }

    private func tap(_ label: String, timeout: TimeInterval = 5) {
        let e = element(label)
        XCTAssertTrue(e.waitForExistence(timeout: timeout), "No '\(label)' on screen")
        e.tap()
    }

    /// Only the intro story ships inside the app: a debug build downloads the others from the draft channel on
    /// Firebase Storage, so publish it first (`cd tools && uv run story publish draft`).
    func testReadToAnEndingAndVisitTheParentsArea() {
        if noelia().label.contains("Bloqueado") {
            // Not subscribed on this simulator yet: once subscribed, the book downloads at once, every language.
            subscribeInTheTestStore()
        }
        noelia().tap()
        // Subscribed, not downloaded: one download brings every language.
        if element("Descargar").waitForExistence(timeout: 3) { tap("Descargar") }
        XCTAssertTrue(
            element("Leer").waitForExistence(timeout: 120) || element("Empezar de nuevo").waitForExistence(timeout: 1),
            "Noelia didn't download: is the draft channel published?"
        )
        // The cog lists every language it's published in.
        tap("Idioma del cuento")
        let english = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", "English")).firstMatch
        XCTAssertTrue(english.waitForExistence(timeout: 5), "No English in the cog's list")
        tap("Cerrar")
        if element("Empezar de nuevo").exists { tap("Empezar de nuevo") } else { tap("Leer") }

        var turned = false
        for step in 0..<40 {
            if element("Fin").exists { break }
            if step == 4, !turned {
                XCUIDevice.shared.orientation = .landscapeLeft
                turned = true
            }
            // A page's corner folds up ("Siguiente") once it's read; a fork's cards and "Fin" rise by themselves.
            let next = element("Siguiente")
            let card = app.descendants(matching: .any).matching(identifier: "choice-0").firstMatch
            var waited = 0
            while !next.exists && !card.exists && !element("Fin").exists && waited < 90 {
                sleep(1)
                waited += 1
            }
            if element("Fin").exists { break }
            if next.exists {
                // A tap on the folded corner turns the page.
                next.tap()
            } else {
                // A fork: one tap on the first card picks it, and the book flips by itself to its page.
                card.tap()
                waited = 0
                while card.exists && waited < 10 {
                    sleep(1)
                    waited += 1
                }
            }
        }
        XCTAssertTrue(element("Fin").waitForExistence(timeout: 5), "Never reached an ending")
        // A "?" badge flips the book back toward an ending not found yet.
        tap("Buscar otro final", timeout: 30)
        XCTAssertTrue(element("Siguiente").exists || !element("Fin").exists)
        XCUIDevice.shared.orientation = .portrait
        tap("Volver a los cuentos")

        tap("Para adultos")
        passTheGate()
        tap("Borrar todo el progreso", timeout: 10)
        tap("Sí, olvidar")
        tap("Volver a los cuentos")
        XCTAssertTrue(shelf.waitForExistence(timeout: 5))
    }

    /// The parents area lists every language with its flag and in its own words: Swiss Standard German switches the
    /// app's words (written with ss) at once, on the shelf too, then Spanish switches them back.
    func testTheParentsAreaSwitchesTheAppsLanguage() {
        tap("Para adultos", timeout: 20)
        passTheGate()
        tap("Deutsch (Schweiz)", timeout: 10)
        XCTAssertTrue(element("Für Erwachsene").waitForExistence(timeout: 5), "The parents area isn't in Swiss Standard German")
        XCTAssertTrue(element("Schriftgrösse").exists, "Swiss Standard German writes ss, never ß")
        keepScreenshot("Parents area in Swiss Standard German")
        tap("Zurück zum Regal")
        XCTAssertTrue(shelf.waitForExistence(timeout: 5))
        keepScreenshot("Shelf in Swiss Standard German")
        tap("Für Erwachsene")
        passTheGate(words: ["drei": 3, "vier": 4, "fünf": 5, "sechs": 6, "sieben": 7, "acht": 8, "neun": 9], times: " mal ")
        tap("Español", timeout: 10)
        XCTAssertTrue(element("Para adultos").waitForExistence(timeout: 5), "Back in Spanish")
        tap("Volver a los cuentos")
    }

    private func keepScreenshot(_ name: String) {
        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = name
        screenshot.lifetime = .keepAlways
        add(screenshot)
    }

    /// Restore purchases, in the parents area, asks RevenueCat (its Test Store, in a debug build) and says whether the
    /// store account has the subscription or lifetime (docs/purchases.md).
    func testRestorePurchasesInTheParentsArea() throws {
        try needsPurchases()
        tap("Para adultos", timeout: 20)
        passTheGate()
        XCTAssertTrue(element("Suscripción").waitForExistence(timeout: 10), "No Subscription section")
        // Below the fold on a phone, and the button is only exposed once it's on screen.
        let restore = element("Restaurar compras")
        for _ in 0..<6 where !(restore.exists && restore.isHittable) { app.swipeUp() }
        XCTAssertTrue(restore.exists, "No Restore purchases button")
        let answers = ["Compras restauradas.", "No hay nada que restaurar en esta cuenta de la tienda."]
        let answer = app.staticTexts.matching(NSPredicate(format: "label IN %@", answers)).firstMatch
        // A tap while the page still glides only stops it, so tap again until RevenueCat answers.
        for _ in 0..<4 where !answer.exists {
            restore.tap()
            _ = answer.waitForExistence(timeout: 10)
        }
        XCTAssertTrue(answer.exists, "RevenueCat didn't answer the restore")
        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = "Restored"
        screenshot.lifetime = .keepAlways
        add(screenshot)
    }

    /// Deleting the downloaded stories, in the parents area, deletes all but the intro stories (`Library.deletable`):
    /// *Noelia and Coco*, inside the app, stays downloaded. Both stay on the shelf. Unless Noelia is locked on this
    /// simulator, it downloads *Noelia and the Baby Squirrel* first, so there's something to delete.
    func testDeletingTheDownloadsKeepsTheIntroStory() {
        let open = !noelia().label.contains("Bloqueado")
        if open {
            noelia().tap()
            if element("Descargar").waitForExistence(timeout: 10) {
                tap("Descargar")
                XCTAssertTrue(element("Leer").waitForExistence(timeout: 120), "The download didn't finish")
            }
            tap("Volver a los cuentos")
        }
        tap("Para adultos")
        passTheGate()
        let delete = element("Borrar los cuentos descargados")
        for _ in 0..<6 where !(delete.exists && delete.isHittable) { app.swipeUp() }
        XCTAssertTrue(delete.exists, "No delete button")
        if delete.isEnabled {
            let yes = element("Sí, borrar")
            for _ in 0..<4 where !yes.exists {
                delete.tap()
                _ = yes.waitForExistence(timeout: 3)
            }
            yes.tap()
            XCTAssertTrue(element("Listo: cada cuento se vuelve a descargar al abrirlo.").waitForExistence(timeout: 10))
        }
        XCTAssertFalse(delete.isEnabled, "Only the intro stories are left: nothing to delete")
        let parents = XCTAttachment(screenshot: app.screenshot())
        parents.name = "Downloaded stories deleted"
        parents.lifetime = .keepAlways
        add(parents)
        let back = element("Volver a los cuentos")
        for _ in 0..<6 where !back.isHittable { app.swipeDown() }
        // A tap while the page still glides only stops it, so tap again until the shelf is there.
        for _ in 0..<4 where !shelf.exists {
            back.tap()
            _ = shelf.waitForExistence(timeout: 3)
        }
        let shelfShot = XCTAttachment(screenshot: app.screenshot())
        shelfShot.name = "The shelf after deleting"
        shelfShot.lifetime = .keepAlways
        add(shelfShot)
        // The intro story is still on the device: its cover reads it at once.
        let coco = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Noelia y Coco'")).firstMatch
        XCTAssertTrue(coco.waitForExistence(timeout: 10) && coco.isHittable, "The intro story isn't on the shelf")
        coco.tap()
        let read = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label IN %@", ["Leer", "Seguir leyendo"])).firstMatch
        XCTAssertTrue(read.waitForExistence(timeout: 10), "The intro story was deleted")
        tap("Volver a los cuentos")
        // The other story is on the shelf still, to download again.
        if open {
            noelia().tap()
            XCTAssertTrue(element("Descargar").waitForExistence(timeout: 10), "A deleted story is still downloaded")
        }
    }

    /// Subscribes in RevenueCat's Test Store (a debug build pays nothing) from the shelf: the locked tile of *Noelia and
    /// the Baby Squirrel*, a subscription story on the draft channel, the gate, RevenueCat's paywall (its pages, then the
    /// monthly plan), then the Test Store's own dialog. The paywall closes, and the book opens and downloads at once.
    /// Once subscribed, this simulator stays subscribed for the Test Store's period, so the test skips itself meanwhile.
    func testSubscribeInTheTestStore() throws {
        try needsPurchases()
        guard noelia().label.contains("Bloqueado") else {
            throw XCTSkip("This simulator is subscribed already (or Noelia isn't a subscription story on the draft channel)")
        }
        subscribeInTheTestStore()
        // Open on the shelf at once: no lock on its tile, and its download under way.
        let open = app.buttons
            .matching(NSPredicate(format: "label CONTAINS 'Noelia y la ardillita' AND NOT (label CONTAINS 'Bloqueado')"))
            .firstMatch
        XCTAssertTrue(open.waitForExistence(timeout: 30), "Still locked on the shelf after subscribing")
        let shelfShot = XCTAttachment(screenshot: app.screenshot())
        shelfShot.name = "Subscribed"
        shelfShot.lifetime = .keepAlways
        add(shelfShot)
        open.tap()
        XCTAssertTrue(element("Leer").waitForExistence(timeout: 120), "The download didn't finish")
    }

    /// Buys lifetime in RevenueCat's Test Store from Noelia's locked tile: the gate, the paywall's lifetime plan, the
    /// Test Store's dialog; the book opens and downloads. Lifetime never ends, so this simulator skips this
    /// test and testSubscribeInTheTestStore from then on: run it on a simulator kept for that.
    func testBuyLifetimeInTheTestStore() throws {
        try needsPurchases()
        guard noelia().label.contains("Bloqueado") else {
            throw XCTSkip("Every story is open on this simulator already (subscribed, or lifetime bought)")
        }
        subscribeInTheTestStore(plan: "De por vida")
        let open = app.buttons
            .matching(NSPredicate(format: "label CONTAINS 'Noelia y la ardillita' AND NOT (label CONTAINS 'Bloqueado')"))
            .firstMatch
        XCTAssertTrue(open.waitForExistence(timeout: 30), "Still locked on the shelf after buying lifetime")
        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = "Lifetime bought"
        screenshot.lifetime = .keepAlways
        add(screenshot)
    }

    /// A locked book's tile opens the parental gate, then RevenueCat's paywall over the whole app (docs/purchases.md,
    /// "The paywall"). Online only, on a simulator that isn't subscribed.
    func testALockedBookOpensRevenueCatsPaywallBehindTheGate() throws {
        try needsPurchases()
        guard noelia().label.contains("Bloqueado") else {
            throw XCTSkip("Every story is open on this simulator already (subscribed, or lifetime bought)")
        }
        noelia().tap()
        let question = app.staticTexts.matching(NSPredicate(format: "label CONTAINS ' por '")).firstMatch
        XCTAssertTrue(question.waitForExistence(timeout: 5), "No gate in front of a locked book")
        let gate = XCTAttachment(screenshot: app.screenshot())
        gate.name = "The gate"
        gate.lifetime = .keepAlways
        add(gate)
        passTheGate()
        // RevenueCat's paywall is presented full screen, over the app's own screen.
        XCTAssertTrue(shelf.waitForNonExistence(timeout: 20), "RevenueCat's paywall didn't open")
        // Its words are the dashboard's, so any text will do; none means it opened blank (a published paywall that
        // iOS can't draw, docs/purchases.md, "The paywall").
        XCTAssertTrue(app.staticTexts.firstMatch.waitForExistence(timeout: 20), "RevenueCat's paywall is blank")
        sleep(1)
        let paywall = XCTAttachment(screenshot: app.screenshot())
        paywall.name = "The paywall"
        paywall.lifetime = .keepAlways
        add(paywall)
        // An iPad turns: the paywall lays the picture beside the benefits in landscape (docs/purchases.md).
        guard UIDevice.current.userInterfaceIdiom == .pad else { return }
        XCUIDevice.shared.orientation = .landscapeLeft
        sleep(4)
        // The screen's own shot: the app's comes out sideways and half black right after turning.
        let landscape = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        landscape.name = "The paywall, landscape"
        landscape.lifetime = .keepAlways
        add(landscape)
        XCUIDevice.shared.orientation = .portrait
    }

    /// The shelf's title: on screen while the shelf is.
    private var shelf: XCUIElement { element("Tale Time") }

    /// Noelia's tile on the shelf, downloaded or not; its label starts with "Bloqueado" (Locked) without a subscription.
    private func noelia() -> XCUIElement {
        XCTAssertTrue(shelf.waitForExistence(timeout: 20), "No shelf")
        let tile = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Noelia y la ardillita'")).firstMatch
        XCTAssertTrue(tile.waitForExistence(timeout: 10), "Noelia isn't on the shelf")
        return tile
    }

    /// From the shelf: Noelia's locked tile, the gate, RevenueCat's paywall (Siguiente through any pages before the
    /// plans), the button of [plan] ("Mensual" or "De por vida"), then the Test Store's own dialog (a debug build pays
    /// nothing). The paywall closes by itself once it's bought. On the new paywall a plan's button buys it at once; on
    /// the old one it only picks the plan and "Abre todos los cuentos" buys it (drop that once the old one is gone).
    private func subscribeInTheTestStore(plan: String = "Mensual") {
        noelia().tap()
        passTheGate()
        // Not the renewal terms under the plans, which name both plans too.
        let tiles = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label CONTAINS %@ AND NOT (label CONTAINS 'renueva')", plan))
        let next = app.descendants(matching: .any).matching(NSPredicate(format: "label == 'Siguiente'"))
        for _ in 0..<6 where !tiles.allElementsBoundByIndex.contains(where: \.isHittable) {
            _ = next.firstMatch.waitForExistence(timeout: 10)
            next.allElementsBoundByIndex.first(where: \.isHittable)?.tap()
            _ = tiles.firstMatch.waitForExistence(timeout: 2)
        }
        guard let tile = tiles.allElementsBoundByIndex.first(where: \.isHittable) else {
            return XCTFail("No '\(plan)' plan on RevenueCat's paywall")
        }
        let plans = XCTAttachment(screenshot: app.screenshot())
        plans.name = "The paywall's plans"
        plans.lifetime = .keepAlways
        add(plans)
        tile.tap()
        let dialog = app.alerts["Test Store Purchase"]
        let buy = element("Abre todos los cuentos")
        if !dialog.waitForExistence(timeout: 5), buy.exists, buy.isHittable { buy.tap() }
        XCTAssertTrue(dialog.waitForExistence(timeout: 20), "No Test Store dialog")
        dialog.buttons["Test valid purchase"].tap()
        XCTAssertTrue(shelf.waitForExistence(timeout: 20), "The paywall didn't close after the purchase")
    }

    /// Answers the parental gate: a multiplication written in words (Spanish unless [words] and [times] say otherwise),
    /// typed on its number pad.
    private func passTheGate(
        words: [String: Int] = ["tres": 3, "cuatro": 4, "cinco": 5, "seis": 6, "siete": 7, "ocho": 8, "nueve": 9],
        times: String = " por "
    ) {
        let question = app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", times)).firstMatch
        XCTAssertTrue(question.waitForExistence(timeout: 5))
        let parts = question.label.components(separatedBy: times)
        let answer = String(words[parts[0]]! * words[parts[1]]!)
        for digit in answer { tap(String(digit)) }
    }
}
