# SAROKH S — development checklist

Legend: DONE = implemented and compiles in CI. UNTESTED = implemented, never run on a device by the developer.
PARTIAL / NOT DONE = see note. "Verified" below only ever means "the Gradle build succeeds"; nothing here has been
exercised on a phone or emulator by the developer.

| # | Requirement | Status | Files | Notes |
|---|-------------|--------|-------|-------|
| 1 | App name صاروخ S, package `com.sarokhs.downloader`, APK names `SAROKH-S-<abi>.apk` | DONE (build verified) | `app/build.gradle`, `app/src/github/AndroidManifest.xml` | Name applied to the `github` flavor only. English name SAROKH S appears in file names, not in the launcher label. |
| 2 | Design system (palette `#09051A #170D2C #FF004C #FF168F #8B00FF #C34BFF`) | PARTIAL | `values/colors_neon.xml`, `values/themes_neon.xml`, `bg_neon_*` | Theme, glass cards, pill tabs, floating nav. Not packaged as the 13 named components (NeonButton…); they exist as styles/drawables. |
| 3 | Logo, adaptive launcher icon, notification glyph | DONE / UNTESTED | `ic_sarokh_rocket.xml`, `ic_launcher_*`, `ic_launcher_foreground_large.xml`, `neon_logo_badge*.xml` | Default icon only. The alternative launcher aliases (blue, green) and pre-API-26 PNG icons keep the old artwork. No splash redesign. |
| 4 | Home screen | PARTIAL | `fragment_home*.xml`, `neon_home_empty_state.xml`, `HomeAddLinkButton.kt` | Empty state + add-link button (opens the real search/link input). Search bar is the original with new colours. |
| 5 | Bottom navigation | PARTIAL | `activity_main*.xml`, `themes_neon.xml` | Floating pill, glow indicator. The original app already shows live counters (nav badge, queue tab badges). |
| 6 | Quick-download sheet | UNTESTED | `CompactQuickDownloadSheet.kt`, `compact_quick_download.xml`, `ShareActivity.kt` | Compiles. Video/audio, container, quality, schedule, advanced. No preview button, no HD badge. |
| 7 | Downloads (history) screen | PARTIAL / UNTESTED | `download_card.xml`, `HistoryPaginatedAdapter.kt` | Horizontal cards are now the default, with a real quality badge (from the stored format) and neon edge. Reference-exact layout (2-column spacing, date row icons) not matched. |
| 8 | Download queue screen | PARTIAL / UNTESTED | `active_download_card.xml`, `queued_download_card.xml`, `ActiveDownloadAdapter.kt` | Running card rebuilt: thumbnail, type icon, quality chip, title, author, progress bar, live output line, pause/resume and cancel buttons (same ids/tags, so progress is real). The live output is still a single text line from yt-dlp, not separate speed/ETA icons. |
| 9 | Resume engine | ANALYSED, no code change | `DownloadWorker.kt`, `YTDLPUtil.kt`, `FileUtil.kt`, `TemporaryFilesUtil.kt` | See TEST_REPORT.md. Partial files already survive pause/failure/restart. Retries, fragment retries, socket timeout, metered-network policy, keep-cache, no-part and the scheduler already exist as settings. A "wait for connection" mode and a per-network retry delay are not added. |
| 10 | Notifications redesign | PARTIAL / UNTESTED | `NotificationUtil.kt`, `notification_download_big.xml`, `bg_notif_card.xml` | Running-download notification now has a branded expanded body (rocket, title, percent, size/speed/ETA text, progress bar) with the real Pause/Cancel actions. No thumbnail inside the notification; the Android 16 promoted style is unchanged; finished/failed/paused states keep the standard layout. |
| 11 | More screen | DONE / UNTESTED | `fragment_more.xml`, `styles.xml` | Glass rows, original IDs. Inner pages (terminal, logs, templates, cookies…) not restyled. |
| 12 | Settings | PARTIAL | `GroupedListUtil.kt` | Glass groups via the shared list util. No logo header/search restyle. |
| 13 | All other screens/dialogs restyled | NOT DONE | — | Only what the theme changes automatically. |
| 14 | App update separated from YTDLnis | DONE (config) | `UpdateUtil.kt` | App update source is now `hald2020ww/vx/releases`. The repo is private, so the check reports a network error until it is public or the URL is changed. Engine (yt-dlp) updates are untouched. |
| 15 | Room migrations | N/A | — | No database schema change was made. |
| 16 | Signed release builds, 5 ABI APKs | PARTIAL | `app/build.gradle` | CI builds debug-signed APKs for 4 ABIs + universal. No release keystore is configured. |
| 17 | On-device testing and screenshots | NOT DONE | — | Not possible in the development environment. |
