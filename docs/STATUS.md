# Status

Up to date on 1 January 2027. How we work is in `CLAUDE.md`.

**Newest test version: 0.3.0-rc19** (version code 30, commit `71c981b`, kit 43 = `e81ab4d`), released on 1 January 2027. The newest full version is 0.2.0.

`docs/GUIDE-CHECK.md` stays: the guide chat checks rc18 against it. Of its part B nothing was to change at B7, B16, B25, B30, B31, B40, B41 and B43.

## List for the next version

**For 0.3.0-rc20. Nothing of it is built; wait for Paul's "start".** Points 1 and 2 of his message (the tab's icon, the real zoom) are in rc19. Point 3, as he changed it on 1 January 2027, in his words:

**The bars while a page is scrolled.** Everything in point 3 (below) stays, except for how they go and come:
- The bars follow what I do, not how the page moves. Add up the way of the finger, the right stick, the D-pad and the cursor pushed against the edge: down a little and they go, up a little and they come back. Firefox does the same with its lower bar.
- That also solves the end of a page: when it stands still and I push on, the bars go, and the last strip is visible. The same on pages only a little longer than the screen. So nothing guesses where a page ends, and the page is never moved up by itself.
- So they must be able to go right from the top too: the rule that they stay near the top of a page goes away. They come back at the top only when I scrolled up to get there, not while I push down. On a page too short to scroll they may go too, until I push up.
- The top as you suggest: the page starts below the header and glides under it, and it moves only while I scroll, in the same direction. When the bars come back in the middle of a page, it is the same the other way round.
- What doesn't count: a pinch, a swipe sideways, and a finger that the page uses itself, as on a map or in a game. onTouchEventForDetailResult tells you that (INPUT_RESULT_HANDLED_CONTENT); its answer comes a moment later, so wait for it. A box that scrolls by itself inside a page may move the bars too, that does no harm.
- The D-pad: if a press goes to a link that lies under the lower bar, the bars go, so the focus is always visible. The focus comes above all.
- When the page becomes shorter, or a new one comes, the bars come back. Look at what ContentDelegate tells you for that.

Tests, besides those of point 3: the end of a long page by stick, D-pad and finger; a page a little longer than the screen; a page shorter than it; up and down again at the top and at the end; a link under the lower bar; a map that takes the finger. Say in the report what only I can try.

**Point 3 as it was first** (what the text above changes no longer holds):

Today they come back 1.5 seconds after scrolling stops, also while I aim with the left stick; almost every button brings them back; slow scrolling does nothing, because BarsRule judges each small movement alone; with a finger they change only once the page rests; and each time the page changes its size and jumps. The new rule, the same for touch and controller:
- Only scrolling moves them. Down a little: they go. Up a little: they come back. Add the way up, so the speed doesn't matter; turning round starts the count anew. Right stick, D-pad, cursor at the edge and finger count the same, with a finger already while it scrolls. As today, they don't go near the top of a page.
- Stopping changes nothing. The 1.5 seconds go away, and so does waiting for the page to rest after a finger.
- The page keeps its size and never jumps. The bars slide over it while it scrolls; the slim strip on a handheld stays as it is while they are away. GeckoView has setDynamicToolbarMaxHeight and setVerticalClipping for this. What a site fixes to its lower edge must stay visible and work, the round corners stay, and the cursor still hits what it points at. At the top of a page nothing of it may lie under the header, and its end must be fully visible with the bars showing.
- A button brings them back only when it opens something of Wildfire's: Address, Bookmarks, Menu, Tabs, Find. A, B, L1, R1, L2, R2 and the sticks leave them alone.
- They always come back at the top of a page, on a new page, in another tab, and on a page too short to scroll. The cursor pushed against the upper edge brings them back too, also where the page can't scroll any further up.
- What nobody scrolled doesn't count: zooming, turning the device, the keyboard, a page that moves by itself or goes back to its old place. Zooming matters most, because it changes the scroll position too.
- Holding R3, the setting "Hide bars while scrolling", full screen video and web games stay as they are.

