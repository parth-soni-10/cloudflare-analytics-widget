# Cloudflare Analytics Widget

A small Android home-screen widget that shows real Cloudflare Web Analytics numbers for the sites in Parth Soni's Cloudflare account. One rounded card, three pages, one settings screen. Built with Kotlin and Jetpack Glance. The published APK is the debug build type, signed with the Android debug key.

The card art is a pixel cloud over a rising bar chart. It is drawn in this app as a vector drawable (`ic_pixel_cloud.xml`) and used both on the card and in the app icon. No brand mark is copied.

## What the card shows

| Page | Content |
| --- | --- |
| 1. Today | The selected site's page views for the latest UTC day in the data, plus visits for that day. |
| 2. Last 7 days | A real 7-day bar chart drawn in the widget with Android `Canvas` into a local bitmap: blue bars are page views, teal bars are visits. Totals sit under the chart. |
| 3. All sites | Every site that has Cloudflare Web Analytics on, read from the API at refresh time. A tap on a row opens `https://<host>` in the browser. |

**Clicks are not shown, because Cloudflare's Web Analytics API does not provide a click count.** The `rumPageloadEventsAdaptiveGroups` dataset returns `count` (page views) and `sum { visits }` only; its `sum` type has just the `visits` field. This was checked with schema introspection against the live API. Parth's portfolio site says the same thing ("Cloudflare's page-load data has no click count"). No click number is invented. Page 1 shows page views and visits, and page 2 charts page views and visits, with a note on the card that the API has no click count.

### Changing pages

A home-screen widget cannot receive finger-drag events, and Jetpack Glance has no swipe gesture for app widgets. **A real swipe is not possible in Glance.** Instead, tap the small `‹` and `›` chevrons or the three dots at the bottom of the card. The left chevron goes to the previous page, the right chevron goes to the next page, and a dot jumps straight to that page. Both wrap around.

On page 3, the card shows a slice of the site list at a time (1 row on a small 2x2 card, 2 rows on 4x2, 6 rows on 4x4) with a `‹ 1 / 2 ›` pager, so every site stays reachable without clipping on small cards. The slice is a view of the full list; every site is on page 3.

### Refresh

- **Manual:** tap `↻` in the top-right of the card, or **Refresh now** in the app. This fetches at once and redraws every placed card. It also works when a token is missing (the card says so).
- **Background:** WorkManager runs a unique periodic job every 12 hours when a network is available. Android may delay it for Doze and battery rules. The app also asks for a refresh when a card is added or its saved data is older than 12 hours. `updatePeriodMillis` is 0 on purpose; WorkManager owns the 12-hour schedule.
- The card always shows the last update time in local time.

### Empty, offline and error states

The card never goes blank and never shows a guessed number.

| State | What the card shows |
| --- | --- |
| No token | "Token not set" and "Open settings ›". A tap on the card opens the app. |
| No network | "Update failed" with "No network connection." and "Tap ↻ to retry". If older saved data exists, the card shows that real saved data with a "Saved data · update failed" strip. |
| API error (bad token, wrong permissions, Cloudflare error) | "Update failed" with the plain Cloudflare message (cut to 140 characters, never the token). Saved data, if any, is shown with the same strip. |
| Loading | "Loading…" with a hint to tap `↻`. |
| Empty account | "No Web Analytics sites" when the account has no RUM site; page 1 shows 0 only when the site exists and Cloudflare returned no page loads for that day, which is a real zero. |

The token is never put in an error message or a log line.

## Cloudflare API used

All calls go to `https://api.cloudflare.com/client/v4` with `Authorization: Bearer <token>`:

1. `GET /accounts?per_page=50` to find the account id for the token. The id is cached in private app storage. (A GraphQL `viewer { accounts }` call returned `not authorized` for the attached token, so the REST account list is used.)
2. `GET /accounts/{account_id}/rum/site_info/list?per_page=50&page=N` for every Web Analytics site. Host patterns such as `(name.pages.dev)$` are cleaned to `name.pages.dev`. Nothing is hard-coded: the site list and page 3 come from this call.
3. `POST /graphql` with the RUM page-load query:

```graphql
query WidgetTraffic($accountTag: String!, $from: Date!, $to: Date!) {
  viewer {
    accounts(filter: { accountTag: $accountTag }) {
      rumPageloadEventsAdaptiveGroups(
        limit: 1000
        filter: { date_geq: $from, date_leq: $to }
        orderBy: [date_ASC]
      ) {
        count
        sum { visits }
        dimensions { date siteTag }
      }
    }
  }
}
```

`count` is page views. `sum.visits` is visits. Rows are summed per site tag and UTC day. The window is the latest 7 UTC days ending on the fetch day. Missing days are real zeros (no page loads recorded). This matches how the portfolio's `functions/api/traffic.js` reads the same dataset.

