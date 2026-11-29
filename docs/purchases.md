# In-app purchases (RevenueCat)

**Status (2026-11-29): built in the app, not on the stores yet.** RevenueCat is set up with both stores' credentials ("What exists in RevenueCat"). The app buys, restores and waits for approval through RevenueCat on both platforms: from the Test Store in debug builds, from the real stores in release builds. Apple's Paid Apps Agreement and Google's payments profile are being processed. *Noelia and the Baby Squirrel* is `paid` in the catalog and on the draft channel (2026-11-29), and buying it from the Test Store works in a debug build. Not yet: its products on both stores, the sandbox tests, the stores' privacy answers. This file is the plan and the reference. Facts about RevenueCat and the stores were checked on 2026-11-29 (sources at the end); check them again before relying on a version number.

## What we're building

- **Each paid book is bought on its own, once, and stays unlocked forever**: a non-consumable product on the App Store, a one-time product on Google Play. Other books are free. No subscriptions, no consumables, no ads. An "unlock all" bundle can come later as one more product (see "Entitlements").
- `content/catalog.json` stays the shelf: it says which stories are `paid` and their `product` id (`story.<name>`, the same on both stores; the schema's pattern already fits both stores' rules). The stores set the prices; the app shows the store's price in the family's currency.
- **Every purchase and restore starts behind the parental gate** (built). The unlock sheet shows the price, Buy, Restore purchases and Not now (built, waiting for a real store).
- **RevenueCat** sits between the app and the two stores: it validates each purchase with Apple or Google, keeps the record, turns it into an **entitlement** the app checks, and handles refunds and Family Sharing. The app never talks to StoreKit or Play Billing directly.

### What changes for privacy

Until now the rule was **collect nothing**: the app sends no identifier anywhere, and the old plan read entitlements from the stores on the device. RevenueCat is the app's **first third-party SDK and the first data that leaves the device**: a random ID the SDK makes up on first launch, the store's records of the purchases, and what any request carries (app and OS version, device model, language, store country, IP address). RevenueCat stores it in the US (AWS), as our processor. Nothing about the child, nothing about reading, no account, no advertising ID, and, with the setting below, no device identifier.

So the rule becomes **collect nothing about the child**, with one named exception: purchases go through RevenueCat under a random ID. The privacy policy, the support page, the in-app "About" text, both stores' privacy forms and AGENTS.md change with it ("Privacy and the stores"). All of them have to be true **before** the version with RevenueCat goes to review.

## How it works

```
catalog.json ── paid story "shy-dragon", product "story.shy_dragon"
        │
App ── Purchases (domain) ── RevenueCatPurchases (common) ── StoreClient ──┬─ Android: purchases-android ── Play Billing
        ▲                                                                   └─ iOS: purchases-ios (Swift) ── StoreKit 2
        └── owned: story ids whose entitlement is active                         both ── RevenueCat servers
```

- **Entitlements.** Each paid story has **one entitlement whose identifier is the story id** (`shy-dragon`), attached to the story's product on the App Store, on Google Play and on RevenueCat's Test Store. The app's `owned` is the set of active entitlement identifiers, so it's a set of story ids, and `isOpen` checks `id in owned` instead of `product in owned`. A bundle later is one more product attached to several stories' entitlements, with no app change (it has to be attached to every new paid story's entitlement too).
- **No offerings, no RevenueCat paywalls.** The app fetches its products by id from the catalog and draws its own unlock sheet.
- **Prices**: `products(ids)` gets the store products through RevenueCat and returns each one's localized price.
- **Buy**: `buy(productId)` buys that store product through RevenueCat. The result maps to `PurchaseResult`:
  - bought → `Bought` (the entitlement is active, `owned` updates);
  - the grown-up cancelled → `Cancelled`;
  - **waiting for approval → `Pending` (new)**: Ask to Buy on a child's Apple account in a Family Sharing group, or a Play payment that clears later (cash, some local methods). The sheet says it's waiting for a grown-up's approval; when the purchase goes through, RevenueCat updates `owned` and the book opens by itself (and downloads, if the cover is still open). A family that gives the child their own Apple ID gets Ask to Buy on every purchase, so this path is common in a kids' app;
  - purchases not allowed (Screen Time, Play parental controls), not sold in this country, store or network problem → `Unavailable(reason)`.
