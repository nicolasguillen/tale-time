# Store releases

How the app gets to the App Store and Google Play: fastlane (`fastlane/Fastfile`, run from the repo root, installed with Homebrew) builds a signed release, uploads it and moves it toward production. Stories aren't part of a release, except the intro stories: release builds download the **production** channel, and a release build puts inside the app the intro stories published there when it's built, so publish them first (`cd tools && uv run story publish production`, only when the user asks). Every `build` lane checks that the production catalog is online and stops otherwise (`skip_catalog_check:true` skips the check).

In short:

```
fastlane ios build | beta | distribute groups:Friends | submit_review [build:N] [auto_release:true]
fastlane android build [version_code:N] | beta [status:draft] | promote [from:internal] [to:production] [rollout:0.2] | listing
```

- Every lane but `build` changes what a store holds: run them only when the user asks for a release.
- iOS signs in with the personal App Store Connect key; Android signs with the upload key `~/.googleplay/taletime-upload.properties` and talks to Play as `~/.googleplay/taletime-play-publisher.json`. Never commit or print either.

## Versions

- **Version name**: `MARKETING_VERSION` in `iosApp/project.yml`, used by both stores. Bump it there for a new version.
- **Build number**: fastlane picks it. On iOS it's the latest TestFlight build + 1, passed to xcodebuild (don't edit `CURRENT_PROJECT_VERSION`). On Android it's the highest versionCode on any Play track + 1, passed as the Gradle property `taletime.versionCode` (`version_code:N` overrides it).

## iOS

```bash
fastlane ios build                       # signed App Store .ipa in iosApp/build/fastlane/, no upload
fastlane ios beta                        # build + upload to TestFlight (doesn't wait for Apple's processing, 5–20 min)
fastlane ios distribute groups:Friends [build:N] [changelog:"…"]   # once processed: external testers (Beta App Review)
fastlane ios submit_review [build:N] [auto_release:true]           # once processed: App Review for the version in project.yml
fastlane ios screenshots                 # both stores' screenshots, on the simulators, no upload ("Store screenshots" below)
fastlane ios listing                     # the App Store listing (text, screenshots) of the version in project.yml, no build
```

- Signs in with the personal App Store Connect API key (`~/.appstoreconnect/AuthKey_C78CP77HT2.p8`; override with `ASC_KEY_ID` / `ASC_ISSUER_ID` / `ASC_KEY_PATH`). Xcode manages signing automatically through that key (team `T9TJS97YP6`), so no certificates or profiles are kept by hand.
- `submit_review` sends only the build: the listing goes up with `listing` ("The App Store listing" below); the age rating, Kids category, privacy answers, copyright and review notes are set in App Store Connect. Without `auto_release:true`, release the approved version from App Store Connect.
- The app record already exists in App Store Connect (`com.nicolasguillen.taletime`).

## Android

```bash
fastlane android build [version_code:N]                 # signed .aab in androidApp/build/outputs/bundle/release/
fastlane android beta [status:draft]                    # build + upload to the internal testing track
fastlane android promote [from:internal] [to:alpha] [status:draft] [rollout:0.2]
fastlane android promote to:production [rollout:0.2]    # production, all at once or a staged rollout
fastlane android listing                                # the store listing in every language (text, icon, feature graphic, screenshots)
```

- Release builds are signed with the **upload key** from `~/.googleplay/taletime-upload.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`; override with `TALETIME_UPLOAD_KEY_PROPERTIES`). Without it, `./gradlew :androidApp:bundleRelease` builds an unsigned bundle and `fastlane android build` stops. Never commit the key or print its passwords. Google re-signs the bundles for players (Play App Signing).
- fastlane talks to Play as the service account key `~/.googleplay/taletime-play-publisher.json` (override with `PLAY_JSON_KEY`).
- While the app has never been published, Play takes only draft releases: pass `status:draft`, then roll the draft out from the Console.
- Track names: `alpha` is closed testing, `beta` is open testing.

### One-time setup

1. **Upload key** (back up both files in a password manager: a lost upload key takes days to reset in the Console):
   ```bash
   keytool -genkeypair -v -keystore ~/.googleplay/taletime-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```
   Then write `~/.googleplay/taletime-upload.properties` with `storeFile=/Users/<you>/.googleplay/taletime-upload.jks`, `storePassword=…`, `keyAlias=upload`, `keyPassword=…`, and `chmod 600` both.