The token needs access to the account, read access to the RUM site list, and Account Analytics read (for example a custom token with Account Analytics: Read and Account Settings: Read, or the equivalent read permissions that allow `GET /accounts` and the RUM site list).

### Live API check done while building this

Using the attached Cloudflare token and account id from the build machine (values never written to this repo, a log, or the README):

- `GET /accounts` returned 1 account.
- `GET /accounts/{id}/rum/site_info/list` returned 7 Web Analytics sites.
- The GraphQL query above, with the same variables the app sends, returned 29 rows across 7 site tags for 2026-12-17 to 2026-12-23 with no errors. Sample row shape: `{"count": 70, "dimensions": {"date": "2026-12-17", "siteTag": "…"}, "sum": {"visits": 70}}`.
- Schema introspection on `AccountRumPageloadEventsAdaptiveGroupsSum` returned only `visits`.

Rows depend on each site's consent banner, browser settings and traffic, so the portfolio's "visits" can differ from the raw sum above; the app shows the raw sums Cloudflare returns. Site tags can cover more than one hostname (preview hosts share a tag); the app sums all rows for the selected tag, like the portfolio.

## Build

Requirements: JDK 17 and Android SDK platform 35 with build-tools 35.0.0. Gradle comes from the wrapper. The project pins AGP 8.7.3, Kotlin 2.0.21, Glance 1.1.1, WorkManager 2.9.1, minSdk 26, targetSdk 35. No paid services or libraries. The debug build type is signed with the Android debug key. The release build type has no signing config and gives an unsigned APK; no signing certificate is needed or suggested.

