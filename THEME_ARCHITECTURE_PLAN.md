# StillShelf themes and styles plan

Status: the main architecture, picker/custom colors, five presets and shared-component implementation are complete, with representative automated and signed-in device checks. Work targets `beta` only. The exhaustive visual compliance sweep in section 6.1 continues with tester feedback on the published v0.9.4-beta.1.

### Beta visual fixes (2026-11-29)

- [x] Prepare the next beta as `0.9.4-beta.2`, version code `145`, above the live F-Droid stable/beta codes `143`/`144`.
- [x] Make ABS/NV portrait rings visible over photos with a shared minimum width/opacity, preserving each preset's card borders and legacy themes.
- [x] Allow the signed-release workflow to build from `beta`, validate beta version names, test both flavors and create a prerelease draft with the existing APK/ZIP asset layout.
- [x] Complete beta.2 review and validation: full unit suites each report 754 tests, zero failures and three skipped; all 18 safe phone UI tests pass. Fix the existing Books test's DataStore scheduler race. Visually confirm home author rings under Nord and Warm Vintage; verify the debug APK contains version `0.9.4-beta.2` / code `145`.
- [x] Isolate Books/Player view-model test preferences from DataStore file I/O; clear Player test view models before resetting Main. Retain failed CI test reports for diagnostics. Production behavior and the unpublished beta.2/code 145 stay unchanged.
- [x] Remove misplaced external sheet outlines from the shared wrapper used by ABS Speed/Timer/Output and NV Output; retain sheet shapes/colors and content-card borders.
- [x] Migrate NV queue track rows to preset card frames while retaining the current-track highlight, actions and immersive styling.
- [x] Migrate Music Radio rows to preset card frames; use spacing instead of thin separators for outlined presets.
- [x] Migrate Downloaded track/album list rows to the same preset card frames and separator rules.
- [x] Match the Downloaded/Music Radio 8 dp outlined-card spacing in shared NV artist, album, song, playlist and internet-radio rows. Preserve legacy separators and section/menu dividers. GitHub debug build/F-Droid Kotlin compilation pass; visually verify artist and album list spacing on the development phone.
- [x] Apply the same 8 dp spacing policy to ABS book/author/genre/facet lists, search, series and downloads; remove doubled gaps where both the list and its divider supplied spacing. Existing ABS entity, chapter/bookmark and podcast rows already use the shared divider. Preserve Classic/Material spacing and settings/menu separators.
- [x] Build the final spacing update for GitHub debug and compile F-Droid Kotlin; visually check ABS Books and Authors on the Pixel, with playback stopped. Remove the duplicate NV Albums page separator in addition to its shared row spacing.
- [x] Outline NV artist portraits, including fallback portraits, through the shared preset border resolver without framing download badges.
- [x] Visually verify Warm Vintage on the connected Pixel development phone: ABS Speed/Timer/Output, NV queue plus nested Output, Music Radio, Downloaded track rows and home artist portraits. No ghost frames or redundant radio/download separators remain on these screens. ABS stayed paused at 4:15; _It_ was not opened. Changes use shared preset rules for Midnight/Nord/Warm Vintage; the exhaustive visual matrix remains separate.
- [x] Validate the final batch: GitHub debug APK and Android test APK assemble, F-Droid Kotlin compilation passes, 22 theme unit tests pass per flavor, and all 18 safe phone UI tests pass with the app and preference hash retained.

### Current continuation (2026-11-29)

- [x] Reconcile completed architecture, preference migration and picker work with the existing implementation/tests instead of restarting it.
- [x] Give settings groups their own semantic role in both backends, rather than silently using ordinary card corners.
- [x] Keep intentionally transparent Nord frames unfilled, without a shadow darkening their center.
- [x] Choose system-bar icon contrast from the actual backdrop, including dark/custom lyrics windows; react to live palette changes.
- [x] Keep Classic/Material custom-color rows readable when page and panel brightness differ, preserving their normal legacy appearance.
- [x] Pass the full GitHub unit suite (752 tests), final targeted F-Droid theme/preference/lyrics checks (32 tests), and both debug builds.
- [x] Recheck lint against the pre-theme baseline: 360 existing errors / 71 warnings; no additional finding IDs or locations.
- [x] Complete the expanded device suite: 13 tests pass, including compact viewports/large text, all-preset opposing custom contrast, transparent frames and live lyrics-window icon colors. App/preferences retained; all five host-runner safety tests pass.
- [x] Verify signed-in playback through appearance changes on ABS and NV, backend isolation, stopping audio at backend selection, and cold restart. Restore both backends to Nord / System / Theme colors and leave playback stopped.
- [x] Remove the perpetual frame subscription for paused/plain lyrics, discovered by the new real-component window test; retain interpolation for playing synced lyrics.

