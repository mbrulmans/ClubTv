# Target device notes

Findings from the setup session of 2026-12-17.

## Hardware and software

| | |
|---|---|
| Model | Qstartech Q20 (`apollo_p7` / `apollo-p7`), Google TV box |
| Chip | Allwinner H618 (`sun50iw9p1`) |
| Android | 12 (API 31), build `SP1A.211105.004`, `user` build, release keys |
| Security patch | 2022-02-05 |
| Display output | 1280×720 (screenshots) |
| Bootloader | locked, verified boot green, OEM unlock not allowed |
| Partitions | A/B, virtual A/B, dynamic partitions, Treble |

Full firmware reflashing would need the vendor's Allwinner `.img` and PhoenixSuit; only signed vendor firmware is accepted.

## Known limitations

- **No Google Cast device certificate.** The Cast receiver (`com.google.android.apps.mediashell`, installed from the
  Play Store, not a system app) starts with empty credentials and crashes. Consequence: Google TV Ambient Mode cannot
  authenticate, and its Google Photos setup fails with "Something went wrong" (`PhotosSetupPresenter: INTERNAL`).
- **Some Play Store apps are "not compatible"** with this device (seen with PicDock, `kr.devdad.picdock`).
- **The install confirmation dialog for app-initiated installs is broken** (2026-12-19): `com.android.packageinstaller`
  answers "There was a problem parsing the package" (`Parse error when parsing manifest`) for a valid, correctly
  signed APK. Club TV therefore updates itself silently only (see docs/developer-guide.md, section 6).
- `pm set-installer` is refused from adb ("Caller does not have same cert"); set the installer at install time with
  `adb install -i <package>` instead.
- Third-party apps cannot use Google Photos via the user's account without their own verified Google OAuth project
  (Photos Library API restricted since 2025-03-31; only the Picker API remains).

## Access (during setup only)

- adb over network: `192.168.86.36:5555` (to be turned off when setup is complete).
- Re-enable when needed: Settings → System → Developer options → network/wireless debugging.
- adb on the dev PC: `%LOCALAPPDATA%\Microsoft\WinGet\Packages\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools\adb.exe`
  (installed with `winget install Google.PlatformTools`; open a new terminal for it to be on PATH).

## Currently installed for testing

- **tv-album-screensaver** (`com.cleanyourtv.albumdream`), built from
  https://github.com/Azertim17/tv-album-screensaver at commit `4b6a6e1`, set as screensaver, synced to one shared album.
- Previous screensaver (Ambient Mode, `com.google.android.apps.tv.dreamx/...Backdrop`) saved on the device in
  `/data/local/tmp/cyt-album-before`.

## Build toolchain

Portable toolchain in `tools\` (excluded from version control, about 1.3 GB):

| Folder | Content |
|---|---|
| `tools\jdk-17` | Microsoft OpenJDK 17.0.21.1 |
| `tools\android-sdk` | cmdline-tools 24.0, platform android-34, build-tools 34.0.0 |
| `tools\gradle-home` | Gradle cache (Gradle 8.9, Android Gradle Plugin 8.5.2) |

Set up a PowerShell session with `. .\env.ps1` (sets JAVA_HOME, ANDROID_HOME, GRADLE_USER_HOME and PATH, including adb).
Note: cmdline-tools 24 takes SDK packages as paths, e.g. `sdkmanager --sdk_root=... platforms/android-34`.

## Home screen and start-up (tested 2026-12-19)

- Home apps found on the box: the Google TV launcher (`com.google.android.apps.tv.launcherx`, the default), the
  older `com.google.android.tvlauncher`, Qstartech's `com.qstar.atvlauncher`, setup recovery, and the settings
  fallback.
- **Another app cannot replace the home screen.** `cmd package set-home-activity` answers "Success", and
  `cmd role add-role-holder android.app.role.HOME` makes Android list the app as home holder, yet the Home key and
  the start-up still open the Google TV launcher. The role was given back to `launcherx` after the test.
- **Start on boot works.** A receiver for `BOOT_COMPLETED` can open an activity, thanks to the "display over other
  apps" app-op (`SYSTEM_ALERT_WINDOW`). The broadcast arrives late: Club TV came up about 2 minutes after the
  restart, with the Google TV home screen showing until then. The app must have been opened once since its install
  (Android does not send the broadcast to an app that was never started).