2. **Service account** (done 2026-11-27): `play-publisher@tale-time-b537d.iam.gserviceaccount.com`, Tale Time's own, in the Cloud project `tale-time-b537d` where the Google Play Android Developer API is enabled:
   ```bash
   gcloud services enable androidpublisher.googleapis.com --project tale-time-b537d
   gcloud iam service-accounts create play-publisher --project tale-time-b537d --display-name "Play Console publisher (fastlane)"
   gcloud iam service-accounts keys create ~/.googleplay/taletime-play-publisher.json \
     --iam-account play-publisher@tale-time-b537d.iam.gserviceaccount.com --project tale-time-b537d
   chmod 600 ~/.googleplay/taletime-play-publisher.json
   ```
   Then in Play Console → Users and permissions → Invite new users: add that email with access to Tale Time only (view app information, release to testing tracks and production, manage testing tracks, manage store presence).
3. **Create the app** in the Play Console (`com.nicolasguillen.taletime`, free, an app).
4. **First upload by hand**: the API needs a bundle on Play already. `fastlane android build version_code:1`, upload the `.aab` to Internal testing in the Console and accept Play App Signing.

## The Play listing

Since 2026-12-06 the listing is in the repo, in fastlane's layout: `fastlane/metadata/android/<language>/` with `title.txt` (30 characters at most), `short_description.txt` (80) and `full_description.txt` (4,000). **Spanish (`es-419`) is the default language**, then German (`de-DE`) and English (`en-US`). `fastlane android listing` uploads all of it, with no build: the text, the icon and the feature graphic (copied from `content/app/`, so `story originals pull` first on a new computer) and the screenshots. It replaces what Play has in those languages. supply uploads a listing only alongside a release it finds on a track, so the lane points it at the newest internal build and leaves that release as it is (it fails until a build is on internal testing). Play's default language isn't set by it: it was switched to `es-419` through the API (`edits.details`, `defaultLanguage`) on 2026-12-06, when the listing first went up.

- **The words must stay true to production**, not to the draft channel: which stories there are in each language, which are narrated (*En la montaña con Noelia* has no narration yet, so no "every story is read aloud"), that nothing is sold. A story or a language that reaches production, or the subscription, changes the three descriptions. English has one story in production, *Noelia and Coco* (2026-12-06), and the English listing says so: one story in English for now, Noelia's others in Spanish. Every language has its own screenshots ("Store screenshots" below).
- **Play's rules for the words**: no "free", "best", "#1", prices or calls to action in the title; no testimonials. The AI paragraph stays (how the stories, pictures and voices are made).
- **Screenshots** (`images/phoneScreenshots/`, `images/tenInchScreenshots/`) aren't in git: Play keeps them (`fastlane run download_from_play_store` gets them back), and `fastlane ios screenshots` makes them again ("Store screenshots" below). Play wants PNG without alpha, phones 9:16 (1080×1920) and tablets 16:9 (2560×1440), and at least 4 of each for the listing to be eligible for promotion in Play's recommendations.

## The App Store listing

