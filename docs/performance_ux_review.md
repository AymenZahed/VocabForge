# VocabForge — navigation performance and UI/UX review

Scope: the native Android app in `android/` (Kotlin + Jetpack Compose). The Python
content generator and the optional FastAPI backend are out of scope: they do not
run on the phone, so they cannot affect navigation speed.

This document records what was measured/inspected, what was changed in this pass,
and what is worth doing next. Everything listed under “Changed” is implemented in
the same commit as this file.

---

## 1. How the app is put together

| Layer | Files | Notes |
|---|---|---|
| Shell | `MainActivity`, `VocabForgeRoot`, `navigation/VocabForgeApp` | one activity, splash → theme → nav shell |
| Navigation | `navigation/VocabForgeNavHost`, `AppRoutes`, `TopLevelDestination` | string routes, single `NavHost`, five tabs + seven detail/session routes |
| Screens | `feature/*` | one composable + one Hilt ViewModel per screen |
| Data | `data/repository/*` → Room DAOs | `Flow`-based, no server round-trip for anything except dictionary, media and AI |
| Design system | `ui/theme/*`, `ui/components/*` | violet “glass” cards, floating header + floating tab bar, Haze blur |

Navigation is entirely local: every tab and detail page reads from Room, so the
time between a tap and a usable screen is dominated by **composition, layout and
animation**, not by I/O. That is where the wins were.

---

## 2. Findings that were fixed

### 2.1 The tab bar lived in a `Scaffold` slot (worst jank source)

`Scaffold(bottomBar = { AnimatedVisibility(...) })` re-measures its
`innerPadding` on **every frame** of the bar's enter/exit animation. The `NavHost`
was padded from that value, and the `LocalBottomBarPadding` composition local was
switched off at the same moment, so a single tap on a tab could force:

1. a full re-layout of the outgoing screen,
2. a re-layout of the incoming screen,
3. a scroll-position clamp in both,
4. while the blur layer was also animating.

**Fix:** both bars now float inside the content `Box` (the top bar already did),
`Scaffold` no longer owns a bottom slot, so its insets are constant. The bar's
height is published through `LocalBottomBarPadding` as a stable
`navigation-bar inset + 66.dp` value.

### 2.2 Every navigation slid sideways, including peer tabs

The `NavHost` used one transition for everything: fade 220 ms + horizontal slide
280 ms. Switching Home → Practice is not a hierarchy move, it is a peer switch, so
the sideways slide both felt wrong and made the shell animate two full-screen
layers plus two blur layers at once.

**Fix:** transitions are now chosen from the real source/destination routes —
tabs cross-fade in 170 ms, detail/session pushes and pops keep a short slide
(240 ms in, 150 ms out, smaller offset). The incoming screen is interactive
sooner and the amount of full-screen animating work per tap is roughly halved.

### 2.3 The blur behind the bars was more expensive than it needed to be

Two `hazeEffect` layers, each with `blurRadius = 24.dp` and `noiseFactor = 0.08`,
were re-rendered while content scrolled under them. The noise factor adds a
per-pixel shader pass on top of the blur, and the `HazeStyle` was rebuilt on every
recomposition.

**Fix (idle):** the style is remembered per background colour, blur is 20 dp, the
noise pass is off, and the blur input is rendered at 75 % scale
(`HazeInputScale.Fixed(0.75f)` — roughly 44 % less pixel work, invisible behind a
tint).

**Fix (scrolling):** Haze's `hazeSource` records the entire screen into a graphics
layer every frame, and then each bar blurs it again — that is the dominant cost of
scrolling a long list. A nested-scroll observer in the shell now detects when a
list is actually moving, and for those frames the bars fall back to Haze's scrim
path (`blurEnabled = false`), which skips the blur render passes entirely. The
tint and the rim stay, so the bar still reads as glass; full frost returns 140 ms
after the scroll settles. Tracking uses a plain `@Volatile` timestamp, so it adds
no per-frame Compose state churn.