Live playback used _Desperation_ on ABS and a music track on NV. _Desperation_ advanced from approximately 2:55 to 3:42 during the authorized playback check; its progress was not reset. _It_ was never used or modified. The final device test updates the app in place and verifies the preference hash; it does not clear data or uninstall.

The application intentionally locks its main activity to portrait. Preserve that existing policy: short/wide viewport tests exercise the shared settings component's constrained/resizable layout, rather than enabling app-wide landscape as part of themes. The exhaustive per-screen visual acceptance matrix in section 6.1 remains the follow-up beta sweep, separate from completing the shared architecture and representative development checks.

### Completed player/overlay checkpoint (2026-11-28)

The previous session stopped after this checkpoint at the user's request. Work resumed on 2026-11-29. Core architecture, preferences and the initial shared UI migration are implemented; current validation and the separate section 6.1 acceptance sweep remain tracked below. No release is authorized by this checkpoint.

- [x] Add semantic control, full-player panel, dialog and sheet shapes to each preset definition.
- [x] Apply those roles to the full-player/queue/lyrics panels and representative playback controls, retaining immersive contrast and Classic/Material geometry.
- [x] Route all 80 standard alert dialogs, 9 modal bottom sheets and 3 remaining native dropdowns through shared adapters; preserve confirmation/dismissal actions, sheet state, gestures and insets.
- [x] Supply one immutable resolved theme at the root; correct custom background/surface contrast in player labels and system-bar icon selection.
- [x] Include navigation styling in preset previews, group radio selections and exclude decorative preview headings from accessibility labels.
- [x] Validate 748 GitHub unit tests, 20 targeted F-Droid preference/theme tests, and both debug APK builds.
- [x] Compare lint with detached pre-theme beta commit `b7fc3d1`: both report 360 errors / 71 warnings. No new code finding; only the externally reported available Gradle version differed between runs. Existing lint failures remain a separate repository issue.
- [x] Finish the final device suite: 10 UI tests pass, including all-preset dialog actions, sheet Back dismissal and fixture music-player transport/custom contrast. The installed app/preferences are retained.
- [x] Spot-check the signed-in paused _Desperation_ player and speed sheet under Nord; dismiss without changing speed, progress or playback.

Next: use tester issue lists to work through the compliance inventory, including Flat/Buttons/Slim player-tool variants and dense list spacing. Frosted glass remains deferred. Do not restart completed foundation or picker work, and never alter _It_'s progress. Preserve the existing portrait activity policy; constrained component tests do not imply landscape support for the entire app.

## Goal

Give Audiobookshelf (ABS) and Navidrome (NV) distinctive, coordinated themes. Presets should change the app's visual character through typography, shapes, surfaces, backgrounds, mini-player treatment, and navigation appearance—not merely recolor the same interface.

Establish an extensible architecture first. Adding a future theme should primarily require a theme definition and previews, rather than edits throughout individual screens. Major layout changes may still need specific components; the architecture should not promise arbitrary layouts through tokens alone.

## Confirmed direction

- [x] Support both ABS and NV as first-class backends.
- [x] Save appearance choices separately per backend.
- [x] Use a dedicated **Appearance → Themes & styles** page.
- [x] Show preset preview cards with a selected border and checkmark.
- [x] Keep display mode (System / Light / Dark) independent from preset choice.
- [x] Offer Theme colors / Wallpaper colors / Custom colors as independent color sources.
- [x] Reveal color controls when Custom colors is selected.
- [x] Make previews reflect the selected display mode and color source.
- [x] Preserve current appearances and existing user preferences.
- [x] Defer frosted glass and real backdrop blur.
- [x] Choose the initial presets: Classic, Material, Midnight, Nord, and Warm Vintage.
- [x] Keep existing screen layouts initially; allow distinctive player and navigation styling without breaking interactions.
- [x] Apply theme selections immediately, with no Apply button.
- [x] Expose custom accent, background, and surface colors.
- [x] Give Midnight a coordinated, crisp white light-mode counterpart.
- [x] Establish the initial preset specifications from the agreed references and rendered light/dark previews; refine visual acceptance through beta testing.

