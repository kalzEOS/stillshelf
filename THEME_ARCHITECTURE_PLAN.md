# StillShelf themes and styles plan

Status: foundation, picker/custom colors, Midnight, Nord, Warm Vintage, and shared component styling are implemented in tested milestones targeting `beta` only. Signed-in backend integration checks and the remaining styling audit are pending; no beta release has been published.

### Latest checkpoint and stopping point

At the user's request, stop after the player/overlay checkpoint; **the full main plan is not yet declared complete**. Work remains in the coverage/accessibility/device matrix and section 6.1. No release is authorized by this checkpoint.

- [x] Add semantic control, full-player panel, dialog and sheet shapes to each preset definition.
- [x] Apply those roles to the full-player/queue/lyrics panels and representative playback controls, retaining immersive contrast and Classic/Material geometry.
- [x] Route all 80 standard alert dialogs, 9 modal bottom sheets and 3 remaining native dropdowns through shared adapters; preserve confirmation/dismissal actions, sheet state, gestures and insets.
- [x] Supply one immutable resolved theme at the root; correct custom background/surface contrast in player labels and system-bar icon selection.
- [x] Include navigation styling in preset previews, group radio selections and exclude decorative preview headings from accessibility labels.
- [x] Validate 748 GitHub unit tests, 20 targeted F-Droid preference/theme tests, and both debug APK builds.
- [x] Compare lint with detached pre-theme beta commit `b7fc3d1`: both report 360 errors / 71 warnings. No new code finding; only the externally reported available Gradle version differed between runs. Existing lint failures remain a separate repository issue.
- [x] Finish the final device suite: 10 UI tests pass, including all-preset dialog actions, sheet Back dismissal and fixture music-player transport/custom contrast. The installed app/preferences are retained.
- [x] Spot-check the signed-in paused _Desperation_ player and speed sheet under Nord; dismiss without changing speed, progress or playback.

Resume with: reconcile completed architecture/preferences checkboxes below against their existing tests, finish remaining main-plan validation (including landscape and signed-in playback/theme switching), then continue the compliance inventory with tester issue lists. Frosted glass remains deferred. Include the Flat/Buttons/Slim player-tool variants and dense list spacing in the polish sweep. Do not restart completed foundation or picker work, and never alter _It_'s progress.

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
- [ ] Finalize each preset's visual specification before implementation.

Screenshots supplied by the user are flexible inspiration, not exact specifications. Adapt their ideas to StillShelf's content, accessibility, and existing interactions. Visual creativity is welcome, while preserving reliable navigation and playback behavior. More substantial layout changes may be proposed later; they are not part of the initial scope.

## Existing code: starting points

- `ui/StillShelfApp.kt` applies a shared `StillShelfTheme` around backend navigation.
- `ui/theme/Theme.kt` resolves light/dark/system, colors, system bar appearance, and the current Material styling flag.
- `ui/screens/AppAppearanceViewModel.kt` already exposes backend-specific appearance state.
- `core/datastore/SessionPreferences.kt` persists separate appearance preferences for ABS and NV.
- Both backend Settings screens currently contain their own Appearance controls.
- Many screens already consume `MaterialTheme.colorScheme` and typography.
- Explicit corner radii and other styling are scattered through screens and components. These need an initial migration into shared semantic styles.
- Shared `MiniPlayerBar` and ABS `RootScaffold` provide useful integration points; NV also has its own player/navigation styling that must be covered.
- The current Material toggle mixes wallpaper-derived colors with surface treatment. These responsibilities must be separated carefully.

Paths above are relative to `app/src/main/java/com/stillshelf/app/`.

## 1. Define the visual contract

- [ ] Inventory shared components and backend-specific equivalents: cards, settings groups, list rows, menus, dialogs, mini-players, full players, and navigation.
- [ ] Audit fixed colors, corner radii, fonts, backgrounds, borders, and elevations.
- [ ] Distinguish meaningful exceptions, such as artwork framing and playback-specific controls, from styling that should follow the theme.
- [ ] Define a small, explicit theme contract covering:
  - Colors and contrasting foreground colors.
  - Typography roles and font families/weights.
  - Semantic shapes for cards, groups, artwork, controls, mini-player, and navigation.
  - Surface/background treatment, borders, and elevation.
  - Mini-player and navigation presentation variants where tokens alone are insufficient.
- [ ] Keep touch targets, readable text scaling, and content behavior independent of decorative choices.
- [ ] Prefer bundled definitions and existing Compose capabilities first; justify any new dependency.

## 2. Build the shared theme architecture

- [x] Introduce stable preset IDs and a central registry of theme definitions (Classic and Material foundation).
- [x] Represent preset, display mode, and color source as separate preferences (custom colors deferred).
- [ ] Resolve those preferences into one immutable theme specification at the app root.
- [ ] Map standard roles into Material colors, typography, and shapes; provide additional semantic styles through a shared Compose theme API.
- [x] Separate preset surface treatment from dynamic wallpaper color resolution; retain compatibility for the existing toggle until the picker replaces it.
- [x] Define color precedence: a chosen color source replaces palette roles while preserving the preset's shapes, typography, and presentation.
- [x] Ensure Wallpaper colors changes color only; it must not silently switch the selected preset.
- [x] Resolve every supported preset in light and dark modes, including automatic system changes.
- [ ] Use explicit, limited presentation variants for genuinely different components; avoid scattered checks such as `if (preset == ...)` in screens.
- [ ] Keep platform status/navigation bar icons legible against the resolved surfaces.
- [ ] Document the contract and the process for adding a theme.

## 3. Preserve preferences and defaults