- **Restore**: `restore()` asks RevenueCat to restore the store account's purchases, **only when a grown-up taps the button** (it can bring up the store's sign-in; Apple says never to restore by itself). It returns what happened (new: restored, nothing to restore, unavailable), so the sheet can say "Nothing to restore on this store account" instead of closing silently. Apple requires a restore mechanism: it's in the unlock sheet, and the parents area gets one too.
- **Who the buyer is**: RevenueCat's **anonymous app user ID** only. Never `logIn`, never set attributes, never call `collectDeviceIdentifiers` (RevenueCat's own docs say not to in apps for children), no attribution or integrations. A new device or a reinstall gets a new anonymous ID, and Restore moves the purchases to it ("Transfer to new App User ID", the default restore behavior for new projects).
- **Device identifier collection off**: the native SDKs' `deviceIdentifierCollectionMode` set to manual only (purchases-ios 5.104.0+, purchases-android 11.5.0+). By default purchases-ios sends the IDFV with every request, and Apple's Kids rules (guideline 1.3) forbid sending device information to third parties. This setting is the main reason for the SDK choice below.
- **Family Sharing**: on for every non-consumable in App Store Connect, so one purchase covers the family. RevenueCat grants and revokes it with no extra setup. It can't be turned off once on, which is fine for books.
- **Offline**: RevenueCat keeps the last customer info on the device and answers from it offline. Lifetime entitlements (no expiry date) stay active in that cache however long the device stays offline (verified in the Android SDK's code; check iOS in testing).
- **Configure once, at launch**, before the shelf asks anything: purchases that finish while the app is closed (Ask to Buy approved, a Play payment cleared, an interrupted purchase) are delivered at launch, and RevenueCat has to be listening.
- **What's still public**: paid stories' files stay public-read on Firebase Storage, as today; the lock is in the app. Enough for v1 (plan.md §7.5). If copying ever matters, a Cloud Function can ask RevenueCat's REST API whether the anonymous ID owns the story before handing out a signed URL.

## The SDK: RevenueCat's native SDKs, not the KMP one

RevenueCat has a Kotlin Multiplatform SDK (`purchases-kmp-core` 4.2.1, 2026-11-25) that needs nothing in the Xcode project. It's the natural fit for this app, but **not yet**:

| | purchases-kmp 4.2.1 | native SDKs |
|---|---|---|
| iOS device identifier (IDFV) | sent with every request; the KMP configuration has no setting to stop it | off with `deviceIdentifierCollectionMode` (purchases-ios 5.104.0+) |
| Kotlin 2.4.21 | built with 2.3.20; its iOS klibs use cinterop, which Kotlin doesn't promise to read across versions | not in the Kotlin build on iOS at all |
| `:shared:allTests` (iOS) | open issue #1067: the klibs hard-code `/Applications/Xcode-16.4.app` in the test link | unaffected |
| Test Store key in a release build | the safety crash is switched off on iOS | crashes on purpose, so a test key can't ship |
| Code | one Kotlin implementation | a small client per platform behind one interface |

**Decision: purchases-android in `androidMain`, purchases-ios through Swift Package Manager in the iOS host, both behind one small interface.** Revisit purchases-kmp once it exposes the device identifier setting and is built against the Kotlin we use: switching would delete the two clients and nothing else. Don't add both: purchases-kmp already contains purchases-ios, and linking it twice crashes at launch (purchases-kmp issue #882).

**Common (`data/RevenueCatPurchases.kt`)**: a callback interface each platform implements, and the `Purchases` built on it:

```kotlin
interface StoreClient {
    fun start(apiKey: String, onOwned: (Set<String>) -> Unit)             // once, at launch; owned = active entitlement ids
    fun prices(productIds: List<String>, done: (Map<String, String>) -> Unit)
    fun buy(productId: String, done: (StoreOutcome, Set<String>?) -> Unit) // owned after a purchase
    fun restore(done: (Set<String>?) -> Unit)                              // owned after restoring, null: no answer
}

enum class StoreOutcome { BOUGHT, CANCELLED, PENDING, NOT_ALLOWED, UNAVAILABLE }
```

Callbacks, not `suspend`, so the Swift side is plain closures. `RevenueCatPurchases(client, apiKey) : Purchases` turns them into suspend functions and a `StateFlow` of story ids, maps outcomes to `PurchaseResult` (`Bought`, `Cancelled`, `Pending`, `Unavailable(notAllowed)`), and is tested in commonTest with a fake `StoreClient`. `App()` injects it at launch, so RevenueCat is configured and listening before anything else asks. `RevenueCatKeys` holds the three public keys and picks one per build.

**Android (`androidMain`)**: `com.revenuecat.purchases:purchases` (11.5.0) in the version catalog. `data/PlayStoreClient` configures with the application context, `DeviceIdentifierCollectionMode.MANUAL_ONLY` and Play's in-app messages off, and listens to customer info updates. Buying needs the current Activity: `MainActivity` hands itself over in `onCreate` (`PlayStoreClient.attach`) and lets go in `onDestroy`. A purchase Play says is already owned (bought before a reinstall, under another anonymous ID) is restored instead. Keep `MainActivity`'s `launchMode` standard (RevenueCat needs standard or singleTop), and don't remove androidx-startup's `InitializationProvider`. **Mark every Play product non-consumable in RevenueCat** (next section), or RevenueCat consumes the purchase and an anonymous user can never restore it.

The SDK merges into the manifest: `com.android.vending.BILLING`, `ACCESS_NETWORK_STATE`, an androidx-startup provider, an Amazon proxy activity and a Test Store dialog activity. It does **not** add `AD_ID`; remove it anyway, so no library can bring it in: `<uses-permission android:name="com.google.android.gms.permission.AD_ID" tools:node="remove" />`. It pins `play-services-ads-identifier` 17.0.1 (18 would add `AD_ID`) and reads the advertising ID only inside `collectDeviceIdentifiers` and the attribution setters, which we never call. If Play's checks ever flag that library, exclude it from the dependency and test the purchase paths again.

**iOS (`iosApp/`)**: in `project.yml`,

```yaml
packages:
  RevenueCat:
    url: https://github.com/RevenueCat/purchases-ios-spm.git
    exactVersion: 5.105.0
targets:
  iosApp:
    dependencies:
      - package: RevenueCat
```

then `cd iosApp && xcodegen generate`. An exact version keeps release builds reproducible; bump it on purpose. `iosApp/iosApp/RevenueCatStore.swift` implements `StoreClient`: configure with `deviceIdentifierCollectionMode` manual only, observe `customerInfoStream`, `products`, `purchase`, `restorePurchases`, and map RevenueCat's errors (`paymentPendingError`, `purchaseNotAllowedError`, `productNotAvailableForPurchaseError`, `storeProblemError`, `networkError`) to `StoreOutcome`. `MainViewController(store:)` takes it, and the iOS platform module puts it in Koin. About 80 lines of Swift; the host stays thin otherwise. No entitlement is needed: In-App Purchase is on by default for the app's App ID. purchases-ios ships its own privacy manifest.

**Keys**: RevenueCat's **public** SDK keys (`appl_…`, `goog_…`, `test_…`) ship inside apps by design and can only act for the anonymous user, so they live in the code, next to the client (`platform/`, picked by platform and `BuildInfo.debug`). **Debug builds use the Test Store key** (no store, no sandbox account, works on emulators and simulators; a release build with it crashes on purpose). **Release builds use the platform key**: TestFlight and Play's testing tracks are release builds, so they test the real stores with sandbox payments. RevenueCat **secret** keys never go into the app or the repo.

## One-time setup

Done by you, except what Claude can do through RevenueCat's tools (next section). Keep every key file with the others (`~/.appstoreconnect/`, `~/.googleplay/`), never in the repo, `chmod 600`.

### Apple (App Store Connect)

1. **Paid Apps Agreement**: Business → Agreements: the Account Holder signs it and fills in banking and tax. Nothing can be sold until it's active.
2. **Small Business Program**: apply (15% commission instead of 30% under USD 1M a year).
3. **In-App Purchase key for RevenueCat** (required): Users and Access → Integrations → In-App Purchase → generate. Download the `.p8` once (`~/.appstoreconnect/SubscriptionKey_<KEYID>.p8`), note the Key ID; the Issuer ID is the account's. No shared secret: that's only for StoreKit 1.
4. **App Store Connect API key for RevenueCat** (optional, lets RevenueCat import products): a new key with the **App Manager** role, plus the Vendor number (Payments and Financial Reports). Not the personal admin key fastlane uses.
5. **App Store Server Notifications V2**: paste RevenueCat's URL (App Store app settings in RevenueCat) as the production and sandbox URL, so refunds and Family Sharing changes arrive right away.
6. **Sandbox**: Users and Access → Sandbox → a tester or two, and a sandbox Family Sharing group to try Ask to Buy.

### Google (Play Console and Cloud)

1. **Payments profile** (the "merchant account"): Play Console → **Manage account → Play apps settings → Monetization settings → Payments profile** (the account's menu, not the app's; called "Google Play Billing" in some consoles; the Console's search box finds it too). It needs a physical address (no PO box) and a bank account in the same country, and its link to the developer account can never be undone. In the **public merchant profile** (what buyers see), enter the public details by hand rather than copying the private ones: website https://tale-time-b537d.web.app/support, support email `tale-time-admin@proton.me`, a short statement name ("TALE TIME"). Then enroll in the 15% service fee tier.
2. **Trader status (EU Digital Services Act)**: every developer declares it by **2027-02-01** (Play Console → Account details). Selling in the EU makes you a trader, and a trader's address and phone number are shown on Google Play from 2027-03-01 (according to third-party guides; check Google's own page). Apple's DSA declaration (App Store Connect → Business) shows a trader's address, phone and email to EU users too. If your home address shouldn't be public, set up a business address before you declare.
3. **A build with RevenueCat on internal testing first**: Play lets you create in-app products only once a build declaring `BILLING` is uploaded.
4. **Service account for RevenueCat**, its own, in `tale-time-b537d` (not fastlane's `play-publisher`):
   ```bash
   gcloud services enable playdeveloperreporting.googleapis.com pubsub.googleapis.com --project tale-time-b537d
   gcloud iam service-accounts create revenuecat --project tale-time-b537d --display-name "RevenueCat"
   for role in roles/pubsub.editor roles/monitoring.viewer; do
     gcloud projects add-iam-policy-binding tale-time-b537d --role "$role" \
       --member serviceAccount:revenuecat@tale-time-b537d.iam.gserviceaccount.com
   done
   gcloud iam service-accounts keys create ~/.googleplay/taletime-revenuecat.json \
     --iam-account revenuecat@tale-time-b537d.iam.gserviceaccount.com --project tale-time-b537d
   chmod 600 ~/.googleplay/taletime-revenuecat.json
   ```
   Then Play Console → Users and permissions → invite that email, Tale Time only: View app information and download bulk reports (read-only); View financial data, orders, and cancellation survey responses; Manage orders and subscriptions. (Manage store presence only if RevenueCat should create the products.) New credentials can take up to 36 hours to work.
5. **Real-time developer notifications** (strongly recommended: without them refunds show up late): RevenueCat creates the Pub/Sub topic and its push subscription with the service account. Its Pub/Sub Editor role can't change the topic's permissions, so grant Google Play the right to publish: `gcloud pubsub topics add-iam-policy-binding Play-Store-Notifications --project tale-time-b537d --member serviceAccount:google-play-developer-notifications@system.gserviceaccount.com --role roles/pubsub.publisher` (done 2026-11-29). Then paste the topic into Play Console → Monetize with Play → Monetization setup and send the test notification.
6. **License testers**: Settings → License testing → your Google account and the testers'.

### RevenueCat

1. Project **Tale Time**.
2. **Apps**: App Store (bundle id `com.nicolasguillen.taletime`, the In-App Purchase key, the optional API key), Play Store (package `com.nicolasguillen.taletime`, the service account JSON, the Pub/Sub topic), and the **Test Store** (Apps and providers → Test configuration).
3. The three **public SDK keys** go into the code (above).
4. Nothing that collects more: no integrations, no customer attributes, no attribution, diagnostics off (the default). Restore behavior: Transfer to new App User ID.

### What exists in RevenueCat

Account: yours, with your personal Proton address. Project **Tale Time** (`proj58e1ce57`), created 2026-11-29:

| App | RevenueCat id | Public SDK key (ships in the app) | Store credentials |
|---|---|---|---|
| Test Store | `appee7f290eb3` | `test_efXxLBcriPJqgOuaLiluzunzmjO` | none needed |
| Tale Time (App Store), `com.nicolasguillen.taletime` | `app28f928fd14` | `appl_DCtBVaBElqorQXWyMaCFDNgZXlT` | In-App Purchase key `MXY359LD93` (valid, 2026-11-29; the file is in `~/.appstoreconnect/`), server notifications set; not yet: the optional API key |
| Tale Time (Play Store), `com.nicolasguillen.taletime` | `appf11394a461` | `goog_ZVWWHNOvtJrnjZsqDevMwIwhCsG` | service account `revenuecat@tale-time-b537d.iam.gserviceaccount.com` created 2026-11-29 (Pub/Sub Editor, Monitoring Viewer; key in `~/.googleplay/taletime-revenuecat.json`), invited in Play Console and uploaded to RevenueCat (all three checks valid, 2026-11-29); Pub/Sub topic `projects/tale-time-b537d/topics/Play-Store-Notifications`, set in Play Console; the test notification reached RevenueCat (HTTP 200, 2026-11-29) |

| Entitlement | id | Products attached |
|---|---|---|
| `noelia-and-the-baby-squirrel` | `entlee5e963736` | Test Store `story.noelia_and_the_baby_squirrel` (non-consumable, USD 2.99: the Test Store takes only USD and never changes a price once set; `proddc755f0cac`) |

No offerings, no paywalls, no webhooks. The store credentials have to be added in the dashboard (each store app's settings) or with `rc setup apple|google`: they're files only you can create. Check two project settings in the dashboard too: restore behavior "Transfer to new App User ID", and no integrations.

### Managing RevenueCat from Claude Code

RevenueCat's AI Toolkit lets Claude create and check the project, apps, products and entitlements, **with an OAuth login in the browser and no API key**. The plugin is installed and logged in (2026-11-29). Either:

- the **plugin** (an MCP server and skills; restart Claude Code after installing): `claude plugins marketplace add RevenueCat/ai-toolkit`, then `claude plugins install revenuecat`;
- or the **CLI** `rc` (works in the running session): `brew install RevenueCat/tap/rc`, then `rc auth login` (browser). `rc setup apple <app id>` and `rc setup google <app id>` upload the store credentials.

OAuth gets your account's permissions across all its projects; revoke it under Account → Security. If a secret API v2 key is ever needed (scripts, CI), keep it in the Keychain like the Gemini key (docs/narration.md), never in the repo or a chat. Anything that changes the stores themselves (RevenueCat can push products to App Store Connect and submit them for review) happens only when you ask.

## Adding a paid story

Every time a story goes on sale. Pick one price and use the closest price point on each store.

1. **Catalog**: `"access": "paid", "product": "story.<name>"` in `content/catalog.json`. A product id can never be changed or reused on either store, even after it's deleted: pick it once.
2. **App Store Connect** → the app → In-App Purchases → **Non-Consumable**: reference name (the title), product ID, price, **Family Sharing on**, localizations **English (U.S.)** and **Spanish (Mexico)** (display name: the title in that language; description: "Unlocks this story forever: its pictures, words and narration." / "Desbloquea este cuento para siempre: sus ilustraciones, su texto y su narración."), and a review screenshot of the unlock sheet. **The first one goes to review with an app version**; later ones can go alone.
3. **Play Console** → Monetize with Play → Products → **One-time products**: the same id, name and description in **en-US** and **es-419**, the price, **one "Buy" purchase option** (the first one is backwards compatible, which is the only one the SDK reads; no extra options or discount offers); activate it.
4. **RevenueCat**: the product on each store and on the Test Store, **the Play product marked non-consumable**; the entitlement **`<story id>`** with all three attached.
5. Try it: a debug build (Test Store), then TestFlight and Play's internal track.

**Order matters.** A story goes `paid` in the production channel only once its product is approved on both stores and attached in RevenueCat. Before that, its cover shows a lock with no price. `access` is in `content/catalog.json`, so it applies to both channels.

### Free to paid, paid to free

- **Paid → free, any time**: `"access": "free"`, drop `product`, publish. Everyone can download it, and families who bought it notice nothing. Take the product off sale on both stores (App Store: remove from sale; Play: deactivate). Its id can never be used again.
- **Free → paid after launch: don't, as the app is today.** `isOpen` looks only at the catalog and at what's owned, so the book would lock for every family that already has it, even downloaded. Doing it would first need the app to keep a book open if it was downloaded while it was free. Before launch it costs nothing, so the launch shelf is the time to decide.

## Building it, step by step

1. ~~**Setup**~~: RevenueCat, its Test Store and both stores' credentials (done 2026-11-29); the store paperwork is being processed.
2. ~~**The first paid story: *Noelia and the Baby Squirrel***~~ (done 2026-11-29): `paid` in `content/catalog.json` with product `story.noelia_and_the_baby_squirrel` (it can't change once it's created in a store), entitlement `noelia-and-the-baby-squirrel`, published to the draft channel. Production gets it at the next `story publish production`, once its store products exist.
3. ~~**Domain**~~ (done): `PurchaseResult.Pending` and `Unavailable(notAllowed)`; `restore()` returns what's owned; `owned` holds story ids and `isOpen` checks the story id; the unlock sheet's notices (`UnlockNotice`) and the strings in both languages.
4. ~~**Common**~~ (done): `StoreClient`, `StoreOutcome`, `RevenueCatPurchases`, `RevenueCatKeys` and their tests.
5. ~~**Android**~~ (done): the dependency, `PlayStoreClient`, the Activity hand-over, the manifest (`AD_ID` removed). The merged manifest has INTERNET, ACCESS_NETWORK_STATE and BILLING.
6. ~~**iOS**~~ (done): the package in `project.yml`, `RevenueCatStore.swift`, `MainViewController(store:)`. `:shared:allTests` still links (the Kotlin framework doesn't touch RevenueCat).
7. ~~**Parents area**~~ (done): Restore purchases, with what it found.
8. ~~**Words**~~ (done): `web/privacy.html` (not deployed), `web/support.html`, `aboutPrivacy`, AGENTS.md.
9. **Test**: the matrix below.
10. **Stores**: the launch products, privacy answers and review notes; deploy the policy (`firebase deploy --only hosting`, with your OK) before the version is submitted; the first products go to review with it.

## Testing

- **commonTest**: `RevenueCatPurchases` with a fake `StoreClient` (every outcome, owned updates, restore results); the cover with `Pending` (the sheet waits, then the book opens when `owned` changes) and restore messages; a book bought or restored on its cover downloads at once; the shelf puts a bought book on My Books and switches there.
- **iOS UI test** `WalkthroughTests.testRestorePurchasesInTheParentsArea`: passes the gate, taps Restore purchases and waits for RevenueCat's answer (the Test Store has nothing to restore, and says so). Passed on iPhone and iPad simulators, 2026-11-29.
- **iOS UI test** `WalkthroughTests.testBuyAPaidStoryFromTheTestStore`: buys Noelia from the Test Store (cover, gate, unlock sheet, the Test Store's dialog) and checks the book opens and starts downloading. It skips itself once that simulator owns Noelia. Passed 2026-11-29.
- **Debug builds** (Test Store): buy, cancel, fail, on emulators and simulators. Check the Test Store handles non-consumables and restore; if it doesn't, use the sandboxes below.
- **TestFlight** (App Store sandbox): buy; cancel; restore after a reinstall and on a second device; Ask to Buy with a sandbox family, approved and declined; Family Sharing on a family member's device; Screen Time "In-app purchases: Don't allow" → unavailable; a sandbox refund → the book locks again.
- **Play internal track** (license testers): buy; cancel; "slow test card" approved and declined (the pending path); restore after a reinstall; a refund from Order management.
- **Offline**: after a purchase, airplane mode and a relaunch → still open; the device's date moved more than three days ahead → still open.
- **The release build** sends no device identifier: watch RevenueCat's requests once (Proxyman or Charles on a test device) and check there's no `X-Apple-Device-Identifier` header.

## Privacy and the stores

### Privacy policy (`web/privacy.html`)

Update before the version ships, and change the date at the top:

- **The short version**: "collects nothing" becomes "collects nothing about your child"; the app goes online to download stories **and to check purchases with RevenueCat under a random ID that isn't linked to you**; "no third-party SDKs" goes.
- **What stays on your device**: add which stories are unlocked (a copy of what RevenueCat says).
- **Purchases**: purchases still happen entirely in the App Store or Google Play. New: to know which stories are unlocked, on every device and after a reinstall, the app uses **RevenueCat, Inc.**, which checks purchases with Apple and Google for us. It receives a random ID made up by the app (not your name, email or store account), the store's records of the purchases (which story, when, price and currency, the store's transaction ID) and what any request carries (app and system version, device model, language, store country, IP address). It stores them in the United States as our processor, under its data processing agreement, keeps the purchase records so they can be restored, and gives us sales figures. It receives nothing your child does in the app, and no advertising or device identifier. Link to https://www.revenuecat.com/privacy. The sentence "the app asks the store, on your device, and the answer stays on your device" goes.
- **What we don't do**: "no other third-party SDKs" becomes "the one third-party SDK is RevenueCat, for purchases"; the network requests add the purchase checks.
- **Children**: still no personal information; the random ID and purchase records don't identify anyone and only unlock what was bought.
- **Your rights**: purchase records are kept by RevenueCat under the random ID; to have them deleted, write to us with the order ID from the store's receipt, and we delete that customer in RevenueCat.

### Support page and the app

- `web/support.html`, "How do paid stories work?": add that a purchase waiting for a grown-up's approval (Ask to Buy) opens the book by itself once approved, and that Restore purchases is also in the grown-ups area. "Privacy": "collects nothing about your child".
- `aboutPrivacy` in `i18n/Strings.kt`, both languages: "Tale Time collects nothing about your child: no accounts, no ads, no analytics, no tracking. Progress and settings never leave this device. Purchases are checked with RevenueCat under a random ID." and the same in Spanish.

### App Store Connect

- **App Privacy**: from "Data Not Collected" to **Purchases → Purchase History**, not linked to the user, not used for tracking, purposes **App Functionality** and **Analytics** (RevenueCat's guide; the Analytics purpose is its sales charts). No Identifiers or Device ID, since the IDFV isn't sent.
- **Kids category**: guideline 1.3 allows no third-party analytics or ads and no personal or device information sent to third parties. RevenueCat is purchase infrastructure, gets no IDFA or IDFV and nothing about the child; say so in the review notes.
- **Review notes**: how to pass the parental gate ("a multiplication written in words: type the answer"), which story is paid, and that purchases go through RevenueCat with an anonymous ID only and device identifier collection off.
- **Listing**: the store shows "In-App Purchases" by itself. The description says which stories are free and that the others are one-time purchases, no subscription.

### Google Play Console

- **Data safety**: from "no data collected" to **Financial info → Purchase history**: collected, not shared (RevenueCat is a service provider), not ephemeral, required, purposes **App functionality** and **Analytics**, encrypted in transit, deletion on request by email. Open question below on the anonymous ID.
- **Families**: the target audience stays children. No `AD_ID`, no advertising ID or hardware identifier sent, no attributes: RevenueCat meets the Families rules as configured. Google's self-certified list is for ads SDKs only.
- **Advertising ID declaration**: still "no".
- **Listing**: the same words as on the App Store.

### The repo's own rules

- **AGENTS.md**: "Collect nothing" becomes "collect nothing about the child", with RevenueCat as the one exception and its limits (anonymous ID, device identifiers off, no attributes, no integrations), and the permissions line lists what the SDK adds.
- **plan.md**: §7.5, §9, Phase 4, open question 6.
- **docs/releases.md**: "What still needs the stores' consoles" points here.

## Costs

- RevenueCat: free below USD 2.5K of monthly tracked revenue, then 1% of it.
- Apple and Google: 15% under USD 1M a year with the small business programs (above), 30% without.

## Risks and open questions

- **Apple's Kids category with a third-party SDK.** The setup above sends no device identifier and nothing personal, and RevenueCat's staff say kids' apps use it without trouble, but a reviewer can still ask. **Fallback**: StoreKit 2 directly in `RevenueCatStore.swift`'s place, behind the same `StoreClient`.
- **The anonymous ID in the privacy forms.** RevenueCat's guides don't declare it. It's an app-scoped random ID, close to what Google calls "Device or other IDs" (its example is a Firebase installation ID). Declaring it is the safer reading (Play: Device or other IDs, App functionality; Apple: Identifiers → User ID, not linked). **It doesn't decide the Kids listing.** Apple's Kids category and Play's Families policy judge what the app does: no ads, no third-party analytics, no advertising ID or hardware identifier, nothing personal sent to third parties. An accurate form is checked against that. An incomplete one is a policy problem of its own. Under COPPA a persistent ID used only to complete and restore purchases is "support for internal operations", which needs no parental consent, as long as it's used for nothing else. Your call before the first submission.
- **"Analytics" as a purpose** in a Kids app's privacy answers is accurate (RevenueCat's charts) but may draw a question in review.
- **Prices.** *Noelia* is the first paid story, at **EUR 1.99** to start (2026-11-29): the base price on both stores, which convert it for other countries.
- **An "unlock all" bundle**: later, one more product on every paid story's entitlement.

## Sources (checked 2026-11-29)

- RevenueCat KMP install and its iOS linking: https://www.revenuecat.com/docs/getting-started/installation/kotlin-multiplatform, https://www.revenuecat.com/blog/engineering/kmp-swift-gradle; issues https://github.com/RevenueCat/purchases-kmp/issues/1067 and /882; the IDFV header and `deviceIdentifierCollectionMode` are in purchases-ios's `HTTPClient.swift` and `Configuration.swift` (5.103.2 vs 5.104.0+).
- Native installs: https://www.revenuecat.com/docs/getting-started/installation/android, https://www.revenuecat.com/docs/getting-started/installation/ios
- Test Store: https://www.revenuecat.com/docs/test-and-launch/sandbox/test-store
- Entitlements, Android non-consumables, restore: https://www.revenuecat.com/docs/getting-started/entitlements, …/entitlements/android-products, …/restoring-purchases, https://www.revenuecat.com/docs/projects/restore-behavior
- Caching: https://www.revenuecat.com/docs/test-and-launch/debugging/caching
- Credentials and notifications: https://www.revenuecat.com/docs/service-credentials/itunesconnect-app-specific-shared-secret/in-app-purchase-key-configuration, …/creating-play-service-credentials, https://www.revenuecat.com/docs/platform-resources/server-notifications/apple-server-notifications, …/google-server-notifications
- Privacy forms: https://www.revenuecat.com/docs/platform-resources/apple-platform-resources/apple-app-privacy, https://www.revenuecat.com/docs/platform-resources/google-platform-resources/google-plays-data-safety; RevenueCat's privacy policy, DPA and sub-processors: https://www.revenuecat.com/privacy, /dpa, /subprocessors
- Kids and Families: https://developer.apple.com/app-store/review/guidelines/ (1.3, 3.1.1, 5.1.4), https://support.google.com/googleplay/android-developer/answer/9893335
- Product ids: https://developer.apple.com/help/app-store-connect/reference/in-app-purchases-and-subscriptions/in-app-purchase-information, https://support.google.com/googleplay/android-developer/answer/1153481; Play's one-time products: https://support.google.com/googleplay/android-developer/answer/16430488
- Claude Code tools: https://www.revenuecat.com/docs/tools/ai-toolkit, https://www.revenuecat.com/docs/tools/mcp/setup, https://www.revenuecat.com/docs/tools/cli
- Pricing: https://www.revenuecat.com/pricing