Screenshots supplied by the user are flexible inspiration, not exact specifications. Adapt their ideas to StillShelf's content, accessibility, and existing interactions. Visual creativity is welcome, while preserving reliable navigation and playback behavior. More substantial layout changes may be proposed later; they are not part of the initial scope.

## Original code: starting points

- `ui/StillShelfApp.kt` applies a shared `StillShelfTheme` around backend navigation.
- `ui/theme/Theme.kt` resolves light/dark/system, colors, system bar appearance, and the current Material styling flag.
- `ui/screens/AppAppearanceViewModel.kt` already exposes backend-specific appearance state.
- `core/datastore/SessionPreferences.kt` persists separate appearance preferences for ABS and NV.
- Both backend Settings screens originally contained their own Appearance controls; they now share the Themes & styles page.
- Many screens already consume `MaterialTheme.colorScheme` and typography.
- Explicit corner radii and other styling are scattered through screens and components. These need an initial migration into shared semantic styles.
- Shared `MiniPlayerBar` and ABS `RootScaffold` provide useful integration points; NV also has its own player/navigation styling that must be covered.
- The current Material toggle mixes wallpaper-derived colors with surface treatment. These responsibilities must be separated carefully.

Paths above are relative to `app/src/main/java/com/stillshelf/app/`.

## 1. Define the visual contract

- [x] Inventory shared components and backend-specific equivalents: cards, settings groups, list rows, menus, dialogs, mini-players, full players, and navigation.
- [x] Complete the initial shared-component styling audit; retain the exhaustive screen-by-screen follow-up in section 6.1.
- [x] Distinguish meaningful exceptions, such as artwork framing and playback-specific controls, from styling that should follow the theme.
- [x] Define a small, explicit theme contract covering:
  - Colors and contrasting foreground colors.
  - Typography roles and font families/weights.
  - Semantic shapes for cards, groups, artwork, controls, mini-player, and navigation.
  - Surface/background treatment, borders, and elevation.
  - Mini-player and navigation presentation variants where tokens alone are insufficient.
- [x] Keep touch targets, readable text scaling, and content behavior independent of decorative choices.
- [x] Prefer bundled definitions and existing Compose capabilities first; justify any new dependency.

## 2. Build the shared theme architecture

- [x] Introduce stable preset IDs and a central registry of theme definitions (Classic and Material foundation).
- [x] Represent preset, display mode, color source and custom colors as separate preferences.
- [x] Resolve those preferences into one immutable theme specification at the app root.
- [x] Map standard roles into Material colors, typography, and shapes; provide additional semantic styles through a shared Compose theme API.
- [x] Separate preset surface treatment from dynamic wallpaper color resolution; retain compatibility for the existing toggle until the picker replaces it.
- [x] Define color precedence: a chosen color source replaces palette roles while preserving the preset's shapes, typography, and presentation.
- [x] Ensure Wallpaper colors changes color only; it must not silently switch the selected preset.
- [x] Resolve every supported preset in light and dark modes, including automatic system changes.
- [x] Use explicit, limited presentation variants for genuinely different components; avoid scattered checks such as `if (preset == ...)` in screens.
- [x] Keep platform status/navigation bar icons legible against the resolved surfaces, with live lyrics-window coverage.
- [x] Document the contract and the process for adding a theme.

## 3. Preserve preferences and defaults

- [x] Store separate preset and color-source selections for ABS and NV using the existing preferences infrastructure.
- [x] Migrate existing Material on/off and light/dark/system settings without changing the user's current look.
- [x] Preserve the current Material-on behavior on devices without wallpaper-color support.
- [x] Provide safe defaults for fresh installs, unknown preset IDs, and malformed saved color values.
- [x] Define an explicit fallback when wallpaper colors are unavailable.
- [x] Provide Reset to defaults for the current backend only.
- [x] Ensure switching backends restores that backend's own selection immediately.

## 4. Create the Themes & styles page

- [x] Reuse one page implementation for both backends, parameterized by backend identity and preference actions.
- [x] Replace duplicated Appearance theme controls with an entry to this page; retain unrelated controls such as Immersive Player in an appropriate location.
- [x] Show a responsive preview grid with preset names and accessible selection state.
- [x] Build previews from the same resolved definitions used by the real UI.
- [x] Include a small card/list, typography sample, mini-player, and navigation sample where space permits.
- [x] Show System / Light / Dark controls and the three color-source choices.
- [x] Implement custom accent, background, and surface colors with derived readable foregrounds and contrast validation.
- [x] Apply selections immediately, without an Apply button; retain an easy reset.
- [x] Handle compact/constrained screens and large fonts; preserve portrait policy and expose selectable radio semantics, labels and pinned navigation. Manual TalkBack traversal remains in the follow-up acceptance sweep.

