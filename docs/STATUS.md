# Status

Up to date on 31 December 2026. How we work is in `CLAUDE.md`.

## Handover (31 December 2026, 0.3.0-rc17 is half done)

Paul stopped the work here: another Claude account finishes this version. He said "start" for it, so it may be built, tested and released as a pre-release under the rules in his message at the end of this section. **Nothing of rc17 is released, and no release was running.** `release-0.3.0` is still rc16 (`5f48808`), `main` is untouched (`dd8b747`).

**Two states on `firelight-kit`:**
- `0a9d083`: rc16's app with kit 42 and the new test `ReachTest`, **still with the old menus**. This is the last commit that was built: 384 tests ran, 1 failed.
- The commit with this handover: on top of it the app code for the new menus. **It was never compiled, never tested and no picture of it was seen.** It carries `[skip ci]`. `FirelightShotsTest.kt` does not fit it yet and will not compile.

**Done**
- `firelight_kit` is at `cbb11ad` (kit 42). Its part of `CHANGES.md` and everything new in the guide on the kit's `main` since kit 41 are read. No difference between the guide and Paul's message was found.
- `ReachTest.kt` (every action of the quick menu can be reached) and `RealApp.kt` (the real app with real key presses or a finger, for this and further tests). Two small things in the app serve only the tests: `MainActivity.gamepad` and the test tag "quick menu" in `Qam.kt`.

**Tests, on today's menus (`0a9d083`, run 52975802581)**
- Passed: all 378 older ones, and of `ReachTest` sideways by touch, 4:3 with a controller and by touch, upright with a controller and by touch.
- **Failed: `ReachTest.sidewaysWithAController`.** In every tab it only finds the first row. All items are there and the same walk works on 4:3 and upright, so the test's own walking is suspected, not the menu: held sideways the way to the right leads to the round buttons, and `putFocus` may not bring the focus back into the list. This is not proven.
- Paul's order: this test has to pass on **today's** menus first. So repair it on top of `0a9d083`, see it pass there, and only then go on with the new menus.

**Half done: written, not compiled** (all in `app/src/main/kotlin/app/hearth/wildfire/`)
- Point 2: `Qam.kt` (tab "Wildfire", `WildfireTab`, `downloadsLine`, Theme gone, "Keep awake" wide, four tiles in one row on a low sheet, `fireTileHeight()`), `MainActivity.kt` (`qamTabs`, where the menu opens, L1 and R1).
- Point 3: `Dialogs.kt` (`Dlg.Access`, `AccessView`), `Settings.kt` (the row opens it while the access is off).
- Point 4: `MainActivity.kt` (`back`, `goBack`, `Closing`, `guest`, `fromAnotherApp`, `moveTaskToBack` when the button is let go), `Screens.kt` (`ClosingMessage`, always "B Back"), `AndroidManifest.xml` (a query for home screens, to tell a start from there).
- Point 5: `Tour.kt`; in `MainActivity.kt` the release of Start is kept from the page (`endedTour`).
- Point 6: `Setup.kt`, `Dialogs.kt` (window for the button, coals in the question for the letter).
- Point 8: `Kit.kt` and `Settings.kt` (`onFirst`). `Licences.kt`: our own `isRule` went, as kit 42 asks.

**Left**
1. `ReachTest` as above, then compile the new code and run the same test on the new menus.
2. `FirelightShotsTest.kt`: `Menu` (`QuickPanel` now takes the list of tabs), `MenuPage`, `MenuStart`, `MenuQuick` and `menuBegins` still have the old menu; `isRule` is used in `licencesAreWhole` and needs a copy in the test; the board `Browse` still says "B Stop".
3. New tests: where the menu opens; L1, R1 and round buttons only through the tabs that are there; a tab that goes away; closing with B and with a real `KEYCODE_BACK` (page, start page, first setup step, 3 seconds, another press or tap, a link from another app, a start from Hearth or the home screen); B while a page loads; Start on every tour card, also after going back; the tour card never over its target; the setup's words and spaces; point 7; a tap on L1 and on R1; a window opened by finger and a tap on the hint "A".
4. The pictures Paul asks for, and the comparison of every changed screen.
5. To look at closely: "Stop loading" and "Bookmark" in the row of four on 4:3, and more so on a square screen. If a word is cut, stop and show Paul.
6. Version 0.3.0-rc17 (versionCode 28), `CHANGELOG.md`, `README.md` (B and the quick menu), then the release and this page.