- [x] Store separate preset and color-source selections for ABS and NV using the existing preferences infrastructure.
- [ ] Migrate existing Material on/off and light/dark/system settings without changing the user's current look.
- [ ] Preserve the current Material-on behavior on devices without wallpaper-color support.
- [ ] Provide safe defaults for fresh installs, unknown preset IDs, and malformed saved color values.
- [ ] Define an explicit fallback when wallpaper colors are unavailable.
- [ ] Provide Reset to defaults for the current backend only.
- [ ] Ensure switching backends restores that backend's own selection immediately.

## 4. Create the Themes & styles page

- [x] Reuse one page implementation for both backends, parameterized by backend identity and preference actions.
- [x] Replace duplicated Appearance theme controls with an entry to this page; retain unrelated controls such as Immersive Player in an appropriate location.
- [x] Show a responsive preview grid with preset names and accessible selection state.
- [x] Build previews from the same resolved definitions used by the real UI.
- [ ] Include a small card/list, typography sample, mini-player, and navigation sample where space permits.
- [x] Show System / Light / Dark controls and the three color-source choices.
- [x] Implement custom accent, background, and surface colors with derived readable foregrounds and contrast validation.
- [x] Apply selections immediately, without an Apply button; retain an easy reset.
- [ ] Handle compact screens, large fonts, landscape, and screen readers.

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

- [ ] Prepare and discuss light/dark mockups before finalizing new presets.
- [ ] Specify the shape, type, background, mini-player, and navigation behavior of each approved preset.
- [x] Check that each remains recognizable when using the same custom accent color (geometry, typography, and player surface roles differ independently).
- [ ] Keep Classic and Material compatible with their current appearances during migration.
- [ ] Do not list Frosted glass as available until its implementation delivers the promised effect.

## 6. Migrate components once

- [ ] Finish the audit of bespoke surfaces, settings groups, menus, and dialogs. Shared Card consumers now use a common adapter; standard Material shapes come from each preset.
- [x] Migrate the ABS mini-player and navigation/home controls.
- [x] Migrate the NV mini-player and navigation/home controls, preserving its current playback interactions.
- [ ] Cover full-player surfaces and controls on both backends.
- [ ] Migrate major Home, Library, Search, detail, queue, downloads, statistics, and Settings surfaces.
- [ ] Audit remaining fixed styling and document intentional exceptions.
- [ ] Keep changes focused; avoid rewriting backend data, playback, or navigation logic to achieve visual styling.
- [ ] Verify a new preset can be added without editing the migrated screens.

### 6.1 Theme compliance inventory — follow-up sweep

Added at the user's request during device feedback. Finish the architecture milestones, then work through this inventory one area at a time on **both ABS and NV**. Shared implementation coverage is separate from visual acceptance: a migrated component does not mean every screen using it has passed device review. Keep adding discoveries here rather than fixing isolated screenshots without tracking their shared source.

Status: **implemented** means code exists; **in progress** means the component migration or consumer audit is incomplete; **pending** means further inspection or migration is needed. All device acceptance boxes below remain open until the full area has been reviewed deliberately.

Checkpoint evidence (2026-11-28): 748 GitHub unit tests pass; 16 targeted theme tests pass per flavor; both debug Kotlin variants compile. Seven safe phone UI tests pass, including preset borders across all card container types, real book-row actions and custom surface-text contrast. Warm Vintage ABS Home/menu/book-list/stacked-series framing and Nord Home/menu surfaces have been visually inspected. This does not close the cross-preset, two-backend acceptance matrix below.

Additional device coverage: Warm Vintage NV songs, artists and album list rows show consistent preset outlines. The original NV Material preset and album grid mode were restored afterward. Check row spacing and redundant legacy dividers during the later polish pass, particularly on dense artist/album lists; this checkpoint establishes framing, not final acceptance of every list layout.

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

- [ ] Add focused tests for theme resolution, backend isolation, preference migration, fallback values, and color-source precedence.
- [ ] Check representative screenshots across ABS/NV, presets, light/dark modes, and available color sources.
- [ ] Verify contrast, large fonts, accessible labels, selection indicators, and touch targets.
- [ ] Check live switching while playback continues, plus process restart and backend switching.
- [ ] Inspect system bars, dialogs, artwork backgrounds, lyrics, and long text for readability.
- [ ] Test on a real device; check scrolling and transitions for unnecessary recomposition or rendering costs.
- [ ] Run relevant unit tests and compile/build both GitHub and F-Droid flavors.
- [ ] Compare lint results against the existing baseline rather than introducing unrelated cleanup.
- [ ] Preserve application ID, signing, release workflows, and flavor-specific updater behavior.

## 8. Suggested delivery sequence

- [ ] **Architecture milestone:** agree on the contract; implement registry/resolver, preference migration, and Classic/Material compatibility.
- [ ] **UI milestone:** add the shared selection page, accurate previews, display modes, color sources, and reset.
- [ ] **Personality milestone:** migrate shared component styling and deliver a small approved set of distinct new presets across both backends.
- [ ] **Coverage milestone:** finish screen audits, device checks, accessibility, and regression validation before calling the system complete.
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

- [ ] Existing users retain their appearance after updating.
- [ ] ABS and NV can retain different selections.
- [ ] Presets differ visibly in geometry, typography, surface treatment, player, and navigation—not only color.
- [ ] Display mode and color source operate independently and predictably.
- [ ] Adding a preset normally requires a new definition, registry entry, and preview/validation coverage rather than screen edits.
- [ ] Both distribution flavors behave consistently and playback remains unaffected.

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

This document began as a planning artifact and now tracks implementation progress. Foundation details and migration coverage are documented in `docs/theme-architecture.md`. No release is implied by checked implementation items; device validation and later milestones remain outstanding.
