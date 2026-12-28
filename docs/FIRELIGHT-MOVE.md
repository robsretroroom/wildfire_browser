# Moving Wildfire to Firelight

The list of Wildfire's real screens, the board each one should look like, and the layout or parts of the kit that
draw it, in the order to move them. It belongs to Wildfire only; docs/FIRELIGHT.md is the guide for all four apps.

## How to move a screen

1. Read docs/FIRELIGHT.md first: the kit, the rules, and the table that says which layout draws which board.
2. Open the board on the canvas "Kindling UI rework", page "Firelight — all four apps", and the picture of the layout
   (`FirelightShotsTest` writes it to `build/screens/`; the build prints each picture in its log as `FIREPIC name`).
3. Change only what the screen **draws**. Every focus requester, `onFocus`, `focusProperties`, key handler, long press,
   scroll-into-view and the order of focusable items stay exactly as they are. Where a layout of the kit takes
   `itemModifier` / `rowModifier` / `tabModifier` / `cardModifier` / `keyModifier` / `modifierOf`, pass the app's own
   focus and click modifiers through it, unchanged.
4. If a board seems to need a change in behaviour (another focus order, another button), stop and ask first.
5. Check the screen: its picture in the build next to its board. The `real_…` pictures show the real app.
   Then read the step "Compare the Firelight pictures": only this screen's pictures may have changed. Make them the new
   references in the same commit (docs/FIRELIGHT.md, "Picture comparison").
6. Add the moved screen to `FirelightShotsTest` as `real_<screen>`, drawn by the app's own code with sample data, and
   save its picture as a reference (docs/FIRELIGHT.md, "Moving a real screen").
   Draw it in Light (`real_<screen>_light`) and on an upright phone (`real_<screen>_phone`) too; AMOLED and 4:3 once at the end.
7. A part with no board of its own follows the closest board named in the table below, built only from kit parts and
   `FirePal`. If nothing fits, or it needs a new part, stop and ask first.
8. One screen per commit, so a screen that looks wrong can be undone alone.

## Step 0: the bridge (do this first)

`firelight/wildfire/WildfireBridge.kt` turns Wildfire's palette into the Firelight palette and draws an item the Firelight way:

- Wrap the root once in `ProvideFire { … }`: MainActivity's `setContent`.
- In Kit.kt (`FocusBox`, `HButton`, `HintKey`, `HintBar`, `Toggle`, `SettingRow`, `StatusBar`), replace only the drawing (background, border, shadow, focus ring) with `Modifier.fireItem(focused, …)` and
  the text colours with `onItem(focused)` / `onItemSub(focused)`. Keep every focus and click modifier, in its order.
  After this step every screen already has Firelight's colours, focus and surfaces; the steps below give each screen
  its Firelight layout.

## The screens, in order

