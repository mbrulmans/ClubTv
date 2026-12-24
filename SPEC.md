# Club TV app: specification

| | |
|---|---|
| Status | Draft v0.2, to be completed and approved before any development |
| Last update | 2026-12-17 |
| Owner | Club (project lead: to be named) |

Each requirement is marked **Decided** (agreed) or **Proposed** (suggestion, to be confirmed). Open points are listed in
section 13 with an ID (Q1, Q2…) and referenced where they apply.

---

## 1. Purpose

A TV in the field hockey clubhouse shows, without anyone operating it:

- the bar's food and drink prices,
- match schedules and results,
- photos of club events,

in the club's colours and with its logo.

## 2. Users and roles

| Role | Who | What they do | Where |
|---|---|---|---|
| Viewer | Members, parents, visitors | Look at the screen | Clubhouse |
| Bar staff | Bar volunteers | Update prices in the Google Sheet | Phone or computer, never on the TV |
| Photo staff | Club staff / communication | Add event photos and sponsor visuals to the shared albums; responsible for adding only appropriate photos | Phone or computer |
| (automatic) | Match data API | Supplies schedules and results; no manual entry | — |
| Administrator | One or two people | Set up the TV, change app settings, install updates | At the TV with the remote |

## 3. Environment

| | |
|---|---|
| Devices | **Two** Qstartech Q20 boxes (Android 12, see DEVICE.md), each with its own settings (**Decided**) |
| Screen | TV connected by HDMI, **landscape** (**Decided**); the box outputs 1280×720 |
| Network | Clubhouse Wi-Fi, on a **separate network not given to visitors** (**Decided**) |
| Remote | The box's remote (D-pad, OK, Back, Home; Menu button to be checked) |
| Debugging | Network debugging (adb) turned off once setup is complete (**Decided**) |

Constraints found during setup (see DEVICE.md): no Google sign-in can be used by the app to read photos, Google TV's
Ambient Mode does not work on this box, and some Play Store apps are not compatible.

## 4. Content sources

### 4.1 Principles (Decided)

- No Google account sign-in on the TV.
- Content is read by the TV through public, read-only links or APIs; nothing is edited on the TV itself.

| Content | Source | Status |
|---|---|---|
| Bar prices | Google Sheet (4.2) | **Decided** |
| Event photos | Google Photos shared albums (4.3) | **Decided** |
| Sponsors | A dedicated Google Photos shared album of sponsor visuals (4.4) | **Decided** |
| Match schedules and results | Fetched from hockey.be (4.5, Appendix A) | **Decided** |
| Announcements | Separate public Google Sheet, maintained by other people (4.6) | **Decided** |

### 4.2 Google Sheet: bar prices (Decided)

One spreadsheet, published read-only, maintained by the bar staff. Proposed structure:

| Tab | Columns | Status |
|---|---|---|
| Prices | category, item, price, highlight | **Decided** |

Not wanted for now: an availability (sold out) column, a size/volume column, an English item name. (**Decided**)

Rules:

- Items are **organized by category**: each category is shown as a heading with its items and prices under it.
  The category of a row is the value of its *category* column. (**Decided**)
- Categories and items are shown in the order of the sheet. (**Proposed**)
- Layout (**Decided**): categories side by side in **columns**. When everything does not fit on one screen, the app
  splits the list into **pages** automatically. A category is never cut between two pages unless it is too long
  for a page on its own; then it continues on the next page with its heading repeated ("Bières (suite)").
- The list has **more than 50 items** (**Decided**), so pages are expected: text size stays readable from the bar
  (minimum size to be fixed in the design) rather than shrinking to fit everything.
- Page timing (**Decided**): the Prices duration applies **per page**, **default 10 s**, so the section shows every
  page once per pass (e.g. 3 pages = 30 s). A page indicator ("1 / 3") shows which page is on screen (**Proposed**).
- **Highlight** column (**Decided**): when filled (e.g. "Nouveau", "Promo"), the item is shown with a badge in the
  club colour.
- Price (**Proposed**): a number in the sheet, written the Belgian way (`2,50`); the TV shows it as `2,50 €`. A
  price that cannot be read as a number is shown as written (e.g. "Prix libre").
- Columns are found by header name, as for the announcements sheet (4.6). (**Proposed**)
- The subtitle under the screen title ("Hockey Namur · Club-house") is a setting per TV, "Sous-titre de « Prix du bar »"; empty
  shows no subtitle. (**Decided**, 2026-12-24)

Sample (2026-12-18): `samples/prices-sample.csv`, 58 items in 7 categories (draught beers, bottled beers, softs,
wines, hot drinks, snacks, food), with two "Nouveau" and one "Promo" highlight, to import into a Google Sheet for
testing the layout and paging.

The club's prices sheet exists (**Decided**): "Bar_prices", ID `1pbIrf5edc4PB1PlQpZ6kOAw4Cfdddoweu9p1fiLAWdw`,
shared "anyone with the link, viewer", one tab, filled with the sample above. Verified on 2026-12-18: readable without
sign-in, 58 items in 7 categories, accents correct, every price exported as `d,dd`.
- The TV re-reads the sheet every 5 minutes. (**Proposed**)
- A row with a missing or invalid value is skipped, never crashes the display. (**Proposed**)

How the TV finds the sheet: an ID entered in the app settings on the TV (section 7), like the albums. (**Decided**)

### 4.3 Google Photos shared albums: event photos (Decided)

- Event photos come from Google Photos albums shared by link. Staff are responsible for adding only appropriate
  photos; the albums are public anyway. (**Decided**)
- An album is identified by its **album ID**: the last segment of its share link. Example: for
  `https://photos.app.goo.gl/cFLp8T9qYkMyrXzt5` the ID is `cFLp8T9qYkMyrXzt5`. (**Decided**)
- The album ID is entered in the app's settings (section 7). (**Decided**)
- **Several albums** can be configured; the photos section mixes the photos of all of them. Volunteers can add an
  album for a new event without removing the older ones. (**Decided**)
- Photos of all albums are **shuffled** together. (**Decided**) Proposed: each photo is shown once before any repeats
  (a new random order each pass).
- Proposed: each album can be removed individually from the list.
- The TV reads the album's public page (no official Google API exists for this), downloads the photos and keeps them
  locally, so they still show if the internet is down. Proven on this box with tv-album-screensaver. (**Decided**)
- Proposed: up to 200 photos per album, newest first; checked for changes every 30 minutes; photos removed from the
  album are removed from the TV after the new ones are downloaded; videos are skipped. (Q10)

Known risk: Google may change its album page at any time, which would stop new photos from being found until the app is
updated. Photos already downloaded keep showing.

### 4.4 Sponsors album (Decided)

