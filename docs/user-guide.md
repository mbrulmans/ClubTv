# Club TV: user guide

Club TV runs on the clubhouse TV boxes (bar and entrance hall). It shows, in turn:

- the bar prices
- the next matches and the latest results
- the club announcements
- photos of club events
- the sponsors

Everything it shows comes from **Google Sheets** and **Google Photos shared albums** that the club maintains. Nobody
needs to touch the TV to change what it shows: edit the sheet or the album, and the TV picks up the change by itself.

This guide covers:

1. [Installing the app on a TV box](#1-installing-the-app-on-a-tv-box)
2. [The TV settings](#2-the-tv-settings)
3. [The central sources sheet](#3-the-central-sources-sheet)
4. [The prices sheet](#4-the-prices-sheet)
5. [The announcements sheets](#5-the-announcements-sheets)
6. [The meals sheets](#6-the-meals-sheets)
7. [Photo albums and the sponsors album](#7-photo-albums-and-the-sponsors-album)
8. [What the TV shows, and for how long](#8-what-the-tv-shows-and-for-how-long)
9. [Troubleshooting](#9-troubleshooting)

> **Version note.** Since version 0.4.0, matches and results come from hockey.be (outdoor and indoor).

---

## Rules that apply to every sheet

These rules apply to the central sources sheet, the prices sheet and the announcements sheets alike.

- **Share it publicly, read-only.** In Google Sheets: **Share** → **General access** → **Anyone with the link** →
  **Viewer**. The TV doesn't sign in to Google, so a sheet that isn't shared this way can't be read.
- **Only the first tab is read.** You can add other tabs for your own use, but keep the data the TV shows in the
  first one.
- **The first row holds the column names**, exactly as written in this guide. Upper or lower case doesn't matter.
- **Column order doesn't matter**, and you can add your own columns (comments, cost price, ...). The TV ignores any
  column it doesn't know.
- **Empty rows are ignored.** A row with a missing required value is skipped; it never breaks the display.
- **Changes appear on the TVs within about 5 minutes.**
- **Editing rights** are managed in Google's sharing settings, as usual. Only people you add as **Editor** can change
  a sheet.

---

## 1. Installing the app on a TV box

The app isn't on the Google Play Store, so it is installed once by someone with a computer.

1. On the TV box, turn on developer options and network debugging: **Settings** → **System** → **About**, press
   **Android TV OS build** 7 times; then **Settings** → **System** → **Developer options** → turn on
   **USB debugging** / **Network debugging**.
2. On the computer, with the Android platform tools installed, connect to the box and install the app:

   ```
   adb connect <box IP address>:5555
   adb install -r -i com.clubtv.signage club-tv.apk
   ```

3. Allow the app to update itself, and to come back on screen after an update and when the box starts. With adb (see the
   [developer guide](developer-guide.md#8-setting-up-a-new-tv-box)):

   ```
   adb shell appops set com.clubtv.signage REQUEST_INSTALL_PACKAGES allow
   adb shell appops set com.clubtv.signage SYSTEM_ALERT_WINDOW allow
   ```

   The first one can also be given later from the app settings (**Autoriser les mises à jour**), or in **Settings** → **Apps** → **Security & restrictions** → **Unknown sources** →
   turn on **Club TV**.
4. Launch **Club TV** from the box's app list. On first launch it opens the settings and asks for the
   **central sources sheet** (section 3). The screens start once that sheet has been entered and can be read.
   From then on, the app opens by itself when the box starts, about 2 minutes after power-on (the Google TV home
   screen shows until then). It must have been opened once after being installed.
5. When setup is complete, turn network debugging off again.

---

## 2. The TV settings

**To open the settings:** while the club screens are showing, **hold OK** (the centre of the arrow pad) on the
remote for about one second.

- Move between fields with the arrow keys; press OK to type in a field.
- **Enregistrer** saves the settings and reloads the content straight away.
- **Back** or **Annuler** leaves without saving.

Anyone holding the remote can open the settings, so keep the remote out of reach (for example behind the bar).

| Setting | What it does |
|---|---|
| Nom de cette TV | A name for this TV, e.g. "TV Bar". Shown at the top of the settings. |
| Feuille centrale des sources | The link (or ID) of the central sources sheet (section 3). Required. |
| Sections affichées | One line per screen (Prix du bar, Au menu, Prochains matchs, Résultats, Annonces, Photos, Nos partenaires). **OK** checks or unchecks the screen; **← →** change its duration in steps of 5 s, 1 s for Au menu (see section 8). At least one screen must stay checked. An unchecked screen keeps its duration, greyed out. |
| Sous-titre de « Prix du bar » | The line under the title of the prices screen. Default "Hockey Namur · Club-house". Empty: no subtitle. |
| Club sur hockey.be | The club whose matches and results are shown, written as on hockey.be (e.g. "Namur"). Case and accents do not matter. Empty: no matches or results. Default "Namur". |
| Matchs et résultats : nombre de jours | How many days of matches (ahead) and results (back) to show. Default 6, from 1 to 30. |
| Matchs et résultats : lignes par page | How many matches per page on "Prochains matchs" and "Résultats". Default 8, from 5 to 10. Fewer rows are larger (bigger logos and more space), but a long list takes more pages. |
| Logos sponsors dans le coin | Shows the sponsor logos in the top-right corner, one every 8 seconds. |
| Dépôt GitHub des mises à jour | Where the app looks for new versions, e.g. `mbrulmans/ClubTv`. Leave empty to turn updates off. |

**Buttons:**

- **Vérifier les sources:** checks that every sheet and album can be read, and shows how many items each one holds.
  Use it after any change of link.
- **Réglages Android:** opens the box's own settings (network, display, ...).

**Two TVs, same or different content.** Give two TVs the same central sheet and they use the same data. Each TV
still chooses on its own what to show (sections, number of days, sponsor corner). A TV that needs different
sources needs its own central sheet.

### Remote control on the club screens

| Key | Action |
|---|---|
| Hold OK | Open the settings |
| Right / Left | Jump to the next / previous screen |
| Back | Leave the app |

### Updates

The app checks the GitHub repository set in the settings and installs newer versions on its own: 2 minutes after
the app starts, then every night at 4:00, without any confirmation on screen. The
installed version and the result of the last check are shown under "Dépôt GitHub des mises à jour" in the
settings. How to publish a new version: see the [developer guide](developer-guide.md#7-publishing-a-new-version).

---

## 3. The central sources sheet

This sheet tells the TV **where everything is**. It lists the links of the prices sheet, the announcements sheets
and the photo albums. Changing a link here changes it on every TV that uses this sheet.

Because it controls what the TVs display, give **Editor** rights on this sheet to a few people only.

**Columns:**

| Column | Required | Content |
|---|---|---|
| `type` | Yes | What the link is: `prices`, `announcements`, `photos`, `sponsors` or `meals` (the French `prix`, `annonces` and `repas` work too) |
| `link` | Yes | The share link of the sheet or album |
| `note` | No | Free text for the people maintaining the sheet; the TV ignores it |

**How many rows of each type:**

| Type | Rows | Points to |
|---|---|---|
| `prices` | One. If there are several, the first is used. | The prices sheet (section 4) |
| `announcements` | Any number; their announcements are combined | An announcements sheet (section 5) |
| `photos` | Any number; their photos are combined | A Google Photos shared album of club events (section 7) |
| `sponsors` | One. If there are several, the first is used. | The sponsors album (section 7) |
| `meals` (or `repas`, `menu`) | Any number; their meals are combined | A meals sheet (section 6) |

**Example:**

| type | link | note |
|---|---|---|
| prices | https://docs.google.com/spreadsheets/d/1pbIrf5edc4PB1PlQpZ6kOAw4Cfdddoweu9p1fiLAWdw/edit | Bar prices, kept by the bar team |
| announcements | https://docs.google.com/spreadsheets/d/1A67JQVvxsOFce4fgSUmmypvpSCzKonHee3mxjRSsCes/edit | Committee announcements |
| announcements | https://docs.google.com/spreadsheets/d/…/edit | Youth section announcements |
| photos | https://photos.app.goo.gl/cFLp8T9qYkMyrXzt5 | Club events |
| photos | https://photos.app.goo.gl/… | U12 tournament, March 2027 |
| sponsors | https://photos.app.goo.gl/vTu1capGC8hXM6Ki8 | Sponsor logos |

- To stop showing an album or sheet, delete its row.
- A row with an unknown type or a link that can't be read is skipped. **Vérifier les sources** in the TV settings
  lists every row with its status.

---

## 4. The prices sheet

Kept by the bar team. One row per item.

**Columns:**

| Column | Required | Content | Example |
|---|---|---|---|
| `category` | Yes | The group the item belongs to; shown as a heading | Bières pression |
| `item` | Yes | The item's name as shown on screen | Jupiler 25 cl |
| `price` | Yes | The price, written the Belgian way | 2,50 |
| `highlight` | No | A short word shown as a red badge next to the item | Nouveau |

**Example:**

| category | item | price | highlight |
|---|---|---|---|
| Bières pression | Jupiler 25 cl | 2,50 | |
| Bières pression | Bière du moment | 4,00 | Nouveau |
| Softs | Coca-Cola | 2,20 | |
| Snacks | Croque-monsieur | 5,00 | Promo |

- **Price:** type a number such as `2,50` or `2.5`. The TV shows `2,50 €`; don't type the € sign yourself. Anything
  that isn't a number is shown as written, e.g. `Prix libre`.
- **Order:** categories appear in the order of their first row in the sheet; items in the order of the rows. Keep
  the rows of one category together, and move rows to change the order on screen.
- **Highlight:** keep it to one short word (`Nouveau`, `Promo`). Leave it empty for most items, or the badges lose
  their effect.
- **Long lists:** the TV places the categories in columns and splits them into pages automatically (10 seconds per
  page). A category that doesn't fit at the bottom of a page continues on the next one, headed "(suite)".
- A ready-made sample with 58 items is in [`samples/prices-sample.csv`](../samples/prices-sample.csv). Import it with
  **File** → **Import** → **Upload** in Google Sheets.

---

## 5. The announcements sheets

Announcements are events, news or promotions, shown on the Announcements screen and in the scrolling line at the
bottom of the other screens.

Several people can each keep **their own announcements sheet** (committee, youth section, bar, ...). Add one
`announcements` row per sheet in the central sources sheet; the TV combines them and sorts them by date. All
announcements sheets use the same columns.

**Columns:**

| Column | Required | Content | Example |
|---|---|---|---|
| `title` | Yes | The announcement's title | Bal annuel |
| `start date` | Yes | The date, or the first day of a period, as `dd/mm/yyyy` | 14/04/2027 |
| `end date` | No | The last day of a period, as `dd/mm/yyyy`. Leave empty for a single date. | 18/04/2027 |
| `description` | No | One short line under the title | Salle polyvalente, 20 h |

**Example:**

| title | start date | end date | description |
|---|---|---|---|
| Bal annuel | 14/04/2027 | | Salle polyvalente, 20 h |
| Stage de Pâques | 06/04/2027 | 10/04/2027 | U8 à U14, inscriptions au bar |
| Happy hour | 01/01/2027 | 31/03/2027 | Tous les vendredis de 18 à 19 h |

- **Past announcements disappear by themselves** the day after their date (or after the end of their period). You
  don't need to delete them, though cleaning up now and then keeps the sheet readable.
- **For a message with no event date** (a promotion, a reminder), use a period: the date it starts showing as
  `start date` and the date it should stop as `end date`.
- **Dates must read as day/month/year.** If your sheet turns `14/04/2027` into something else, set the sheet's
  locale to Belgium or France: **File** → **Settings** → **Locale**.
- **Keep it short:** the title and the description each show on one line; longer text is cut with "…".
- The Announcements screen shows 4 announcements at a time; more than 4 are shown on several pages.

---

## 6. The meals sheets

The meals served at the club-house (full meals, not the snacks of the prices sheet) are shown on the **Au menu**
screen: the whole menu of the day as a list on the left, and one meal at a time, large, with its photo, on the right.

Add one `meals` row per meals sheet in the central sources sheet. Several sheets are combined, like the
announcements.

**Columns:**

| Column | Required | Content | Example |
|---|---|---|---|
| `name` | Yes | The meal's name | Lasagne maison |
| `description` | No | One or two short lines, shown with the photo | Salade verte et pain |
| `price` | Yes | As in the prices sheet: `15,50` is shown as `15,50 €`; text is shown as written | 15,50 |
| `start date` | Yes | First day the meal is available, as `dd/mm/yyyy` | 19/12/2026 |
| `end date` | No | Last day it is available, as `dd/mm/yyyy`. Leave empty for a single day. | 21/12/2026 |
| `highlight` | No | As in the prices sheet: "Nouveau", "Promo"… shown as a badge | Nouveau |
| `photo` | No | Google Photos share link of the meal's photo (see below) | https://photos.app.goo.gl/… |

**Example:**

| name | description | price | start date | end date | highlight | photo |
|---|---|---|---|---|---|---|
| Lasagne maison | Salade verte et pain | 15,50 | 19/12/2026 | 21/12/2026 | Nouveau | https://photos.app.goo.gl/… |
| Vol-au-vent | Frites ou riz | 16,50 | 15/12/2026 | 31/12/2026 | Promo | |
| Boulettes sauce tomate | Avec frites | 14,00 | 20/12/2026 | | | https://photos.app.goo.gl/… |

A ready-made example is in the repository: `samples/meals-sample.csv` (**File** → **Import** in Google Sheets).

- **Availability:** a meal is shown from its start date to its end date, both included, and hidden outside that
  period. Past meals disappear by themselves; meals to come are not shown yet.
- **The photo:** in Google Photos, open the photo and choose **Share** → **Create link**, then paste the link in the
  `photo` cell. A link to a shared album also works (its first photo is used), and so does a link to one photo
  inside a shared album. A private link (`photos.google.com/album/…`) does not work: use the share link.
- **Without a photo**, or with a link that cannot be read, the meal is still in the menu list; it is only left out of
  the large part on the right. **Vérifier les sources** in the settings says, for each meal, whether its photo can
  be read.
- The TV downloads each photo once and keeps it. To change a meal's photo, put a new link in the cell.
- **Keep names short:** a name that does not fit on one line is cut with "…".
- **Duration** (settings): seconds per meal shown large, 6 s by default. Each meal with a photo is shown large once
  per pass, so 10 meals with photos take about a minute.

---

## 7. Photo albums and the sponsors album

Both are **Google Photos shared albums**, used through their share link.

**To get an album's share link:** in Google Photos, open the album → **Share** → **Create link** (or **Copy
link**). Put it in the central sources sheet. Two forms work:

- the short share link, `https://photos.app.goo.gl/…`;
- the long share link it opens, `https://photos.google.com/share/…?key=…` (the `key=` part is required).

**Don't use** a `https://photos.google.com/album/…` address copied from your browser while you're signed in: it's
your private view of the album and the TV can't open it. **Vérifier les sources** flags it as "lien privé".

### Event photos (`photos`)

- Add or remove photos in the album as usual. The TV checks albums every 30 minutes.
- Photos are shown in a random order, each once before any repeats, 8 seconds each.
- The album's **title** is shown on screen with the photos, so give it a meaningful name (e.g. "Tournoi U12 · mars
  2027").
- Up to 200 photos per album are kept on the TV.
- Landscape photos fill the screen best. Portrait photos are shown whole, with a blurred copy filling the sides.
- **Videos are not shown.**
- Remember that everyone in the clubhouse sees these photos: check that the people pictured are fine with it.

### Sponsors (`sponsors`)

- **One image per sponsor.** The TV shows them in the top-right corner of the screens (one every 8 seconds) and on
  the "Nos partenaires" screen (6 per page).
- **Use logos on a white or transparent background.** The TV trims white margins around a logo automatically.
- Image size and quality requirements will be set during development; a good-quality logo, at least 400 pixels wide,
  works well.
- To add or remove a sponsor, add or remove its image in the album.

---

## 8. What the TV shows, and for how long

The TV goes through the screens checked in its settings, in the order below, one after the other, then starts again.
Each screen's duration is set in the settings: for most screens it is the time **per page**, and a screen shows
all its pages once in each pass, so a long list stays longer. For photos it is the **total** time of the screen.

| Screen | Content | Duration setting | Default | Range |
|---|---|---|---|---|
| Prix du bar | The prices sheet, by category, in columns | per page | 10 s | 5–120 s |
| Au menu | The meals available today, one shown large with its photo (section 6) | per meal shown large | 6 s | 3–60 s |
| Prochains matchs | The club's matches not played yet, from today (today's matches stay until their score is in) | per page of matches | 10 s | 5–120 s |
| Résultats | The club's matches with a score, today included | per page of results | 10 s | 5–120 s |
| Annonces | Current and upcoming announcements (4 per page) | per page | 15 s | 5–120 s |
| Photos | Event photos, in full screen, one every 8 s | total | 60 s | 10–600 s |
| Nos partenaires | All the sponsor logos (6 per page) | per page | 5 s | 5–120 s |

- A screen with nothing to show (no announcements, no photos, ...) is skipped. If none of the checked screens has
  anything to show, the TV says "Rien à afficher pour les écrans cochés" (section 9).
- Photos: each photo is shown once per pass. An album with fewer photos than fit in the total time makes the screen
  shorter (e.g. 3 photos = 24 s).
- **Top-left:** the club logo. **Top-right:** the sponsor logo rotation (when turned on).
- **Bottom line:** a scrolling line with the announcements, or the latest results or next matches.
- If the internet connection drops, the TV keeps showing the last content it received.
- **Matches and results** come from hockey.be, outdoor and indoor together. A match moves from "Prochains matchs" to
  "Résultats" as soon as its score is entered on hockey.be; the TV checks for scores from about 1 h 30 after the start,
  every half hour, for 4 hours. A match never scored (cancelled, score not entered) disappears the next day. When
  hockey.be cannot be read for a long time, the subtitle says how old the matches are ("données du 20 déc. 14:05").

### Result icons

Each result shows an icon at the end of the row instead of "won / lost / drawn". The icon depends on the score,
always from the club's side, whether the club played at home or away. The rules are checked from the top of the
list down, and the first one that applies decides the icon:

| Result | Rule | Icon | Example |
|---|---|---|---|
| Big win | won by 5 goals or more | 🔥🔥🔥 | 7-1 |
| Clean-sheet win | won without conceding a goal | 💪 | 3-0 |
| Narrow win | won by 1 goal | 😅 | 2-1 |
| Narrow loss | lost by 1 goal | 😢 | 1-2 |
| Any other result | win by 2 to 4 with a goal conceded, draw, loss by 2 or more | no icon | 4-2, 2-2, 0-4 |

Because the list is checked from the top, a win by 5 or more always shows 🔥🔥🔥, even if the club conceded no goal
(6-0 shows 🔥🔥🔥, not 💪). A clean-sheet win by 1 to 4 goals shows 💪 (1-0 and 4-0 both show 💪).

---

## 9. Troubleshooting

| Problem | What to check |
|---|---|
| A change in a sheet doesn't appear | Wait 5 minutes. Check you edited the **first tab**. |
| "illisible (partagée publiquement ?)" in **Vérifier les sources** | The sheet isn't shared as "Anyone with the link · Viewer". |
| An item or announcement is missing | A required column is empty in that row, or a column name in the first row is misspelled. |
| An announcement doesn't show | Its date is past, or the date isn't written as `dd/mm/yyyy` (check the sheet's locale). |
| New photos don't appear | Albums are checked every 30 minutes. Check the photo is in the album linked in the central sheet. |
| The TV shows the Google TV home screen | Just after power-on: wait about 2 minutes, the app opens by itself. Otherwise the app was closed (Back or Home key): start **Club TV** from the app list, or restart the box. If it never opens by itself, check the second permission of section 1, step 3. |
| The settings don't open | Hold OK for a full second while the club screens are showing, not the Google TV home screen. |
| A black border all around the picture | A setting of the TV, not of the app: with the **TV's** remote, set the picture format to **16:9**, **Wide**, **Full** or **Auto** instead of "Original", "1:1" or "Just scan" (the box sends a 1280×720 picture, which such TVs show at its real size). |
| "Chargement du contenu…" stays on screen | The TV is still reading the sheets and albums, which takes up to a minute after start-up, longer with many new photos. If it lasts, check the internet connection. |
| "Rien à afficher pour les écrans cochés" | Everything was read, but none of the screens checked in the settings has anything to show: e.g. only **Au menu** is checked and no meal is available today, or only **Photos** and the album link doesn't work. Hold OK and check more screens, or fill the sheet behind the checked screen. |
| A meal is missing from **Au menu** | Today is outside its start and end dates, or its name, price or start date is empty or unreadable. |
| A meal is never shown large | It has no photo, or its photo link can't be read: **Vérifier les sources** says why for each meal (section 6). |
