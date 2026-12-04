# Every story: the subscription and lifetime (RevenueCat)

**Status (2026-12-04): built in the app, not on the stores yet.** Tale Time sells **one thing, every story that isn't free, two ways**: a **monthly subscription** (4.99) or **lifetime** (29.99, paid once). The free stories (each character's intro story, like *Noelia and Coco*) are open to everyone. This replaces the one-time purchase per story built on 2026-11-29, which never reached a store (nobody bought anything), and, the same day, a monthly-or-yearly version. Lifetime can't be a subscription on either store: it's a **non-consumable in-app purchase** on the App Store and a **one-time product** on Google Play. It's still one product for everything, never a purchase per story. RevenueCat is set up with both stores' credentials and the Test Store's two plans ("What exists in RevenueCat"). The app subscribes, buys lifetime, restores, waits for approval and follows renewals and lapses through RevenueCat on both platforms: the Test Store in debug builds, the real stores in release builds. Both plans work from the Test Store in a debug build (iOS UI tests, 2026-12-04). Not yet: the plans on both stores, the sandbox tests, the stores' privacy answers. This file is the plan and the reference. Facts about RevenueCat and the stores were checked on 2026-11-29 (sources at the end); check them again before relying on a version number.

## What we're building

- **Every story that isn't free opens with either plan**: the monthly subscription (an auto-renewable subscription on the App Store, a subscription with a monthly base plan on Google Play) or lifetime (a non-consumable on the App Store, a one-time product on Google Play). No purchase per story, no consumables, no ads.
- `content/catalog.json` stays the shelf: each story is `"access": "free"` or `"access": "subscription"` (open with the subscription or lifetime). No product ids per story: a new subscription story needs nothing on the stores or in RevenueCat ("Adding a subscription story").
- **The stores set the prices** (4.99 a month, 29.99 lifetime: "The plans on the stores"); the app shows each plan's price in the family's currency, and a free trial only when the store offers one to this account (only the monthly plan can have one).
- **Every purchase and restore starts behind the parental gate.** A locked book's cover says **Subscribe to read**; after the gate, the sheet lists the plans (monthly first and picked, then lifetime), Subscribe (or Start the free trial, or **Buy** when lifetime is picked), how the picked plan renews and how to cancel it (or that lifetime is one payment and never renews), the Terms of Use and Privacy Policy, Restore purchases and Not now ("The subscription sheet"). The parents area says whether the account is subscribed, has lifetime, or neither, with **Manage subscription** (the store's own page) while a subscription is active, and Restore purchases.
- **When the subscription ends, the subscription books lock again**, downloaded or not. Their files stay on the device (on My Books, locked), and they open again at once on subscribing, buying lifetime or restoring. Lifetime never ends. The free books stay open.
- **RevenueCat** sits between the app and the two stores: it validates each purchase with Apple or Google, follows renewals, lapses, refunds and billing retries, turns either plan into the same **entitlement** the app checks, and handles Family Sharing. The app never talks to StoreKit or Play Billing directly.

### What changes for privacy

The rule was **collect nothing**: the app sent no identifier anywhere. RevenueCat is the app's **first third-party SDK and the first data that leaves the device**: a random ID the SDK makes up on first launch, the store's records of the purchases (the plan, its price, start, renewals, expiry, trial, cancellation, refund) and what any request carries (app and OS version, device model, language, store country, IP address). RevenueCat stores it in the US (AWS), as our processor. Nothing about the child, nothing about reading, no account, no advertising ID, and, with the setting below, no device identifier.

So the rule became **collect nothing about the child**, with one named exception: the purchases go through RevenueCat under a random ID. The privacy policy, the support page, the in-app "About" text, both stores' privacy forms and AGENTS.md say so ("Privacy and the stores"). All of them have to be true **before** the version with RevenueCat goes to review.

## How it works

```
catalog.json ── story "shy-dragon", access "subscription"
        │
App ── Purchases (domain) ── RevenueCatPurchases (common) ── StoreClient ──┬─ Android: purchases-android ── Play Billing
        ▲                                                                   └─ iOS: purchases-ios (Swift) ── StoreKit 2
        └── subscription: is the entitlement "subscription" active          both ── RevenueCat servers
            (and does it never expire: lifetime)
```

