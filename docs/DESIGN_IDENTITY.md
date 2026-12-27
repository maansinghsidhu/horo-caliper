# HoroCaliper — Design Identity & Visual Contract

## 1. Brand Archetype & Mood
- **Archetype:** *Tactile Instrument* — precision horological workshop gauge inspired by brass Mitutoyo vernier calipers, blued-steel watchmaker screwdrivers, and brushed Swiss dial plates.
- **Core Feeling:** Crisp, weighted, mechanical accuracy. Zero generic purple Material templates, zero SaaS cards with bloated shadows, zero forced onboarding walls.

## 2. Verified Light & Dark Color System (`>= 4.5:1` WCAG AA Contrast)
- **Light Mode ("Watchmaker Brushed Paper"):**
  - `background` / `surface`: `#F4F6F9`
  - `surfaceContainerLow`: `#FFFFFF`
  - `surfaceContainer`: `#E8ECF2`
  - `surfaceContainerHigh`: `#DDE3EC`
  - `onSurface`: `#10151E` (**Contrast vs `#F4F6F9`: 16.9:1**, vs `#FFFFFF`: 18.4:1)
  - `onSurfaceVariant`: `#434C5C` (**Contrast vs `#F4F6F9`: 7.9:1**, vs `#FFFFFF`: 8.6:1)
  - `primary` (Burnished Brass for text/buttons): `#855D14` (**Contrast vs `#FFFFFF`: 5.8:1**, vs `#F4F6F9`: 5.3:1)
  - `onPrimary`: `#FFFFFF`
  - `primaryContainer` (Signature Brushed Brass Hairline/Highlight): `#F5E5C4` with `onPrimaryContainer` `#2C1D03` (13.4:1)
  - `brassAccent` (Calibrated Jaw Accent): `#B8862D` (graphical strokes, ticks, icons paired with `#2C1D03` or `#10151E` text)
  - `secondary` (Blued Watchmaker Steel): `#285586` (**Contrast vs `#FFFFFF`: 7.4:1**, vs `#F4F6F9`: 6.8:1)
  - `onSecondary`: `#FFFFFF`
  - `secondaryContainer`: `#D7E6F7` with `onSecondaryContainer` `#0D2540` (12.1:1)
  - `steelAccent`: `#3A6EA5`
  - `error`: `#B3261E`, `onError`: `#FFFFFF` (6.3:1)
- **Dark Mode ("Midnight Chronometer Dial"):**
  - `background` / `surface`: `#0B0E14`
  - `surfaceContainerLow`: `#121722`
  - `surfaceContainer`: `#181F2D`
  - `surfaceContainerHigh`: `#20293B`
  - `onSurface`: `#EEF1F6` (**Contrast vs `#0B0E14`: 16.9:1**)
  - `onSurfaceVariant`: `#AEB7C7` (**Contrast vs `#0B0E14`: 9.1:1**)
  - `primary` (Luminous Horological Gold): `#DDA94B` (**Contrast vs `#0B0E14`: 9.3:1**, vs `#1B1406` `onPrimary`: 8.2:1)
  - `onPrimary`: `#1B1406`
  - `primaryContainer`: `#3D2C0C` with `onPrimaryContainer` `#FAE2B0` (11.5:1)
  - `secondary` (Luminous Blued Steel): `#7CB0E8` (**Contrast vs `#0B0E14`: 8.8:1**)
  - `onSecondary`: `#091E36`
  - `secondaryContainer`: `#1A3554` with `onSecondaryContainer` `#D4E6FA` (10.7:1)
- **Material You Dynamic Color:** Optional toggle in Settings & Sync (defaults to `false` so HoroCaliper's signature Brass & Blued-Steel identity appears on launch).

## 3. Typography System (`res/font/` + Tabular Numerals)
- **Display / Editorial Headers:** `Instrument Serif` (`instrument_serif_regular.ttf`) for screen titles, watch brand headers, and collector dossier headings.
- **Technical Readouts, Vernier Scales & Metrics:** `IBM Plex Mono` (`ibm_plex_mono_regular/medium/semibold.ttf`) with `fontFeatureSettings = "tnum"` on every millimeter reading, ratio, beat rate (`28,800 vph`), accuracy drift (`+1.8 s/d`), and price string.
- **Body & Controls:** Clean `FontFamily.SansSerif` tuned for `1.5x` system `fontScale` resilience with `maxLines` + ellipsis only on compact chips, never clipping action buttons or measurement cards.

## 4. Bespoke Navigation: Split-Pane Vernier Caliper & Vault Drawer
- **Compact Width (`< 600.dp`):** Top instrument header with Vault Drawer button (`ModalNavigationDrawer` listing saved Watch Box pieces + quick reference calibration presets) and 4-tab bottom instrument rail (`Caliper`, `Hallmarks`, `Watch Box`, `Pro & Sync`).
- **Expanded Width (`>= 600.dp`):** `PermanentNavigationDrawer` Watch Box & Preset sidebar paired side-by-side with the active studio pane.

## 5. Signature Compose `Canvas` Control
- **`VernierCaliperCanvas`:**
  - Dual-jaw optical vernier caliper overlay supporting Reference Calibration Mode (`ISO Card 85.60 mm`, `US Quarter 24.26 mm`, `Euro 1€ 23.25 mm`, `UK £1 23.03 mm`, or `Custom Strap Width`) and Measurement Mode (`Case Diameter`, `Lug-to-Lug`, `Lug Width`, `Thickness`).
  - Pinch-zoom lock (`transformable` / scale slider `1.0x–4.0x`) + drag-handle jaws with `0.1 mm` vernier sub-ticks and `HapticFeedbackType.TextHandleMove` mechanical detents every `0.5 mm`.
  - Integrated **Wrist-Fit Proportion Arc** visualizing `lugToLug / wristWidthMm` and `thickness / caseDiameter` with instant ergonomic verdict.

## 6. Native Android Superpowers
1. **Dynamic App Shortcuts (`shortcuts.xml` + `ShortcutManagerCompat`):** `"Measure Lug Width"` and `"Log Accuracy Drift"`.
2. **Jetpack Glance Watch-Rotation Widget (`WatchRotationGlanceWidget`):** Live home-screen card displaying today's active rotation timepiece, movement caliber, beat rate, lug width, and latest drift (`s/d`).
