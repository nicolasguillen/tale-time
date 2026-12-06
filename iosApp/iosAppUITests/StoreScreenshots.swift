import XCTest

/// Takes the store screenshots' captures (docs/releases.md, "Store screenshots"): Noelia y Coco held still on four
/// pages, with the agent switches, in the language and into the folder `fastlane ios screenshots` gives it
/// (`TEST_RUNNER_SHOTS_LANGUAGE`, `TEST_RUNNER_SHOTS_DIR`). It skips otherwise, so the walkthrough's runs pass it by.
/// The lane installs the app afresh for each language: the first launch asks which language to read in, and only the
/// ending shown has been found. A phone reads in portrait, an iPad in landscape.
final class StoreScreenshots: XCTestCase {
    private let story = "noelia-and-coco"

    /// What each language calls itself on the first launch's question (domain/Language).
    private let names = ["es": "Español", "de": "Deutsch", "en": "English"]

    /// "The End" in each language (i18n/Strings.theEnd): an ending's closing has risen.
    private let theEnd = ["es": "Fin", "de": "Ende", "en": "The End"]

    func testStoreScreenshots() throws {
        let env = ProcessInfo.processInfo.environment
        guard let language = env["SHOTS_LANGUAGE"], let folder = env["SHOTS_DIR"] else {
            throw XCTSkip("Only `fastlane ios screenshots` runs it")
        }
        let name = try XCTUnwrap(names[language], "No language \(language)")
        continueAfterFailure = false
        XCUIDevice.shared.orientation = UIDevice.current.userInterfaceIdiom == .pad ? .landscapeLeft : .portrait

        // The first launch asks which language to read in, then switches the story on the device to it in the
        // background: answered once, before any shot, so no shot opens the story before it's switched.
        try shot(nil, folder, [], answer: name, wait: 8)
        // 1. The first page, read aloud: held with most of its words come and the next one fading in.
        try shot("1-reader", folder, ["-openEnding", "p01-coco", "-holdReading", "0.86"], wait: 30)
        // 2. The fork: its question and its two cards.
        try shot("2-choice", folder, ["-skipReading", "-openEnding", "p04-fetch"], wait: 6)
        // 4. A page caught mid-turn (Play only).
        try shot("4-page-turn", folder, ["-skipReading", "-openEnding", "p02-sit", "-holdFold", "0.22"], wait: 6)
        // 3. An ending, the only one found: its badge and a "?" for the other. Last, so no other ending is found.
        try shot("3-endings", folder, ["-skipReading", "-openEnding", "e1-broom"], until: theEnd[language], wait: 4)
    }

    /// Launches the app on [arguments], answers the first launch's question with [answer] if it's asked, waits for
    /// [until] to show if given, then [wait] for the page to settle (and the home indicator to hide), and saves the
    /// screen as `<folder>/<file>.png` (with no [file], nothing).
    private func shot(
        _ file: String?,
        _ folder: String,
        _ arguments: [String],
        answer: String? = nil,
        until label: String? = nil,
        wait: TimeInterval
    ) throws {
        let app = XCUIApplication()
        // What's published for the stores (the production channel), not the draft a debug build reads.
        app.launchArguments = ["-hideSystemBars", "-production"] + (file == nil ? [] : ["-openStory", story]) + arguments
        app.launch()
        if let answer {
            let pick = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", answer)).firstMatch
            XCTAssertTrue(pick.waitForExistence(timeout: 20), "The first launch didn't ask for a language")
            pick.tap()
        }
        if let label {
            let shown = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label)).firstMatch
            XCTAssertTrue(shown.waitForExistence(timeout: 30), "No '\(label)' on screen")
        }
        Thread.sleep(forTimeInterval: wait)
        if let file {
            let png = XCUIScreen.main.screenshot().pngRepresentation
            try png.write(to: URL(fileURLWithPath: folder).appendingPathComponent("\(file).png"))
        }
        app.terminate()
    }
}