- Sponsor visuals (logos, banners) come from **one dedicated Google Photos shared album**, separate from the event
  albums, read the same way (4.3). (**Decided**)
- Its album ID is entered in its own field in the settings, so sponsor visuals never mix with event photos. (**Decided**)
- **Option C is chosen** (**Decided**): the app supports both a corner rotation and a full-screen Sponsors section,
  **each switchable on or off per TV** in the settings, so the club can use either or both without a new version.
  - Corner rotation: on/off setting, in one of the permanent corner areas (5.2); in the **top-right** corner (5.2),
    each logo shown for **8 s** (**Decided**).
  - Full-screen section: a normal section of the rotation (included or not, duration, order), see 5.1.

Options considered:

| Option | Description | For | Against |
|---|---|---|---|
| A. Corner rotation | Sponsor logos shown in one of the permanent corner areas (5.2), changing continuously (e.g. every 8 s), over every section | Maximum visibility time; does not take time from other sections | Small display size: logos must be simple and legible; needs logo files, not banners |
| B. Sponsors section | A full-screen section in the rotation | Large, impactful display, banners possible | Takes time from other sections; each sponsor seen less often |
| C. Both | Corner rotation permanently, plus an occasional full-screen section | Combines visibility and impact | More visuals to prepare |

- Whatever the option: visuals shown whole (never cropped), on a neutral tile so logos of any colour stay legible,
  each sponsor shown equally often.

**Principle** (**Decided**): the sponsor visuals are whatever images are in the shared sponsors album. Changing a
sponsor means changing the album, never the app.

**Image requirements** (**Open**, to be set during development): recommended size, format, background and margins of
the final sponsor images will be determined while building and testing the corner tile and the full-screen section,
then written here so whoever prepares the images can follow them. The final images will meet these values.

Current images are **placeholders** (2026-12-18): the 22 logos of hockeynamur.be/sponsoring (5 main partners,
17 partners), downloaded to `branding/sponsors/` (PNG, plus the website's original WebP in `webp/`). Square, white
background with wide margins, no transparency; most 1000×1000, two small (219×230, 325×325). Useful for testing.

- Main partners vs partners: no difference in display for now (equal frequency, as above).

The club's sponsors album exists (**Decided**): "Sponsors_logos", album ID `vTu1capGC8hXM6Ki8`
(https://photos.app.goo.gl/vTu1capGC8hXM6Ki8), shared by public link. Verified on 2026-12-18: readable without
sign-in, 22 images found (the placeholder logos above). Final images will replace them in the same album.

### 4.5 Match schedules and results (Decided)

**Source** (**Decided**): the Belgian hockey federation's public competition data, as shown on
https://www.hockey.be/fr/competition-overview/program-outdoor/, read with the same web (GET) requests that page uses.
No manual entry, no club-specific key. The competition administration behind it runs on Sportlink.

- The requests are documented in Appendix A (**Decided**, 2026-12-24, in v0.4.0). Outdoor and indoor are both read and
  shown together.
- The service can be down (a Sportlink outage was announced in December 2026). The app must cope with it being
  unavailable for hours or days: keep the last data received, show its date, never show an empty or broken section.
  (**Decided**)

**Club selection**: in the settings, the administrator **types the club's name as hockey.be writes it** (default
"Namur"; case and accents ignored), stored per TV (**Decided** for v0.4.0, 2026-12-24). hockey.be offers no list of
clubs to choose from; selecting from a list (as first decided) stays possible later.

**Results section** shows, for each match (**Decided**):

| Field | Note |
|---|---|
| Date and time | |
| Division | e.g. the league/category the match belongs to |
| Home team name and club logo | |
| Away team name and club logo | |
| Score | |

**Result icon** (**Decided**, 2026-12-19): next to the score, an icon that depends on the score from the club's
side, instead of the plain "Victoire / Défaite / Nul" label. Rules are checked in order and the first match wins:

| Situation | Rule | Icon |
|---|---|---|
| Big win | won by 5 goals or more | 🔥🔥🔥 (three flames) |
| Clean-sheet win | won without conceding a goal | 💪 |
| Narrow win | won by 1 | 😅 |
| Narrow loss | lost by 1 | 😢 |
| Any other result | win by 2 to 4 with a goal conceded, draw, loss by 2 or more | no icon |

- A 6-0 win shows 🔥🔥🔥: a big win takes priority over a clean sheet. (**Decided**)
- The club's own teams are written in the club colour, bold; opponents in the normal text colour, in the results and
  the schedule. (**Decided**, 2026-12-24)
- Win by 2 to 4 (🏆), draw (🤝) and loss by 2 or more (💪) no longer show an icon; 💪 now marks a clean-sheet win
  (was 🧱) and 😢 a narrow loss (was 😬). (**Decided**, 2026-12-24)
- The icon is shown on its own at the end of the row, with no text and no coloured chip behind it. The win/draw/loss chip
  colours are dropped. (**Decided**, 2026-12-19, after the test on the TV)
- The thresholds (5 goals for a big win) are easy to change. (**Proposed**)
- The icons, the three flames included, render correctly on the Q20 at their real size. (**Decided**, tested
  2026-12-19; 😢 tested 2026-12-24)
- Rows (results and schedule) sit on **one white panel** with rounded corners, separated by a 2 px line in a tinted grey
  (`Club.Dot`) clear enough for TVs with less contrast (**Decided**, 2026-12-24, replacing the white / tint stripes of
  v0.2.4). On white, club logos with a white background blend in, and the space of the gaps goes to larger rows and
  logos. The announcement cards keep alternating white and tint.
- Logos: the club's own teams show the app's club logo (the large, sharp one of the header); other teams their
  hockey.be logo, shrunk by the app to the exact screen size; a team without a logo, its initials. (**Decided**,
  2026-12-24)

**Matches (schedule) section** shows, for each match (**Decided**):

| Field | Note |
|---|---|
| Date and time | |
| Division | |
| Home team name and club logo | |
| Away team name and club logo | |
| Field (pitch) name | |

All of these fields, including club logos, are available from the federation's requests (**Decided**, per project
lead; to be confirmed in Appendix A).

**Time window** (**Decided**): set in the settings as a number of days, **default 6**. Teams play weekly, so 6 days
avoids showing the same team twice (e.g. today's match and last week's).

- Results: matches of the selected club played in the **last N days**, **newest first**, by date and time: the
  latest match is at the top, also within a day (**Decided**, 2026-12-19).
- Schedule: matches of the selected club in the **next N days**, **soonest first** by date and time; matches at the same time in any order (**Decided**, 2026-12-19); using the **same N** as results.
  (**Decided**)
- All teams of the club are included. (**Decided**)