## 5. Design genuinely distinct presets

The initial set is Classic, Material, Midnight, Nord, and Warm Vintage. The directions below guide visual design; exact treatments remain open. Frosted glass is deferred.

| Candidate | Intended personality | Visual differences to explore |
| --- | --- | --- |
| Classic | Familiar StillShelf | Preserve the existing non-Material appearance and behavior. |
| Material | Soft and contemporary | Rounded surfaces, coordinated tonal containers, pill-like player/navigation treatment; wallpaper colors remain a separate choice. |
| Midnight | Crisp, minimal, high contrast | Black dark-mode background with a coordinated crisp white light counterpart; restrained borders/elevation, tighter geometry, stronger type hierarchy, compact-looking player without smaller touch targets. |
| Nord-inspired | Quiet and structured | Muted surfaces, orderly outlined cards, medium radii, calm typography and restrained navigation. Establish its own identity beyond its palette. |
| Warm vintage | Editorial and tactile | Serif headings where appropriate, paper/ink-inspired surfaces, squarer cards, distinct player/control framing. |
| Frosted glass | Deferred | Translucent layered surfaces and real backdrop treatment, with performance and older-device fallbacks. |

- [x] Use the user-provided references and rendered light/dark previews to establish the initial five presets.
- [x] Specify the shape, type, background, mini-player, and navigation behavior of each approved preset.
- [x] Check that each remains recognizable when using the same custom accent color (geometry, typography, and player surface roles differ independently).
- [x] Keep Classic and Material compatible with their current appearances during migration.
- [x] Do not list Frosted glass as available until its implementation delivers the promised effect.

## 6. Migrate components once

- [x] Complete the initial shared-component audit of bespoke surfaces, settings groups, menus and dialogs. Shared Card consumers use a common adapter; standard Material shapes come from each preset. Per-screen visual acceptance remains in section 6.1.
- [x] Migrate the ABS mini-player and navigation/home controls.
- [x] Migrate the NV mini-player and navigation/home controls, preserving its current playback interactions.
- [x] Cover full-player surfaces and controls on both backends.
- [x] Migrate shared card/row/menu/dialog surfaces used by major Home, Library, Search, detail, queue, downloads, statistics and Settings screens; retain bespoke exceptions in the follow-up inventory.
- [x] Record remaining fixed styling and intentional exceptions for the systematic visual sweep.
- [x] Keep changes focused; avoid rewriting backend data, playback, or navigation logic to achieve visual styling.
- [x] Verify a new preset can be added without editing the migrated screens.

### 6.1 Theme compliance inventory — follow-up sweep

Added at the user's request during device feedback. Finish the architecture milestones, then work through this inventory one area at a time on **both ABS and NV**. Shared implementation coverage is separate from visual acceptance: a migrated component does not mean every screen using it has passed device review. Keep adding discoveries here rather than fixing isolated screenshots without tracking their shared source.

Status: **implemented** means code exists; **in progress** means the component migration or consumer audit is incomplete; **pending** means further inspection or migration is needed. All device acceptance boxes below remain open until the full area has been reviewed deliberately.

Checkpoint evidence (2026-11-28): 748 GitHub unit tests pass; 16 targeted theme tests pass per flavor; both debug Kotlin variants compile. Seven safe phone UI tests pass, including preset borders across all card container types, real book-row actions and custom surface-text contrast. Warm Vintage ABS Home/menu/book-list/stacked-series framing and Nord Home/menu surfaces have been visually inspected. This does not close the cross-preset, two-backend acceptance matrix below.

Additional device coverage: Warm Vintage NV songs, artists and album list rows show consistent preset outlines. The original NV Material preset and album grid mode were restored afterward. Check row spacing and redundant legacy dividers during the later polish pass, particularly on dense artist/album lists; this checkpoint establishes framing, not final acceptance of every list layout.

First tester issue batch (2026-11-29), authorized after the main implementation:

- [x] ABS player Buttons: remove the redundant group frame; keep the preset outline on each button.
- [x] ABS player Flat: leave both the group and individual tool backgrounds unframed. Dock keeps its panel frame.
- [x] Non-immersive ABS play/pause: use the selected preset's control outline, preserving immersive and legacy styling.
- [x] Replace redundant chapter/bookmark/series/genre/download/search list separators with spacing for outlined presets; retain legacy and menu/settings-section separators.
- [x] Give podcast show/episode rows the common preset card treatment and circular author portraits the preset outline without changing their crop.
- [x] Finish the batch's automated and signed-in phone checks before merging to beta: both debug flavors build; 20 theme unit tests pass per flavor; all 15 safe phone UI tests pass on the final APK. Visually inspect Warm Vintage Flat/Buttons/Dock, Nord Buttons, Midnight Flat, chapter gaps, podcast show/episode frames and circular author outlines. Preserve saved preferences during installation.
- [ ] Look for the same unwanted group-frame pattern elsewhere across ABS/NV and presets during the section 6.1 sweep. Review each container's meaning rather than removing every outline globally.

This batch leaves ABS on Warm Vintage / System / Theme colors with Flat tools, matching the tester's starting choices. _Desperation_ was briefly resumed through its Home Continue Listening tile during navigation, then paused at approximately 4:15; no progress reset was performed. _It_ was never opened or modified. The final app update was installed in place, with a verified private backup and unchanged preference hash during instrumentation.

Pre-beta review follow-up:

- [x] Resolve ABS player foregrounds against their actual composited backdrop for Flat/Buttons/Dock and play/pause, including opposite custom brightness and mid-gray surfaces.
- [x] Make the shared ABS/NV custom editor inherit the root's wallpaper-aware palette; keep untouched fields current without discarding editing drafts. Use page ink for page labels and a themed panel for the color fields.
- [x] Pass 22 targeted theme unit tests per distribution flavor and assemble both debug APKs.
- [x] Complete the expanded phone regression suite: all 18 tests pass, including the actual ABS player across five presets, three tool styles and three custom palettes, plus the shared editor on both backends. Inspect black/white/mid-gray player captures; app/preferences retained and no real playback started.