### 2.4 The splash added a fixed one-second wait and could flash the wrong theme

`VocabForgeRoot` unconditionally delayed 900 ms before the first real frame.
Because settings arrive asynchronously, a user who saved **Dark** could see a
light-themed splash and a light-to-dark flip.

**Fix:** the splash is now shown until the settings DataStore has emitted its
first snapshot (`settingsLoaded`), with a 220 ms floor so it never flickers, and
it cross-fades into the app. Cold start is ~0.7 s faster and the theme no longer
flips. The splash progress bar also sweeps instead of sitting at 60 %.

### 2.5 Home recomposed 60 times a second, forever

`AnimatedHeroBackground` read an infinite animation value during **composition**,
inside a `BoxWithConstraints`, so the hero subtree (and its gradient math) was
recomposed every frame for as long as Home was on screen — including while the
user scrolled.

**Fix:** the phase is read inside `drawBehind`, which only invalidates the draw
pass. The hero animation is unchanged visually and now costs no recomposition.

### 2.6 Home and Practice loaded the entire progress dashboard to show three numbers

Home's stat strip and Practice's word counter both subscribed to
`ProgressRepository.summary`, which joins six queries and builds weekly, monthly,
growth and 8-day due-forecast series — including a correlated difficult-word
query — just to display words/streak/accuracy. The aggregation also ran on the
collector's dispatcher, i.e. **the main thread**.

**Fixes:**

- `ProgressRepository.overview` is a light flow (word count + review log only) for
  Home and a plain `ProgressRepository.wordCount` for Practice.
- `ProgressRepository.summary` now aggregates in a **single pass** per source list
  (date buckets + one forward walk for cumulative growth) instead of scanning the
  review log once per day of every chart, and runs on `Dispatchers.Default`.

### 2.7 Library list could hide its last row under the bar

`LazyColumn` used a hard-coded `bottom = 116.dp`, while every other screen used
the measured `LocalBottomBarPadding`. Gesture-navigation and 3-button devices have
different insets, so the last word could sit under the floating bar.

**Fix:** the list now uses `Space.xxl + LocalBottomBarPadding`, consistent with
`StitchScaffold`.

### 2.8 Platform behaviour that made the app feel stiff

- **Predictive back** was off, so Android 13+ showed the app's own back animation
  after the gesture instead of animating with the swipe. Enabled via
  `android:enableOnBackInvokedCallback="true"`.
- **Keyboard covered forms**: no `windowSoftInputMode`, so `adjustResize` was not
  guaranteed for the Add/Edit Word editors. Set explicitly.
- **Rotation recreated the activity** and replayed the splash. The activity now
  handles orientation/size/ui-mode config changes, so Compose just recomposes and
  every screen keeps its state and scroll position.
- **System bar icons ignored the in-app theme**: choosing Dark inside the app while
  the phone was in Light left dark status-bar icons on a dark background.
  `MainActivity` now drives `isAppearanceLightStatusBars` /
  `isAppearanceLightNavigationBars` from the saved `ThemeMode`.
- **Window background** is now the brand surface colour (`#F6F3FF` / `#0C0A14`)
  instead of pure white/black, so the first frame no longer flashes.

### 2.9 My Words scrolling

Flinging the word list was the slowest surface in the app. Three things
contributed:

1. the backdrop blur described in 2.3,
2. every row with an image created its own `Crossfade`, which put an
   `AnimatedContent` (two subtrees) inside each visible row,
3. `MediaImage` read the whole file into a `ByteArray` before decoding it, even
   though a row thumbnail is 46 dp.

**Fixes:**

- List thumbnails no longer animate (`MediaImage(animateIn = false)`); larger
  images still fade in, and that fade is driven from a `graphicsLayer` block so it
  never recomposes the caller.
- Local files are decoded straight from the path with `BitmapFactory.decodeFile`
  and `inSampleSize`, so no multi-megabyte byte array is allocated per row.