Since 2026-12-06 it's in the repo too, in deliver's layout: `fastlane/metadata/ios/<locale>/` with `name.txt` (30 characters at most), `promotional_text.txt` (170), `description.txt` (4,000), `keywords.txt` (100 bytes, comma-separated, no spaces, none of the name's words, which the App Store already searches), `support_url.txt` and `privacy_url.txt` (the site's page in that language). The languages are English (`en-US`, the app's primary language in App Store Connect), Spanish (Mexico) (`es-MX`) and German (`de-DE`). `fastlane ios listing` uploads it with the screenshots (`fastlane/screenshots/<locale>/`), with no build, onto the version in `project.yml` while it's still editable, replacing what App Store Connect has in those languages; a language the version lacks is added.

- **It began as Play's words** (2026-12-06): the name is Play's title, the promotional text its short description, the description its full description, so the two stores say the same. Change both when one changes; the rules of "The Play listing" above hold here too. The keywords are the App Store's own.
- **No subtitle yet** (30 characters, optional): one would go in `subtitle.txt`. The copyright is set in App Store Connect.

## Store screenshots

Since 2026-12-06 both stores' screenshots are made by one command, `fastlane ios screenshots` (about 10 minutes, nothing uploaded). It takes them from the app itself, on the iPhone 17 Pro Max and iPad Pro 13-inch (M5) simulators (the newest iOS that has them), and lays them out:

1. **Captures.** They show what's published for the stores: the lane builds the debug build with production's intro story inside (`ORG_GRADLE_PROJECT_contentChannel=production`), and the app reads the production channel (`-production`), not the draft a debug build reads. `iosAppUITests/StoreScreenshots.swift` installs that build afresh for each store language, answers the first launch's question with that language, and launches *Noelia y Coco* (the free intro story, the only book in every language) four times with the agent switches ([app.md](app.md)): page 1 read aloud, held with most of its words come and the next one fading in (`-holdReading 0.86`); the fork's cards (`-openEnding p04-fetch`); page 2 caught mid-turn (`-holdFold 0.22`); and the first ending, the only one found ("1 of 2 endings found"), taken last. `-hideSystemBars` hides the status bar and the home indicator, so the same captures serve both stores. The iPad reads in landscape. They go to `iosApp/build/screenshots/<device>/<lang>/`.
2. **Layout.** `cd tools && uv run story screenshots` puts each capture on a store-sized canvas: its own picture blurred and washed in cream behind, a headline in Andika Bold with a few words on a gold marker, the screen as a rounded page with a soft shadow, a few gold sparkles. No device frames (Google advises against them). The headlines are in `fastlane/screenshots/captions.json`: edit them there and run `story screenshots` again, without capturing. The App Store gets shots 1–3 (iPhone 1320×2868, iPad 2752×2064), in `fastlane/screenshots/<locale>/` (deliver's layout: es-MX, de-DE, en-US); Play gets all four (phone 1080×1920, tablet 2560×1440 with the headline in a column on the left), in `fastlane/metadata/android/<locale>/images/`. Each folder's screenshots are replaced; none are in git.
3. **Upload**, only when the user asks, with each store's listing: `fastlane ios listing` and `fastlane android listing`. First uploaded on 2026-12-06.

Take them again when the screens change. A new language needs its headlines in `captions.json` and its name on the first launch's question in `StoreScreenshots.swift`.

## The App Review walkthrough

A video of the app in use, for App Review's notes, made like Nim's (2026-12-08, for the first submission): `fastlane ios walkthrough` (about 12 minutes once built: half recording, half layout; nothing uploaded) writes `iosApp/build/walkthrough/TaleTime-walkthrough.mp4`, 1920×1080, about five minutes.

1. **Recording.** The lane builds the Release build (production's stories, as the App Store has it, and as smooth as it gets), installs it afresh on a simulator kept for this, "Tale Time Walkthrough" (an iPhone 17 Pro on the newest iOS, made on first use so its Home Screen has only Apple's apps; before the video's first frame, the test takes the test runner's icon off the Home Screen, into the App Library, and opens Tale Time's page), sets its status bar to 9:41 and records its screen (`simctl io recordVideo`) while `iosAppUITests/ReviewWalkthrough.swift` walks the app in English: the Home Screen and the icon, the first launch's question, the shelf, *Noelia and Coco*'s cover, the story read aloud to its first ending, a "?" badge back to the fork and on to the other ending, back to the shelf, the parental gate, the parents area and its privacy policy in Safari, then Spanish and its shelf. The test waits for each page to be read, as a child would, and writes when each step starts and where each tap lands (`timeline.jsonl`).
2. **Sound.** A simulator's recording has none, and the Mac has no loopback to record it. So the lane also streams the app's log (only its AudioQueue lines): AVAudioPlayer leaves an AudioQueue start and an immediate stop there for every clip, and `story walkthrough` lays each clip back in where it played, from the app's own files (copied from its data container), picking the clip by its length.
3. **Layout.** `cd tools && uv run story walkthrough` (`storytool/walkthrough.py`, with ffmpeg) puts it together like the store screenshots: the first page's picture blurred and washed in cream, the screen in a phone on the left, each step's number and caption on the right, a dot where each tap lands, a title card before and an end card after (nothing to buy, no account, no ads, no tracking; the support and privacy pages), and the footer says it was recorded in the Simulator. The words are in `fastlane/walkthrough.json`: edit them there and run `story walkthrough` again, without recording.

Where it goes: App Store Connect → the version → App Review Information → Notes, as a link anyone can open without signing in, or attached there, with the notes that say what the app is, how to use it and what it connects to. **Apple may ask for a recording "captured on a physical device, running the latest operating system"** (guideline 2.1, Information Needed; it asked Nim, 2026-11-21): this one is the Simulator's. For that, run the same test on a physical iPhone while it records its own screen (Control Center's Screen Recording, which keeps the narration) and send that recording as it is. Make the video again when the screens or the stories in production change.

## What still needs the stores' consoles

- **Families / Kids:** Play's target audience (children: the app falls under the Families policy and the Teacher Approved program is optional) and App Store's Kids category with its age band. Both forbid third-party analytics and ads, which the app doesn't have.
- **Privacy:** nothing is collected (App Store "Data Not Collected", Play Data safety: no data collected or shared), content rating questionnaires. That's v1, which sells nothing ([purchases.md](purchases.md), "Off in v1"). It changes with the subscription: the answers for RevenueCat are in purchases.md, "Privacy and the stores". Privacy policy URL: https://tale-time-b537d.web.app/privacy; Support URL (App Store): https://tale-time-b537d.web.app/support (the site is `web/`, see [firebase.md](firebase.md)).
- **Listing:** in the repo and uploaded by the `listing` lanes ("The Play listing", "The App Store listing"), but the App Store's copyright, which is set in App Store Connect.
- **The subscription:** not in v1, which sells nothing: don't add the plans to the App Store version's submission, deactivate them on Play, and declare the Kids category ([purchases.md](purchases.md), "Off in v1"). From the version that turns it on, the app sells every story two ways through RevenueCat: a monthly subscription or lifetime, a non-consumable paid once (built 2026-12-04, instead of a one-time purchase per story). The steps on both stores are in [purchases.md](purchases.md), "The plans on the stores". The first subscription and in-app purchase go to App Review with an app version, App Store Connect needs the Terms of Use (EULA) in the description or its EULA field, and Play lets you create subscriptions and one-time products only after a build with RevenueCat is on a track.
- **Production access on Play:** a personal developer account created after November 2023 needs a closed test with at least 12 testers opted in for 14 days in a row before it can apply for production. Granted for Tale Time (2026-12-06).

### App Store Connect's answers for v1

Set on 2026-12-08 for version 1.0, with build 1.0 (6) attached and nothing submitted (most through the App Store Connect API, which the personal key can write):

- **App information**: categories Books, then Education. Content rights: no third-party content. Age rating 4+, every question "none" or "no" but parental controls (the gate) and age assurance; **Made for Kids**, age band **5 and under**, which puts it in the Kids category (the stories are for 2 to 8: *Noelia and Coco* 2–5, the mountain 4–5, the squirrel 6–8).
- **Pricing and availability**: free (base country United States), in all 175 countries and regions and new ones as they're added, as Nim.
- **Version**: copyright "2026 Nico Guillén"; released automatically once approved.
- **App Review information**: no sign-in; the contact is the developer, with tale-time-admin@proton.me; the notes are `fastlane/review_notes.txt` (what the app is and for whom, how to use it, its services, regions, third-party material: what guideline 2.1 asks); the attachment is the walkthrough video ("The App Review walkthrough" above). Update both in App Store Connect when the app or production's stories change.
- **App Privacy**: "Data Not Collected". The API has no way to set or read it: it's done on the website, App Privacy → Get Started → "No, we do not collect data from this app" → Publish.

### Google Play Console's answers for v1

What the app does in v1 (nothing sold, nothing collected), so the answers below; the subscription's are in [purchases.md](purchases.md), "Google Play Console".

- **App access**: all functionality is available without special access (the parental gate is a multiplication written in words, not a login).
- **Ads**: no ads. **Advertising ID**: not used (`AD_ID` is removed from the manifest).
- **Content rating** (IARC questionnaire): not a game; no violence, fear, sexuality, bad language, drugs, crude humor or gambling; no user interaction or chat, nothing shared, no location, no purchases, no web browsing inside the app (the privacy policy opens in the browser, behind the gate). Expected: PEGI 3, USK 0, ESRB Everyone.
- **Target audience and content**: ages **5 and under** and **6–8** only (the stories are for 2 to 8), so the Families policy applies: no ads, no AAID or other device identifiers sent, no location permission, COPPA and GDPR. Teacher Approved is optional.
- **Data safety**: no user data collected or shared (the downloads carry no identifier; the IP address that any request shows isn't collected by the app). No account creation.
- **Government, financial, health, news**: none.
- **Privacy policy**: https://tale-time-b537d.web.app/privacy (in English, with links to the Spanish and German versions). The app links it in its parents area, in the app's language, as Play's User Data policy asks.
- **Store settings**: category Books & Reference; contact email tale-time-admin@proton.me, website https://tale-time-b537d.web.app/support.
- **In-app products**: the subscription's base plan `monthly` and `stories.lifetime` stay inactive (checked 2026-12-06).

## Gotchas

- A release APK signed with the upload key can't install over a debug build (different signature).
- versionCode must go up with every upload, drafts included. Let fastlane pick it.
- Production needs its countries first: Play Console → Production → Countries / regions. The API can't set them, and `promote to:production` fails with "Release in track targeting no countries" until they're there (2026-12-06).
- `fastlane lanes` lists the lanes and fails if the Fastfile doesn't parse.