| Area and source (relative to `app/src/main/java/com/stillshelf/app/`) | Current coverage / remaining work | ABS device acceptance | NV device acceptance |
| --- | --- | --- | --- |
| Standard filled cards — `ui/theme/ThemedCard.kt` | Implemented; audit in progress replaces faint decorative border overrides with preset outlines. Preserve explicit warning/state borders through a semantic override. | [ ] | [ ] |
| Outlined cards — `absstats/AbsStatisticsScreen.kt`, `AbsStatisticsSettings.kt` | In progress: use `ThemedOutlinedCard` so history, annual summaries and settings follow the same preset frame. | [ ] | N/A |
| Settings groups, Themes & styles preset group | Implemented; check all sections, nesting, container colors, borders and long labels. | [ ] | [ ] |
| Home library/category menu block — `MainScreens.kt`, `navidrome/NavidromeScreens.kt` | In progress: stop weak legacy decorative borders from overriding preset framing. | [ ] | [ ] |
| Books and stacked series in list mode — `MainScreens.kt` (`BookListItem`, `SeriesStackListItem`) | In progress: custom row containers now share card shape, background, outline and elevation. Verify cover stacks, download progress and overflow actions. | [ ] | N/A |
| Authors, narrators, genres, series and generic entity lists — `FacetDetailScreens.kt`, `MainScreens.kt` | In progress: migrate custom whole-row containers; inspect previously framed Card consumers too. | [ ] | N/A |
| Collections, playlists, series/author details and search result rows | Existing Card consumers migrated; pending whole-screen review, particularly grid artwork versus actual card frames. | [ ] | [ ] |
| Bookmarks and downloaded content list rows | In progress: include active bookmark styling and download indicators; verify list/grid switching. | [ ] | [ ] |
| Albums, artists, playlists, tracks and internet-radio rows — `NavidromeScreens.kt` | In progress: migrate custom rows; retain current-track markers, active backgrounds, download badges and all actions. Music-radio generator rows still need review. | N/A | [ ] |
| Home shelves / Continue Listening / Listen Again / recent albums | Existing Card/cover helpers cover some items. Pending complete shelf review: contrast, clipping, border consistency and scroll behavior. | [ ] | [ ] |
| Grid tiles and stacked artwork across browse/detail/download screens | Pending: distinguish actual tile containers from artwork/sequence badges; do not add redundant frames around every image. Preserve cover aspect ratios. | [ ] | [ ] |
| Book/episode details, chapter lists and player chapter/bookmark sheets | In progress: shared custom card frames with meaningful active-row colors retained. Verify tabs, descriptions, long titles and enabled actions. | [ ] | N/A |
| Listening statistics cards, metrics and history panels — `scrobbling/`, `absstats/` | In progress: Surface-based panels and outlined cards join the shared card contract. Charts/tooltips require their own review. | [ ] | [ ] |
| Server/library selection — `ui/screens/auth/` | In progress: migrate Surface-based panels; preserve active-server state. Review server-management settings separately; do not change accounts during visual QA. | [ ] | [ ] |
| Overflow menus — `ui/components/AppMenus.kt` | In progress: shared ordinary and field-anchored popup menus get preset geometry, opaque surfaces, outlines and elevation. Includes the reported Home menu. Retain explicit immersive-player contrast overrides. | [ ] | [ ] |
| Remaining native dropdowns and backend-specific popup menus | Pending: two direct `DropdownMenu` consumers in `absstats/AbsStatisticsScreen.kt` (library/year selectors) and one in `scrobbling/ListeningTrendsScreen.kt`; review these alongside player-specific menus before deciding whether to use the shared menu component. | [ ] | [ ] |
| Warning windows and destructive-action confirmations | Pending: explicitly include the reported **Reset Book Progress?** window (`MainScreens.kt`, `ResetBookProgressConfirmationDialog`), shared `ui/components/ActionConfirmation.kt`, finish/unfinish, delete/remove, clear queue/cache/history, disconnect and overwrite prompts. Check preset outline, shape, surface, typography, scrim and action colors; preserve warning meaning, Cancel/default focus and confirmation behavior. Never confirm destructive actions merely to test styling. | [ ] | [ ] |
| Other dialog/popup windows — every app-owned type | Pending: all `AlertDialog`, `BasicAlertDialog`, custom `Dialog` and `Popup` consumers, including add/edit/rename, download/update, server/login/connection/error, permission explanations, scrobbling/statistics/album chooser, custom-color and player controls. Review outer shell, content groups, keyboard, scrolling, focus, dismissal and contrast. Include new discoveries even when the window is not a card or menu. | [ ] | [ ] |
| Bottom sheets and their content panels | Pending: queue, playlist, timer/speed/output, lyrics and customization. Frame content panels appropriately; drag handles and chips are not cards. | [ ] | [ ] |
| Mini-player, floating Home, pinned headers and navigation | Implemented; pending final cross-preset acceptance, landscape/large text and scrolled-header comparisons. | [ ] | [ ] |
| Full-player surfaces, transport/tool panels and immersive backgrounds | Partial. Pending careful audit of bespoke Surface/Box panels and art-derived contrast overrides; do not blanket-convert transport buttons into cards. | [ ] | [ ] |
| Lyrics, queue, output-device selection, sleep timer, playback speed | Partial output-row framing in progress; remaining chrome/readability audit pending. Preserve selected/synced/current states. | [ ] | [ ] |
| Podcasts — `ui/screens/podcasts/` | Settings Card consumers implemented; episode/chapter rows and show panels in progress. Review show/episode list/grid/download variants. | [ ] | N/A |
| Loading, offline, stale-cache, error and empty states | Preserve meaningful warning colors/borders. Pending screen-by-screen review; don't replace warnings with decoration. | [ ] | [ ] |
| Buttons, chips, icon backgrounds, toggles, dividers, text fields and artwork badges | Pending separate control audit. These need appropriate control/artwork roles, not indiscriminate card frames. | [ ] | [ ] |

For each area:

- [ ] Inspect all consumers and record additional fixed styling here.
- [ ] Fix through a shared semantic component/style wherever possible; avoid per-preset conditions in screens.
- [ ] Review Classic and Material for preserved legacy appearance, including Material wallpaper colors.
- [ ] Review Midnight, Nord and Warm Vintage in light/dark, then one custom palette and wallpaper colors.
- [ ] Check long text, large fonts, accessible labels, clipping, scroll behavior and touch targets.
- [ ] Verify click/long-press/selection/disabled/download/playback behavior using safe fixtures or another book; never alter _It_.
- [ ] Mark ABS and NV independently, attach reproduction details/screenshots for findings, and keep unfinished items visible.
- [ ] Run appropriate host tests, both-flavor builds and safe direct device tests before merging the checkpoint into `beta`.

Intentional exceptions to review, not automatically restyle: actual cover art, circular artist portraits, small sequence/download badges, chart marks/tooltips, drag handles, active-track markers, immersive contrast overlays, backend-selection illustrations, and Android-owned notification/lock-screen/Auto UI. App-owned containers around them should still follow their relevant theme roles.