- At most three decodes run at once, so a fast fling cannot queue dozens of
  decodes and remote fetches.
- The lazy list declares a `contentType`, letting it reuse row slots while
  scrolling.

### 2.10 Small UX polish

- Tab labels raised from 10.5 sp to 11 sp (`lineSpacing` 14 sp) — the old size was
  below Material's minimum legible label size.
- Navigation haptics and the sliding selection pill were kept as-is; they are
  cheap and already give good tap feedback.
- The Home hero keeps its **original visual design** exactly (travelling gradient
  plus a 200 dp top-end glow and a 170 dp bottom-start glow). Only the drawing
  strategy changed: it no longer recomposes the hero every frame.

---

## 3. Findings that were deliberately *not* changed in this pass

These need a migration or a benchmark, so they are recommended next steps rather
than blind edits:

1. **No indexes on foreign-key columns.** `meaning.vocabularyId`,
   `media.vocabularyId`, `media.meaningId`, `learning_item.meaningId`,
   `review_state.learningItemId`, `example.meaningId` and
   `collection_word.vocabularyId` have no index, and SQLite only indexes the
   parent side of a foreign key. The word-list query in `VocabularyDao` runs two
   correlated subqueries per row, and word detail joins five tables. With a few
   thousand meanings this is the next measurable cost. It needs entity
   `indices = [...]`, `@Database(version = 4)` and a `MIGRATION_3_4` with
   `CREATE INDEX IF NOT EXISTS index_<table>_<column> ...`, plus regenerating
   `app/schemas/…/4.json` when a build machine is available.
2. **Baseline profile / Macrobenchmark.** `androidx.profileinstaller` plus
   `:baselineprofile` would cut cold start and first-navigation jank measurably
   on release builds. There is no module for it yet, and it must be generated on
   a device/emulator.
3. **Image loading.** `MediaImage` is a hand-rolled loader (its own `LruCache`,
   own disk cache, own `HttpURLConnection`). It works and is off the main thread,
   but it has no request de-duplication or paging. Coil 3 would add memory/disk
   caching, request coalescing and cross-fade for free.
4. **`LibraryScreen` filtering in Kotlin.** The DAO already filters by search text
   and collection; CEFR, state and sort are applied in memory on every emission.
   Moving them into SQL (`ORDER BY` / `WHERE`) plus `Paging 3` would keep large
   libraries smooth.
5. **Per-tab nested nav graphs.** Each tab currently shares one back stack, so a
   detail page hides the tab bar. Independent nested graphs would allow
   “detail inside a tab” with the bar visible, and make tab-state restoration
   explicit. This is a larger refactor than this pass.
6. **Word detail shows a full-screen spinner** for a local DB read
   (`LoadingState`). A skeleton of the eventual layout, or a 120 ms delay before
   showing the spinner, would remove the perceived flash.
7. **`WordDetailViewModel` loads twice on first open** (`init { refresh() }` plus
   the screen's `ON_RESUME` effect). Harmless but redundant.

---

## 4. How to verify

On a device or emulator (the sandbox used to prepare this change has no Android
SDK/JDK, so the app was not compiled here):

```bash
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then check, in order:

1. Cold start — splash appears briefly, no light→dark flash, Home usable in well
   under a second.
2. Tab switching — cross-fade, no sideways slide, no visible re-layout of content,
   last row of **My Words** clears the floating bar.
3. Home → word → back — slide in, slide back, scroll positions preserved.
4. Fling **My Words** hard, then flick back up — motion should stay smooth; the
   bars sharpen to a scrim while moving and re-frost ~140 ms after settling.
5. Scroll Home for 10–15 s with the GPU profiler open — the frame timeline should
   be flat, and the hero must look exactly as it did before this branch.
6. Progress tab — charts and due forecast still show the same numbers as before
   (the aggregation was rewritten, not the meaning).
7. Rotate the device — no splash replay, no lost filter state.
8. Switch theme to Dark while the phone is in Light — status/navigation bar icons
   follow the app theme.
