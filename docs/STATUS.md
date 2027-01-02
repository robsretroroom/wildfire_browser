# Status

Up to date on 2 January 2027. How we work is in `CLAUDE.md`.

**Newest test version: 0.3.0-rc32** (version code 33, commit `5dbac70`, kit beta = `d27003c`), released on 2 January 2027. The newest full version is 0.2.0. All seven apps have the same number from rc31 on, so rc21 to rc30 don't exist.

The guide chat has checked rc20. rc31 and rc32 are not checked yet.

## What rc32 decided

**The switch in the backup:** "See-through menus" (`seeThrough`) is one more setting there, false at first; the format is the same. A backup that doesn't name it leaves it as it is, as with every other setting.

**Glass with "See-through menus" on:** the quick menu's ground, the menu beside something held on a page (`Dlg.Menu`), the lists of `Dlg.Pick`. **Solid:** "Move" of a bookmark and "Which letter is on that button?" (`glass = false`), and every other window. **Fits no line of the table, left as it is:** the view of the tabs and the find bar.

**Own choices, told to Paul in the report; the shorter text is fine with him until kit gamma:**
- On the lowest screens (under 424 units) the switch's long text goes without ", and so does AMOLED": the kit's whole text is a line too long there.
- "Address" and "Learn the confirm button" dim the bar too.
- A press of A that Android cancels, or that is still held when Wildfire goes to the back, is forgotten as well.

**Time and battery under a long list (Paul, 2 January 2027):** in every shape, where "Bookmarks", "History" or "Downloads" covers any part of the time or the battery, both are hidden while it is open, and back when it closes; where it touches neither, both stay. Nothing else in the header moves. `OverTime`, `underWindow` and `liesOverTime` in `Kit.kt`; tests `timeUnderLists…` and `timeUnderAList…`.

## List for the next version

What Paul reports or wishes goes here until he says "start". Nothing of it is built.

- **Fault in rc32, reported by Paul on 2 January 2027:** with "Button hints" on "With the cursor", a window or the address bar over a web page has its hints right on the page, so its words show through them. rc32 took away the bar's ground there (`HintsOver` in `Screens.kt` is not up while `a.dialog` is set). Proposal, with a mockup: while a window is open the ground is there again, empty, below the dimmed layer, so the page ends above the bar as with "Always". Needs a picture and a test in this mode, in every shape; the tests had only "Always".
- With kit gamma: it gets a shorter `SEE_THROUGH_ABOUT`. Then the shorter text on low screens in `LookPage` (`Settings.kt`) goes, when `aboutTextsFit` passes without it.

## Open faults

- **Scroll bar:** the engine's own bar shows, and its ends may be cut a little by the page's round corners. GeckoView tells an app only the scroll position and the zoom, not the page's height, and has no setting that keeps the bar away from the corners.

- **Lists in windows, perhaps** (seen only in a test, never on a device, cause not proven): where a list rests with its lower edge in a row's words, a short drag near the top may spring back. In `selectsSeveral` steps of 30 units never reached a row further down; the test scrolls by 60 now, so it no longer shows this. Seen again with rc32, in a test only: `performScrollToNode` and that rule moved a list back and forth without end (`realDownloadsPaused`); with the focus alone it stands still. Likely reason: the rule for where a list rests pulls it back together with the focused row.

- **Google Play services:** Firefox's engine brings along four parts of it (signing in with security keys). They are not free software, while Wildfire is under the GPL 3.0. rc13 is the first version whose licences say it. **Paul decides about it before the full 0.3.0; change nothing there until then.**

## What only Paul can try

No result from a device is known here for these. Drop what works.
- **The glass over a real web page (rc32):** GitHub can't run the engine, so there it was tested with a drawn page. Whether the page shows in the right place behind the quick menu and the lists, with the bars there and away, in a private tab, and whether the menu opens without a stutter.
- **A button held while another app comes over Wildfire (rc32).**
- **The chime (rc31):** whether it comes at the right moments on real downloads and a real update, above all once when the update is loaded, right before Android's window; and that a download that failed chimes while its coal is lit.
- **The preview of a theme (rc31)** on the handheld, in Settings, Look and sound.
- **Bars (rc20), on real pages,** as GitHub can't run the engine: whether the page glides smoothly under the header; the last line at the end of a long page, of one a little longer than the screen and of a short one, by stick, D-pad and finger; a map or game that takes the finger; what a site fixes to its lower edge; a link that lies under a bar; the bars coming back when a page gets shorter; whether the way they need (28 units, `BARS_WAY`) feels right.
- **Speed (rc20):** whether scrolling feels slower than in rc19.
- **A short drag with a finger** near the top of a long list in a window, as one with several choices: does it spring back? See "Open faults".
- **Zoom (rc19):** whether 200% is really twice as big; L2 and R2 pressed and held, on a page for phones and on one laid out as on a computer; that a step looks smooth; pinching and then L2; the number after turning the device and after going back; a map under the cursor.
- **Permissions (rc18):** Android's own questions after Wildfire's window (camera and microphone on a real site, default browser, notifications, Do not disturb), and after a no the way to Android's settings.
- **Updating from rc17 to rc18 (rc18):** the backup before it; when Android asks to allow installing, the update goes on by itself afterwards.
- **Holding a link (rc18)** with a finger, and with the cursor: the menu beside it. A link chosen with the D-pad has no place the engine tells, so the menu stands in the middle.
- **The name of a folder or bookmark (rc18):** on opening, the text is selected, so typing takes its place.
- **A phone sideways with its camera at the side (rc18):** page, quick menu, tour and Settings keep clear of it.
- **Closing (rc17):** Android's back gesture and B on the start page, on the first page of a tab and on the setup's first step: the message, then the second press closes, and tabs, downloads and music carry on. A link opened from a real app (mail, chat): back leads there without a message; a start from Hearth or the home screen asks.
- **Quick menu (rc17)** on a real 4:3 or square handheld: the four tiles, and "Stop loading" while a slow page loads.
- **Notification access (rc17)** on Android 13 or newer: both steps from Settings, System, and the window closes by itself afterwards.
- **Start in the tour (rc17):** the page behind never opens its tabs.
- **Backups (rc13), on a real device:** the tests use a folder in memory, not Android's own list of files. "Back up now" has to make a file in Documents/Hearth/Wildfire, "Restore" has to read it, a second start within a week makes none, and with more than ten the oldest goes.
- **Updates:** the installed version has to find the newest one. From rc13 on it makes a backup before the update, silently, after the download, if something changed since the newest one.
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