Confirmed exception: the two illustrated backend-selection cards (`ProductModeScreens.kt`, `BackendSelectionCard`) retain their original gradient, rounded shape and border-free treatment. The user prefers their original presentation; a preset's smaller outer frame must not surround their rounded inner artwork. This exception applies only to these two chooser cards, not ordinary Home/settings/library cards.

Popup discovery starting points: `ui/components/ActionConfirmation.kt`, `MainScreens.kt`, `FacetDetailScreens.kt`, `NavidromeScreens.kt`, `StillShelfApp.kt`, `DiagnosticLogsSettings.kt`, auth screens, podcast episode details, `absstats/AbsLocalHistoryControls.kt`, and the scrobbling settings/connection/history/album chooser screens. Do a final source search for dialog/popup/menu/sheet consumers rather than assuming these starting points are exhaustive. Android-owned permission/install/system dialogs remain controlled by Android; inspect only app-owned explanations and surrounding UI.

## 7. Validation and regression checks

- [x] Add focused tests for theme resolution, backend isolation, preference migration, fallback values, and color-source precedence.
- [x] Check representative screenshots across ABS/NV, presets, light/dark modes and color sources; exhaustive screen acceptance remains separate.
- [x] Verify representative contrast, large fonts, accessible labels, selection indicators and touch targets through component/device tests; manual TalkBack testing remains pending.
- [x] Check live switching while playback continues, plus process restart and backend switching.
- [x] Inspect representative system bars, dialogs, artwork backgrounds, lyrics and long text for readability.
- [x] Test on a real device; validate scrolling/transitions and remove the unnecessary paused/plain-lyrics frame loop. Formal performance profiling remains outside this checkpoint.
- [x] Run relevant unit tests and compile/build both GitHub and F-Droid flavors.
- [x] Compare lint results against the existing baseline rather than introducing unrelated cleanup.
- [x] Preserve application ID, signing, release workflows, and flavor-specific updater behavior.

## 8. Suggested delivery sequence

- [x] **Architecture milestone:** agree on the contract; implement registry/resolver, preference migration, and Classic/Material compatibility.
- [x] **UI milestone:** add the shared selection page, accurate previews, display modes, color sources, and reset.
- [x] **Personality milestone:** migrate shared component styling and deliver a small approved set of distinct new presets across both backends.
- [x] **Development coverage milestone:** complete the initial source audit, representative device/accessibility checks and regression validation. This completes the main implementation plan, not the exhaustive visual acceptance matrix.
- [ ] **Beta visual acceptance milestone:** work through section 6.1 and tester issue lists across both backends, including manual TalkBack checks and the deferred grouping outlines.
- [ ] **Later milestone:** investigate and implement frosted glass independently.

Use focused feature branches from synchronized `beta` for this work, merge validated changes back into `beta`, and build beta releases from `beta` only. Do not publish a release as part of this plan without a subsequent implementation/release instruction.

## Beta rollout and tester feedback

The user is the sole beta tester and has a dedicated device for this work. They will report visual issues, bugs, and regressions directly; use those reports to guide focused fixes and subsequent beta builds.

The connected phone is authorized for development testing. **Do not use _It_ (read by Steven Weber) for testing or alter its progress:** the user is actively listening to it. Use another title, such as _Desperation_, for playback experiments.

- [x] Choose beta-first delivery to protect stable users' daily usage.
- [x] Confirm the user as sole beta tester on their dedicated testing device.
- [ ] Synchronize remote `beta` before each new feature or fix branch; preserve any existing beta work.
- [ ] Follow the existing beta version naming and increment rules, with GitHub releases marked as prereleases.
- [ ] First beta milestone: shared architecture and Classic/Material migration, checking saved preferences and current appearances.
- [ ] Next beta milestone: Themes & styles page and the approved new presets across ABS and NV.
- [ ] Give each beta a short testing checklist and identify what changed, what remains unfinished, and any known issues.
- [ ] Ask the user to test backend switching, theme persistence, light/dark modes, custom colors, navigation, mini-player/full-player interactions, and playback while changing themes.
- [ ] Record reported issues with preset, backend, display mode, reproduction steps, and screenshots when useful; fix and verify in focused branches.
- [ ] Keep stable `main` releases and the independent F-Droid repository on stable distribution; verify prereleases remain excluded from their update selection.
- [ ] Promote the tested work to `main` only after explicit user approval and satisfactory beta validation. Do not automatically publish stable releases from beta milestones.