**Changed pictures.** Seen so far, from kit 42 alone and expected ("Later" is quiet now): `real_update`, `real_update_light`, `real_update_phone`. They are not saved to `docs/firelight-pictures` yet. Expected with the rest: every `real_qam*` and `real_flare_qam*`, the tour, the first setup step, `real_setup_extras*` (rows of cards 12 apart), `real_setup_learn*`, `real_setup_letter*`, `real_learn`, `real_letter`, and `wildfire_browse` ("B Back"). The licences should look the same.

**Chosen by the chat, not by Paul** (check them, or tell him)
- With the access on, the row "Notification access" opens Android's list at once, as before. The window is only there while it is off, and closes by itself when the access was turned on.
- With access but no connection to Android yet, the tab Notifications is there and reads as empty.
- The row "Downloads" keeps its own "1 running" beside the new line under the title.
- "Run the setup again" from Settings: on its first step B does nothing, as before; the message is only for the very first start.
- Wildfire ignores Android's text size, so its own screens have no large letters to test (it is under "Later").

**Decisions of Paul not written down before:** all of them for this version are in his message, here in full:

~~~text
Start: the next test version of Wildfire, with kit 42.

BEFORE YOU BEGIN
- Set the submodule firelight_kit to commit cbb11addca156a04a7f6a6b69c6b6142d56122ce (kit 42). Read the part "Kit 42" in its CHANGES.md.
- Read the guide, FIRELIGHT.md, in its newest version on the main branch of firelight_kit. It is newer than the kit's commit. Look up every point below there. Where this message and the guide differ, stop and ask me.
- Go through the points one by one. If the app already does one of them, leave it and say so in the report. Do nothing that isn't in this message or on your own list from me.
- Nothing here needs a new saved setting. If you find that one is needed, stop and ask me.

1. FIRST, ON TODAY'S MENUS
Before you move a single row, build the test "every action can be reached". It lists every action of today's menus by name and passes only if each one can be reached sideways, held upright and on 4:3, with a controller and by touch, on a page and on the start page. It has to pass on today's menus. Then change the menus. Then the same test has to pass again: no action may be missing, only its place may be new. For a row in the settings it is enough that the row is there.

2. QUICK MENU
- Tabs in this order: This page, Wildfire (new, icon FireIcons.globe), Quick settings, Notifications. "This page" isn't there on the start page, "Notifications" isn't there without access. A tab that is only empty stays.
- L1, R1 and the round buttons go only through the tabs that are there: one shared list instead of QamTab.entries.
- On a page the menu opens on "This page" with the focus on Reload. On the start page it opens on "Wildfire" with the focus on Settings. It no longer opens on the tab used last.
- If a tab goes away while it is open, the menu moves to Quick settings and the focus stays in the menu.
- "This page": Reload (or Stop loading), Bookmark, Back, Forward, Open in <app>, Find in page, Reader view, Zoom, Translate page, Desktop site, Controller to the page, Share, Add to home screen. Each with the condition it has today.
- "Wildfire": Settings, Bookmarks, History, Downloads, New private tab, Text size. The line under the title: "1 download running", "2 downloads running", or "Nothing is downloading".
- "Quick settings" loses Theme, which stays in Settings, Look and sound. "Keep awake" becomes a tile as wide as the row. "Android settings" and the rest stay.
- Where the menu is a low sheet on 4:3 (the large size), Reload, Bookmark, Back and Forward stand in one row of four, so that the next row is in view. If a word is cut there, stop and show me.
- Reload, Bookmark, Back and Forward are as high as the kit's tiles: fireTileHeight().

3. NOTIFICATION ACCESS, BEFORE THE TAB GOES
The tab without access has the button "Allow restricted settings" (Android 13 and newer). First it moves: the row "Notification access" in Settings, System opens a window with that step and "Turn on Wildfire". Only when both can be reached there may the tab go.