Both build types run R8 code shrinking and resource shrinking. The keep rules are in `app/proguard-rules.pro`. They keep the Glance tap callbacks (`NavAction`, `RefreshAction`), the WorkManager worker (`RefreshWorker`) and the widget receiver (`CloudflareWidgetReceiver`), because Android, Glance and WorkManager create those classes by name. Library resources are kept in English only (`resourceConfigurations += listOf("en")`); the app's own strings are English only.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk      # or write sdk.dir in local.properties (not committed)
./gradlew assembleDebug
./gradlew lintDebug testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk` and the unsigned release APK to `app/build/outputs/apk/release/app-release-unsigned.apk`. `gradle.properties` uses small heaps (1 GB Gradle, 768 MB Kotlin daemon) so it also builds on a 4 GB machine without swap.

### Checks run on the build machine

These are the real results from the final clean run:

| Command | Result |
| --- | --- |
| `./gradlew clean assembleDebug assembleRelease lintDebug testDebugUnitTest` (v1.0.1) | Passed (`BUILD SUCCESSFUL`). 40 unit tests, 0 failures, 0 errors, 0 skipped. Lint: 0 errors, 7 warnings. Debug APK 3,906,444 bytes; unsigned release APK 2,376,292 bytes. |

The 8 lint warnings fixed in v1.0.1 were: API-31-only widget attributes (`UnusedAttribute`; those attributes now live in `res/xml-v31/cloudflare_widget_info.xml`, the base file has only attributes for API 26+), a redundant activity label, the `mipmap-anydpi-v26` folder name (now `mipmap-anydpi`, since minSdk is 26), the long monochrome vector path (rewritten as 17 merged pixel runs, same 60 pixels), and an unused string (`widget_label`).

The 7 remaining lint warnings are all `GradleDependency`, which only say that a newer library version exists: glance-appwidget 1.2.0, work-runtime-ktx 2.12.0, core-ktx 1.20.0, appcompat 1.8.0, material 1.14.0, activity-ktx 1.13.1 and lifecycle-runtime-ktx 2.11.1. They are left on purpose. These are upgrade suggestions, not defects. A proper fix means upgrading, and the newer AAR metadata shows core-ktx 1.20.0 needs compileSdk 37 and AGP 9.1.0, and activity-ktx 1.13.1 needs compileSdk 36 and AGP 8.9.1. Upgrading Glance, WorkManager, AppCompat or Material could also change how the card draws or behaves, and no phone or emulator is available here to check that.

Unit tests cover:

- **API parsing** (`CloudflareJsonTest`): host pattern cleaning, account list, site list, RUM rows, GraphQL errors, missing/negative values rejected, REST error text.
- **7-day aggregation** (`SevenDayTest`): summing rows per site tag and day, other sites and out-of-window rows ignored, missing days as zeros, totals and max, year boundary.
- **Page state** (`PageStateTest`): next/previous wrap, dot jump, list slice paging and clamping, rows-per-page.
- **Date handling** (`DateUtilsTest`): UTC "today" around midnight, 7-day window, month/year edges, invalid dates, labels and local formatting.
- **Widget state and storage** (`WidgetStateTest`): no-token/loading/ready/error states, snapshot encoding round trip, rejecting bad saved data, host shortening and digit grouping.

The test JSON is fixed sample text in the same shapes as the live responses verified above, not live calls.

## Install the APK

Release page: <https://github.com/parth-soni-10/cloudflare-analytics-widget/releases/tag/v1.0.1>

Direct APK: <https://github.com/parth-soni-10/cloudflare-analytics-widget/releases/download/v1.0.1/cloudflare-analytics-widget-debug.apk>

- **APK size:** 3,906,444 bytes (3.73 MiB), down from 8,687,896 bytes (8.29 MiB) in v1.0.0
- **SHA-256:** `fbfc94535d59116fa9632b919b9f59a5ccf1e460f9dab2f331fda351cefdd229`

The asset keeps the v1.0.0 name and is still a debug build signed with the Android debug key, now built with R8 code shrinking, resource shrinking and English-only library resources. The repository has no GitHub Actions workflow, so release assets are built on the build machine and attached to the release by hand.

To install:

1. Open the direct link on the phone and download the APK.
2. Allow "Install unknown apps" for the browser when Android asks.
3. Open the APK and install it. It is a debug build signed with the Android debug key, not a store build.
4. Or with USB debugging on: `adb install -r cloudflare-analytics-widget-debug.apk`.

Then open **Cloudflare Analytics**, paste the token, tap **Save token** (this fetches at once), pick the site for page 1, and add the **Cloudflare Analytics** widget from the home-screen widget picker.

## Token storage rule

- The token is stored **only** in this app's private SharedPreferences (`cf_widget_private`, key `cloudflare_token`) on the phone.
- `android:allowBackup="false"` and `data_extraction_rules.xml` keep the private preferences out of cloud backup and device-to-device transfer.
- The token is never committed, never written to logs, never put in an error message, and never shown back in the settings screen. The screen shows only **Token: set** or **Token: not set**. The input field is a password field and clears after save.
- **Clear** removes the token, cached account id, cached analytics snapshot and site pick.
- The token is not encrypted a second time on top of the Android app sandbox. Any app with root access or a compromised device can read private storage. Treat the phone lock screen as the protection.
- The saved snapshot (site hosts and aggregate counts) is also private app storage; it contains no token.

## What was checked and what was not

**Checked for real on the build machine:**

- Clean `./gradlew clean assembleDebug assembleRelease lintDebug testDebugUnitTest` passes with R8 and resource shrinking on, with 40 passing unit tests and lint 0 errors, 7 warnings.
- The built APKs were inspected with `aapt2` and `apkanalyzer`: the manifest still has `MainActivity` and `CloudflareWidgetReceiver` with the widget provider meta-data (`xml/cloudflare_widget_info` in both the default and `v31` configurations), the launcher icons, `ic_pixel_cloud`, `ic_launcher_monochrome` and `activity_main` are present, and `NavAction`, `RefreshAction`, `RefreshWorker` and `CloudflareWidgetReceiver` are kept by name for reflection. The debug APK verifies as signed with the Android Debug key (`apksigner verify`); the release APK is unsigned, as expected.
- The Cloudflare REST and GraphQL calls above were run against the live API with the attached token and returned real data.
- The repository contains no token, account id, or env file (checked before commit).

**Not checked:**

- **No Android emulator or phone was available on the cloud build machine.** The APK was never installed or launched, and the widget was never placed on a home screen. The shrunk (R8) APK is therefore only checked by inspecting its contents and keep rules, not by running it. That means the following are unverified by running them:
  - how the card looks and whether text clips at 2x2, 4x2 or 4x4 cells;
  - the pixel art and icon rendering on a real launcher;
  - taps on the chevrons, dots, site rows, `↻`, and "Open settings";
  - the tap-to-browser flow;
  - the settings screen flow (typing a token, Save, Refresh now, Clear, spinner);
  - the 12-hour WorkManager run and the no-token / no-network / API-error cards on a device;
  - light and dark themes (the card uses one deep-navy palette in both, but no screen was viewed).
- Only the unsigned release build type exists (no signing config); no release workflow, no store build.

**What to look at on the phone:**

1. Settings: token state reads "Token: not set" before saving and "Token: set" after; the token never appears again; "Refresh now" updates "Last updated"; the site list fills with your 7 sites.
2. Add the widget at 4x2, then resize to 2x2 and 4x4. Check that the number, labels, chart and footer do not clip and that chevrons and dots are easy to tap.
3. Page 1 shows the site chosen in settings, page views for the current UTC day and visits. Page 2 shows 7 bars labelled with weekdays and the "no click count" note on larger sizes. Page 3 opens each site in the browser.
4. Tap `↻` with Wi-Fi and mobile data off: the card should say the network is missing (or show saved data with the "update failed" strip), not blank and not fake numbers.
5. Switch the phone between light and dark theme and check the card still reads well.
6. After 12 hours (or the next day), check that "Updated" changed on its own.

## License

MIT. See [LICENSE](LICENSE).
