import XCTest

/// Walks the whole app the way a child and a grown-up would: shelf, cover (its download and its language cog), a
/// play-through to an ending (turning the device on the way), "Try another path", the parental gate and the parents
/// area, in Spanish, the app's language until a grown-up picks one (domain/Language). It fails if the app crashes.
final class WalkthroughTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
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

    /// No story ships inside the app: a debug build downloads them from the draft channel on Firebase Storage, so
    /// publish it first (`cd tools && uv run story publish draft`).
    func testReadToAnEndingAndVisitTheParentsArea() {
        tap("El zorro y el farolito", timeout: 20)
        if !element("Leer").waitForExistence(timeout: 3) && !element("Empezar de nuevo").exists {
            // Not downloaded yet: one download brings every language.
            XCTAssertTrue(element("Descargar").waitForExistence(timeout: 10), "Nothing to download: is the draft channel published?")
            element("Descargar").tap()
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
        tap("Probar otro camino")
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

    /// Restore purchases, in the parents area, asks RevenueCat (its Test Store, in a debug build) and says what the
    /// store account owns (docs/purchases.md).
    func testRestorePurchasesInTheParentsArea() {
        tap("Para adultos", timeout: 20)
        passTheGate()
        XCTAssertTrue(element("Compras").waitForExistence(timeout: 10), "No Purchases section")
        // Below the fold on a phone, and the button is only exposed once it's on screen.
        let restore = element("Restaurar compras")
        for _ in 0..<6 where !(restore.exists && restore.isHittable) { app.swipeUp() }
        XCTAssertTrue(restore.exists, "No Restore purchases button")
        let answers = ["Compras restauradas.", "No hay compras para restaurar en esta cuenta de la tienda."]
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

    /// Buys *Noelia and the Baby Squirrel*, paid on the draft channel, from RevenueCat's Test Store (a debug build pays
    /// nothing): the cover's Buy forever, the gate, the unlock sheet with the store's price, then the Test Store's own
    /// dialog. The book opens and downloads at once. Once bought, this simulator owns it, so the test skips itself after its first run.
    func testBuyAPaidStoryFromTheTestStore() throws {
        // In My Books once bought (or downloaded while it was free), else in the Store.
        XCTAssertTrue(element("Mis libros").waitForExistence(timeout: 20), "No shelf")
        // The book's tile: its title, after "Bloqueado" (Locked) while it isn't bought.
        let noelia = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Noelia y la ardillita'")).firstMatch
        if !(noelia.waitForExistence(timeout: 5) && noelia.isHittable) { tap("Tienda") }
        XCTAssertTrue(noelia.waitForExistence(timeout: 10), "Noelia isn't on the shelf")
        noelia.tap()
        let buyForever = element("Comprar para siempre")
        guard buyForever.waitForExistence(timeout: 10) else {
            throw XCTSkip("Noelia is already bought on this simulator (or isn't paid on the draft channel)")
        }
        buyForever.tap()
        passTheGate()
        let buy = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH 'Comprar por'")).firstMatch
        XCTAssertTrue(buy.waitForExistence(timeout: 20), "No price from the store")
        buy.tap()
        let dialog = app.alerts["Test Store Purchase"]
        XCTAssertTrue(dialog.waitForExistence(timeout: 20), "No Test Store dialog")
        dialog.buttons["Test valid purchase"].tap()
        let open = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label IN %@", ["Descargando", "Leer", "Continuar"])).firstMatch
        XCTAssertTrue(open.waitForExistence(timeout: 30), "The book didn't open and download after the purchase")
        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = "Bought"
        screenshot.lifetime = .keepAlways
        add(screenshot)
        // Back on the shelf, it's on My Books, which the shelf now shows.
        tap("Volver a los cuentos")
        XCTAssertTrue(noelia.waitForExistence(timeout: 10) && noelia.isHittable, "Noelia isn't on My Books")
        let shelf = XCTAttachment(screenshot: app.screenshot())
        shelf.name = "My Books"
        shelf.lifetime = .keepAlways
        add(shelf)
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