**Long lists** (**Decided** in principle): with many teams, a list can be longer than the screen. It moves on
**page by page, in whole rows** (changed 2026-12-19: the continuous scroll of v0.1 left rows half hidden under the
header).

Paging rules:

- Each page holds a **set number of rows**, a setting per TV: "lignes par page", **default 8**, from 5 to 10. The rows
  share the panel's height (8 rows: about 64 px each on the 1280×720 boxes, logos 45 px; 6 rows: about 86 px, logos
  60 px); a row is never cut at the top or bottom. (**Decided**, 2026-12-24; was "as many rows as fit")
- The section stays on screen until every page has been shown once, even if that is longer than its configured
  duration: **the duration is a minimum**, so every match is seen in each pass. (**Decided**)
- 10 s per page, with the page indicator ("1 / 2") as for the prices; a list that fits on one page stays 15 s.
  (**Proposed**, to tune on the real TVs)
- The list header (section title, column labels) stays fixed. (**Proposed**)
- **The date is shown in the same column as the time** (short day and date above the time, e.g. "Sam. 19 déc." /
  "10:00"), in both the schedule and the results; no separate day headings. (**Decided**, 2026-12-19)

**Schedule or results** (**Decided**, 2026-12-24): a match **without a score** is in the schedule, from today (today's
matches stay until their score is in); a match **with a score** is in the results, **today included** (the last N days
are today and the N − 1 days before). A past match never scored (cancelled, score not entered) is in neither.

**Refresh** (**Decided**, 2026-12-24; hockey.be is a public site and its answers are not cached, so the TV asks only
when something can have changed), per season:

- Routine read every **6 hours** (a changed time, a new or cancelled match).
- Score checks: from **1 h 30** after a match's start, every **30 minutes** until its score is in, for at most **4 hours**
  after the start, and not after midnight. Matches ending close together share the same reads.
- Never two reads less than 30 minutes apart; no reads between **00:30 and 06:30**.
- Errors: retry after 15 min, 30 min, 1 h, then every 2 h. The last answer stays on the TV, also across restarts; when
  it is more than 16 hours old, the subtitle of the matches and results says so ("données du 20 déc. 14:05").
- The season's `programType` is read from its page once a day (it changes each season).
- Club logos (from hockey.be) are downloaded once and kept on the TV.

A quiet day costs 4 reads per season; a busy Saturday about one read per half hour, only for the season being played.

### 4.6 Announcements (Open)

Content of an announcement (**Decided**):

| Field | Required | Notes |
|---|---|---|
| Title | Yes | e.g. "Souper du club" |
| Date | Yes | Either a single date ("Sat 20 Jan") or a period ("10–18 Jan") |
| Description | No | Short text under the title |

Display (**Decided**): announcements are **stacked**: several on one screen, one under the other, in date order.
Proposed details:

- **Past events are not displayed** (**Decided**): an announcement disappears automatically after its date (or the
  end of its period).
- If they do not all fit on one screen, pages as for the prices (4.2). (**Proposed**)

Source (**Decided**): **one or more separate Google Sheets**, distinct from the prices sheet because they are
maintained by other people, published read-only like the prices sheet. Several sheets let several people push
announcements, each in their own sheet (**Decided**, 2026-12-19). All sheets use the same columns; their
announcements are merged and sorted by date. Their IDs are entered in the settings (section 7). Same mechanism as
the prices: no account or token, re-read every 5 minutes. A sheet that cannot be read keeps its last known content.

The club's sheet exists (**Decided**): "Anouncements", ID `1A67JQVvxsOFce4fgSUmmypvpSCzKonHee3mxjRSsCes`, shared
"anyone with the link, viewer", one tab, verified readable without sign-in on 2026-12-18. Its layout:

| Column (header row, as written) | Content | Example |
|---|---|---|
| title | Required | Bal annuel |
| start date | Required, `dd/mm/yyyy` | 14/04/2027 |
| end date | Optional, `dd/mm/yyyy`; empty = single date | |
| description | Optional | sample description |

- The app reads the **first tab** and finds the columns **by their header name** (not their position), so the
  maintainers can reorder columns or add their own without breaking the TV. (**Proposed**)
- A row with an empty title or an unreadable start date is skipped. (**Proposed**)

- Alternatives considered and set aside for now: Facebook page, Instagram account (Meta API needs a developer app
  and a token).
- Point of attention: Facebook and Instagram only give access to posts through Meta's developer APIs, which need a
  Meta developer app and an access token linked to the club's page/account, and may need Meta's review. This must be
  checked before choosing them.

### 4.7 Meals (Decided, 2026-12-20; built in v0.3.0)

The club also serves full meals, not only the snacks of the prices sheet. They get their own screen, **"Au menu"**,
with a photo of each meal.

**Source** (**Decided**): a separate Google Sheet, shared "anyone with the link, viewer", listed in the central
sources sheet (7.1) with the type `meals` (also accepted: `repas`, `menu`). As for the announcements, several sheets
are allowed; their meals are merged.

| Column | Content | Example |
|---|---|---|
| name | Required | Lasagne maison |
| description | Optional | Salade et pain |
| price | Required, written as for the prices sheet (`15,50`; shown as `15,50 €`; text shown as written) | 15,50 |
| start date | Required, `dd/mm/yyyy`: first day the meal is available | 19/12/2026 |
| end date | Optional, `dd/mm/yyyy`: last day; empty = that single day | 21/12/2026 |
| highlight | Optional, as for the prices sheet: "Nouveau", "Promo"… shown as a badge in the club colour | Nouveau |
| photo | Optional: share link of a Google Photos photo or album (first picture used) | https://photos.app.goo.gl/… |

Rules (**Proposed**):

- **Availability:** a meal is shown from its start date to its end date included, and hidden outside that period,
  so the staff decide when it appears and disappears. Meals to come are not shown.
- Columns are found by header name; a row with no name, no price or an unreadable start date is skipped (as for
  the other sheets).
- **Photo:** downloaded once, sized for the screen and kept on the TV, like the album photos; checked again when the
  link changes. A meal without a photo, or with a link that cannot be read, is still listed in the menu; it is only
  left out of the large featured part, so the screen never shows an empty space. The settings' check button reports,
  per row, whether the photo could be read.
- **Screen** (**Decided**, 2026-12-20, layout B; the club has about 10 meals, too many for photo cards): two parts.
  - Left, **the menu**: every meal available today as a row (name, badge, price), in the order of the sheet, so
    the whole menu is readable at once. More meals than fit: pages, following the meal shown on the right.
  - Right, **one meal at a time, large**: its photo, name, badge, description and price. It changes every few
    seconds, and its row is highlighted in the menu. Meals without a photo are not featured, only listed.
