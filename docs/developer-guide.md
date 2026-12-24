# Club TV: developer guide

This guide is for whoever builds, releases or maintains the app, including clubs that fork the project. It covers:

1. [Project layout](#1-project-layout)
2. [Build environment](#2-build-environment)
3. [Building and installing](#3-building-and-installing)
4. [The release signing key](#4-the-release-signing-key)
5. [How the app is linked to the GitHub repository](#5-how-the-app-is-linked-to-the-github-repository)
6. [How the app updates itself](#6-how-the-app-updates-itself)
7. [Publishing a new version](#7-publishing-a-new-version)
8. [Setting up a new TV box](#8-setting-up-a-new-tv-box)
9. [Forking the project for another club](#9-forking-the-project-for-another-club)

For what the app does and how its Google Sheets are laid out, see the [user guide](user-guide.md). For the
decisions behind it, see [`SPEC.md`](../SPEC.md).

---

## 1. Project layout

| Path | Content |
|---|---|
| `app/src/main/java/com/clubtv/signage/` | The app's Kotlin source code (below) |
| `app/src/main/res/` | Icons, banner, club logo (`drawable-nodpi/club_logo.png`; the app makes its smaller sizes itself), strings, themes |
| `app/src/main/assets/fonts/` | Manrope variable font (licence in `branding/Manrope-OFL.txt`) |
| `app/build.gradle.kts` | Version number, dependencies, release signing |
| `docs/` | User guide and this guide |
| `SPEC.md` | Specification and decisions log |
| `DEVICE.md` | Notes on the TV boxes (Qstartech Q20) |
| `design/project/` | Screen mockups (Claude design canvas) |
| `branding/` | Club logo sources, sponsor logos (placeholders) |
| `samples/` | Sample prices sheet (CSV) |
| `env.ps1` | Sets the build environment variables (section 2) |
| `tools/` | Local JDK, Android SDK and Gradle cache. **Not in git** (about 1.3 GB). |

**Source code** (`app/src/main/java/com/clubtv/signage/`):

| File | Role |
|---|---|
| `MainActivity.kt` | The signage screen: rotates through the sections; remote keys (hold OK = settings) |
| `SettingsActivity.kt` | The settings screen (plain Android views, for reliable remote focus) |
| `Prefs.kt` | Stored settings (`Config`); the sections with their duration settings (`Section`) |
| `data/Repo.kt` | Background loop: reads the central sheet and every source it lists; local cache for offline use |
| `data/Sources.kt` | Parses the central sources sheet |
| `data/Sheets.kt` | Reads public Google Sheets as CSV; prices, announcements and meals parsers |
| `data/Federation.kt` | hockey.be requests (`Federation`) and the matches table parser (`ProgramParser`), SPEC Appendix A |
| `data/MatchRefresh.kt` | When to read hockey.be again (SPEC 4.5 "Refresh"); pure function, unit tested |
| `data/MatchSync.kt` | Background loop for matches: reads outdoor and indoor, keeps the last answers and club logos on the TV |
| `album/` | Reads Google Photos shared albums (no API: parses the share page) and keeps a local copy; `MealPhotos.kt`: one photo per meal |
| `ui/` | Compose screens (`Sections.kt`, `Meals.kt` for "Au menu"), theme, fonts, layout of the prices pages |
| `update/Updater.kt` | Self-update from GitHub releases (section 6) |
| `update/UpdateReceiver.kt` | Installer results; brings the app back on screen after an update |
| `BootReceiver.kt` | Opens the signage when the box has started (start on boot) |
| `net/Http.kt` | Minimal HTTP GET |

---

## 2. Build environment

| Tool | Version |
|---|---|
| JDK | 17 |
| Android SDK | platform `android-34`, build-tools `34.0.0`, platform-tools (adb) |
| Gradle | 8.9 (downloaded by the wrapper, `gradlew`) |
| Android Gradle plugin / Kotlin | 8.5.2 / 2.0.21 (Compose compiler plugin) |

Either install Android Studio, which brings all of this, or keep a self-contained toolchain in `tools/` as on the
original development PC:

```
tools/jdk-17/          a JDK 17 (e.g. Microsoft Build of OpenJDK)
tools/android-sdk/     Android command-line tools, then:
                       sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"
tools/gradle-home/     Gradle cache (created by the first build)
```

`local.properties` (not in git) must point to the SDK, e.g.
`sdk.dir=C\:\\Temp\\Android TV - Club-app\\tools\\android-sdk`.

On Windows, load the environment in each new PowerShell window before building:

```powershell
. .\env.ps1
```

It sets `JAVA_HOME`, `ANDROID_HOME`, `GRADLE_USER_HOME` and puts `java` and `adb` on the `PATH`.

---

## 3. Building and installing

| Command | Result |
|---|---|
| `.\gradlew.bat assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk`, signed with the local debug key. For testing only. |
| `.\gradlew.bat assembleRelease` | `app/build/outputs/apk/release/app-release.apk`, minified and signed with the **release key** (section 4). This is the one that goes to the TVs and to GitHub. |
| `.\gradlew.bat testDebugUnitTest` | Runs the unit tests (hockey.be parser and refresh plan); report in `app/build/reports/tests/`. |

**Install on a TV box** (network debugging must be on, see [`DEVICE.md`](../DEVICE.md)):

```powershell
adb connect 192.168.86.36:5555
adb install -r app\build\outputs\apk\release\app-release.apk
```

- A debug build and a release build are signed with different keys. Android refuses to replace one with the other:
  `adb uninstall com.clubtv.signage` first. Uninstalling deletes the TV's settings and cached content.
- After `adb install -r`, the Google TV home screen may come to the front; start the app again from the app list or
  with `adb shell am start -n com.clubtv.signage/.MainActivity`.
- Useful while testing: `adb exec-out screencap -p > screen.png` (screenshot) and `adb logcat -s Repo MatchSync Updater`
  (the app's own log lines).

---

## 4. The release signing key

Every APK is signed. Android only accepts an **update** signed with the **same key** as the installed app. The
release key is therefore what makes self-updates possible, and what makes them safe.

### Where it is

The key is kept **outside the project**, in the developer's user folder:

```
%USERPROFILE%\.clubtv\clubtv-release.jks      the key (PKCS12, RSA 4096, valid 50 years)
%USERPROFILE%\.clubtv\keystore.properties     its location and passwords
```

`app/build.gradle.kts` reads `~/.clubtv/keystore.properties` when it exists and signs release builds with it.
Without that file, release builds are left unsigned and cannot be installed. `.gitignore` also excludes `*.jks`,
`*.keystore` and `keystore.properties` in case one is ever copied into the project.

Its fingerprint (to recognise it): SHA-256
`fa40e78062d3405336cbcc7446dff84c5470b207c836b7e46f47f8336986c290`. Check an APK with
`apksigner verify --print-certs app-release.apk` (in `tools/android-sdk/build-tools/34.0.0/`).

### What can go wrong

**Losing the key** (disk failure, PC replaced without a backup):
- No update can be installed on the existing TVs any more; GitHub releases signed with a new key are refused.
- Fix: on each TV, `adb uninstall com.clubtv.signage`, install the new build, enter the settings again. About half an
  hour for two boxes: a nuisance, not a disaster.
- **Prevention: back up both files** (`clubtv-release.jks` and `keystore.properties`) somewhere outside this PC: a
  password manager, or a private club drive. Never in the GitHub repository.

**Leaking the key** (published by mistake, PC compromised):
- Someone holding the key could build an app that the TVs accept as an update, and make the clubhouse screens show
  anything.
- To get it onto the TVs they would *also* need to publish a release in the repository the TVs read (so control of
  the GitHub account), or hold a TV's remote to change its update repository.
- The reverse protects you too: someone who takes over the GitHub account but doesn't have the key can publish a
  release, but the TVs refuse to install it.
- So the key and the GitHub account are **two separate locks**. Keep them separate:
  - Sign releases **on the developer's PC**, never in GitHub Actions: a key stored as a GitHub secret would let a
    GitHub account takeover open both locks at once.
  - Turn on **two-factor authentication** on the GitHub account.
- If the key leaks: create a new key, and reinstall every TV by hand with a build signed with it (as for a lost key).

The debug key (`%USERPROFILE%\.android\debug.keystore`, password `android`) is not secret at all, which is why debug
builds must never be published.

---

## 5. How the app is linked to the GitHub repository

There is **no git on the TV** and the TV never reads the source code. The only link is the repository's
**Releases**:

- Each TV has a setting **"Dépôt GitHub des mises à jour"**, in the form `owner/repo` (a full `github.com` link is
  accepted and shortened). It is pre-filled with `mbrulmans/ClubTv` (`DEFAULT_UPDATE_REPO` in `Prefs.kt`). Empty
  means no updates.
- The TV asks GitHub's public API for the latest release:
  `GET https://api.github.com/repos/<owner>/<repo>/releases/latest`.
  - No account or token: this only works because the repository is **public**.
  - "Latest" excludes **drafts** and **pre-releases**, so a pre-release can be used to stage a version without the
    TVs taking it.
  - GitHub allows 60 such requests per hour per internet connection; the TVs make a handful per day.
- From the answer it uses the **tag name** (the version, e.g. `v0.2.1`) and the first attached file ending in
  `.apk`.

The source code, `SPEC.md` and the guides in the repository are for people. The TVs only care about releases.

---

## 6. How the app updates itself

All of this is in `update/Updater.kt` and `update/UpdateReceiver.kt`.

**When:** 2 minutes after the app starts, then every night at 04:00. The settings screen shows the installed version
and the result of the last check.

**Steps:**

1. **Check:** read the latest release (section 5). Parse its tag as a version number (`v0.2.1` → 0.2.1) and compare it
   with the installed `versionName`. Equal or older: nothing to do ("à jour").
2. **Permission:** Android must allow Club TV to install apps ("install unknown apps"). If not, the check stops and
   the settings show a button to grant it (section 8).
3. **Download** the `.apk` into the app's cache.
4. **Verify** before installing:
   - it is the same app (`com.clubtv.signage`);
   - its `versionCode` is higher than the installed one (Android refuses older versions anyway).
   The signature itself is checked by Android at install time: an APK not signed with the release key is refused.
5. **Install** through Android's `PackageInstaller`, asking for no confirmation
   (`USER_ACTION_NOT_REQUIRED`, Android 12 and later). Android grants that only when **all** of these hold:
   - the app is updating **itself**;
   - it is the **installer of record** of the installed version. After a plain `adb install` the installer is
     empty, so the adb install must name the app as installer: `adb install -i com.clubtv.signage …` (section 8).
     After a self-update, the app is its own installer of record, so this carries on by itself;
   - the installed version declares the `UPDATE_PACKAGES_WITHOUT_USER_ACTION` permission (in the manifest since
     0.2.2).

   Otherwise Android shows a confirmation dialog. **On the Q20 that dialog is broken**: it answers "There was a
   problem parsing the package" and the update is abandoned (tested 2026-12-19). So on these boxes the conditions
   above are not optional: without them, updates never install.
6. **Restart:** Android stops the app to replace it. When the new version is in place, Android sends
   `MY_PACKAGE_REPLACED`, and the app brings its screen back. Starting a screen from the background requires the
   "display over other apps" permission, granted once with adb during setup (section 8).

**Only while the app is on screen** (seen 2026-12-19): when Club TV is sent to the background (Back or Home on the
remote), Android freezes it as a cached process and its timers stop, so no check runs. On a signage box the app is
normally always in front, and it opens by itself when the box starts (v0.2.5, `BootReceiver`); kiosk mode was dropped, the Q20 refuses it (SPEC 8). A check that runs while the
app is in front is not affected.

**When something fails** (no internet, GitHub down, a broken APK, a refused install): the current version keeps
running, the error is shown in the settings, and the next check tries again. A bad release can't be "rolled back"
(Android refuses older versions): publish a fixed version with a higher number.

---

## 7. Publishing a new version

1. In `app/build.gradle.kts`, raise **both**:
   - `versionCode`: an integer, +1 for every release (Android compares this one);
   - `versionName`: the version shown to people and used for the tag, e.g. `0.2.1`.
2. Build and check the signature:

   ```powershell
   . .\env.ps1
   .\gradlew.bat assembleRelease
   & "$env:ANDROID_HOME\build-tools\34.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk
   ```

   The SHA-256 must match the fingerprint in section 4.
3. Test the APK on one TV over adb if the change is risky.
4. Commit and push the version change.
5. On GitHub: **Releases** → **Draft a new release**:
   - **Tag:** `v` + `versionName`, e.g. `v0.2.1` (create the tag on publish, on `main`).
   - **Title:** the same; **description:** what changed.
   - **Attach** `app-release.apk`, renamed e.g. `club-tv-0.2.1.apk` (any name ending in `.apk`).
   - Leave **"Set as a pre-release"** unticked, or the TVs ignore it. Tick it to stage a version without
     distributing it.
   - **Publish release.**
6. **Check the release from outside**, as a TV sees it (no sign-in):

   ```powershell
   curl.exe -s https://api.github.com/repos/mbrulmans/ClubTv/releases/latest
   ```

   The answer must show the new `tag_name` and, under `assets`, a `browser_download_url` ending in `.apk`. A
   "Not Found" answer means there is no non-pre-release yet. Two easy mistakes on the GitHub page: the APK still
   uploading when **Publish** is pressed (the release then has no file), and **pre-release** left ticked.
7. The TVs pick it up at 04:00, or 2 minutes after their app restarts. Check the result in each TV's settings.
8. Add the version to the [release history](#release-history) below.

The `versionName` and the tag must agree: the TV compares the tag with its installed `versionName`, then refuses
the APK if its `versionCode` isn't higher. A tag raised without raising `versionCode` gives an error in the settings
rather than a broken TV.

### Release history

All releases are signed with the release key of section 4 (SHA-256 `fa40e780…6986c290`).

| Version | versionCode | Date | Published on GitHub | Content |
|---|---|---|---|---|
| 0.1.0 | 1 | 2026-12-18 | No (debug build, installed over adb) | First test version: prices, matches and results (sample data), announcements, photos, sponsors. |
| 0.2.0 | 2 | 2026-12-19 | No (installed over adb on the bar box) | Central sources sheet; self-update from GitHub; first build signed with the release key. Replacing 0.1.0 needed an uninstall (different key). |
| 0.2.1 | 3 | 2026-12-19 | [v0.2.1](https://github.com/mbrulmans/ClubTv/releases/tag/v0.2.1) | Same code as 0.2.0; first GitHub release, used to test the self-update. The test showed the Q20's confirmation dialog fails, and that silent updates need the `UPDATE_PACKAGES_WITHOUT_USER_ACTION` permission, missing from 0.2.0 and 0.2.1: **a TV running either of them cannot update itself** and must be reinstalled over adb (section 8). |
| 0.2.2 | 4 | 2026-12-19 | [v0.2.2](https://github.com/mbrulmans/ClubTv/releases/tag/v0.2.2) | Adds the `UPDATE_PACKAGES_WITHOUT_USER_ACTION` permission: first version that can update itself silently. Tested on the bar box: updated from 0.2.1 to 0.2.2 with no confirmation, and came back on screen by itself. |
| 0.2.3 | 5 | 2026-12-19 | No (installed over adb on the bar box; skipped on GitHub, its changes are in 0.2.4) | Results sorted newest first also within a day; schedule soonest first (sorting done in the app, whatever the data order). Score box of the results: same width for every score (up to 99 – 99). Sharper club logo in the header and photos corner: the app shrinks the logo itself to the exact pixel size needed (`Images.shrinkLogo`). Installed on the bar box over adb. |
| 0.2.4 | 6 | 2026-12-19 | [v0.2.4](https://github.com/mbrulmans/ClubTv/releases/tag/v0.2.4) | Match, result and announcement rows alternate white / light tint (`Club.CardAlt`), visible on low-contrast TVs. Result icons depending on the score instead of the win/draw/loss chip (user guide, section 7). Sample results cover every icon. Settings: one checkbox per section and a duration per section (`Section`, `Config.sections` / `durations`), replacing the Tout / Bar / Hall presets; a TV coming from 0.2.x keeps what its preset showed. The fixed 15 s minimum per section is gone. Photos: no caption bottom-left (album name and counter removed). Colours: one club colour (`Club.base`), every other colour calculated from it (`Hsl`), the settings screen included. Score box of the results in the club colour. Installed on the bar box over adb. |
| 0.2.5 | 7 | 2026-12-19 | No (installed over adb on the bar box; skipped on GitHub, its changes are in 0.3.0) | Start on boot: `BootReceiver` opens the signage on `BOOT_COMPLETED` (permission `RECEIVE_BOOT_COMPLETED`; uses the "display over other apps" permission already granted at setup). Tested on the bar box: the app came up by itself about 2 minutes after a restart. Kiosk mode (the app as home screen) was tested and dropped: the Q20 refuses it. |
| 0.3.0 | 8 | 2026-12-20 | [v0.3.0](https://github.com/mbrulmans/ClubTv/releases/tag/v0.3.0) | "Au menu" screen (SPEC 4.7): meals sheets (`meals` rows in the central sheet; name, description, price, start/end date, highlight, Google Photos photo link). Layout: the day's menu as a list on the left, one meal at a time large with its photo on the right (`ui/Meals.kt`); photos downloaded once (`album/MealPhotos.kt`). Settings: "Au menu" checkbox, duration per meal shown large (default 6 s, 1 s steps); sections added by an update come checked on TVs that already had settings (`known_sections`). Check button reports each meal photo. Sample: `samples/meals-sample.csv`. Waiting screen: "Rien à afficher pour les écrans cochés" once everything was read and no checked section has content (was "Chargement du contenu…" forever; `Repo.loaded`). |
| 0.4.0 | 9 | 2026-12-24 | [v0.4.0](https://github.com/mbrulmans/ClubTv/releases/tag/v0.4.0) (also installed over adb on the box at 192.168.86.40 before publishing) | Real matches and results from hockey.be, outdoor and indoor (SPEC 4.5, Appendix A); sample matches removed. One request per season returns only the matches table (`download-program-data`), for the window today − N to today + N + 1; the season's `programType` is read once a day from its programme page. A match without a score is in the schedule, with a score in the results (results now include today). Reads planned by `MatchRefresh`: every 6 h, score checks from 1 h 30 after a match's start every 30 min for 4 h, nothing between 00:30 and 06:30, back-off on errors. Club logos from hockey.be downloaded once (`files/logos`). New setting "Club sur hockey.be" (default Namur). Subtitle shows the data's date when older than 16 h. Result icons reduced to four (🔥🔥🔥 big win, 💪 clean-sheet win, 😅 narrow win, 😢 narrow loss), other results without an icon. Matches and results on one white panel with a line between rows (no more stripes), a set number of rows a page sharing the height (setting "lignes par page", `Config.matchRows`, default 8, 5 to 10): logos 45 px, shrunk to the exact size (`TeamLogos`); the club's teams use the app's club logo (`ClubBadge`). Unit tests: `ProgramParserTest` (on real rows, `src/test/resources/program-sample.html`), `MatchRefreshTest`. |
| 0.4.1 | 10 | 2026-12-24 | Not yet | New setting "Sous-titre de « Prix du bar »" (`Config.pricesSubtitle`, default `DEFAULT_PRICES_SUBTITLE` "Hockey Namur · Club-house"; empty: no subtitle line). Club logo described as "Logo du club" instead of the club's name. README with screenshots (`docs/screenshots`). Not installed on a box (developer options turned off). |

To test 0.2.2, the bar box got a one-off build of the 0.2.2 code labelled 0.2.1 (versionCode 3) over adb, installed
with `-i com.clubtv.signage`; it is not published.

---

## 8. Setting up a new TV box

Over adb, from the developer's PC (see [`DEVICE.md`](../DEVICE.md) for turning on network debugging):

```powershell
adb connect <box IP>:5555
# -i: record the app as its own installer, required for silent self-updates (section 6)
adb install -r -i com.clubtv.signage club-tv-<version>.apk
# allow self-updates ("install unknown apps")
adb shell appops set com.clubtv.signage REQUEST_INSTALL_PACKAGES allow
# allow the app to come back on screen by itself after an update
adb shell appops set com.clubtv.signage SYSTEM_ALERT_WINDOW allow
adb shell am start -n com.clubtv.signage/.MainActivity
```

The app opens on its settings: enter the central sources sheet (and the TV name, sections, ...), then
**Enregistrer**. Without adb, the install permission can also be given from the settings screen (**Autoriser les
mises à jour**). Android TV usually has no screen for "display over other apps", so that one is granted with adb;
without it the app may stay in the background after an update until it is started again.

Check with `adb shell dumpsys package com.clubtv.signage | findstr installerPackageName`: it must say
`installerPackageName=com.clubtv.signage`. A box installed without `-i` (or running 0.2.0 or 0.2.1) is fixed by
running the `adb install -r -i …` line again with the current release; settings and content are kept.

When setup is done, turn network debugging off again.

---

## 9. Forking the project for another club

1. Fork the repository on GitHub (keep it public, or the TVs can't read its releases without a token).
2. Change what is specific to Hockey Namur:
   - `DEFAULT_UPDATE_REPO` in `Prefs.kt`: your `owner/repo`;
   - the club logo `app/src/main/res/drawable-nodpi/club_logo.png` (a large PNG with a transparent background; the
     app makes the small sizes itself, see `ClubBadge` in `ui/Frame.kt`), the launcher icon and banner;
   - in `Prefs.kt`: `DEFAULT_CLUB` (the club as hockey.be names it) and `DEFAULT_PRICES_SUBTITLE` (subtitle of the
     prices screen); each TV can also change both in its settings;
   - the club colours in `ui/Theme.kt`.
3. Create **your own** release key (section 4); never reuse another club's. For example:

   ```powershell
   keytool -genkeypair -keystore $env:USERPROFILE\.clubtv\clubtv-release.jks -storetype PKCS12 -alias clubtv -keyalg RSA -keysize 4096 -validity 18250
   ```

   then write `keystore.properties` next to it (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).
4. Build, publish releases in your fork (section 7) and set your fork in each TV's settings.
