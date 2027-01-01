# رسپی — Raspi

A **Wear OS reader built for one device: the Galaxy Watch 6 Classic** (450 × 450 round, 2.0 density, Super AMOLED).

It is a miniature *book simulator*, but the book is not literature: it is a fixed body of
high-value 11th-grade Persian language & literature Q&A (lessons 1–7). Everything is tuned so
that you can read a line **with a glance of your peripheral vision**, in the shortest time
possible, without touching the screen more than necessary.

The app is **fully offline**. The text lives in `assets/book.txt`, the personality lives in a
private `SharedPreferences` file. There is no `INTERNET` permission in the manifest and no
network code anywhere.

![رسپی logo](docs/logo-512.png)

---

## What the watch screen looks like

```
        ┌───────────────────────────────┐
        │  ۱۰:۴۲ · ۸۶٪   (status strip) │  ← 15 % of the face
        │                               │
        │      درس سوم: آغازگری تنها     │  ← mint heading
        │                               │
        │  ۱۲. موضوع اصلی درس «آغازگری   │
        │  تنها» چیست؟ پاسخ: زندگی و     │  ← the reading band, 15 %…84 %
        │  اندیشه‌های اصلاح‌طلبانه         │    line-broken inside the circle
        │  عباس‌میرزا.                    │
        │                               │
        │  ۱۳. نویسنده درس ...           │
        │                               │
        │   ╭─────────────────────────╮ │
        │   │ ⌕  جستجو…            ×  │ │  ← liquid-glass search bar
        │   ╰─────────────────────────╯ │    (hides while reading down)
        └───────────────────────────────┘
```

* **The text column is a lens, not a rectangle.** `WatchCircle.halfWidthAt` derives the
  column from the narrowest chord the reading band touches, so no glyph is ever clipped by
  the bezel — and the line length stays around 22 Persian characters, which is the sweet spot
  for peripheral reading on a 1.4″ face.
* **Line-granular scrolling.** A drag moves the text freely, then snaps to the nearest line
  start when you lift your finger. You never stare at a half-cut line.
* **The page fades into the bezel** at the top and bottom of the band, so a line entering the
  glass never looks chopped off.

![layout reference](docs/ui-mockup.png)

*A proportion diagram of the reading screen (band, column, glass bar, progress arc).*

## The feature contract (what was asked, and how it is implemented)

| Requirement | Implementation |
|---|---|
| Small bottom search bar with a liquid-glass theme and an icon | `GlassSearchBar` (frosted gradient, bright top bevel, specular arc, mint halo, stroke edge, self-drawn magnifier) |
| Typing searches the text | `TextSearch.findMatches` on every keystroke; Persian-normalised |
| An **X** appears next to the bar only when the field has content | `if (query.isNotEmpty())` → round clear button on the left of the field |
| The bar hides when scrolling down and returns when scrolling up | `hideAccum` / `revealAccum` with dp thresholds, divided by the sensitivity setting; works for touch *and* the rotating bezel |
| The sensitivity must not be annoying | 64 dp to hide, 18 dp to reveal, both divided by a 1–3 sensitivity setting exposed in Settings |
| Search priority: matches higher up first | Non-overlapping top-down scan → `List<SearchMatch>` is ordered by offset; inside a paragraph, line-initial matches come before mid-line ones |
| On search, stop at the first match and centre that line on screen | `DocGeometry.offsetForChar` → `offsetToCenter` → the matched line lands on the exact vertical centre of the glass |
| A soft, pale highlight on matches | `SpanStyle(background = Amber @ 11–28 % alpha)` for every hit; the focused hit gets a rounded marker stroke behind the glyphs plus bold ink |
| A next-match control that steps through the hits, going **down** first | `MatchStepper` (▲ ‹ ۲ از ۷ › ▼); the first press moves from hit 1 to hit 2 |
| Settings open with a **3-second** long press on the app page | Raw-pointer hold timing with a mint ring that fills for exactly 3 000 ms and cancels if you start scrolling |
| Settings expose everything the user should be able to change | Two pages: text size, line spacing, brightness, background level, font weight, highlight strength, scroll sensitivity, warm tint, haptics, glass look, auto-hide, keep-screen-on, status strip, reset position → see below |
| The text must be inserted unchanged | `app/src/main/assets/book.txt`; CI compares the SHA-256 of the asset **inside the built APK** with the source file |
| All data lives in the app and works offline | No `INTERNET` permission; asset text + `SharedPreferences` JSON |
| Reopening resumes **exactly** where you stopped | Anchor = (paragraph, line-in-paragraph, pixels into that line) saved with a synchronous `commit()`, debounced 140 ms and flushed in `onDispose`; the inverse function restores it pixel-exactly |

## Settings

**Reader page** — text size (14–30 sp), line spacing (1.05–1.85×), screen brightness
(45–100 % via a black scrim, so the AMOLED panel and your eyes both win), background level
(pure black / charcoal / matte), text weight (regular / medium / semibold / bold).

**Behaviour page** — highlight strength, scroll sensitivity, warm paper tint, haptics,
liquid-glass search bar, auto-hide the search bar, keep the screen awake, clock + battery
strip, and *reset to the top of the text*.

## Build & verify

```bash
./gradlew testDebugUnitTest     # search contract (Persian folding, ranking, offsets)
./gradlew assembleRelease       # signed with the debug key unless a release keystore is provided
```

CI (`.github/workflows/build.yml`) runs both and then proves the artefact is healthy:

* the watch feature `android.hardware.type.watch` is declared,
* `assets/book.txt` inside the APK has the **same SHA-256** as the source file,
* all four Vazirmatn weights ship in the APK,
* the launcher icon and label resolve through `aapt2 badging`.

To sign with your own key, provide `RELEASE_KEYSTORE_PATH`, `RELEASE_KEYSTORE_PASSWORD`,
`RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` as environment variables (or repository
secrets).

## Project layout

```
app/src/main/
  assets/book.txt                  the hardcoded study text (unchanged)
  java/com/raspi/watch/
    MainActivity.kt                Compose entry point, edge-to-edge
    RaspiApp.kt                    empty Application (instant start)
    data/
      Models.kt                    AppSettings, ReadingPosition, DocumentSource
      LocalStore.kt                JSON in SharedPreferences, synchronous position commit
    search/
      PersianNormalizer.kt         ی/ي، ک/ك، harakat, ZWNJ, digits folding
      TextSearch.kt                ranked matches + offset mapping
    ui/
      Geometry.kt                  measured document, line anchors, exact restore maths
      ReaderFrame.kt               round-face geometry, typography from settings
      ReaderDocument.kt            paragraph splitting with absolute offsets
      ReaderScreen.kt              reading surface, gestures, 3-second hold
      ReaderOverlay.kt             status strip, glass search bar, match stepper
      Drawing.kt                   highlights, marker stroke, progress arc, fades
      SettingsScreen.kt            two-page settings
      SystemBits.kt                battery percent, clock label
      WatchCircle.kt               circle chord maths
      theme/RaspiTheme.kt          colours, Vazirmatn family
  res/font/                        Vazirmatn regular / medium / semibold / bold (SIL OFL)
  res/mipmap-*/                    the generated app logo
tools/make_logo.py                 regenerates every icon from code (Pillow)
docs/source-text.txt               the text exactly as it was supplied
```

## Fonts and credits

**Vazirmatn** by Saber Rastikerdar (SIL Open Font License 1.1) — bundled in `res/font/`.