- **Rotation:** "Au menu" is one more section with its checkbox (5.1). Its duration is **seconds per featured meal**,
  default 6 s, 3–60 s: each meal with a photo is featured once per pass (10 meals = 60 s). No meal with a photo:
  the menu stays one duration per page. No meal available today = section skipped.
- The sheet is re-read with the others (every 5 minutes).

To decide (**Open**):

- Serving hours within the day (e.g. lunch only, "12:00–14:00"), so the TV stops showing a meal once the kitchen is
  closed? Not asked for now: the availability is by day.
- Sheet sample and the club's sheet, to be created as for the prices.

## 5. Screen layout

### 5.1 Sections in rotation (Decided)

The screen shows **sections** one after the other, each full screen. On each TV, the administrator chooses in the
settings **which sections are included** in the rotation and **how long each one is displayed**. The two TVs can
therefore show different content. The two TVs are placed at the **bar** and in the **entrance hall**. (**Decided**)

Proposed default selection (changeable in the settings):

| TV | Default sections |
|---|---|
| Bar | Prices (long), Photos, Sponsors |
| Entrance hall | Matches, Results, Photos, Announcements, Sponsors |

```
+----------------------------------------------------------------------------+
|                                                                            |
|      current section, full screen                                          |
|      e.g. PRICES (20 s) -> PHOTOS (60 s) -> MATCHES (15 s) -> RESULTS (15 s)|
|                                                                            |
+----------------------------------------------------------------------------+
```

Sections available (content from section 4):

| Section | Content | Status |
|---|---|---|
| Prices | Google Sheet, grouped by category, in columns, paged when too long (4.2) | **Decided** |
| Photos | Event albums, shuffled | **Decided** |
| Matches | Upcoming matches, from the API | **Decided** |
| Results | Latest results, from the API | **Decided** |
| Sponsors | Sponsors album | **Decided** |
| Announcements | Announcements sheet, upcoming only, stacked (4.6) | **Decided** |
| Au menu (meals) | Meals sheet, available today: menu list and one meal large with its photo (4.7) | **Decided**; built in v0.3.0 |

Proposed rules:

- A section with no content is skipped (e.g. no match this week), so the screen never shows an empty section.
- If only one section is selected, it stays on screen permanently (e.g. a prices-only TV).
- Photos section: one photo every 8 seconds within the section's duration, continuing where it stopped on the next
  pass. (**Decided**)

Default durations, changeable per TV (**Decided**; replaced on 2026-12-19 by "Duration per section" below):

| Section | Default duration |
|---|---|
| Prices | 10 s per page (see 4.2) |
| Photos | 60 s (one photo every 8 s) |
| Matches | 15 s |
| Results | 15 s |
| Announcements | 15 s |
| Sponsors | 15 s |

Content refresh (**Decided**): sheet re-read every 5 minutes, albums checked every 30 minutes.
- The **order of the sections** is chosen per TV in the settings. (**Decided**)

**Choosing the sections** (**Decided**, 2026-12-19): the settings show **one checkbox per section**, replacing the
three presets (Tout / Bar / Hall) of v0.2:

- Prix du bar (prices)
- Prochains matchs (schedule)
- Résultats (results)
- Annonces (announcements)
- Photos
- Nos partenaires (sponsors, full-screen section)

Rules:

- A new TV starts with every box checked. (**Decided**, built in v0.2.4)
- At least one box must stay checked; saving with none checked is refused with a message. (**Decided**, built in v0.2.4)
- A TV updated from v0.2 keeps what it showed: Tout → all checked; Bar → prices, photos, sponsors; Hall → schedule,
  results, announcements, photos, sponsors. (**Decided**, built in v0.2.4)
- The sections keep their fixed order for now; choosing the order (below) comes later. (**Decided**, built in v0.2.4)
- "Sponsors in corner" stays a separate switch: it is not a section. (**Decided**)

**Duration per section** (**Decided**, 2026-12-19): next to each checkbox, the settings show the section's duration,
changed with the remote's left/right keys in steps of 5 s. The number means what fits the section:

| Section | The setting is | Default | Range |
|---|---|---|---|
| Prix du bar | seconds per page | 10 s | 5–120 s |
| Prochains matchs | seconds per page | 10 s | 5–120 s |
| Résultats | seconds per page | 10 s | 5–120 s |
| Annonces | seconds per page | 15 s | 5–120 s |
| Photos | total time of the section (one photo every 8 s) | 60 s | 10–600 s |
| Nos partenaires | seconds per page of logos | 5 s | 5–120 s |

- Every page of a paged section is shown once in each pass, so a long list takes longer (pages × duration). (**Decided**, built in v0.2.4)
- The fixed 15 s minimum of v0.2 is dropped: a section of one page stays exactly its duration. (**Decided**, built in v0.2.4)
- The duration is kept when a box is unchecked, and greyed out until it is checked again. (**Decided**, built in v0.2.4)
- The photo interval (8 s) stays fixed. (**Decided**, built in v0.2.4)
- Photos: each photo is shown once per pass; an album with fewer photos than fit in the total time makes the
  section shorter. (**Decided**, built in v0.2.4)

### 5.2 Permanent areas (Decided in principle, content later)

Three areas stay on screen over every section; what they show is decided later (Q20):

```
+----------------------------------------------------------------------------+
| [club logo]                                            [sponsor logos]   |
|                                                                            |
|                       current section                                      |
|                                                                            |
| <<< scrolling text line <<<                                                |
+----------------------------------------------------------------------------+
```

- **Top-left** area: club logo. (**Decided**)
- **Top-right** area: sponsor logo rotation, 8 s per logo, when switched on (4.4). (**Decided**) What it shows when
  the rotation is off is still open (Q20).
- **Bottom scrolling text line**: content to be defined (**Open**). Candidates: upcoming announcements, latest
  results, next match(es). Nothing decided yet. When it shows announcements it carries **no "À venir" label**, as
  announcements are not always future events (e.g. a promotion) (**Decided**, 2026-12-19).
- Sections are laid out so these areas never hide important content.
- Text readable from about 5 m (to be checked on the real TVs).
- Landscape only; portrait is not supported. (**Decided**)

## 6. Branding (Decided)

- Club logo, colours and fonts in the app.
- All colours defined in one place.
- **Light theme only** (**Decided**, 2026-12-18): light background, dark text, club red for headings and accents.
  No dark theme and no theme setting. Photos and Settings screens stay dark by nature (full-screen photo; settings
  panel). Reason: light backgrounds hold up better against daylight reflections. Design reference: the "Light theme"
  page of the first design canvas (`design/`).