- **The chime (Paul, 1 January 2027):** the rule is in the guide and at `toast` in `MainActivity.kt`. Added by the chat with rc31, told to Paul in the report: a website's download that failed chimes without a message, as its coal in the header says it, and not during a video, the setup or the tour; holding R3 to hide the bars has the sound of a press; "Nothing here has a long-press menu" is silent; questions a website brings up are silent as before.
- **"About this setting" (rc31):** every text fits on a screen of 800 by 400 units: four lines under a title of one line, three under one of two. `aboutTextsFit` names every one that doesn't.

- **For all Firelight apps (Paul):** check all screens to the end first. If something is cut off, overlaps or newly scrolls, stop only once and show everything together, with a suggestion for each point.
- Fast scrolling: normal pace for half a second, then up to 5 times after 3 seconds. Paul judges it on the device; the numbers stand together in `ScrollPace.kt`.
- **The bars (Paul, 1 January 2027):** they follow what the player does (finger, right stick, D-pad, cursor pushed at the edge), never how the page moves: a little down and they go, a little up and they come back, turning round starts the count anew, stopping changes nothing. They may go right from the top and on a page too short to scroll. Nothing guesses where a page ends, and the page is never moved up by itself. Going from link to link the focus comes above all. Only what opens something of Wildfire's brings them back, the other buttons don't; a new page, another tab and the cursor at the upper edge do.
- Added by the chat with rc20, told to Paul in the report: the engine doesn't tell where a D-pad link lies, so a press forward always takes the bars away, and going back they return only when the page moved up with it or the first link is reached; after a window closes they go again if the D-pad chose the link; a little push at the very top springs back; with the find bar, the keyboard or the setting off the page ends at the bars as before; on a handheld the header fades out before the slim strip comes.
- R3 held hides the bars until it is held again. They still show on the start page, without a controller, and while something is open over the page. The message comes every time.
- The page of licences lists every library in the app, checked against the build's own list on 30 December. A new Firefox can bring new ones: `gradle :app:dependencies --configuration releaseRuntimeClasspath` shows them.
- Bookmarks, History and Downloads are windows, not pages. No search field on the start page. The quick menu looks like Hearth's, not like the old boards. A web page itself is never restyled.
- Of several messages that come while Wildfire is away, only the last one shows. "Download finished" waits while anything plays in the open tab, music too.
- **Hints of windows:** a window with one button has one hint, "A" and the word on it ("A Close", "A OK"), else "A Select" and "B Back", whatever the buttons say. A slider while its bar has the focus: change, "A Done", "B Cancel". Own hints keep: lists, pages ("Wildfire stopped" is one, its B says "Continue"), the quick menu, and Unselect and "Start Done" where several can be chosen. The window that waits for the confirm button has none and no focus, because A or B is the answer there; Start or a tap on Cancel leaves it. Windows in the setup show none.
- A message stands 12 above the bar, in the setup 12 above its buttons. Android's own error text goes into the log only.
- "Skip" in the setup is glass, never in the accent. "Confirm button" is a card while it stands alone, and a row below Hearth's rows.
- The time and battery stand in the strip held upright; on 4:3 and square in the header of Settings and Licences, nowhere in the setup, and in the strip on the start page and web pages, whose bar is full.
- Licences: lines made only of dashes or equals signs become empty lines, the indents stay (the kit knows titles by them), and no word is ever changed.
- Every question starts on its way out ("Cancel"), because it deletes or replaces something or a website brought it up. Wildfire's own window before Android asks starts on "Continue" when the player pressed for it, and on "Not now" when a website did.
- Permissions stand in Settings, System, "Access": Notification access, Default browser and Notifications always; camera, microphone, location and Do not disturb once they were asked for. What was asked is kept in the setting `askedFor`, which is not in the backup.
- A high window ends below the time. Only above an open keyboard it takes all the room, so the question can be read. So long lists there show about one row fewer since rc18, and History on a large screen scrolls where it didn't before. Paul saw the pictures and released it "with the shorter lists": no fault.
- Without Hearth both rows of the page Hearth are locked and say "Needs Hearth".
- The weekly backup is Hearth's: on at first, only when something changed since the newest one, silent. The newest ten stay, those from "Back up now" included. Wildfire sees and deletes only files it wrote itself since it was installed. The backup before an update is made also when the weekly one is off.
- The backup holds every setting except what belongs to the device. Open tabs, history, downloads and passwords stay out. Downloads go to Android's Download folder, internal or SD card: its folder picker can't choose that one.
- Reload, Bookmark, Back and Forward: one row where all their words fit, else two by two; the words decide, never the screen's shape. "Stop loading" may take two lines. On every tab of the menu no text is cut and no word broken (`nothingIsCut` in `WaysTest`). On a square screen "A confirms. Press to change" may take two lines.
- The closing message may lie over a card of the setup for its 3 seconds, never over the large buttons.
- Added by the chat with rc18, told to Paul in the report: long file names are cut in the middle, so the ending shows; the accent colours have their names for TalkBack; the row "Default browser" moved from Sites to System, Access.
- Added by the chat with rc17, told to Paul in the report: with the access on, the row "Notification access" opens Android's list at once, and its window is only there while the access is off; with the access but no connection yet the tab Notifications is there and reads as empty; the row "Downloads" keeps its own "1 running"; on the first step of "Run the setup again" B does nothing.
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