## Completion criteria

- [x] Existing users retain their appearance after updating.
- [x] ABS and NV can retain different selections.
- [x] Presets differ visibly in geometry, typography, surface treatment, player, and navigation—not only color.
- [x] Display mode and color source operate independently and predictably.
- [x] Adding a preset normally requires a new definition, registry entry, and preview/validation coverage rather than screen edits.
- [x] Both debug distribution flavors build and their relevant tests pass; representative playback survives theme changes. The signed-in phone runs GitHub debug; F-Droid device-update acceptance remains part of release testing.

## Decisions confirmed by the user

| Topic | Decision |
| --- | --- |
| Initial presets | Classic, Material, Midnight, Nord, and Warm Vintage. |
| Layout scope | Retain existing screen layouts initially. Give player and navigation components distinctive styling while preserving their interactions. Attractive visual changes are welcome when they fit the app and remain reliable. |
| Application | Apply selections immediately; no Apply button. |
| Custom colors | Accent, background, and surface, with readable derived foreground colors. |
| Midnight light mode | Coordinated, crisp white counterpart. |
| Screenshot references | Inspiration rather than fixed specifications; adapt designs to StillShelf. |
| Authorization | User authorized starting implementation on 2026-11-28, with beta synchronized to main first. Release and stable promotion still require subsequent instructions. |

## Remaining design work before coding

- [x] Review the user's Midnight, Nord, Warm Vintage, and future Frosted Glass references.
- [x] Specify and compare initial versions of all five presets across light and dark modes, including player and navigation styling.
- [x] Confirm the designs remain distinctive with identical custom colors and existing screen layouts (shared semantic styles and automated tests).

## Visual references supplied by the user

These observations capture visual direction, not requirements to reproduce another app. Adapt or omit treatments when they conflict with StillShelf's usability, architecture, or reliable interactions. The references do not authorize implementation.

| Preset | Reference cues | StillShelf interpretation and constraints |
| --- | --- | --- |
| Midnight (Image 1) | Black background, fine outlined rectangular rows, restrained corners, technical/monospaced typography, understated compact player. | Explore crisp outlines and a strong typographic identity. Improve text contrast and clarity substantially over the reference; do not reproduce its dim labels or tiny text. Keep accessible touch targets and create the agreed crisp white light counterpart. Disc/vinyl decoration is optional. |
| Nord (Image 2) | Calm blue surfaces, generous whitespace, soft depth, circular artwork, rounded queue panel, clean type and controls. | Explore soft layered surfaces and spacious, calm styling. Do not require circular cropping of book or album covers; preserve readable artwork. Initial scope retains existing layouts. No real blur dependency is required for Nord. |
| Warm Vintage (Image 3) | Cream and rust colors, strong framing, tactile radio-inspired details, prominent titles and warm contrasting panels. | Explore editorial headings, framed artwork/cards and distinctive player/control styling. Keep actual cover art and familiar playback actions. A literal radio illustration, simulated knobs, or replacement player layout is optional future exploration rather than an initial requirement. Personality must survive custom palette overrides. |
| Frosted Glass (Image 4; later) | Translucent floating panel, fine luminous border, rounded geometry, background visible through the player, clear foreground controls. | Retain as a later rendering reference. Real backdrop treatment needs its own feasibility, contrast, performance, and compatibility work. Do not replace StillShelf controls with platform-specific symbols or unrelated functions from the example. |

- [ ] Evaluate each direction using StillShelf content from both ABS and NV, including long titles and non-square book covers.
- [ ] Preserve the hierarchy and visual personality when users override accent, background, and surface colors.
- [ ] Avoid textures, gradients, decoration, or animation that reduces legibility or scroll performance.
- [ ] Capture approved visual specifications before starting app code; screenshots remain inspiration rather than fixed acceptance images.

## Reference

- User-provided Themes & styles mockup: two-column preset cards, display mode, and color-source controls.
- Levyra documents both appearance presets and broader skins: https://github.com/LUC4N3X/Levyra-deepsound
- Compose blur compatibility: https://developer.android.com/reference/kotlin/androidx/compose/ui/Modifier

This document began as a planning artifact and now tracks implementation progress. Foundation details and migration coverage are documented in `docs/theme-architecture.md`. No release is implied by checked implementation items; exhaustive beta visual acceptance, hardware coverage beyond the development phone and later milestones remain outstanding.
