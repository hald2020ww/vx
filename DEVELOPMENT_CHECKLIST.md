# SAROKH S — development checklist

Legend: DONE = implemented and compiles in CI. UNTESTED = implemented, never run on a device by the developer.
PARTIAL / NOT DONE = see note. "Verified" below only ever means "the Gradle build succeeds"; nothing here has been
exercised on a phone or emulator by the developer.

| # | Requirement | Status | Files | Notes |
|---|-------------|--------|-------|-------|
| 1 | App name صاروخ S, package `com.sarokhs.downloader`, APK names `SAROKH-S-<abi>.apk` | DONE (build verified) | `app/build.gradle`, `app/src/github/AndroidManifest.xml` | Name applied to the `github` flavor only. English name SAROKH S appears in file names, not in the launcher label. |
| 2 | Design system (palette `#09051A #170D2C #FF004C #FF168F #8B00FF #C34BFF`) | PARTIAL | `values/colors_neon.xml`, `values/themes_neon.xml`, `bg_neon_*` | Theme, glass cards, pill tabs, floating nav. Not packaged as the 13 named components (NeonButton…); they exist as styles/drawables. |
| 3 | Logo, adaptive launcher icon | DONE / UNTESTED | `ic_sarokh_rocket.xml`, `ic_launcher_*`, `neon_logo_badge*.xml` | Default icon only. The alternative launcher aliases (blue, dark…) and pre-API-26 PNG icons keep the old artwork. No splash redesign. |
| 4 | Home screen | PARTIAL | `fragment_home*.xml`, `neon_home_empty_state.xml`, `HomeAddLinkButton.kt` | Empty state + add-link button (opens the real search/link input). Search bar is the original with new colours; no nav counters. |
| 5 | Bottom navigation | PARTIAL | `activity_main*.xml`, `themes_neon.xml` | Floating pill, glow indicator. Navigation order already matches. No download counters. |
| 6 | Quick-download sheet | UNTESTED | `CompactQuickDownloadSheet.kt`, `compact_quick_download.xml`, `ShareActivity.kt` | Compiles. Video/audio, container, quality, schedule, advanced. No preview button, no HD badge. |
| 7 | Downloads (history) screen | PARTIAL | `history_card*.xml`, `HistoryPaginatedAdapter.kt` | Card edge/glow only. Quality badges, 2-column/list toggle styling not done. |
| 8 | Download queue screen | PARTIAL | `themes_neon.xml` (tabs, cards) | Pill tabs + card edges. Tab counters, ETA/size rows from the reference not restyled. |
| 9 | Resume engine | ANALYSED, no code change | `DownloadWorker.kt`, `YTDLPUtil.kt`, `FileUtil.kt`, `TemporaryFilesUtil.kt` | See TEST_REPORT.md. `tempFileDir.delete()` does not remove non-empty folders, so partial files already survive pause/failure/restart. No new retry/Wi-Fi-only settings were added. |
| 10 | Notifications redesign | NOT DONE | — | `NotificationUtil.kt` untouched. |
| 11 | More screen | DONE / UNTESTED | `fragment_more.xml`, `styles.xml` | Glass rows, original IDs. Inner pages (terminal, logs, templates, cookies…) not restyled. |
| 12 | Settings | PARTIAL | `GroupedListUtil.kt` | Glass groups via the shared list util. No logo header/search restyle. |
| 13 | All other screens/dialogs restyled | NOT DONE | — | Only what the theme changes automatically. |
| 14 | App update separated from YTDLnis | DONE (config) | `UpdateUtil.kt` | App update source is now `hald2020ww/vx/releases`. The repo is private, so the check reports a network error until it is public or the URL is changed. Engine (yt-dlp) updates are untouched. |
| 15 | Room migrations | N/A | — | No database schema change was made. |
| 16 | Signed release builds, 5 ABI APKs | PARTIAL | `app/build.gradle` | CI builds debug-signed APKs for 4 ABIs + universal. No release keystore is configured. |
| 17 | On-device testing and screenshots | NOT DONE | — | Not possible in the development environment. |