- **One entitlement, `subscription`.** Both plans on every store (and on the Test Store) are attached to it. `Purchases.subscription` is active while it is, and `lifetime` when it has no expiry date (a lifetime purchase). `CatalogEntry.isOpen(subscribed)` is `access == FREE || subscribed`. Any other entitlement on the account (the old per-story one, say) is ignored. The identifier stays `subscription` although lifetime unlocks it too: it's only a name.
- **One offering, `default`**, RevenueCat's current offering, with the standard packages **`$rc_monthly`** and **`$rc_lifetime`**. The app asks for the current offering's packages and shows each one as a plan: **the ones that renew first, shortest first, then lifetime** (sorted in the app, not by the dashboard's order). A plan added, removed or repriced in RevenueCat or on a store shows up without an app update (a yearly plan, say, would go between the two). A locked book's cover opens the app's own sheet; RevenueCat's paywall shows only once, on the first launch ("The welcome").
- **Plans**: `plans()` returns each package's id, its localized price, its period (null for lifetime) and, when this store account is eligible for one, its free trial (`Plan`, with periods read from ISO 8601: `P1M`, `P1Y`, `P7D`). On iOS a package is lifetime when its product is a non-consumable; the trial shows only when the product's introductory offer is a free trial and RevenueCat says the account is eligible. On Android a package is lifetime when its product has no period (a one-time product); the trial is the default offer's free phase.
- **Subscribe or buy**: `subscribe(planId)` buys that package through RevenueCat, whichever kind it is. The result maps to `PurchaseResult`:
  - subscribed or bought → `Subscribed` (the entitlement is active, `subscription` updates, the book downloads at once);
  - the grown-up cancelled → `Cancelled`;
  - **waiting for approval → `Pending`**: Ask to Buy on a child's Apple account in a Family Sharing group, or a Play payment that clears later. The sheet says it's waiting; when it goes through, RevenueCat updates `subscription` and the book opens by itself (and downloads, if its cover is still open). A family that gives the child their own Apple ID gets Ask to Buy every time, so this path is common in a kids' app;
  - purchases not allowed (Screen Time, Play parental controls), not sold in this country, store or network problem → `Unavailable(notAllowed)`.
- **Restore**: `restore()` asks RevenueCat to restore the store account's purchases, **only when a grown-up taps the button** (it can bring up the store's sign-in; Apple says never to restore by itself). It returns whether every story is open now, or null when the store couldn't answer, so the app can say "There's nothing to restore on this store account" instead of closing silently. Apple requires a restore button: it's on the sheet and in the parents area.
- **Manage subscription**: while a subscription is active, the parents area opens the store's own subscription page (RevenueCat's `managementURL`) once the store has given one. A lifetime buyer has nothing to manage, unless they also still have a monthly subscription running: then the button is there to cancel it. The Test Store gives no page, so a debug build shows no button.
- **Who the buyer is**: RevenueCat's **anonymous app user ID** only. Never `logIn`, never set attributes, never call `collectDeviceIdentifiers` (RevenueCat's own docs say not to in apps for children), no attribution or integrations. A new device or a reinstall gets a new anonymous ID, and Restore moves the purchases to it ("Transfer to new App User ID", the default restore behavior for new projects).
- **Device identifier collection off**: the native SDKs' `deviceIdentifierCollectionMode` set to manual only (purchases-ios 5.104.0+, purchases-android 11.5.0+). By default purchases-ios sends the IDFV with every request, and Apple's Kids rules (guideline 1.3) forbid sending device information to third parties. This setting is the main reason for the SDK choice below.
- **Family Sharing**: turn it on for both App Store products, so one purchase covers the family. RevenueCat grants and revokes it with no extra setup. It can't be turned off once on.
- **Renewals, lapses, refunds**: the stores tell RevenueCat (server notifications, below), and the SDK passes it on (`StoreClient.start`'s `onCustomer`, again after every change). A lapse or a refund locks the subscription books the next time the app hears of it (a refunded lifetime too). With the stores' **billing grace period** on, the books stay open while the store retries a failed payment.
- **Offline**: RevenueCat keeps the last customer info on the device and answers from it offline. **Lifetime** has no expiry date, so it stays open however long the device stays offline (seen in the Android SDK's code in 2026-11; check iOS in testing). **The subscription** has an expiry date, so a family offline past a renewal date may find the books locked until the app is online again. How long each SDK keeps an expired-in-cache subscription open offline is still to check (Testing).
- **Configure once, at launch**, before the shelf asks anything: purchases that finish while the app is closed (Ask to Buy approved, a Play payment cleared, an interrupted purchase) and renewals are delivered at launch, and RevenueCat has to be listening.
- **What's still public**: subscription stories' files stay public-read on Firebase Storage, as today; the lock is in the app. Enough for v1 (docs/archive/plan-v1.md §7.5). If copying ever matters, a Cloud Function can ask RevenueCat's REST API whether the anonymous ID has the entitlement before handing out a signed URL.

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
    fun start(apiKey: String, onCustomer: (StoreCustomer) -> Unit)            // once, at launch; again after every change
    fun plans(done: (List<StorePlan>) -> Unit)                                // the current offering's packages
    fun subscribe(planId: String, done: (StoreOutcome, StoreCustomer?) -> Unit) // subscribes, or buys lifetime
    fun restore(done: (StoreCustomer?) -> Unit)                               // null: no answer
}

// Active entitlement ids, the store's page to manage a subscription, and the active ones that never expire (lifetime).
data class StoreCustomer(val entitlements: Set<String>, val manageUrl: String?, val forever: Set<String> = emptySet())
// ISO 8601 periods; period null: lifetime.
data class StorePlan(val planId: String, val price: String, val period: String?, val trial: String?)
enum class StoreOutcome { SUBSCRIBED, CANCELLED, PENDING, NOT_ALLOWED, UNAVAILABLE }
```

Callbacks, not `suspend`, so the Swift side is plain closures. `RevenueCatPurchases(client, apiKey) : Purchases` turns them into suspend functions and a `StateFlow<Subscription>` (active while `subscription` is among the entitlements, `lifetime` while it's among those that never expire, plus the store's management URL), drops a plan whose period it can't read, sorts the plans (renewing ones shortest first, then lifetime), maps outcomes to `PurchaseResult` (`Subscribed`, `Cancelled`, `Pending`, `Unavailable(notAllowed)`), and is tested in commonTest with a fake `StoreClient`. `App()` injects it at launch, so RevenueCat is configured and listening before anything else asks. `RevenueCatKeys` holds the three public keys and picks one per build.

**Android (`androidMain`)**: `com.revenuecat.purchases:purchases` (11.5.0) in the version catalog. `data/PlayStoreClient` configures with the application context, `DeviceIdentifierCollectionMode.MANUAL_ONLY` and Play's in-app messages off (the app says itself when a payment is waiting), and listens to customer info updates. Plans come from `awaitOfferings()`' current offering; a one-time product (no period) is lifetime, and a subscription's trial is its default option's free phase. Buying needs the current Activity: `MainActivity` hands itself over in `onCreate` (`PlayStoreClient.attach`) and lets go in `onDestroy`. A plan Play says is already owned (bought before a reinstall, under another anonymous ID) is restored instead. Keep `MainActivity`'s `launchMode` standard (RevenueCat needs standard or singleTop), and don't remove androidx-startup's `InitializationProvider`. **Mark the Play lifetime product non-consumable in RevenueCat** (its product type), or RevenueCat consumes the purchase and an anonymous user can never restore it.

The SDK merges into the manifest: `com.android.vending.BILLING`, `ACCESS_NETWORK_STATE`, an androidx-startup provider, an Amazon proxy activity and a Test Store dialog activity. It does **not** add `AD_ID`; it's removed anyway, so no library can bring it in: `<uses-permission android:name="com.google.android.gms.permission.AD_ID" tools:node="remove" />`. It pins `play-services-ads-identifier` 17.0.1 (18 would add `AD_ID`) and reads the advertising ID only inside `collectDeviceIdentifiers` and the attribution setters, which we never call. If Play's checks ever flag that library, exclude it from the dependency and test the purchase paths again.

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

then `cd iosApp && xcodegen generate`. An exact version keeps release builds reproducible; bump it on purpose. `iosApp/iosApp/RevenueCatStore.swift` implements `StoreClient`: configure with `deviceIdentifierCollectionMode` manual only, observe `customerInfoStream`, read the current offering's packages (`offerings()`; a non-consumable is lifetime, any other product without a subscription period is skipped), check free-trial eligibility (`checkTrialOrIntroDiscountEligibility`), `purchase(package:)`, `restorePurchases`, and map RevenueCat's errors (`paymentPendingError`, `purchaseNotAllowedError`, `productNotAvailableForPurchaseError`, `storeProblemError`, `networkError`) to `StoreOutcome`. `MainViewController(store:)` takes it, and the iOS platform module puts it in Koin. About 100 lines of Swift; the host stays thin otherwise. No entitlement is needed: In-App Purchase is on by default for the app's App ID. purchases-ios ships its own privacy manifest.

**Keys**: RevenueCat's **public** SDK keys (`appl_…`, `goog_…`, `test_…`) ship inside apps by design and can only act for the anonymous user, so they live in the code, next to the client (`platform/`, picked by platform and `BuildInfo.debug`). **Debug builds use the Test Store key** (no store, no sandbox account, works on emulators and simulators; a release build with it crashes on purpose). **Release builds use the platform key**: TestFlight and Play's testing tracks are release builds, so they test the real stores with sandbox payments. RevenueCat **secret** keys never go into the app or the repo.

**Links** (`platform/StoreLinks.kt`): the privacy policy (https://tale-time-b537d.web.app/privacy) on both platforms, and on iOS the Terms of Use, Apple's standard EULA (https://www.apple.com/legal/internet-services/itunes/dev/stdeula/). Android shows no Terms link (`termsOfUseUrl` is null): Google Play's terms apply. A custom EULA later changes the iOS link and App Store Connect's EULA field together.

## One-time setup

Done by you, except what Claude can do through RevenueCat's tools (below). Keep every key file with the others (`~/.appstoreconnect/`, `~/.googleplay/`), never in the repo, `chmod 600`.

### Apple (App Store Connect)

1. **Paid Apps Agreement**: Business → Agreements: the Account Holder signs it and fills in banking and tax. Nothing can be sold until it's active.
2. **Small Business Program**: apply (15% commission instead of 30%, under USD 1M a year).
3. **In-App Purchase key for RevenueCat** (required): Users and Access → Integrations → In-App Purchase → generate. Download the `.p8` once (`~/.appstoreconnect/SubscriptionKey_<KEYID>.p8`), note the Key ID; the Issuer ID is the account's. No shared secret: that's only for StoreKit 1.
4. **App Store Connect API key for RevenueCat** (optional, lets RevenueCat import products and their prices): a new key with the **App Manager** role, plus the Vendor number (Payments and Financial Reports). Not the personal admin key fastlane uses.
5. **App Store Server Notifications V2**: paste RevenueCat's URL (App Store app settings in RevenueCat) as the production and sandbox URL, so renewals, lapses, refunds and Family Sharing changes arrive right away.
6. **Billing Grace Period** (the app's subscription settings): on, so a family keeps reading while Apple retries a failed payment.
7. **Sandbox**: Users and Access → Sandbox → a tester or two, and a sandbox Family Sharing group to try Ask to Buy.

### Google (Play Console and Cloud)

1. **Payments profile** (the "merchant account"): Play Console → **Manage account → Play apps settings → Monetization settings → Payments profile** (the account's menu, not the app's; called "Google Play Billing" in some consoles; the Console's search box finds it too). It needs a physical address (no PO box) and a bank account in the same country, and its link to the developer account can never be undone. In the **public merchant profile** (what buyers see), enter the public details by hand rather than copying the private ones: website https://tale-time-b537d.web.app/support, support email `tale-time-admin@proton.me`, a short statement name ("TALE TIME"). Then enroll in the 15% service fee tier.
2. **Trader status (EU Digital Services Act)**: every developer declares it by **2027-02-01** (Play Console → Account details). Selling in the EU makes you a trader, and a trader's address and phone number are shown on Google Play from 2027-03-01 (according to third-party guides; check Google's own page). Apple's DSA declaration (App Store Connect → Business) shows a trader's address, phone and email to EU users too. If your home address shouldn't be public, set up a business address before you declare.
3. **A build with RevenueCat on internal testing first**: Play lets you create subscriptions and one-time products only once a build declaring `BILLING` is uploaded.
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
5. **Real-time developer notifications** (required in practice: without them renewals, lapses and refunds show up late): RevenueCat creates the Pub/Sub topic and its push subscription with the service account. Its Pub/Sub Editor role can't change the topic's permissions, so grant Google Play the right to publish: `gcloud pubsub topics add-iam-policy-binding Play-Store-Notifications --project tale-time-b537d --member serviceAccount:google-play-developer-notifications@system.gserviceaccount.com --role roles/pubsub.publisher` (done 2026-11-29). Then paste the topic into Play Console → Monetize with Play → Monetization setup and send the test notification.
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

Every story (2026-12-04):

| What | id | Details |
|---|---|---|
| Entitlement `subscription` | `entl43c8fc359f` | Test Store `stories.monthly` and `stories.lifetime` attached |
| Test Store product `stories.monthly` | `prod5f80407640` | subscription, `P1M`, USD 4.99 (the Test Store takes only USD and never changes a price once set) |
| Test Store product `stories.lifetime` | `prod6ff484cfaa` | non-consumable, USD 29.99 |
| Offering `default` (current) | `ofrng97794c0751` | packages `$rc_monthly` (`pkge3e22339900`, `stories.monthly`) and `$rc_lifetime` (`pkgedfb43d8689`, `stories.lifetime`) |
| Paywall (the welcome) | `pw5088497a50984b9f` | on the `default` offering, made with RevenueCat's paywall AI editor 2026-12-04: three pages (welcome, why families like it, the plans), Spanish, English and German, no pictures; published 2026-12-04 ([builder](https://app.revenuecat.com/projects/58e1ce57/paywalls/pw5088497a50984b9f/builder)) |

The App Store and Play products get attached to the same entitlement and packages once they exist ("The plans on the stores"). **Left over**: the Test Store product `stories.yearly` (`prod5f980bba93`, archived 2026-12-04, attached to nothing), and from the one-time purchases the entitlement `noelia-and-the-baby-squirrel` (`entlee5e963736`) and the Test Store product `story.noelia_and_the_baby_squirrel` (`proddc755f0cac`). The app ignores them; archive the last two when you like. One paywall, the welcome's ("The welcome"), on the `default` offering; no webhooks. The store credentials are added in the dashboard (each store app's settings) or with `rc setup apple|google`: they're files only you can create. Check two project settings in the dashboard too: restore behavior "Transfer to new App User ID", and no integrations.

### Managing RevenueCat from Claude Code

RevenueCat's AI Toolkit lets Claude create and check the project, apps, products, entitlements and offerings, **with an OAuth login in the browser and no API key**. The plugin is installed and logged in (2026-11-29). Either:

- the **plugin** (an MCP server and skills; restart Claude Code after installing): `claude plugins marketplace add RevenueCat/ai-toolkit`, then `claude plugins install revenuecat`;
- or the **CLI** `rc` (works in the running session): `brew install RevenueCat/tap/rc`, then `rc auth login` (browser). `rc setup apple <app id>` and `rc setup google <app id>` upload the store credentials.

OAuth gets your account's permissions across all its projects; revoke it under Account → Security. If a secret API v2 key is ever needed (scripts, CI), keep it in the macOS Keychain, never in the repo or a chat. Anything that changes the stores themselves (RevenueCat can push products to App Store Connect and submit them for review) happens only when you ask.

## The plans on the stores

Once, before launch. **Prices, decided 2026-12-04: 4.99 a month and 29.99 lifetime.** Set them in your base currency on each store (the price you pick there is converted for the other countries); the Test Store has them in USD. A free trial for the monthly plan is still to decide (none for now). A product id can never be changed or reused on either store, even after it's deleted.

1. **App Store Connect** → the app:
   - **Subscriptions** → a **subscription group** "Tale Time" (localized display name in **English (U.S.)** and **Spanish (Mexico)**) with one **auto-renewable subscription** `stories.monthly` (1 month): reference name, price, **Family Sharing on**, localizations (display name "Every story, monthly" / "Todos los cuentos, mensual"; description "Every Tale Time story, and each new one as it comes." / "Todos los cuentos de Tale Time, y cada uno nuevo que llegue."), a review screenshot of the sheet. A free trial is an **introductory offer**, type Free (a family gets one per group, once).
   - **In-App Purchases** → a **Non-Consumable** `stories.lifetime`: reference name, price, **Family Sharing on**, localizations ("Every story, lifetime" / "Todos los cuentos, de por vida"; "Every Tale Time story for good, new ones included. One payment." / "Todos los cuentos de Tale Time para siempre, también los nuevos. Un solo pago."), a review screenshot of the sheet with lifetime picked.
   - **The first subscription and in-app purchase go to review with an app version** (added to the version's submission).
2. **Play Console** → Monetize with Play → Products:
   - **Subscriptions**: one subscription `stories` (name and benefits in **en-US** and **es-419**) with one **auto-renewing base plan** `monthly` (1 month) and its price; activate it. A free trial is an **offer** on the base plan, a free phase, eligibility "New customer acquisition". Leave grace period and account hold on (Play's defaults).
   - **One-time products**: `stories.lifetime`, the same names and descriptions, the price, **one "Buy" purchase option** (the first one is backwards compatible, which is the only one the SDK reads; no extra options or discount offers); activate it.
3. **RevenueCat**: import or add the products: App Store `stories.monthly` (subscription) and `stories.lifetime` (non-consumable); Play `stories:monthly` (RevenueCat names a Play subscription `<subscription id>:<base plan id>`) and `stories.lifetime`, **marked non-consumable**. Attach all four to the entitlement `subscription`, and add each to the `default` offering's package of its kind (`$rc_monthly`, `$rc_lifetime`).
4. Try it: a debug build (Test Store), then TestFlight and Play's internal track.

## The welcome: RevenueCat's paywall on the first launch

**Added 2026-12-04.** The first time the app opens online, the parental gate rises over the shelf. Answered, it opens **RevenueCat's paywall** full screen: a few pages about Tale Time, then the plans of the current offering, built in RevenueCat's dashboard (a multi-page paywall) and drawn by RevenueCatUI. Closed (the gate, or the paywall's close button), the shelf is there with the free story. It's offered once: `Settings.welcomed` is set as soon as the gate is answered or closed. A locked book's cover keeps the app's own sheet (below).

- **When**: not offline (the store's plans aren't there: the next launch online offers it), not to a store account that's subscribed already, not when an agent opens a story or passes `-skipWelcome`; `-showWelcome` shows it again (`AgentFlags`).
- **Code**: `feature/welcome/` (`WelcomeViewModel`; its gate sits over every screen in `navigation/TaleNavHost`), `domain/WelcomePaywall`, on Android `data/PlayPaywall` (purchases-ui's `PaywallActivityLauncher`, registered by `MainActivity` like `PlayStoreClient`), on iOS `iosApp/iosApp/RevenueCatPaywall.swift` (RevenueCatUI's `PaywallViewController`, presented full screen; handed over by `MainViewController(store:paywall:)`). purchases-ui and RevenueCatUI are the same versions as the SDKs they come with. The paywall buys and restores through RevenueCat itself, and the app hears of it the way it hears of Ask to Buy: the customer info listener. It speaks the app's language (`overridePreferredUILocale`), not the device's.
- **The paywall** lives in RevenueCat, on the `default` offering ("What exists in RevenueCat"). Its pages and words change in the dashboard without an app update, in Spanish, English and German. Only its published version reaches the app; with none, the SDK shows RevenueCat's plain default template. **Try every change on iOS before publishing it** (the welcome's UI test fails on a blank paywall): the three pages are two nested `tabs`, and each must name its first tab's real id as `default_tab_id`. The AI editor wrote the sentinel `__FIRST__`, which Android reads as the first tab but iOS (RevenueCatUI 5.105) looks up as an id, finds nothing and draws a blank page. No picture was generated for it: add delivered pictures in the paywall editor if wanted. Apple's rules for paywalls hold: the close button from the start, no trial toggle, no countdown, no second offer on close; the Terms of Use, the Privacy Policy and Restore purchases on the plans page.
- **What RevenueCat gets on top** (RevenueCatUI's paywall events, which the SDK can't turn off): when the paywall and its pages are shown and closed, the plan picked, the buttons tapped, a purchase started or failed, with the anonymous ID, the language and whether the device is in dark mode. It's what a grown-up does behind the gate, never the child; the privacy policy says so ("Privacy and the stores").

## The subscription sheet

What both stores ask a purchase screen to show, and what ours does (`SubscribeSheet` in `feature/cover/CoverScreen.kt`):

- **What it gets**: "Every story": the book whose cover it was opened from, every other story in the Store, and each new one, on every device signed in to the store account.
- **Each plan's name, length and price**, in the store's own words and currency ("Monthly, $4.99 a month"; "Lifetime, $29.99, once"), the monthly one picked first; a free trial's length when this account gets one, and then the button says **Start the free trial**. With lifetime picked, the button says **Buy**.
- **How the picked plan renews and how to cancel it**: "It renews automatically at the price shown until it's cancelled. Cancel any time, at least a day before it renews, in the store's subscription settings.", plus, with a trial, when the first payment is charged. With lifetime picked: "One payment, no subscription: nothing renews, and every story stays open for good, new ones included."
- **Links to the Terms of Use (EULA) and the Privacy Policy**, which Apple checks in the app for every auto-renewable subscription (guideline 3.1.2). They open in the browser, behind the gate like the rest of the sheet. App Store Connect needs them too: the privacy policy URL in its field, and the Terms of Use as a link in the app's description (Apple's standard EULA) or a custom EULA.
- **Restore purchases** and **Not now**.

## Adding a subscription story

`"access": "subscription"` in `content/catalog.json`, and that's all: no store product, no RevenueCat change, no app update. Subscribers and lifetime buyers get it at the next `story publish`. Every intro story stays `"access": "free"`.

### Free to subscription, subscription to free

- **Subscription → free, any time**: `"access": "free"`, publish. Everyone can download it, and subscribers notice nothing.
- **Free → subscription after launch: don't, as the app is today.** `isOpen` looks only at the catalog and the entitlement, so the book would lock for every family that already has it and has neither plan, even downloaded. Doing it would first need the app to keep a book open if it was downloaded while it was free. Before launch it costs nothing, so the launch shelf is the time to decide.
- **An older app** reads any `access` it doesn't know as `subscription` (`AccessSerializer`): a new kind of book stays locked rather than breaking the catalog. The app built before 2026-12-04 reads `subscription` as an unknown kind too, but that app never shipped.

## Building it, step by step

1. ~~**Setup**~~: RevenueCat, its Test Store and both stores' credentials (done 2026-11-29); the store paperwork is being processed.
2. ~~**One-time purchases per story**~~ (2026-11-29, replaced 2026-12-04, never on a store).
3. ~~**RevenueCat**~~ (done 2026-12-04): entitlement `subscription`, the Test Store's monthly plan and lifetime, the `default` offering.
4. ~~**The app**~~ (done 2026-12-04): `Purchases` (`subscription` with `lifetime`, `plans`, `subscribe`, `restore`), `StoreClient` on both platforms, the cover's Subscribe to read and the sheet with both plans, the shelf, the parents area (subscribed, lifetime or neither, Manage subscription, Restore purchases), the strings in both languages, the tests.
5. ~~**The pipeline**~~ (done 2026-12-04): `access` is `free` or `subscription` in both catalog schemas, no `product`; `story check`, `story package`, the studio.
6. ~~**The draft channel**~~ (published 2026-12-04): *Noelia and the Baby Squirrel* is `subscription` there.
7. **Test**: the matrix below.
8. **Stores**: the plans ("The plans on the stores"), the privacy answers and review notes; deploy the policy (`firebase deploy --only hosting:public`, with your OK) before the version is submitted; the first products go to review with it.

## Testing

- **commonTest**: `RevenueCatPurchases` with a fake `StoreClient` (every outcome, plans in order with lifetime last and unreadable ones dropped, lifetime from an entitlement that never expires, the old per-story entitlement ignored, restore results, the management URL); `Period.parse`; the catalog (an unknown `access` stays locked); the shelf (a subscription book opens and locks with the entitlement, a downloaded one stays on My Books, locked); the cover (plans picked, lifetime bought, `Pending` then the book opens by itself, restore notices, a purchase opens and downloads the book at once); the parents area (subscribed or not, restore answers).
- **iOS UI test** `WalkthroughTests.testSubscribeInTheTestStore`: Noelia's cover, Subscribe to read, the gate, the sheet with the Test Store's plans, the monthly one, the Test Store's own dialog; the book opens, downloads and is on My Books. It skips itself while every story is open on that simulator. Passed on iPhone 17 Pro, 2026-12-04.
- **iOS UI test** `WalkthroughTests.testBuyLifetimeInTheTestStore`: the same with the lifetime tile (the button turns into Comprar). Lifetime never ends, so run it on a simulator kept for that. Passed on iPad Pro 11-inch, 2026-12-04 (the book opened; the test's own check was fixed afterwards to accept "Seguir leyendo" on a book already read halfway).
- **iOS UI test** `WalkthroughTests.testRestorePurchasesInTheParentsArea`: passes the gate, taps Restore purchases and waits for RevenueCat's answer. Passed with lifetime (iPad Pro: "De por vida") and with the Test Store's monthly subscription run out (iPhone 17 Pro: "Sin suscripción", nothing to restore), 2026-12-04.
- **commonTest** `WelcomeViewModelTest`: the gate on the first launch, then the paywall in the app's language; closed, never again; offline, it waits; a subscribed account and agents' switches skip it.
- **iOS UI test** `WalkthroughTests.testTheWelcomeOpensRevenueCatsPaywallBehindTheGate` (`-showWelcome`): the gate over the shelf, then RevenueCat's paywall over the app. The other UI tests launch with `-skipWelcome`.
- **Debug builds** (Test Store): subscribe, buy lifetime, cancel, fail, on emulators and simulators; let a Test Store subscription run out and check the books lock. The welcome's paywall: each page, both plans, the close button on every page, Restore, both languages (pick English in the parents area, then `-showWelcome`).
- **TestFlight** (App Store sandbox, where renewals come much faster than in real life): subscribe, with and without a free trial; buy lifetime; cancel; let the subscription lapse → the books lock, the free ones stay open; resubscribe → they open without downloading again; restore after a reinstall and on a second device, for each plan; a subscriber who buys lifetime → "De por vida", and Manage subscription still there to cancel the monthly; Ask to Buy with a sandbox family, approved and declined; Family Sharing on a family member's device; Screen Time "In-app purchases: Don't allow" → unavailable; a failed renewal in the grace period → still open; sandbox refunds of each → locked; Manage subscription opens the App Store's page.
- **Play internal track** (license testers, renewals also sped up): the same, plus "slow test card" approved and declined (the pending path), account hold, and lifetime restored after a reinstall (the non-consumable setting).
- **Offline**: with each plan, airplane mode and a relaunch → still open; then the device's date moved past the renewal date → note what each SDK does with the subscription (lifetime should stay open), and write it under "Offline" above.
- **The release build** sends no device identifier: watch RevenueCat's requests once (Proxyman or Charles on a test device) and check there's no `X-Apple-Device-Identifier` header.

## Privacy and the stores

### Privacy policy (`web/privacy.html`)

Updated in the repo (not deployed); deploy it, with its date, before the version ships:

- **The short version**: the app collects nothing about your child; it goes online to download stories **and to check purchases with RevenueCat under a random ID that isn't linked to you**.
- **What stays on your device**: whether the stories are unlocked (a copy of what RevenueCat says).
- **The subscription and lifetime**: bought (and a subscription renewed and cancelled) entirely in the App Store or Google Play. To know whether the stories are unlocked, on every device and after a reinstall, the app uses **RevenueCat, Inc.**, which checks the purchases with Apple and Google for us. It receives a random ID made up by the app (not your name, email or store account), the store's records of the purchases (plan, price and currency, purchase date, renewals, expiry, trial, cancellation, refund, the store's transaction ID) and what any request carries (app and system version, device model, language, store country, IP address). It stores them in the United States as our processor, under its data processing agreement, keeps the records so purchases can be restored, and gives us sales figures. It receives nothing your child does in the app, and no advertising or device identifier. Link to https://www.revenuecat.com/privacy.
- **The welcome** (2026-12-04): RevenueCat's paywall on the first launch also tells RevenueCat when its pages are shown and closed, the plan picked and the buttons tapped, under the same random ID. "The short version", "Purchases", "What we don't do" and "Children" say so.
- **What we don't do**: the one third-party SDK is RevenueCat, for purchases and the welcome.
- **Children**: still no personal information; the random ID and purchase records don't identify anyone and only unlock the stories.
- **Your rights**: purchase records are kept by RevenueCat under the random ID; to have them deleted, write to us with the order ID from the store's receipt, and we delete that customer in RevenueCat. Cancelling a subscription is in the store's subscription settings.

### Support page and the app

- `web/support.html`: how it works (free stories; everything else with a monthly subscription, renewing until cancelled, or lifetime, paid once), how to cancel the subscription (the store's subscription settings, or Manage subscription in the grown-ups area), what happens when it ends (the stories lock again and the free ones stay), Ask to Buy, Restore purchases. "Privacy": "collects nothing about your child".
- `aboutPrivacy` in `i18n/Strings.kt`, both languages: "… Purchases are checked with RevenueCat under a random ID."

### App Store Connect

- **App Privacy**: from "Data Not Collected" to **Purchases → Purchase History**, not linked to the user, not used for tracking, purposes **App Functionality** and **Analytics** (RevenueCat's guide; the Analytics purpose is its sales charts). With the welcome's paywall, also **Usage Data → Product Interaction**, not linked, not tracking, purpose **Analytics**. No Identifiers or Device ID, since the IDFV isn't sent.
- **Kids category**: guideline 1.3 allows no third-party analytics or ads and no personal or device information sent to third parties, and puts purchases behind a parental gate. RevenueCat is purchase infrastructure, gets no IDFA or IDFV and nothing about the child; say so in the review notes.
- **Review notes**: how to pass the parental gate ("a multiplication written in words: type the answer"), which stories are free and which need the subscription or lifetime, how often new stories come, and that purchases go through RevenueCat with an anonymous ID only and device identifier collection off.
- **Listing**: the store shows "In-App Purchases" with both products by itself. The description says which stories are free, that the others come with a monthly subscription or lifetime, and links the Terms of Use (Apple's standard EULA).

### Google Play Console

- **Data safety**: from "no data collected" to **Financial info → Purchase history**: collected, not shared (RevenueCat is a service provider), not ephemeral, required, purposes **App functionality** and **Analytics**, encrypted in transit, deletion on request by email. With the welcome's paywall, also **App activity → App interactions**, collected, not shared, purpose **Analytics**. Open question below on the anonymous ID.
- **Families**: the target audience stays children. No `AD_ID`, no advertising ID or hardware identifier sent, no attributes: RevenueCat meets the Families rules as configured. Google's self-certified list is for ads SDKs only.
- **Advertising ID declaration**: still "no".
- **Listing**: the same words as on the App Store. Play's subscriptions policy wants the price, the billing period, the trial and how to cancel clear before buying: the sheet shows all four.

### The repo's own rules

- **AGENTS.md**: "collect nothing about the child", with RevenueCat as the one exception, for purchases, and its limits (anonymous ID, device identifiers off, no attributes, no integrations); the permissions line lists what the SDK adds.
- **docs/releases.md**: "What still needs the stores' consoles" points here.

## Costs

- RevenueCat: free below USD 2.5K of monthly tracked revenue, then 1% of it.
- Apple: 15% with the Small Business Program (under USD 1M a year); without it, 30%, except a subscription after its first year (15%). Google: 15% on subscriptions; 15% on one-time products too in the 15% service fee tier (the first USD 1M a year).

## Risks and open questions

- **Lifetime is an in-app purchase.** Neither store has a lifetime subscription: Apple's auto-renewable subscriptions always renew, and a non-renewing subscription has to have an end. So lifetime is a non-consumable (Apple) and a one-time product (Google). It's still one product that opens everything, through the same entitlement, and nothing is sold per story.
- **"Ongoing value" (App Store guideline 3.1.2(a)).** An auto-renewable subscription has to keep giving something new. At launch the shelf has one intro story and a few subscription stories (plan.md §5): a reviewer may ask what a family gets month after month. Have the next stories planned, say how often new ones come in the review notes and the listing, and keep that promise.
- **A subscriber who buys lifetime keeps paying monthly** until they cancel: the stores don't cancel it for them. The parents area keeps Manage subscription there while a subscription is active; the support page could say it too. And a subscriber can't buy lifetime from the app today (the sheet only opens on a locked book's cover): a "Get lifetime" button in the parents area would be a small addition if wanted.
- **Free → subscription after launch locks families' books** ("Free to subscription"): decide every launch story's `access` before launch.
- **A lapse locks downloaded books.** A family that stops paying loses the books they read, which is fair for a subscription but can feel harsh to a child. Lifetime is the answer for families who want to keep them.
- **Apple's Kids category with a third-party SDK.** The setup above sends no device identifier and nothing personal, and RevenueCat's staff say kids' apps use it without trouble, but a reviewer can still ask. **Fallback**: StoreKit 2 directly in `RevenueCatStore.swift`'s place, behind the same `StoreClient`.
- **The anonymous ID in the privacy forms.** RevenueCat's guides don't declare it. It's an app-scoped random ID, close to what Google calls "Device or other IDs" (its example is a Firebase installation ID). Declaring it is the safer reading (Play: Device or other IDs, App functionality; Apple: Identifiers → User ID, not linked). **It doesn't decide the Kids listing.** Apple's Kids category and Play's Families policy judge what the app does: no ads, no third-party analytics, no advertising ID or hardware identifier, nothing personal sent to third parties. An accurate form is checked against that. An incomplete one is a policy problem of its own. Under COPPA a persistent ID used only to complete and restore purchases is "support for internal operations", which needs no parental consent, as long as it's used for nothing else. Your call before the first submission.
- **"Analytics" as a purpose** in a Kids app's privacy answers is accurate (RevenueCat's charts) but may draw a question in review.
- **The welcome's paywall events and the Kids category.** Guideline 1.3 allows no third-party analytics in a Kids app, and Play's Families policy is close. RevenueCatUI's events are about a grown-up's taps behind the gate, not the child, and they only measure the purchase screens, but a reviewer may read them as analytics. **Fallback**: the welcome opens the app's own sheet instead of RevenueCat's paywall (`WelcomePaywall` is the only seam), and purchases-ui and RevenueCatUI come out.
- **A free trial** for the monthly plan: to decide (plan.md §12).

## Sources (checked 2026-11-29)

- RevenueCat KMP install and its iOS linking: https://www.revenuecat.com/docs/getting-started/installation/kotlin-multiplatform, https://www.revenuecat.com/blog/engineering/kmp-swift-gradle; issues https://github.com/RevenueCat/purchases-kmp/issues/1067 and /882; the IDFV header and `deviceIdentifierCollectionMode` are in purchases-ios's `HTTPClient.swift` and `Configuration.swift` (5.103.2 vs 5.104.0+).
- Native installs: https://www.revenuecat.com/docs/getting-started/installation/android, https://www.revenuecat.com/docs/getting-started/installation/ios
- Test Store: https://www.revenuecat.com/docs/test-and-launch/sandbox/test-store
- Entitlements, offerings, Android non-consumables, restore: https://www.revenuecat.com/docs/getting-started/entitlements, https://www.revenuecat.com/docs/offerings/overview, …/entitlements/android-products, …/restoring-purchases, https://www.revenuecat.com/docs/projects/restore-behavior
- Subscriptions and in-app purchases on the stores: https://www.revenuecat.com/docs/getting-started/entitlements/ios-products; https://developer.apple.com/app-store/subscriptions/; https://support.google.com/googleplay/android-developer/answer/140504; Play's one-time products: https://support.google.com/googleplay/android-developer/answer/16430488
- Caching: https://www.revenuecat.com/docs/test-and-launch/debugging/caching
- Credentials and notifications: https://www.revenuecat.com/docs/service-credentials/itunesconnect-app-specific-shared-secret/in-app-purchase-key-configuration, …/creating-play-service-credentials, https://www.revenuecat.com/docs/platform-resources/server-notifications/apple-server-notifications, …/google-server-notifications
- Privacy forms: https://www.revenuecat.com/docs/platform-resources/apple-platform-resources/apple-app-privacy, https://www.revenuecat.com/docs/platform-resources/google-platform-resources/google-plays-data-safety; RevenueCat's privacy policy, DPA and sub-processors: https://www.revenuecat.com/privacy, /dpa, /subprocessors
- Kids, Families and subscriptions: https://developer.apple.com/app-store/review/guidelines/ (1.3, 3.1.1, 3.1.2, 5.1.4), https://support.google.com/googleplay/android-developer/answer/9893335; Apple's standard EULA: https://www.apple.com/legal/internet-services/itunes/dev/stdeula/
- Product ids: https://developer.apple.com/help/app-store-connect/reference/in-app-purchases-and-subscriptions/in-app-purchase-information, https://support.google.com/googleplay/android-developer/answer/1153481
- Claude Code tools: https://www.revenuecat.com/docs/tools/ai-toolkit, https://www.revenuecat.com/docs/tools/mcp/setup, https://www.revenuecat.com/docs/tools/cli
- Pricing: https://www.revenuecat.com/pricing