4. CLOSING WILDFIRE, AND A FAULT
- The fault: Android's back gesture does nothing where no step is left. dispatchKeyEvent hands Android the press of KEYCODE_BACK but swallows its release.
- B and Android's back (gesture or button) always do the same and go back one step, also while a page loads. B no longer stops a loading page. The hint on a page is always "B Back", never "B Stop". Loading is stopped with "Stop loading" in the quick menu, or by touch with the button for it.
- Where no step is left (the start page, the first page of any tab, the setup's first step at the very first start) the first press shows a message for 3 seconds: after B "Press B again to close Wildfire", with the printed letter; after Android's back "Go back again to close Wildfire". A second press of either kind in that time closes. Any other press or tap takes the message away. Use FireKeyMessage. "This is the first page of the tab" goes.
- Closing means moveTaskToBack, never finish: tabs, private tabs, downloads and what is playing carry on as with Home.
- A page that another app opened with a link: while it is open and no step is left, the first press goes back to that app, without a message. A start from Hearth or the home screen doesn't count.
- Test all of it with B and with a real back gesture (press and release of KEYCODE_BACK).

5. TOUR
- Start only ends the tour, on every card, also after going back a card. The page behind never gets that press.
- With a controller every card shows the hint "Start Skip tour", the first card too, in the bar or on the card. The one exception is a last card whose button only ends the tour: no hint there, but Start still ends it.
- By touch there is a button "Skip tour" only where that hint isn't shown. Never both.
- "Back" and "Skip tour" are quiet buttons (FireButtonStyle.Quiet).
- The card "The quick menu": "Select opens it: this page, Wildfire with its settings, bookmarks, history and downloads, and quick settings." By touch: "This button opens it: ...", the same words after that. The card never covers what it points at, on 4:3, square and a phone. If it would, shorten the text and show me.

6. SETUP AND WINDOWS
- "Confirm button", as a card and as a row below Hearth's rows: before it is learned "Press here, then press the button you use to confirm", after it "A confirms. Press to change", with the printed letter, without an ember, and in the row without a value at the right.
- The window that waits for the button, here and in the settings: title "Press the button you use to confirm", sentence "Then choose the letter on it.", button "Cancel". In the question for the letter a lit ember stands on the current one and a coal on the other.
- Rows of cards stand 12 apart, two cards beside each other 24, in every shape.

7. SETTINGS
They already open on the page that was open last. Check only that coming back from a window or a page inside a page the focus is on the row that was left.

8. KIT
- FireHint has onFirst now: with "L1/R1" a tap on L1 does what L1 does, in the settings, the licences and the quick menu.

TESTS AND PICTURES
- Every point gets a test, or a picture where only the look changes. No old check is loosened.
- Compare every changed screen in 16:9, 4:3, square and on a phone, upright and sideways, also with large letters. If something is cut off, overlaps, or starts to scroll that didn't before, stop and show me the picture.
- Test each changed screen with a controller and by touch. The focus is always visible, also after a window closes.
- Open a window by finger and tap the hint "A": it only ever presses something in that window, never what lies behind it.
- One picture of each tab of the quick menu in 16:9, 4:3 and on a phone held upright, on a page and on the start page, one of each also in Light and AMOLED.

THE RELEASE
- When every test ran and passed (read the log) and only the expected pictures changed, release it as a pre-release yourself.
- Stop before the release and report to me first if anything changes in backups, restoring, saves, or deleting and moving files, or if data could get lost.
- The report has ten lines at most: version, tests, which pictures changed and why, which points were done already, what only I can try. Update your docs/STATUS.md.

These instructions come on top of the changes I have already decided with you in this chat; those stay. If something here clashes with one of them, stop at that point and ask me before you change anything there.
~~~

**Newest test version: 0.3.0-rc16** (version code 27, commit `5f48808`, kit 41 = `d5612c8`). The newest full version is 0.2.0. 0.3.0-rc17 is half done.

## List for the next version

Started on 31 December with kit 42, see "Handover" above.

1. **The new menus,** in all apps in the same round: Paul's message is under "Handover".
2. **"Confirm button" card in the setup:** once the button is set, its second line breaks and leaves "it" alone on a line of its own. "A confirms. Press to change" in place of "A confirms. Press here to change it" (`Setup.kt`); check in a picture that it fits on one line.

Paul adds to it.

## Open faults

- **Scroll bar:** the engine's own bar shows, and its ends may be cut a little by the page's round corners. GeckoView tells an app only the scroll position and the zoom, not the page's height, and has no setting that keeps the bar away from the corners.

- **Google Play services:** Firefox's engine brings along four parts of it (signing in with security keys). They are not free software, while Wildfire is under the GPL 3.0. rc13 is the first version whose licences say it. **Paul decides about it before the full 0.3.0; change nothing there until then.**

## What only Paul can try

No result from a device is known here for these. Drop what works.
- **Backups (rc13), on a real device:** the tests use a folder in memory, not Android's own list of files. "Back up now" has to make a file in Documents/Hearth/Wildfire, "Restore" has to read it, a second start within a week makes none, and with more than ten the oldest goes.
- **Updates:** the installed version has to find rc16. From rc13 on it makes a backup before the update, silently, after the download, if something changed since the newest one.
- **Licences:** L1 and R1 scroll the text; on 4:3 and on a phone A or a tap opens it, B goes back to the list.
- **4:3 or square handheld (rc15):** Settings and Licences with the time and battery in the header, the setup without them, the start page and web pages with the strip.
- **The top held upright (rc14)** on Paul's phone, beside Hearth: the strip with the time and battery, then the header directly below, on every screen.
- **Setup** on a real phone upright and on 4:3: start by touch, then press a button on a controller. Only the key in "Back" comes, with the right letter, and Next stays where it is.
- **Hints:** a tap above or below a hint in the bar counts; with the cursor too, right below the page.
- **Downloads** on real sites: pause and continue, Wi-Fi off and on, leaving Wildfire, the notification, the percent with several files; no lit ember or coal in the address bar after tapping a download link.
- **Fast scrolling** on a real stick, R3 pressed short and held, and a list with several choices on a real page (no test covers the handover to the page).
- **The frame:** the cursor at the page's edges, on the download button and between the hints; hints sliding in "With the cursor".
- **Ember's keyboard** over a question a website asks: a line of the question has to show.
- Older ones: learning the confirm button on a controller with swapped letters; a backup restored on another device; downloads to an SD card, also with the card out.

## Decisions that stand neither in the guide nor in the code's comments

- Fast scrolling: normal pace for half a second, then up to 5 times after 3 seconds. Paul judges it on the device; the numbers stand together in `ScrollPace.kt`.
- R3 held hides the bars until it is held again. They still show on the start page, without a controller, and while something is open over the page. The message comes every time.
- The page of licences lists every library in the app, checked against the build's own list on 30 December. A new Firefox can bring new ones: `gradle :app:dependencies --configuration releaseRuntimeClasspath` shows them.
- Bookmarks, History and Downloads are windows, not pages. No search field on the start page. The quick menu looks like Hearth's, not like the old boards. A web page itself is never restyled.
- Of several messages that come while Wildfire is away, only the last one shows. "Download finished" waits while anything plays in the open tab, music too.
- **Hints of windows:** "A Close" when Close is the only button, else "A Select" and "B Back", whatever the buttons say. Own hints keep: lists, pages ("Wildfire stopped" is one), the quick menu, a slider while its bar has the focus, and Unselect and "Start Done" where several can be chosen. The window that waits for the confirm button has none, because A or B is the answer there. Windows in the setup show none.
- A message stands 12 above the bar, in the setup 12 above its buttons.
- "Skip" in the setup is glass, never in the accent. "Confirm button" is a card while it stands alone, and a row below Hearth's rows.
- The time and battery stand in the strip held upright; on 4:3 and square in the header of Settings and Licences, nowhere in the setup, and in the strip on the start page and web pages, whose bar is full.
- Licences: lines made only of dashes or equals signs become empty lines, the indents stay (the kit knows titles by them), and no word is ever changed.
- Every question starts on its way out ("Cancel"), because it deletes something or a website brought it up.
- The weekly backup is Hearth's: on at first, only when something changed since the newest one, silent. The newest ten stay, those from "Back up now" included. Wildfire sees and deletes only files it wrote itself since it was installed. The backup before an update is made also when the weekly one is off.
- The backup holds every setting except what belongs to the device. Open tabs, history, downloads and passwords stay out. Downloads go to Android's Download folder, internal or SD card: its folder picker can't choose that one.
- Focus order, keys and long press are Wildfire's own. If a design needs another order or button, ask first.
- The app starts with Amber; test pictures are drawn in Orange, as Hearth's.
- The three buttons of a phone's bar and 4:3 without a download button stay as they are.
- Added by the chat, reported, no objection from Paul: sideways above a keyboard a question's card stands 6 from the edge in place of 12; a download's line may take two lines on a phone; when downloads end, the ember is lit for a second, or a coal if one failed, and paused or waiting shows only the icon.

## Decided against

- A script in every page, for our own scroll bar: it would run on every site and can be wrong. Perhaps later.
- The loading line, and other loading signs: the ember in the address bar took their place.
- The word "Start" beside "Learn the confirm button": it read as if the Start button were meant.
- The private line in the bottom bar: it pushed hints out.
- Tick boxes in lists with several choices: ember and coal are the one sign for on and off.

## Later, after the full 0.3.0

1. **Fill in addresses and cards:** saved in Wildfire, encrypted on the device, Wildfire asks before it saves, never in private tabs. Cards need a fingerprint or PIN before filling. Paul's drawing: a list under the field ("Home", "Work", "Manage addresses…"), A fills in, B closes. Saved addresses go into the backup only while a switch for it is on, and that switch is off at first. Passwords and cards stay out.
2. **Our own scroll bar:** 4 wide, `pal.sub`, in the middle of the right edge, only while scrolling. Needs the script above.
3. **A notification when a download finishes** while Wildfire is closed.
4. **Add-ons** from Firefox's add-on site. Paul's drawing: a settings page "Add-ons" with on/off and remove, "Find add-ons", uBlock Origin built in and not removable.
5. **Android's text size,** for all apps together; the rule comes from the guide chat.
6. **Sync:** only a name so far.
7. **An error page of Wildfire's own** when a page doesn't load.

**The full 0.3.0,** only on Paul's word: first his decision about Google Play services (under "Open faults"). Then one section `## 0.3.0` in `CHANGELOG.md` made from the rc sections; in `README.md` the notes about test versions and about `main` go; then pull request #1 is merged, and the push to `main` releases. Everyone on a test version has to find it.

The full versions come out in this order, each one still only when Paul says so: Ember, Wildfire and Woodpile first, then Cauldron and Skewer, then Hearth, and Roost last.

**Google's check of developers** from 2027 on concerns all seven apps. The guide chat takes care of it; there is nothing to do here.

## Good to know

- Tests that start the real app use the test's clock (`MainActivity.ownClock = false`, helpers `started()` and `letRun()`). With Compose's own clock they hung for half an hour. A test that hangs shows as a run that never ends: cancel it and read the log.
- Don't use `performScrollTo` on a list in a window: such a list rests with its lower edge in a row's words, and the two pull against each other for ever.
- `boundsInRoot` is cut at the edge of a list; the size isn't. Inside a button the word is only found with `useUnmergedTree = true`.
- The first focus on a page needs a few frames (`startHere()`). `clearFocus` hands the focus to GeckoView, which then swallows the D-pad.
- A settings page must read its value while it is drawn; `Tick` in `Prefs.kt` does it.
- A screen over the page fills itself with the theme's background first, or the web view shines through. A press on an empty spot of a bar falls through to the page unless the bar has `solid()`.
- One unit of the screen is a share of its short side (`ScaleSpec.kt`): a phone 360 to 411 wide has 444 to 467 of them.
- The alpha that `firelight-kit` builds ("Firelight", 0.2.9.9) installs beside the normal app and doesn't find the normal Hearth. That is normal.
- `real_camera_*` are the real app held upright with a camera cutout as Android reports it (`withCamera` in the tests; `fixedClock` keeps their time the same). Only the strip leaves the camera's room there; what doesn't stand in a column below it keeps clear by `LocalStrip`.
- `tools/wait-for-build.sh` shows at most 90 lines of a job: with many changed pictures, read `FIRECHANGE` in the log itself.
- Pictures that aren't named `real_*` are samples of the design, not Wildfire's screens.
- The icon is only drawn (`ic_launcher_*.xml`); there are no ready-made `mipmap-*dpi` pictures.
- A download without a known size can't be checked for its size at the end.
- The build names the branch `firelight-kit` for the tests, pictures and the alpha. If the branch gets another name, change `.github/workflows/build.yml` with it.
- A new chat needs GitHub connected to its Claude account, with the right to push to this repo.
- A new Firefox: raise `geckoviewVersion` in `app/build.gradle.kts`.
