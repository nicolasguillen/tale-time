import XCTest

/// Walks the whole app the way a child and a grown-up would: shelf, Noelia's cover (subscribed in the Test Store if this
/// simulator isn't yet, its download and its language cog), a
/// play-through to an ending (turning the device on the way), "Try another path", the parental gate and the parents
/// area, in Spanish, the app's language until a grown-up picks one (domain/Language). It fails if the app crashes.
final class WalkthroughTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
        // Not the first launch's welcome: testTheWelcomeOpensRevenueCatsPaywallBehindTheGate asks for it.
        app.launchArguments = ["-skipWelcome"]
        app.launch()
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
        openNoelia()
        if !element("Leer").waitForExistence(timeout: 3) && !element("Empezar de nuevo").exists {
            let either = app.descendants(matching: .any)
                .matching(NSPredicate(format: "label IN %@", ["Suscribirse para leer", "Descargar"])).firstMatch
            XCTAssertTrue(either.waitForExistence(timeout: 10), "Nothing to unlock or download: is the draft channel published?")
            if element("Suscribirse para leer").exists {
                // Not subscribed on this simulator yet: once subscribed, the book downloads at once, every language.
                subscribeInTheTestStore()
            } else {
                // Subscribed, not downloaded: one download brings every language.
                tap("Descargar")
            }
        }
        _ = element("Leer").waitForExistence(timeout: 60) || element("Empezar de nuevo").waitForExistence(timeout: 1)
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
        // The buttons rise last, after "Fin", the badges and the closing line (said aloud).
        tap("Probar otro camino", timeout: 30)
        XCTAssertTrue(element("Siguiente").exists || !element("Fin").exists)
        XCUIDevice.shared.orientation = .portrait
        tap("Volver a los cuentos")

        tap("Para adultos")
        passTheGate()
        tap("Borrar todo el progreso", timeout: 10)
        tap("Sí, olvidar")
        tap("Volver a los cuentos")
        XCTAssertTrue(element("Mis libros").waitForExistence(timeout: 5))
    }

    /// Restore purchases, in the parents area, asks RevenueCat (its Test Store, in a debug build) and says whether the
    /// store account has the subscription or lifetime (docs/purchases.md).
    func testRestorePurchasesInTheParentsArea() {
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

    /// Deleting the downloaded stories, in the parents area, deletes only the subscription's (`Library.deletable`):
    /// *Noelia and Coco*, free and inside the app, stays on My Books. On a simulator with every story open, it downloads
    /// *Noelia and the Baby Squirrel* first, so there's something to delete.
    func testDeletingTheDownloadsKeepsTheFreeStory() {
        openNoelia()
        if element("Descargar").waitForExistence(timeout: 10) {
            tap("Descargar")
            XCTAssertTrue(element("Leer").waitForExistence(timeout: 120), "The download didn't finish")
        }
        tap("Volver a los cuentos")
        tap("Para adultos")
        passTheGate()
        let delete = element("Borrar los cuentos de la suscripción")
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
        XCTAssertFalse(delete.isEnabled, "Only free stories are left: nothing to delete")
        let parents = XCTAttachment(screenshot: app.screenshot())
        parents.name = "Subscription stories deleted"
        parents.lifetime = .keepAlways
        add(parents)
        let back = element("Volver a los cuentos")
        for _ in 0..<6 where !back.isHittable { app.swipeDown() }
        // A tap while the page still glides only stops it, so tap again until the shelf is there.
        let myBooks = element("Mis libros")
        for _ in 0..<4 where !myBooks.exists {
            back.tap()
            _ = myBooks.waitForExistence(timeout: 3)
        }
        myBooks.tap()
        let coco = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Noelia y Coco'")).firstMatch
        XCTAssertTrue(coco.waitForExistence(timeout: 10) && coco.isHittable, "The free story was deleted")
        let squirrel = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Noelia y la ardillita'")).firstMatch
        XCTAssertFalse(squirrel.exists && squirrel.isHittable, "A subscription story is still on My Books")
        let shelf = XCTAttachment(screenshot: app.screenshot())
        shelf.name = "My Books after deleting"
        shelf.lifetime = .keepAlways
        add(shelf)
    }

    /// Subscribes in RevenueCat's Test Store (a debug build pays nothing) from the cover of *Noelia and the Baby
    /// Squirrel*, a subscription story on the draft channel: Subscribe to read, the gate, the subscription sheet with
    /// the store's plans, then the Test Store's own dialog. The book opens and downloads at once. Once subscribed, this
    /// simulator stays subscribed for the Test Store's period, so the test skips itself meanwhile.
    func testSubscribeInTheTestStore() throws {
        openNoelia()
        guard element("Suscribirse para leer").waitForExistence(timeout: 10) else {
            throw XCTSkip("This simulator is subscribed already (or Noelia isn't a subscription story on the draft channel)")
        }
        subscribeInTheTestStore()
        let open = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label IN %@", ["Descargando", "Leer", "Seguir leyendo"])).firstMatch
        XCTAssertTrue(open.waitForExistence(timeout: 30), "The book didn't open and download after subscribing")
        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = "Subscribed"
        screenshot.lifetime = .keepAlways
        add(screenshot)
        // Once downloaded, it's on My Books.
        XCTAssertTrue(element("Leer").waitForExistence(timeout: 120), "The download didn't finish")
        tap("Volver a los cuentos")
        tap("Mis libros")
        // Found again: the test report names an element by the label it was first found with, and the tile found
        // before subscribing said "Bloqueado".
        let noelia = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Noelia y la ardillita'")).firstMatch
        XCTAssertTrue(noelia.waitForExistence(timeout: 10) && noelia.isHittable, "Noelia isn't on My Books")
        // Open on the shelf too, at once: no lock on its tile.
        XCTAssertFalse(noelia.label.contains("Bloqueado"), "Still locked on My Books: '\(noelia.label)'")
        let shelf = XCTAttachment(screenshot: app.screenshot())
        shelf.name = "My Books"
        shelf.lifetime = .keepAlways
        add(shelf)
    }

    /// Buys lifetime in RevenueCat's Test Store from Noelia's cover: the sheet, its lifetime tile, Comprar, the Test
    /// Store's dialog; the book opens and downloads. Lifetime never ends, so this simulator skips this test and
    /// testSubscribeInTheTestStore from then on: run it on a simulator kept for that.
    func testBuyLifetimeInTheTestStore() throws {
        openNoelia()
        guard element("Suscribirse para leer").waitForExistence(timeout: 10) else {
            throw XCTSkip("Every story is open on this simulator already (subscribed, or lifetime bought)")
        }
        subscribeInTheTestStore(plan: "De por vida")
        let open = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label IN %@", ["Descargando", "Leer", "Seguir leyendo"])).firstMatch
        XCTAssertTrue(open.waitForExistence(timeout: 30), "The book didn't open and download after buying lifetime")
        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = "Lifetime bought"
        screenshot.lifetime = .keepAlways
        add(screenshot)
    }

    /// The first launch's welcome, shown again with `-showWelcome`: the parental gate over the shelf once the store's
    /// plans are there, then RevenueCat's paywall over the whole app (docs/purchases.md, "The welcome"). Online only.
    func testTheWelcomeOpensRevenueCatsPaywallBehindTheGate() {
        app.terminate()
        app.launchArguments = ["-showWelcome"]
        app.launch()
        let question = app.staticTexts.matching(NSPredicate(format: "label CONTAINS ' por '")).firstMatch
        XCTAssertTrue(question.waitForExistence(timeout: 20), "No gate on the welcome: are the store's plans there?")
        let gate = XCTAttachment(screenshot: app.screenshot())
        gate.name = "Welcome gate"
        gate.lifetime = .keepAlways
        add(gate)
        passTheGate()
        // RevenueCat's paywall is presented full screen, over the app's own screen.
        XCTAssertTrue(element("Mis libros").waitForNonExistence(timeout: 20), "RevenueCat's paywall didn't open")
        // Its words are the dashboard's, so any text will do; none means it opened blank (a published paywall that
        // iOS can't draw, docs/purchases.md, "The welcome").
        XCTAssertTrue(app.staticTexts.firstMatch.waitForExistence(timeout: 20), "RevenueCat's paywall is blank")
        sleep(1)
        let paywall = XCTAttachment(screenshot: app.screenshot())
        paywall.name = "Welcome paywall"
        paywall.lifetime = .keepAlways
        add(paywall)
    }

    /// Opens Noelia's cover: in My Books once downloaded, else in the Store. Returns its tile.
    @discardableResult
    private func openNoelia() -> XCUIElement {
        XCTAssertTrue(element("Mis libros").waitForExistence(timeout: 20), "No shelf")
        // The book's tile: its title, after "Bloqueado" (Locked) without a subscription.
        let noelia = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Noelia y la ardillita'")).firstMatch
        if !(noelia.waitForExistence(timeout: 5) && noelia.isHittable) { tap("Tienda") }
        XCTAssertTrue(noelia.waitForExistence(timeout: 10), "Noelia isn't on the shelf")
        noelia.tap()
        return noelia
    }

    /// On a locked book's cover: Subscribe to read, the gate, the sheet (its button is enabled once the store's plans
    /// are there, the monthly one picked), the tile of [plan] ("Mensual" or "De por vida"), then the Test Store's own
    /// dialog (a debug build pays nothing).
    private func subscribeInTheTestStore(plan: String = "Mensual") {
        tap("Suscribirse para leer")
        passTheGate()
        let buttons = ["Suscribirse", "Empezar la prueba gratis", "Comprar"]
        let subscribe = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label IN %@ AND enabled == true", buttons)).firstMatch
        XCTAssertTrue(subscribe.waitForExistence(timeout: 20), "No plans from the store")
        let sheet = XCTAttachment(screenshot: app.screenshot())
        sheet.name = "Subscription sheet"
        sheet.lifetime = .keepAlways
        add(sheet)
        let tile = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", plan)).firstMatch
        XCTAssertTrue(tile.waitForExistence(timeout: 5), "No '\(plan)' plan")
        tile.tap()
        if plan == "De por vida" {
            XCTAssertTrue(element("Comprar").waitForExistence(timeout: 5), "Lifetime picked, but the button isn't Comprar")
            let picked = XCTAttachment(screenshot: app.screenshot())
            picked.name = "Lifetime picked"
            picked.lifetime = .keepAlways
            add(picked)
        }
        subscribe.tap()
        let dialog = app.alerts["Test Store Purchase"]
        XCTAssertTrue(dialog.waitForExistence(timeout: 20), "No Test Store dialog")
        dialog.buttons["Test valid purchase"].tap()
    }

    /// Answers the parental gate: a multiplication written in Spanish words, typed on its number pad.
    private func passTheGate() {
        let question = app.staticTexts.matching(NSPredicate(format: "label CONTAINS ' por '")).firstMatch
        XCTAssertTrue(question.waitForExistence(timeout: 5))
        let words = ["tres": 3, "cuatro": 4, "cinco": 5, "seis": 6, "siete": 7, "ocho": 8, "nueve": 9]
        let parts = question.label.components(separatedBy: " por ")
        let answer = String(words[parts[0]]! * words[parts[1]]!)
        for digit in answer { tap(String(digit)) }
    }
}
