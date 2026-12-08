import XCTest

/// Walks the app for App Review's walkthrough video (docs/releases.md, "The App Review walkthrough"), from a fresh
/// install of a Release build, in English, the way a family would: the Home Screen, the first launch's language
/// question, the shelf, *Noelia and Coco* read aloud to its first ending, a "?" badge back to the fork and on to the
/// other ending, the parental gate, the parents area with its privacy policy, and Spanish. `fastlane ios walkthrough`
/// records the screen meanwhile; this writes when each step starts and where each tap lands to
/// `<WALKTHROUGH_DIR>/timeline.jsonl`, for `story walkthrough` to caption the recording. It skips otherwise.
final class ReviewWalkthrough: XCTestCase {
    private let app = XCUIApplication()
    private var timeline: FileHandle?

    func testReviewWalkthrough() throws {
        guard let folder = ProcessInfo.processInfo.environment["WALKTHROUGH_DIR"] else {
            throw XCTSkip("Only `fastlane ios walkthrough` runs it")
        }
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
        let file = URL(fileURLWithPath: folder).appendingPathComponent("timeline.jsonl")
        FileManager.default.createFile(atPath: file.path, contents: nil)
        timeline = try FileHandle(forWritingTo: file)
        defer { try? timeline?.close() }

        // 1. The Home Screen, on Tale Time's page: the video starts there, before the app is launched. First, out of
        // the video, the test runner's icon comes off the Home Screen, so only Tale Time's own icon shows.
        XCUIDevice.shared.press(.home)
        hold(1)
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        removeTheRunnersIcon(from: springboard)
        let icon = springboard.icons["Tale Time"]
        showThePage(of: icon, in: springboard)
        hold(2)
        step(1)
        hold(3)
        tap(icon, in: springboard)

        // 2. The first launch asks which language to read in.
        let english = element("English")
        XCTAssertTrue(english.waitForExistence(timeout: 30), "The first launch didn't ask for a language")
        step(2)
        hold(3)
        tap(english)

        // 3. The shelf.
        let book = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Noelia and Coco'")).firstMatch
        XCTAssertTrue(book.waitForExistence(timeout: 20), "Noelia and Coco isn't on the shelf")
        step(3)
        hold(4)
        tap(book)

        // 4. The cover: its title is read aloud.
        let read = element("Read")
        XCTAssertTrue(read.waitForExistence(timeout: 20), "No Read on the cover")
        step(4)
        hold(5)
        tap(read)

        // 5–7. The first path: every page read aloud to its end, the fork's first card, then the ending.
        step(5)
        readUntilAFork(caption: 6)
        step(7)
        pick(0)
        readUntilTheEnd()
        step(8)
        hold(14)

        // 9. A "?" badge flips the book back to the fork, where a gold arrow points the way to the other ending.
        tap(element("Find another ending"), timeout: 30)
        step(9)
        readUntilAFork(caption: nil)
        pick(1)
        readUntilTheEnd()

        // 10. Every ending found: a button back to the shelf.
        // The reader's quiet home button has the same label: the end's button is the last one.
        let back = app.buttons.matching(NSPredicate(format: "label == 'Back to the shelf'"))
        let all = NSPredicate { _, _ in back.count > 1 }
        XCTAssertEqual(XCTWaiter.wait(for: [expectation(for: all, evaluatedWith: nil)], timeout: 60), .completed,
                       "No button back to the shelf once every ending is found")
        step(10)
        hold(5)
        tap(back.allElementsBoundByIndex.last!)

        // 11. The parental gate in front of the grown-ups' area.
        tap(element("For grown-ups"), timeout: 20)
        step(11)
        hold(4)
        passTheGate()

        // 12. The parents area: language, text size, progress, downloads.
        XCTAssertTrue(element("Text size").waitForExistence(timeout: 10), "No parents area")
        step(12)
        hold(5)
        scroll(by: 0.35)
        hold(4)

        // 13. About Tale Time, and the privacy policy on the website (Safari), then back to the app.
        let policy = element("Privacy policy")
        for _ in 0..<4 where !(policy.exists && policy.isHittable) { scroll(by: 0.35) }
        step(13)
        hold(5)
        tap(policy)
        // Safari shows the policy once it has loaded (the lane opens it once before recording, past Safari's first run).
        let safari = XCUIApplication(bundleIdentifier: "com.apple.mobilesafari")
        _ = safari.wait(for: .runningForeground, timeout: 15)
        let policyPage = safari.webViews.staticTexts.matching(NSPredicate(format: "label CONTAINS[c] 'privacy'")).firstMatch
        XCTAssertTrue(policyPage.waitForExistence(timeout: 20), "Safari didn't show the privacy policy")
        hold(6)
        app.activate()
        hold(2)

        // 14. Spanish: the app's words and the shelf change, with every story published in Spanish.
        let spanish = element("Español")
        for _ in 0..<4 where !(spanish.exists && spanish.isHittable) { scroll(by: -0.35) }
        step(14)
        hold(3)
        tap(spanish)
        XCTAssertTrue(element("Para adultos").waitForExistence(timeout: 5), "The parents area isn't in Spanish")
        hold(3)
        let volver = element("Volver a los cuentos")
        for _ in 0..<4 where !(volver.exists && volver.isHittable) { scroll(by: -0.35) }
        tap(volver)
        XCTAssertTrue(element("Tale Time").waitForExistence(timeout: 10), "No shelf")
        hold(6)
        step(15)
    }

    // MARK: - Reading