**Google's check of developers** from 2027 on concerns all seven apps. Paul decides about it before the full versions.

## Good to know

- **The zoom** (`Zoom.kt`), from Firefox's source: the engine says how many screen pixels a CSS pixel takes, first with a page's first paint. It swallows the first 35 screen pixels of a pinch, so the old short steps did little. It rounds the place of a finger down to whole pixels, so a step can be off by about 1%. Its upper limit is 10 times (`apz.max_zoom`), which is 1000% on a page made for phones and more on one made to fit; a page can set a lower one. Turning the device scales the page and its 100% alike. Going back brings a page's zoom back, so Wildfire keeps what its 100% was.
- While a zoom step runs, what it does to the page's place doesn't move the bars.
- **The bars** (`Bars.kt`, `PageView.kt`, `PageFrame` in `Screens.kt`): once a page is taller than the view without the bars, the engine scrolls it only as far as if they were away, so its last strip lies under them while they show. It tells an app neither a page's height nor its end. `setVerticalClipping` moves what a site fixes to the lower edge; for the upper edge the view itself moves. `PageView` asks the engine with every finger whether the page uses it itself; in tests `MainActivity.touchAnswer` answers.
- **Quick tests:** `QuickClock` (from the kit's `testing/`) stands in every test class that opens screens. With it all 647 tests take under 3 minutes, the whole test job about 5; before it 16. Robolectric leaves a thread behind after each test, and each slows the next ones; nothing in the app was slow. A new test class needs the rule too. The run's log lists the slowest tests (`SLOW`, `CLASS`).
- The first test that starts the real app gets the window "Wildfire stopped": the engine's library can't be loaded there. `WebBarsTest` closes it, and fails if anything else was the reason.
- `MainActivity.engineTouch` lets a test stand in for the engine and get the made-up fingers (`ZoomTest`).

- Android's text size changes nothing in Wildfire today: it draws in its own units and ignores that setting. So "compare with large letters" shows no difference until the rule under "Later", point 5, comes.
- Keep the chain of modifiers of a focusable row the same with and without the focus. A greyed entry lost its `graphicsLayer` when it got the focus, and then the list didn't bring it into view. Now only the alpha changes (`Dialogs.kt`).
- The text of a question is selected with the keys Home and then Shift+End, with a frame after each (`Dialogs.kt`). Ctrl+A doesn't work in the tests: Robolectric types "a".
- The branch `readme-0.3.0` points to the same commit as `main` (`dd8b747`) and holds nothing of its own. Delete no branch without Paul's word.
- While a finger is down, what it came down on must not change: `touched` turns on with the finger, and the tour's hint "Start Skip tour" became a button under it, so the tap was lost. `MainActivity.fingerOn` holds it until the finger has left.
- In the tests the app finds out on a thread of its own that there is no Hearth. Wait for it before you set `HearthTheme.status`.
- Tests that start the real app use the test's clock (`MainActivity.ownClock = false`, helpers `started()` and `letRun()`). With Compose's own clock they hung for half an hour. A test that hangs shows as a run that never ends: cancel it and read the log.
- `ReachTest` (every action of the menu can be reached) and `WaysTest` (closing, the menu's tabs, the tour, the windows) use the real app through `RealApp`, with real presses or a finger. `MainActivity.gamepad`, `MainActivity.leaves` and the test tag "quick menu" serve only them.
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