Tests: slow and fast scrolling, by stick, D-pad and finger; stopping for 10 seconds with the bars away and with them showing; aiming with the left stick after scrolling; A on a link, B, L1, R1 and zooming with the bars away; turning round; the upper edge with the cursor; a short page; a new page and another tab. Change the old tests of BarsRule to the new rule, and say in the report which ones. Correct the texts that describe the old way (settings, tour, README), if there are any. Pictures: a web page with the bars showing, half way and away, at the top and at the end of the page. Compare every changed screen in 16:9, 4:3, square and on a phone, upright and sideways, also with large letters. If something is cut off, overlaps, or starts to scroll that didn't before, stop and show me the picture.

**Found in Firefox's source for it** (read, not tried):
- Once a page is taller than the view without the bars, the engine scrolls it only as far as if the bars were away (`UpdateCompositionBoundsForRCDRSF`). With the bars showing its last strip lies under them. The engine tells an app neither a page's height nor its end.
- `setVerticalClipping` moves what a site fixes to the lower edge. There is nothing of the kind for the upper edge: the view itself has to move, as Firefox does it (`EngineViewClippingBehavior`).
- `CompositorScrollDelegate` says with every change whether the player or the page did it.

## Open faults

- **Scroll bar:** the engine's own bar shows, and its ends may be cut a little by the page's round corners. GeckoView tells an app only the scroll position and the zoom, not the page's height, and has no setting that keeps the bar away from the corners.

- **Google Play services:** Firefox's engine brings along four parts of it (signing in with security keys). They are not free software, while Wildfire is under the GPL 3.0. rc13 is the first version whose licences say it. **Paul decides about it before the full 0.3.0; change nothing there until then.**

## What only Paul can try

No result from a device is known here for these. Drop what works.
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

- Fast scrolling: normal pace for half a second, then up to 5 times after 3 seconds. Paul judges it on the device; the numbers stand together in `ScrollPace.kt`.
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
- A high window ends below the time. Only above an open keyboard it takes all the room, so the question can be read.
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

**Google's check of developers** from 2027 on concerns all seven apps. The guide chat takes care of it; there is nothing to do here.

## Good to know

- **The zoom** (`Zoom.kt`), from Firefox's source: the engine says how many screen pixels a CSS pixel takes, first with a page's first paint. It swallows the first 35 screen pixels of a pinch, so the old short steps did little. It rounds the place of a finger down to whole pixels, so a step can be off by about 1%. Its upper limit is 10 times (`apz.max_zoom`), which is 1000% on a page made for phones and more on one made to fit; a page can set a lower one. Turning the device scales the page and its 100% alike. Going back brings a page's zoom back, so Wildfire keeps what its 100% was.
- While a zoom step runs, what it does to the page's place doesn't move the bars.
- `MainActivity.engineTouch` lets a test stand in for the engine and get the made-up fingers (`ZoomTest`).
- The icon of the tab "Wildfire" stands in `Kit.kt` until the next kit has it.

- While a finger is down, what it came down on must not change: `touched` turns on with the finger, and the tour's hint "Start Skip tour" became a button under it, so the tap was lost. `MainActivity.fingerOn` holds it until the finger has left.
- In the tests the app finds out on a thread of its own that there is no Hearth. Wait for it before you set `HearthTheme.status`.
- The kit's `FireSettingRow` keeps every tap for itself while it is locked, and has no way to answer one. Wildfire sees the finger before it does (`lockedTap` in `Kit.kt`); when the kit gets its own way, that goes.
- Tests that start the real app use the test's clock (`MainActivity.ownClock = false`, helpers `started()` and `letRun()`). With Compose's own clock they hung for half an hour. A test that hangs shows as a run that never ends: cancel it and read the log.
- `ReachTest` (every action of the menu can be reached) and `WaysTest` (closing, the menu's tabs, the tour, the windows) use the real app through `RealApp`, with real presses or a finger. `MainActivity.gamepad`, `MainActivity.leaves` and the test tag "quick menu" serve only them. With them the tests take 6 to 9 minutes.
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
