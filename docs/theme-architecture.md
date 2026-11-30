# Theme architecture: foundation

The foundation and shared selection page/custom color controls are implemented and merged into `beta`. Midnight, Nord, and Warm Vintage are implemented in the preset milestone.

## Resolution

1. `SessionPreferences` resolves an `AppThemeSelection` independently for ABS and Navidrome.
2. `AppAppearanceViewModel` exposes both selections; `StillShelfApp` selects the active backend's appearance.
3. `AppThemeRegistry` supplies a complete preset definition: light/dark palettes, typography, Material shapes, semantic geometry, and surface treatment.
4. `StillShelfTheme` resolves display mode and color source, then provides standard Material roles and `LocalAppThemeDefinition` to components.

Wallpaper colors replace the palette only, preserving preset geometry, typography, and surface treatment. If unavailable, the preset palette is used. Material's native palette follows the phone's wallpaper colors by default, matching the original Material toggle; other presets keep their own default palettes. Explicit custom colors override the resolved palette. The platform-independent resolver is shared with previews and tests, and regression tests compare Material's default against the legacy toggle path in both display modes.

## Preference compatibility

New keys are `app_theme_preset` / `app_theme_color_source` and their `navidrome_` equivalents. Existing light/dark/system keys remain unchanged.

Missing or unknown new values fall back to the existing backend's Material flag: off means Classic + Theme colors; on means Material + Wallpaper colors. Migration is read-through and does not rewrite storage at startup. Old Android versions still fall back to the original palette.

Compatibility Material setters write the legacy flag and both new choices atomically. The new selection setter also updates the legacy style flag, keeping Material-specific components consistent. The picker replaces the old controls while retaining the original toggle's palette/surface behavior as Material's default.