Club: **Hockey Namur** (formerly Royal Hockey Club Namurois, RHCN), founded 1912.

Found on https://www.hockeynamur.be/ (2026-12-17), copies in `branding/`:

| Item | Value | Source |
|---|---|---|
| Logo (2025 badge) | Round badge "HOCKEY NAMUR 1912" with crown, dark red on transparent background, 461×541 px WebP | `branding/hockeynamur_2025-logo-badge_darkred.webp` (site header) |
| Square icon | 192×192 px WebP | `branding/logo-icon-square-192.webp` (site favicon) |
| Website colours | Red `#E62A27` (headings, links, highlighted sections), black `#000000`, white `#FFFFFF` | Website stylesheet (2024 theme) |
| Logo colour | Dark red **`#7C0215`** (measured: dominant colour of the logo's solid pixels) | Logo image |
| Font | **Manrope** (bold for headings), free Google Font | Website stylesheet |

Colour palette (**Decided**: the logo's dark red is the main colour):

| Role | Colour |
|---|---|
| Main colour (titles, highlights, section headers) | Dark red `#7C0215` |
| Text on main colour | White `#FFFFFF` |
| Neutral | Black `#000000`, white `#FFFFFF` |
| Font | Manrope |

The website's brighter red `#E62A27` is not used as a main colour (it may serve as an accent if needed; to be decided
with the screen designs).

Still to obtain (Q6):

- A **vector (SVG) or high-resolution** version of the 2025 badge: the website copy is only 461×541 px, enough for a
  corner logo but not for a full-screen display.
- A white (single-colour) version of the badge for dark backgrounds.
- Proposed: wins highlighted in the club colour in the results panel.

**One club colour, everything else calculated** (**Decided**, 2026-12-19; built in v0.2.4): to share the app with other
clubs, each with its own colour, the app is built on **a single club colour** (`Club.base` in `ui/Theme.kt`). Every
other colour is calculated from it:

- It keeps the club colour's **hue** and sets its own saturation and lightness. The values reproduce the original
  Hockey Namur palette from `#7C0215`.
- Light screens: text (`Ink`, `Body`, `Muted`, `Soft`), page background, alternate rows, page dots.
- Dark settings screen: panels, focus, hints, notices.
- Overlays on photos: the darkest shade (`Ink`), see-through.
- The greys are tinted with the club's hue, so they match any colour; a grey club colour gives plain greys.
- Pure white (cards, text on the club colour) is the only colour not taken from the club colour.
- Exceptions, not calculated: the launcher banner (`res/drawable/banner.xml`, a fixed file shown by Android) and the
  logo image. Both change with the club's own logo. The sample opponents keep their own colours (other clubs).
- How another club sets its colour (built-in value, a setting or the central sheet) is to be decided. Candidate to
  test: `#00263e` (dark navy). (**Open**)


### 6.1 Club identity outside the app (Proposed, 2026-12-19; postponed until another club asks)

Goal: **one APK for every club**. The club's name, colour and logo are read at runtime instead of being built into the
app, so a new club needs no recompiling and all clubs share the same GitHub updates.

**Where they are stored** (**Proposed**): in the **central sources sheet** (7.1), as three more row types, rather
than in each TV's settings. One club = one central sheet, so every TV of the club gets the same identity, and it is
changed once for all TVs, from a computer rather than with the remote.

| type | link | Example |
|---|---|---|
| `club` | the club's name | Hockey Namur |
| `colour` | the club colour, hex | #7C0215 |
| `logo` | share link of a Google Photos album holding the logo (first image used) | https://photos.app.goo.gl/… |

The other way, entering them in each TV's settings, would be typed with the remote on every TV and could differ
between TVs of the same club.

Rules (**Proposed**):

- Every other colour is calculated from `colour` (built in v0.2.4, section 6).
- The logo is downloaded once and kept on the TV, like the albums; the app sizes it itself (`Images.shrinkLogo`).
  It is checked again when the central sheet changes.
- The TV keeps the last identity received, so it shows correctly without internet.
- Missing or wrong value: the app uses a neutral built-in identity (name "Club TV", a neutral colour, no logo)
  and the check button in the settings says which row is wrong.
- The launcher banner (Android TV home screen tile) stays in the app: it becomes a generic "Club TV" banner.
- The "Hockey Namur" logo and colour are removed from the app; Hockey Namur's central sheet gets the three rows.

To check before building (**Open**):

- Google Photos may not keep a logo's **transparent background** (it can serve images as JPEG). On the white header
  and the white corner tile this does not show; on the coloured waiting screen it would show a white box. To be
  tested with the Hockey Namur logo. Fallback: a direct link to a PNG file (e.g. from the club's website).
- Name of the row types: French (`club`, `couleur`, `logo`) and English accepted, as for the other types.
## 7. Settings (Decided: all settings are entered on the TV)

Each TV has its own settings, entered with the remote (**Decided**). The only exception is the list of data sources,
kept in the central sources sheet that the TV's settings point to (7.1, 2026-12-19).
Opened by **holding OK on the remote for about 3 seconds**; no PIN code. (**Decided**) Anyone with the remote can
therefore change the settings: the remote should be kept out of reach (e.g. behind the bar).

Content:

| Setting | Description | Status |
|---|---|---|
| Event album IDs | List of album IDs (last segment of each share link); add, remove | **Decided** |
| Sponsors album ID | One album ID, separate from the event albums | **Decided** |
| Prices Sheet ID | Identifies the published prices spreadsheet | **Decided** |
| Announcements Sheet IDs | One or more published announcements spreadsheets (separate from prices), comma-separated; IDs or links | **Decided** |
| Club | Chosen from the list of clubs fetched from the federation's data | **Decided** |
| Match window (days) | Number of days covered by Results (past) and Schedule (future); default 6 | **Decided** |
| Sponsors in corner | Corner rotation of sponsor logos on/off | **Decided** |
| Rotation | For each section: included yes/no (one checkbox per section, see 5.1), display duration | **Decided**; checkboxes replace the v0.2 presets (2026-12-19) |
| Section order | Order of the sections in the rotation (move up/down) | **Decided** |
| Update repository | GitHub repository whose releases the TV updates from automatically; pre-filled, empty = no updates (section 11) | **Decided** |
| Check button | Reads the album/sheet and shows its name and number of items before saving | **Proposed** |
| Status | Last successful update, number of photos, last error | **Proposed** |
| Leave to Android settings | Opens the box's own settings (network, display), useful to reach the network and display settings | **Decided**; built |

### 7.1 Central sources sheet (Decided, 2026-12-19; built)

Instead of typing every album and sheet into each TV, the TV references **one central Google Sheet** that lists the
links of all the other sheets and albums (**Decided**). This replaces the "Event album IDs", "Sponsors album ID",
"Prices Sheet ID" and "Announcements Sheet IDs" rows above.

- The central sheet is **specified in the TV settings** (link or ID), like the other settings. (**Decided**)
- The central sheet holds **sources only**. Two TVs given the same central sheet use the **same data sources**; what
  each TV displays and how (sections shown, match window, sponsors in corner, ...) stays in **each TV's own
  settings**. (**Decided**) To give a TV different sources, give it a different central sheet.

Layout: one tab, header row, columns found by header name (as for 4.2 and 4.6). No per-TV column (**Decided**).

| Column | Content | Example |
|---|---|---|
| type | `prices`, `announcements`, `photos`, `sponsors` or `meals` (4.7) | photos |
| link | Share link of the sheet or album (full link or ID) | https://photos.app.goo.gl/cFLp8T9qYkMyrXzt5 |
| note | Optional, free text for the maintainers; ignored by the TV | Tournoi U12, mars 2027 |

Proposed rules:

- `prices` and `sponsors`: one source expected; if there are several rows, the first one is used.
  `photos` and `announcements`: any number of rows, merged.
- The type is read without regard to case or accents, and the French words are accepted too (`prix`, `annonces`).
- The central sheet is shared "anyone with the link, viewer", like the others, and re-read every 5 minutes; adding
  or removing a row changes what the TVs show without touching them.
- The last known copy is kept on the TV, so the TVs keep working offline or if the sheet is broken.
- A row with an unknown type or an unreadable link is skipped; "Vérifier les sources" lists every row with its status.
- On the TV, the settings become: TV name, central sheet, sections shown, match window, sponsors in corner.
  The individual source fields are removed from the TV. (**Proposed**)
- Anyone with **edit** access to the central sheet controls what every TV using it displays: edit access should be
  limited to a few people. The content sheets (prices, announcements) keep their own editors.

Input rules (as built, 2026-12-19):

- Sheets: a whole link or the bare ID is accepted.
- Albums: the short share link (`photos.app.goo.gl/…`, or its bare ID) and the long share link it leads to
  (`photos.google.com/share/…?key=…`) are both accepted; both open without sign-in (verified 2026-12-19).
- A `photos.google.com/album/…` link is the owner's private view (it asks for a Google sign-in): the row is skipped
  and "Vérifier les sources" explains that the share link is needed.
- Removing a row from the central sheet removes that source's content and its local copy from the TV.

## 8. Behaviour

| Requirement | Status |
|---|---|
| Starts on its own when the box powers on, and after a power cut: the app opens itself when Android reports the start-up is complete (about 2 minutes after power-on on the Q20, the Google TV home screen shows until then) | **Decided**; built in v0.2.5 (2026-12-19) |
| ~~Kiosk mode: the app is the box's home screen~~ | **Dropped** (2026-12-19): the Q20 refuses it. Made the home app (default home and home role, over adb), Club TV was accepted by Android but the Google TV launcher still opened on Home and at start-up. Home therefore leads to Google TV; the app comes back at the next start-up, or from the app list. |
| Way out for the administrator: from the app's settings, open Android's settings (and switch back) | **Decided** |
| Keeps the screen on while open | **Proposed** |
| Works offline with the last downloaded content | **Proposed** |
| Shows a clear message on screen when content cannot be loaded, instead of a blank screen | **Proposed** |
| Screen off outside opening hours (HDMI-CEC, to be tested on this box) | **Later** (not in version 1) |

## 9. Languages

App texts (settings, messages, section titles) in **French and English**, following the box's language setting;
French by default. (**Decided**) Content from the sheet, albums and match API is shown as received.

## 10. Security and privacy

- Content is read through public links: anyone with a link can see that album or sheet. Only put in them what can be
  public. (**Decided**: accepted trade-off)
- Photos of people, especially minors, may need consent under GDPR; the club's photo policy applies (Q15).
- Network debugging is off in normal operation (**Decided**).
- The app collects nothing and sends nothing about viewers or the TV. (**Proposed**)

## 11. Installation and updates

- First installation over adb during setup, since the app is not on the Google Play Store. (**Decided**)
- **First launch** (**Decided**, 2026-12-19; built): after installing, the person launches the app, which opens on a setup
  screen asking for the **central sources sheet** URL (7.1). Nothing is pre-filled: the signage starts once a
  readable sheet has been entered. The other settings can be filled in at the same time or later.
- Update method once debugging is off (**Decided**): **self-update from GitHub releases**. The app checks the
  project's GitHub releases for a newer version, downloads it and starts the install (Android asks for a confirmation
  on the TV). **Developed last**, after all other features. Until then, updates go over adb.
- **Automatic** (**Decided**, 2026-12-19; built in 0.2.0, see docs/developer-guide.md): the TV checks the update repository on its own and installs a newer
  release without anyone touching it. Built: every night at 04:00, plus 2 minutes after the app
  starts.
  - Tested on the Q20 (2026-12-19): its on-screen install confirmation is broken ("problem parsing the package"),
    so updates must be **silent**. Android 12 allows that when the app is its own installer of record (adb install
    with `-i com.clubtv.signage`) and declares `UPDATE_PACKAGES_WITHOUT_USER_ACTION` (from 0.2.2). Details in
    docs/developer-guide.md, section 6. Fallback if this ever stops working: "device owner" mode (set once with adb;
    needs the Google account removed from the box).
  - Android asks once to allow "install unknown apps" for Club TV; done during setup.
  - The settings show the installed version and the result of the last check. (**Proposed**)
- **The update repository is a TV setting** (**Decided**, 2026-12-19): the GitHub repository to read the releases
  from (`owner/repo` or a full github.com link) is entered in the settings, so a club that forks the project points
  its TVs at its own repository. **Pre-filled** with `mbrulmans/ClubTv` (**Decided**); an empty field turns updates
  off.
- **Public repository** (**Decided**, 2026-12-19): the code is public (other clubs may fork it); the TV reads the
  latest release without any account or token. No sensitive data is kept in the repository.
- Proposed details:
  - "Newer" means a higher version than the installed one; Android refuses older versions anyway. Pre-releases are
    ignored.
  - The release must hold one `.apk` file; the app downloads it, then hands it to Android's installer. Once only,
    Android asks to allow "install unknown apps" for Club TV.
  - The **release signing key** must sign every version, or Android refuses the update. It is never put in the
    repository and is backed up outside GitHub. Switching from the current debug key to the release key needs one
    manual reinstall on each TV.
  - After the update the app restarts on its own.
  - A release that fails to download or install is retried at the next check; the current version keeps running.

## 12. Out of scope for the first version (Proposed)

- Live scores during matches.
- QR codes, time-based (happy hour) prices, "sold out" marking of items.
- Screen off outside opening hours (Q13).
- Several screens with different content.

## 13. Open questions

| ID | Question | Notes |
|---|---|---|
| Q1 | ~~Who edits which content?~~ | **Answered**: prices in the Sheet by bar staff; matches/results from an API; photos and sponsors in albums by staff |
| Q2 | ~~Screen orientation?~~ | **Answered**: landscape (more standard) |
| Q3 | ~~Network?~~ | **Answered**: Wi-Fi, separate from the guest network |
| Q4 | ~~One album or several?~~ | **Answered**: several, mixed |
| Q5 | ~~Where are album IDs and the Sheet ID managed?~~ | **Answered**: all on the TV |
| Q6 | Branding: SVG / high-resolution and white versions of the 2025 badge | Main colour **answered**: logo dark red `#7C0215`; font Manrope |
| Q7 | ~~Screen layout?~~ | **Answered**: full-screen sections, chosen per TV with a duration each |
| Q8 | ~~Extra content for version 1?~~ | **Answered**: Announcements and Sponsors sections; "sold out" later |
| Q9 | ~~Match data requests~~ | **Answered** 2026-12-24: documented in Appendix A |
| Q10 | ~~Timings?~~ | **Answered**: proposed defaults (section 5.1) |
| Q11 | ~~Settings access and PIN?~~ | **Answered**: hold OK, no PIN |
| Q12 | ~~Kiosk mode?~~ | **Answered**: yes |
| Q13 | ~~Screen off outside opening hours?~~ | **Answered**: later, not in version 1 |
| Q14 | ~~Languages?~~ | **Answered**: French + English |
| Q15 | ~~Photo policy?~~ | **Answered**: staff responsible for adding only appropriate photos; albums are public |
| Q16 | ~~How should updates be installed once debugging is off?~~ | **Answered**: self-update from GitHub releases, developed last; automatic; repository set in the settings (pre-filled); public repository (section 11) |
| Q17 | ~~Second TV box model and placement?~~ | **Answered**: same model (Q20); TVs at the bar and in the entrance hall |
| Q18 | ~~Photo order with several albums?~~ | **Answered**: shuffled |
| Q19 | ~~Section order configurable?~~ | **Answered**: configurable per TV |
| Q20 | Content of the permanent areas | Top-left = club logo, top-right = sponsor rotation (decided). Still open: top-right when the rotation is off, and the bottom scrolling line (candidates: upcoming announcements, latest results, next match) |
| Q21 | ~~Announcements source: Facebook page, Instagram account, other?~~ | Content and display **answered** (title, date or period, optional description; stacked). Source **answered**: separate public Google Sheet; past events hidden (4.6) |
| Q22 | ~~Sponsors corner rotation: which corner, interval per logo?~~ | **Answered**: option C (corner rotation and full-screen section, each switchable per TV); top-right corner; 8 s per logo |
| Q23 | Default sections per TV (bar / entrance hall), as proposed in 5.1? | |
| Q24 | ~~Matches/Results: which teams, which period, long lists?~~ | **Answered**: all teams; last/next N days (default 6, configurable); long lists shown page by page in whole rows (changed 2026-12-19, was continuous scroll) |
| Q25 | ~~Scrolling details?~~ | **Answered**: same N for both; section shows every page once (duration = minimum); 10 s per page proposed (was: fixed scroll speed) |
| Q26 | ~~Central sources sheet (7.1): per-TV options in the sheet too? Per-TV sources?~~ | **Answered**: the sheet is entered in the TV settings; it holds sources only, no TV column; display options stay per TV |

## 14. Decisions log

| Date | Decision |
|---|---|
| 2026-12-17 | Target device: Qstartech Q20 box. Google sign-in based photo apps and Ambient Mode ruled out (see DEVICE.md). |
| 2026-12-17 | Content from a published Google Sheet (prices, matches, results) and Google Photos shared albums. No sign-in on the TV. |
| 2026-12-17 | Album identified by the last segment of its share link, entered in the app's settings. |
| 2026-12-17 | Club branding (logo, colours). |
| 2026-12-17 | No code until this specification is complete and approved. |
| 2026-12-17 | Two TVs, each configured on the device itself (album IDs, Sheet ID, rotation). |
| 2026-12-17 | Several albums, photos mixed in one Photos section. |
| 2026-12-17 | Full-screen sections in rotation; per TV: which sections are included and how long each shows. |
| 2026-12-17 | Second TV is the same model (Qstartech Q20). |
| 2026-12-17 | Section order configurable per TV. Photos of all albums shuffled. |
| 2026-12-17 | Permanent areas reserved: top-left, top-right, bottom scrolling line; their content decided later. |
| 2026-12-17 | Settings opened by holding OK, no PIN. Kiosk mode (app is the home screen). French + English. Default timings accepted. |
| 2026-12-17 | Announcements and Sponsors sections in version 1. Screen schedule and "sold out" marking later. Wi-Fi on a separate network. |
| 2026-12-17 | Sources: prices in a Google Sheet; matches and results from an API; sponsors from a dedicated shared album; announcements source open. |
| 2026-12-17 | Staff responsible for appropriate photos in the public albums. TVs at the bar and in the entrance hall. |
| 2026-12-17 | Branding: Hockey Namur 2025 badge; main colour the logo's dark red `#7C0215`; font Manrope. |
| 2026-12-17 | Match data from the Belgian hockey federation (Sportlink). App must tolerate API downtime with cached data. |
| 2026-12-17 | Matches/results: all teams of the club over N days (default 6, configurable); long lists scroll vertically. |
| 2026-12-17 | Same N for schedule and results; a scrolling section finishes its scroll (duration = minimum); fixed scroll speed. |
| 2026-12-17 | Sponsors: option C, corner rotation and full-screen section, each switchable per TV. |
| 2026-12-17 | Landscape only (vertical displays are less standard). |
| 2026-12-18 | Sponsors corner rotation: top-right, 8 s per logo. Club logo top-left. |
| 2026-12-18 | Prices organized by category, in columns, split into pages when too long (50+ items). Sheet columns: category, item, price, highlight. 10 s per page (replaces the 20 s section default). |
| 2026-12-18 | Announcements: title, date (single date or period), optional description; stacked on screen. Source: a separate public Google Sheet (other maintainers); past events not displayed. |
| 2026-12-18 | Announcements sheet created (columns: title, start date, end date, description; dates dd/mm/yyyy); public read verified. |
| 2026-12-18 | Sponsors album "Sponsors_logos" (ID vTu1capGC8hXM6Ki8) created with the 22 website logos as placeholders; public read verified. Sponsor image size/quality requirements to be set during development. |
| 2026-12-18 | Prices sheet "Bar_prices" (ID 1pbIrf5edc4PB1PlQpZ6kOAw4Cfdddoweu9p1fiLAWdw) created from the sample; public read verified. |
| 2026-12-18 | Updates: self-update from GitHub releases, developed last. |
| 2026-12-18 | Light theme only (dark theme reviewed in the design and set aside). |
| 2026-12-19 | Announcements: several sheets allowed (one per contributor), merged and sorted by date. |
| 2026-12-19 | Matches/results: date shown in the time column; long lists move page by page in whole rows instead of a continuous scroll. |
| 2026-12-19 | Bottom line: no "À venir" label on announcements (not always future events). |
| 2026-12-19 | Central sources sheet (7.1): entered in the TV settings; lists the prices, announcements, photos and sponsors links (type, link, note); no per-TV column. TVs sharing a central sheet share their sources; display options stay in each TV's settings. |
| 2026-12-19 | Updates: automatic self-update from the GitHub repository set in the TV settings (pre-filled with mbrulmans/ClubTv); the code repository is public. First launch asks for the central sources sheet URL; app installed over adb (not on the Play Store). |
| 2026-12-19 | Sorting: schedule soonest first (same time: any order); results newest first, also within a day. |
| 2026-12-19 | Match and result rows alternate white / light tint, so they stand out on low-contrast TVs (v0.2.4). |
| 2026-12-19 | Results: icon depending on the score (🔥🔥🔥 big win, 🧱 clean sheet, 🏆 win, 😅 narrow win, 🤝 draw, 😬 narrow loss, 💪 loss) instead of the text label and its coloured chip; tested on the Q20 and built (v0.2.4). |
| 2026-12-19 | Settings: one checkbox per section (prices, schedule, results, announcements, photos, sponsors) replaces the three presets; each section has its own duration (per page, or total for photos). |
| 2026-12-19 | Photos: no caption in the bottom-left corner (the "PHOTOS" label, album name and photo counter are removed). |
| 2026-12-19 | Colours: a single club colour (`Club.base`); every other colour is calculated from it (same hue), so another club only changes that one colour. |
| 2026-12-19 | Results: the score box takes the club colour (was the darkest text colour). Tested with `#00263e` on the bar box. |
| 2026-12-24 | Results icons reduced to four: 🔥🔥🔥 big win, 💪 clean-sheet win, 😅 narrow win, 😢 narrow loss; other results show no icon. |
| 2026-12-24 | Matches and results: one white panel with lines between rows (replaces the stripes), 8 larger rows a page by default (setting "lignes par page", 5 to 10), logos 45 px; the club's teams show the app's club logo. |
| 2026-12-19 | Club identity (name, colour, logo) read from the central sheet (6.1): proposed, postponed until another club asks for the app. |
| 2026-12-19 | Kiosk mode dropped (the Q20's Google TV launcher keeps Home and the start-up); replaced by start on boot (v0.2.5). |
| 2026-12-20 | Meals (4.7, proposed): separate Google Sheet (name, description, price, start/end date, highlight, Google Photos photo link), listed in the central sheet; "Au menu" section with photos. |
| 2026-12-20 | Meals screen: layout B (menu list on the left, one meal large with its photo on the right; about 10 meals); duration per featured meal, default 6 s. Built in v0.3.0. |
| 2026-12-17 | Match data read with the public requests behind hockey.be's competition pages (no club key). Club chosen from a list in the settings. Results: date/time, division, both teams with logos, score. Schedule: date/time, division, both teams with logos, field. |

---

## Appendix A. Federation match data requests

Found on 2026-12-24 by reading hockey.be's programme pages and their scripts (used from v0.4.0). No header, token or
cookie is needed; the site is behind Cloudflare, whose answers for these requests are not cached (`cf-cache-status:
DYNAMIC`). No script calls Sportlink from the browser: hockey.be renders the data on its own server.

| Purpose | Request (GET) | Answer |
|---|---|---|
| Programme page (outdoor / indoor) | `https://www.hockey.be/fr/competition-overview/program-outdoor/?period=&search=namur` (indoor: `program-indoor`) | Full page (about 190 kB), 12 matches per page (`&page=N`). Used only to read the season's `programType` from its "Télécharger aperçu" link: `/fr/competition/download-program?programType=3015&search=namur`. |
| Matches table | `https://www.hockey.be/fr/competition/download-program-data?programType=3015&search=namur&period=<start>+-+<end>` | Only the HTML table, every match in one answer (no paging): 649 rows / 3.4 MB for a whole outdoor season, about 130 kB for 2 weeks. |
| Club logo | Address taken from the table, e.g. `https://www.hockey.be/files/Club-Logos-dont-change-the-name/Namur/_96xAUTO_crop_center-center_80_none/7934/CC6VD3E.webp` | WebP, 48 and 96 px wide variants (the app takes 96), plus PNG and AVIF. |

Parameters:

- `programType`: the season's programme: **3015** outdoor and **3019** indoor in 2026-27. It changes with each season,
  so the app reads it from the programme page once a day and keeps these values as a fallback.
- `search`: free text matched on club, municipality and venue: `namur` also returns other clubs' matches played at
  Namur's venue (34 of 346 indoor rows). The app keeps only rows where one side's club is the configured club.
- `period`: `<start> - <end>` in Unix seconds, both included. The app sends Belgian midnight of the first day to
  23:59:59 of the last day. Empty = the whole season.

Matches table (`<tbody id="competitionProgram">`, one `<tr>` per match, 7 cells):

| Cell | Example | Notes |
|---|---|---|
| Date | `28 nov. 2026` | French abbreviated months (`janv.`, `févr.`, `mars`, `avr.`, `mai`, `juin`, `juil.`, `août`, `sept.`, `oct.`, `nov.`, `déc.`) |
| Time | `10:00` | Belgian local time |
| Poule | `Reg. 3 E` | The category is in the team names (`U14B`) |
| Home side | club `Deers Team` (div `text-lg`), team `Deers Team U14B-1` (`<span>`), logo (`<picture>`) | Club and logo sometimes missing (e.g. `Rasante M-1`) |
| Result | `3-3` | **Empty** until the score is entered (future matches, and played ones not yet entered) |
| Away side | as home | |
| Address | `Vogelstang 7<br>3790 Fouron-saint-martin` | The app shows the municipality as the "field" |

- Rows come sorted by date, not by time within a day: the app sorts.
- No match: a short fragment "Aucun résultat trouvé pour les filtres sélectionnés." with the same footer.
- Not seen yet: how a cancelled or postponed match appears (no such row in the 2026-27 data read so far); a match that
  is never scored drops out of the screens the next day.
