# Club TV

Club TV is an Android TV app that turns the TVs of a sports club-house into information screens. It was made for
the TVs of the Hockey Namur club-house (bar and entrance hall) and shows, one screen after
the other:

- the bar prices and the meals of the day,
- the club's next matches and latest results,
- the club announcements,
- photos of club events,
- the sponsors.

Nobody needs to touch the TV to change what it shows. The content comes from Google Sheets, Google Photos shared
albums and hockey.be: edit a sheet or an album, and every TV picks up the change by itself within a few minutes. The
app also updates itself from the releases of this repository.

The screens are in French, the language of the club.

![The "Résultats" screen](docs/screenshots/results.png)

## Data sources

| Source | Used for | Maintained by |
|---|---|---|
| **Central sources sheet** (Google Sheet) | The list of links to every other sheet and album below. Each TV only needs this one link. | A few administrators |
| **Prices sheet** (Google Sheet) | The bar prices, by category, with optional "Nouveau" or "Promo" badges | The bar team |
| **Meals sheets** (Google Sheets) | The meals of the day, each with its price, dates of availability and an optional photo | The kitchen team |
| **Announcements sheets** (Google Sheets) | Events, news and promotions, shown on their own screen and in the line at the bottom of the screen; they disappear after their date | The committee, the youth section, the bar… (one sheet each, combined on screen) |
| **Event photo albums** (Google Photos shared albums) | Full-screen photos of club events, with the album's title | Anyone with access to the album |
| **Sponsors album** (Google Photos shared album) | Sponsor logos, on their own screen and in rotation in the top-right corner of every screen | The sponsorship team |
| **[hockey.be](https://www.hockey.be)** (Belgian hockey federation) | The club's matches, outdoor and indoor: upcoming matches, then results as soon as the score is entered. Read with care for the public site: a few times a day, and more often only while a score is expected. | Nothing to maintain: set the club name in the TV settings |

The sheets and albums are read through their public share links: the TV never signs in to Google. How to set up
each one, with the exact columns, is in the [user guide](docs/user-guide.md).

## Screens

Each TV chooses which screens it shows and for how long (settings opened by holding OK on the remote). A screen with
nothing to show is skipped.

### Prix du bar

The prices sheet, by category, in columns. Long lists are split into pages automatically.

![The "Prix du bar" screen](docs/screenshots/prices.png)

### Au menu

The meals available today: the whole menu as a list, and one meal at a time, large, with its photo.

![The "Au menu" screen](docs/screenshots/menu.png)

### Prochains matchs and Résultats

The club's matches from hockey.be, with the opponents' logos and the club's teams in the club colour. A match moves
from "Prochains matchs" to "Résultats" as soon as its score is entered. Results get an icon from the club's point of
view: 🔥🔥🔥 for a big win, 💪 for a clean sheet, 😅 for a narrow win, 😢 for a narrow loss.

![The "Résultats" screen](docs/screenshots/results.png)

### Annonces

Current and upcoming announcements, with their date. The bottom line of the other screens scrolls through them, or
through the latest results and next matches.

![The "Annonces" screen](docs/screenshots/announcements.png)

### Photos

Event photos in full screen, in random order. Portrait photos are shown whole, on a blurred background.

![The "Photos" screen](docs/screenshots/photos.jpg)

### Nos partenaires

All the sponsor logos, six per page.

![The "Nos partenaires" screen](docs/screenshots/sponsors.png)

### Settings

Set on each TV with the remote: the central sources sheet, the club on hockey.be, the screens shown and their
duration, and where updates come from.

![The settings screen](docs/screenshots/settings.png)

## Installing

The app is not on the Play Store. Download the APK of the [latest release](https://github.com/mbrulmans/ClubTv/releases/latest)
and install it once on each TV box with `adb`, as described in the
[user guide](docs/user-guide.md#1-installing-the-app-on-a-tv-box). After that, the app starts with the box and
installs new releases by itself every night.

It was developed and tested on Qstartech Q20 Google TV boxes (Android 12, 1280×720 output).

## Documentation

- [User guide](docs/user-guide.md): installing, the TV settings, the sheets and albums, troubleshooting.
- [Developer guide](docs/developer-guide.md): building, signing, publishing a release, setting up a new box, and
  [using the app for another club](docs/developer-guide.md#9-forking-the-project-for-another-club).
- [Specification](SPEC.md): the detailed behaviour of every screen.

## Built with

Kotlin and Jetpack Compose, for Android TV (Android 8.0 and later). No server, no account: the app reads public links
only.