| # | Screen | Code today | Board | Layout and parts |
|---|---|---|---|---|
| 1 | Browsing: header, address bar, page sheet, bar | Screens.kt `BrowserScreen`, `TopBar`, `SlimStrip`, `TouchBar`, `BarItem`; Kit.kt `HintBar`, `StatusBar` | Wildfire — Browsing | `FireWildfireHeader`, `FireWildfireSheet`, `FireBottomBar` |
| 2 | Private tab | `TopBar` (the private state) | Wildfire — Private tab | `FireWildfireHeader(isPrivate = true)`, the line at the left of the bar |
| 3 | New tab | Screens.kt `StartPage` | Wildfire — New tab | `FireWildfireStart` |
| 4 | Tabs | Screens.kt `TabsPanel`, `Segment`, `TabCard` | Wildfire — Tabs | `FireWildfireTabs` (the shown Normal/Private is the quiet pill) |
| 5 | Find bar | Screens.kt `FindBar` | Find bar | `FireWildfireFindBar` |
| 6 | Address and suggestions | Address.kt `AddressScreen`, `AddressView`; Screens.kt `BrowseTop(ownField)` | Wildfire — address suggestions | `FireWildfireHeader(editing = true)`, `FireWildfireSuggestions` |
| 7 | Bookmarks, History | Lists.kt `ListWindow`, `BookmarksView`, `HistoryView`, `WindowRow`; Dialogs.kt `SiteIcon`; Bookmarks.kt | Wildfire — Bookmarks, History: only their rows | Windows as before, not the boards' pages: `FireScrim` and `FireDialogCard` 640 wide, ending above the hint bar; `FireWildfireRow`, `fireEdgeFade`, `FireButton` and `FireIconButton` (Quiet) |
| 8 | Downloads | Lists.kt `DownloadsView`; Data.kt `Downloads` | Wildfire — Downloads: only its rows | The same window: a lit ember for done, a coal for failed, the loading line and "Stop" while it runs, "Clear all"; no Share, Open folder or search |
| 9 | Quick menu | Qam.kt `QuickMenu`, `QuickPanel`, `RailButton`, `QRow`, `PageTab`, `ZoomRow`, `QuickTab`, `Tile`, `SliderRow`, `PageTiles`, `WildfireRows`, `NotificationsTab`, `NotifRow`, `MediaCard`, `MediaView`; MainActivity.kt `qamSlide`, `menuMoving` | Hearth's real quick menu (`real_qam`), not the board: the round tabs stay at the right edge | `FireQuickSlide`, `FireQuickMotion`, `FireQuickGrip`, `FireQuickRow`, `FireStepper`, `FireToggleTile` two in a row, `FireBarTrack`; the music card looks like Hearth's own (`real_qam_notifications`), not like `FireMediaCard`; the panel is `fireWildfirePanel`, solid |
| 10 | Dialogs | Dialogs.kt `DialogFrame`, `DialogButton`, `DialogField`, `PickView`, `ConfirmView`, `MessageView`, `TypeView`, `LearnConfirmDialog`; Lists.kt `PasswordsView` (`DTitle` stays for the tour) | Dialog, Picker | `FireScrim`, `FireDialogCard`, `FireRow` with `ember`, `FireButton` (Quiet, Accent). Every question starts on its way out: it deletes something, or a website brought it up |
| 11 | Settings | Settings.kt `SettingsScreen`, `SettingsHome`, `SettingsDetail`, `Setting`, `Swatches`, one function per page; Dialogs.kt `SliderView`; Sounds.kt | Settings — Wildfire, settings pages | `FireSettingsHome` with `WildfireSettingsCards`; `FireSettingsPage`, `FireSettingRow`, `FireAboutPanel` 244 wide as in Hearth. Pages: Privacy, Sites, Hearth, Look and sound, Controls, System (Paul). No phone reference of the cards before kit 28 |
| 12 | Licences | Dialogs.kt `LicencesDialog`, `LicencesView` | Hearth's own dialog, 640 wide, not the board's page (few licences) | `DialogFrame` 640 wide: NOTICE.md, LICENSE, then the MPL; `fireEdgeFade` |
| 13 | Crash | Dialogs.kt `CrashDialog`, `CrashView`, Crash.kt | Crash screen | `FireStateScreen` with `FireCoal`: Continue in place of Restart (Wildfire runs again already), Copy details, Report on GitHub |
| 14 | Setup | Setup.kt `SetupScreen`, `Choices`, `Welcome`, `Search`, `LookPicker`, `HearthStep`, `Links`, `Option`, `Done`; its rows are Settings.kt `Setting`, `Swatches` | Setup — Wildfire, step 2, and Hearth's real setup | `FireSetupFrame` with Wildfire's own five steps, no band; `FireSettingRow` for what has a value, `FireOptionCard` with `task` for the links step, one button under each step (`fireSetupNext`) |
| 15 | Splash | Setup.kt `SetupSplash`, `SplashView`; MainActivity.kt `skipSplash` | The video of 26 December 2026 (treeline), not the board's W ridge | `FireSplashFrame`, `FireSound.SplashWildfire`; the pines grow, the flame opens, the sparks fly off |
| 16 | Tour | Tour.kt `TourOverlay`, `TourView`, `tourHoles`; MainActivity.kt `skipTour` | Tour — Wildfire | `FireTourVeil` around the **whole** element (`tourTarget` bounds) and its hint, `FireTourCard`; Start skips, B and Back go back |

## Notes

- The web page itself is never restyled: only what Wildfire draws around it.
- The web view never shows behind Wildfire's own screens: a screen over it always fills itself with the theme's
  background first (the start page once let its white through).
- Wildfire opens Ember to type: there is no keyboard of its own to move.
- A tour step lights the **whole** element it names: measure the outermost element (`onGloballyPositioned` of the
  focusable item, with its grow), never a part inside it. The hole is 12 larger on every side.