    /// Turns every page once it's read (its corner folds up) until a fork's cards are out and read; [caption] marks
    /// the first corner folded up.
    private func readUntilAFork(caption: Int?) {
        var captioned = caption == nil
        for _ in 0..<20 {
            let next = element("Next")
            let card = app.descendants(matching: .any).matching(identifier: "choice-0").firstMatch
            var waited = 0.0
            while !next.exists && !card.exists && waited < 90 {
                Thread.sleep(forTimeInterval: 0.25)
                waited += 0.25
            }
            if card.exists {
                note("fork")
                return
            }
            XCTAssertTrue(next.exists, "Neither a folded corner nor a fork")
            note("read")
            if !captioned, let caption {
                step(caption)
                captioned = true
                hold(4)
            } else {
                hold(1.5)
            }
            tap(next)
        }
        XCTFail("No fork")
    }

    /// Picks the fork's card [index] once the question and both labels are read.
    private func pick(_ index: Int) {
        hold(12)
        tap(app.descendants(matching: .any).matching(identifier: "choice-\(index)").firstMatch)
    }

    /// Turns every page once it's read until "The End" rises.
    private func readUntilTheEnd() {
        let end = element("The End")
        for _ in 0..<20 {
            let next = element("Next")
            var waited = 0.0
            while !next.exists && !end.exists && waited < 90 {
                Thread.sleep(forTimeInterval: 0.25)
                waited += 0.25
            }
            if end.exists {
                note("end")
                return
            }
            note("read")
            hold(1.5)
            tap(next)
        }
        XCTFail("Never reached an ending")
    }

    // MARK: - The parents area

    /// Answers the parental gate: a multiplication written in words, typed on its number pad.
    private func passTheGate() {
        let words = ["three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9]
        let question = app.staticTexts.matching(NSPredicate(format: "label CONTAINS ' times '")).firstMatch
        XCTAssertTrue(question.waitForExistence(timeout: 5), "No gate")
        let parts = question.label.components(separatedBy: " times ")
        let answer = String(words[parts[0]]! * words[parts[1]]!)
        for digit in answer {
            tap(element(String(digit)))
            hold(0.6)
        }
    }

    /// Scrolls the screen slowly by [share] of its height: up for a positive share, back down for a negative one.
    /// The finger goes down in the cards' right margin, past their buttons (which end at 0.9 of the width), so the
    /// video never shows it pressing one, such as "Delete downloaded stories".
    private func scroll(by share: CGFloat) {
        let x: CGFloat = 0.93, y: CGFloat = share > 0 ? 0.75 : 0.3
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: x, dy: y))
        let to = from.withOffset(CGVector(dx: 0, dy: -share * app.frame.height))
        write(["drag": [x, y, x, y - share]])
        from.press(forDuration: 0.05, thenDragTo: to, withVelocity: .slow, thenHoldForDuration: 0.2)
    }

    // MARK: - Steps and taps

    /// Takes the UI test runner's icon (XCUITest installs the runner next to the app) off the Home Screen, with its
    /// menu's Remove App → Remove from Home Screen: it stays in the App Library and keeps running the test, and it
    /// stays off when the runner is installed again. Never Delete App: that would end the test.
    private func removeTheRunnersIcon(from springboard: XCUIApplication) {
        let runner = springboard.icons.matching(NSPredicate(format: "label BEGINSWITH 'iosAppUITests'")).firstMatch
        guard runner.waitForExistence(timeout: 3) else { return }
        showThePage(of: runner, in: springboard)
        runner.press(forDuration: 1.5)
        let remove = springboard.buttons["Remove App"]
        XCTAssertTrue(remove.waitForExistence(timeout: 5), "No Remove App in the test runner icon's menu")
        remove.tap()
        let offTheHomeScreen = springboard.buttons["Remove from Home Screen"]
        XCTAssertTrue(offTheHomeScreen.waitForExistence(timeout: 5), "No Remove from Home Screen")
        offTheHomeScreen.tap()
        XCTAssertTrue(runner.waitForNonExistence(timeout: 5), "The test runner's icon is still on the Home Screen")
        hold(1)
    }

    /// Brings the Home Screen page with [icon] into view: from the first page, swiping left until it's there.
    private func showThePage(of icon: XCUIElement, in springboard: XCUIApplication) {
        XCTAssertTrue(icon.waitForExistence(timeout: 10), "No '\(icon)' on the Home Screen")
        guard !icon.isHittable else { return }
        XCUIDevice.shared.press(.home)
        hold(1)
        for _ in 0..<4 where !icon.isHittable {
            springboard.swipeLeft()
            hold(1)
        }
    }

    private func element(_ label: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label)).firstMatch
    }

    /// Taps [element] once it's there, and writes where (a share of the screen) for the video's touch marker.
    private func tap(_ element: XCUIElement, in owner: XCUIApplication? = nil, timeout: TimeInterval = 10) {
        XCTAssertTrue(element.waitForExistence(timeout: timeout), "No '\(element)' on screen")
        let screen = (owner ?? app).frame
        let frame = element.frame
        write(["tap": [Double(frame.midX / screen.width), Double(frame.midY / screen.height)]])
        element.tap()
        // The touch lands just before tap() returns: the video's dot is timed from here.
        write(["tapped": true])
    }

    private func step(_ number: Int) { write(["step": number]) }

    private func note(_ what: String) { write(["note": what]) }

    private func hold(_ seconds: TimeInterval) { Thread.sleep(forTimeInterval: seconds) }

    private func write(_ entry: [String: Any]) {
        var line = entry
        line["t"] = Date().timeIntervalSince1970
        guard let data = try? JSONSerialization.data(withJSONObject: line) else { return }
        timeline?.write(data + Data("\n".utf8))
    }
}