The shared picker uses the same `StandardTopScreen` as Scrobbling & Statistics: navigation stays pinned, the large scrolling title fades into the top bar, and keyboard insets are handled consistently on both backends. The backend label is omitted and the preset selector is grouped in a settings card. The ABS host consumes its existing manual top padding so nested headers do not apply status-bar spacing twice or cover the expanded title; this follows [Compose inset-consumption guidance](https://developer.android.com/develop/ui/compose/system/insets-ui#inset-consumption). Phone tests include the real `RootScaffold` host and check the expanded title below the controls, their fixed positions while scrolling, and both navigation callbacks.

## Adding presets

`LocalResolvedAppTheme` now supplies the immutable resolved definition, color scheme and light/dark state at the root. `LocalAppThemeDefinition` remains available for semantic component styling. The geometry contract also includes `control`, `playerPanel`, `dialog` and `sheet`: Midnight has tight/cut controls and compact panels, Nord uses soft rounded panels, and Warm Vintage uses smaller editorial corners. The preset preview includes a navigation sample in addition to typography, rows and mini-player.

Filled cards and Surface-based panels select `AppPanelShape.Card`, `SettingsGroup`, `Player` or `Control`. New presets resolve that role from their definition; Classic/Material retain the caller's legacy shape. Main ABS settings groups, the NV grouped-settings helper and the preset-selector group use the settings role. Intentionally transparent frames retain their outline without casting a shadow through an unfilled center. These rules are shared by both card overloads and the Surface adapter.

Layout-only player tool groups opt out with `applyPresetFrame = false`: Flat has no frame and Buttons frames each control separately. Dock retains the player-panel frame. Non-immersive play/pause and individual Buttons controls use the same preset border resolver as other controls; immersive contrast overrides remain authoritative. `ThemedListDivider` replaces redundant separators between outlined list cards with spacing, while Classic/Material keep their original separators. Menu, section and grouped-settings dividers are intentionally distinct. Podcast show/episode rows share the card-row adapter; circular author portraits use the preset outline while retaining their circular crop.

| Preset | Headings | Card / settings group | Player panel / controls | Dialog / sheet top corners |
| --- | --- | --- | --- | --- |
| Classic | Original StillShelf | Caller-provided legacy shapes | Original player/control treatment | Original Material defaults |
| Material | Original StillShelf | Caller-provided legacy shapes; original tonal treatment | Original Material treatment and native wallpaper palette | Original Material defaults |
| Midnight | Semibold monospace | 3 dp / 3 dp rounded | 4 dp rounded / 4 dp cut corners | 6 dp / 6 dp |
| Nord | Medium sans serif | 14 dp / 20 dp rounded | 24 dp / 18 dp rounded | 24 dp / 24 dp |
| Warm Vintage | Semibold serif | 6 dp / 8 dp rounded | 8 dp / 6 dp rounded | 8 dp / 8 dp |

The registry owns palettes, fonts, shapes, border opacity/width, elevation and player/navigation surface roles. A new preset needs a stable model/storage ID, one definition/registration and coverage; migrated screens choose roles without knowing its ID. The role-resolution regression test deliberately gives a Classic-ID definition different geometry with legacy preservation disabled, to catch accidental ID-based presentation logic.

Author/artist portraits use `presetPortraitOutline`: preset outline colors with at least a 1 dp width and 65% opacity so the ring stays visible against photo edges. Classic/Material retain their legacy treatment. This covers ABS home, entity lists and author details, plus NV artist artwork; card borders retain the preset's original subtler values.

`ThemedAlertDialog` and `ThemedBottomSheet` forward the original actions, properties, state, gestures and insets to Material components. They preserve legacy default shapes/colors and apply preset geometry. Alert dialogs and sheet content cards receive preset outlines; the modal sheet's external modifier must remain unframed because Material applies its sheet placement inside that modifier, leaving an external border at the unshifted origin. The source audit finds 80 alert-dialog and 9 sheet consumers using these adapters; the three remaining statistics dropdowns now use `AppDropdownMenu`. Full-screen statistics/lyrics Dialog windows remain page containers, rather than receiving an alert-dialog frame.

Full-player/queue/lyrics panels use `ThemedCardSurface` with a player shape role; transport/tool controls use the control role. Explicit immersive borders/colors remain authoritative. Music-panel text uses surface ink; audiobook text on the player backdrop uses background ink, including opposing custom brightness. System-bar icon selection follows the actual custom/preset backdrop, consistent with [Android's edge-to-edge contrast guidance](https://developer.android.com/develop/ui/compose/system/setup-e2e).

- Add a stable storage ID to `AppThemePreset` and register one complete definition.
- Supply coordinated light/dark colors, typography, semantic shapes, and surface treatment. Registry coverage tests require one definition per preset.
- Reference roles such as `geometry.miniPlayer` and `geometry.navigation` from components; do not compare preset IDs inside screens.
- Introduce limited reusable presentation variants if a design cannot be expressed through existing roles. Preserve callbacks, navigation destinations, playback state, and accessible hit targets.
- Extend tests and previews alongside each new definition.

## Current migration coverage

Both backends' mini-player outlines, shapes, surface roles, artwork, and navigation controls consume shared definitions. Standard Material colors, typography, and shapes come from the definition. Shared Card consumers use `ThemedCard`: Classic/Material retain existing arguments, while new presets supply geometry, elevation, and borders. Decorative legacy borders must yield to preset framing; meaningful warnings or state indicators explicitly opt in with `semanticBorder = true`. Both clickable and disabled-card behavior are covered by phone UI tests. New header controls use preset geometry while maintaining callbacks and accessible hit targets.

The current compliance audit extends this contract to `ThemedOutlinedCard`, `ThemedCardSurface`, and `Modifier.themedCardContainer`. Use the modifier for custom whole-row containers without changing their click/drag handlers; provide the original shape/color for Classic/Material compatibility. `semanticColor` retains meaningful active-row highlights over an opaque preset surface. Omitting legacy shape leaves previously unframed Classic/Material rows intact. Do not apply card framing to drag handles, artwork badges, chart marks or individual tabs.

For custom palettes with opposite page/panel brightness, legacy rows also composite their fill/highlight onto the panel and use its readable text. This is the exception to the unframed legacy-row behavior: otherwise a transparent row and panel-colored text could disappear against the page. Normal Classic/Material palettes retain their original rendering. Tests cover both brightness directions across all five presets.

Audiobook player tool ink is checked against the composited item/group/page backdrop for Flat, Buttons and Dock. Legible legacy ink is retained; opposing custom brightness and middle-gray controls fall back to stronger contrast. Play/pause and its loading sweep use the same contrast rule, including Material's accent glyph. Immersive contrast choices remain explicit.

The shared ABS/NV custom editor resolves colors with the same wallpaper palette as the root theme. Untouched fields track their inherited colors when the palette changes; a user's editing draft remains stable. Color fields sit on a themed surface card, while page section/help text uses background ink, keeping both readable with opposite custom page/panel brightness.

`AppDropdownMenu` resolves ordinary and field-anchored menu shapes, outlines and elevation from the same preset. New presets use opaque surfaces; explicit player contrast colors/borders remain authoritative. Native dropdowns that bypass this component are tracked separately. The screen/component inventory and independent ABS/NV device acceptance checklist are in section 6.1 of `THEME_ARCHITECTURE_PLAN.md`; implemented shared styling is not equivalent to completing that checklist.

The two illustrated backend chooser cards deliberately use the original Material Card with their existing coordinated gradient and rounded inner artwork. They are an agreed visual exception, avoiding a small-corner preset frame around a large-corner illustration. Ordinary application cards continue through the theme adapters.

Framed book covers and Navidrome album art use the artwork role without changing aspect ratio or scaling; circular artist images retain their intentional shape. Mini-player/navigation content colors follow their actual surface role, including custom palettes with opposing background/surface brightness. Remaining audit work includes bespoke full-player/lyrics surfaces, popup details, and individual fixed-radius elements that do not use the shared card/artwork/navigation components. This milestone does not claim that every decorative exception has been migrated.

Preset identities are independent of color: Midnight uses technical headings, tight geometry and outlined flat panels; Nord uses softer geometry, raised cards and pill-like player/navigation containers; Warm Vintage uses serif headings, stronger framing and accent-tinted player/navigation panels. Midnight has black dark and crisp white light backgrounds. New definitions are covered by tests for distinct shapes/type/surface roles, coordinated palettes, and foreground contrast.

The preset milestone passed the full GitHub debug unit suite (743 tests before the final player-surface regression case was added), followed by 16 targeted theme checks per flavor on the final implementation. Four phone UI tests pass via direct instrumentation: backend-specific selection, valid/invalid custom input and reset, all presets in light/dark plus 160% text scaling, and card/navigation click and disabled-state behavior. Ten preview captures were generated, with representative Midnight and Warm Vintage captures visually inspected for layout/contrast. A protected local backup was verified before direct testing, and the preference-file hash matched before/after. Actual signed-in backend navigation/playback checks remain pending; isolated picker tests use a mocked view model and do not cover server integration.

The second milestone adds custom accent/background/surface colors, opaque RGB validation, derived foreground colors, persistence, and controls. Preset and color source updates use a DataStore transaction to avoid stale UI snapshots overwriting another choice.

The picker milestone passes 12 theme tests per flavor and two automated phone UI tests. Those UI tests use a mocked appearance view model; full navigation and actual backend persistence checks are still pending after the connected phone's server connections are restored. Custom accent shades are adjusted toward black/white for contrast against background and surface. Some contrasting surface pairs cannot share one accent with 4.5:1 contrast; the resolver uses the best available shade and the page explains how to improve it.

## Device-test data preservation

Use `rtk run env JAVA_HOME=/usr/lib/jvm/java-17-openjdk python3 scripts/test_themes_on_device.py` for the isolated theme suite. It selects one authorized device (or accepts `--serial`), refuses `main`, builds only debug APKs, refuses active playback, verifies a private local backup before installation, runs direct instrumentation, and checks installation/preferences afterward. Add `--skip-build` only when the current debug APKs are already assembled. It never restores automatically or runs uninstall/clear-data commands. Backups contain private app data and must remain local. This helper does not replace signed-in playback QA.

The Gradle connected-test runner uninstalls both tested APKs by default (`uninstall_after_test: true`). An initial picker test run removed the development app's local data. Do not use that default workflow on a configured phone again. Assemble the app/test APKs without connected execution, install with `adb install -r`, and invoke the specific test class using `adb shell am instrument` without any clear-data or uninstall step. Verify app retention afterward. Obtain a protected local backup of development app data before any future test workflow that can delete or replace data. Never experiment with the user's active book, _It_.

The runner also distinguishes stale inactive PLAYING sessions from active sessions, and checks actual started audio players before stopping the app. Five runner unit tests cover device selection, instrumentation-result parsing, stale-session handling and real audio blocking. This does not authorize interrupting the user's listening.

## Validation

Development coverage checkpoint (2026-11-29): **752 GitHub unit tests**, **32 targeted F-Droid theme/preference/lyrics tests**, both debug APK builds and the GitHub test APK pass in one serial clean build. The safe runner passes **13 phone UI tests** and its **5 host safety tests**. Added coverage exercises both backends at compact sizes and up to 200% text scaling, every preset with opposite custom page/panel brightness, transparent Nord frames and the actual lyrics component's light/dark/live-custom window icon flags. Paused/plain lyrics now use the supplied playback position without a perpetual frame subscription; playing synced lyrics retain frame interpolation. This also lets paused lyrics reach Compose idle normally.

Signed-in playback continued while ABS changed Nord/System to Warm Vintage/Dark and NV changed Nord/System to Midnight/Dark. Backend selection stopped actual audio, ABS retained its own preset, and Nord remained selected after a cold restart. Both backends were restored to Nord / System / Theme colors with playback stopped. Testing used _Desperation_ (advancing approximately 48 seconds to 3:42) and an NV music track, never _It_. The activity remains portrait-locked; short/wide tests exercise the constrained shared component without changing app orientation policy.

Lint still reports the pre-existing 360 errors / 71 warnings, with no added finding IDs or normalized locations compared with pre-theme `b7fc3d1`. The clean rebuild followed that comparison. No application ID, signing, release workflow or flavor-specific updater configuration changed. These checks complete the representative development coverage; manual TalkBack traversal, exhaustive screen-by-screen visual acceptance and long-duration/device-specific testing remain in the plan. In particular, the user deferred the redundant outer outline around ABS player **Buttons** and similar grouping artifacts until that visual sweep. No release or stable promotion is implied.

Earlier checkpoint records below are historical; their pending signed-in checks are superseded by the development coverage checkpoint above.

Player/overlay checkpoint: 748 GitHub unit tests and 20 targeted F-Droid theme/preference tests pass; GitHub and F-Droid debug APKs assemble. Lint was compared with a detached pre-theme beta baseline (`b7fc3d1`): both have 360 errors / 71 warnings. Normalizing source paths shows no new code findings; only a remote Gradle-version availability warning changed. Lint therefore remains failing for existing repository issues, rather than being reported as passing.

The final safe phone suite passes 10 UI tests: the prior seven, all-preset dialog Cancel/Confirm behavior, all-preset sheet Back dismissal, and fixture music-player rendering/transport callbacks in light/dark plus custom surface contrast. The fixture has no playback service. App retention and unchanged preference hashes are verified. A signed-in Nord _Desperation_ player/speed-sheet spot check left playback paused and speed/progress unchanged. Landscape and the broader live playback/theme-switching matrix remain for the next session; the user requested stopping at this checkpoint rather than declaring the whole main plan complete.

Card/menu consistency checkpoint (2026-11-28): the full GitHub debug unit suite passes **748 tests**; targeted theme tests pass **16 per flavor**; both debug Kotlin variants compile and the GitHub app/test APKs assemble. The safe device runner passes **7 UI tests**, including rendered outlines for filled/outlined/Surface/custom-row containers, book-row navigation and collection-menu callbacks across all presets, and readable title ink with opposite custom background/surface brightness. The preference-file hash matches before/after; the app remains installed. The runner's own three host tests also pass.

Signed-in ABS visual checks confirm the Warm Vintage Home group, ordinary overflow menu, book rows and stacked-series rows share the preset outline and geometry. Nord Home/menu surfaces were also inspected. Signed-in NV Warm Vintage songs, artists and album list rows show the preset frames; its original Material preset and album grid mode were restored afterward. These are representative checks, not acceptance of every screen in the plan's compliance inventory; dense-row spacing/dividers and the broader popup/full-player audit remain tracked separately. No test interacted with _It_'s progress.

Preference tests cover legacy state, separate backend selections, reopening storage, fallback values, and compatibility switches. Resolver tests cover palette-source independence, unavailable wallpaper colors, registry completeness, and current Classic palette preservation.

Foundation checks completed on 2026-11-28:

- Full GitHub debug unit suite: 735 tests passed.
- Targeted F-Droid theme preference/resolution suite: 7 tests passed.
- Both debug Kotlin variants compiled; GitHub debug APK assembled and installed as an update preserving app data.
- Pixel 10: Navidrome Material/light Settings matched the previous installed build pixel-for-pixel outside system bars.
- Navidrome Classic/dark preference survived a cold restart; ABS retained its independent Material/light selection.
- ABS Classic/dark switching worked while a separate test audiobook continued playing; returning to Material/light worked.
- Switching from ABS to Navidrome stopped audiobook playback and left both media sessions inactive.
- Both backends' original Material/light settings were restored; playback was left stopped.

These checks cover the foundation, not future preset screens, all devices, older Android wallpaper fallbacks on hardware, or long-duration background playback.
