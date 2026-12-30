# Status

Up to date on 30 December 2026. How we work is in `CLAUDE.md`.

**Newest test version: 0.3.0-rc12** (version code 23, commit `1fe31d1`, kit 39 = `243a43c`). The newest full version is 0.2.0. Nothing is unfinished.

## List for the next version

**With kit 40 = `56e4fca`.** Paul's list of 30 December. Build it only when he says "start". It changes backups: build and test, then stop before the release and report to him first.

Read "Kit 40" in the kit's `CHANGES.md`, and in the guide "About", "Licences", "Same order everywhere", "Empty screens", "Errors", "A backup before every update" and "Going back by going forward".

1. **System:** Updates, Backup, Access (today "Android"), Help, About. About starts with "About Wildfire", "Source code" and "Licences"; "Engine" comes after them. "GitHub repository" under Updates and the copyright line at the end go.
2. **Licences** become the kit's page, one row for each part, with owner and full text. Fraunces with the full text of the OFL is missing in the app today: it has to be in (`docs/FRAUNCES-OFL.txt`).
3. **The other pages in the guide's order:** one group "Hearth"; "Sound and feel" last in Look and sound; "Buttons" first in Controls. Rows only move or get another name, every saved setting stays.
4. **Quick menu:** the tab "Quick settings" takes `FireIcons.switches`. "Settings" stays the first row of "This page"; the guide says so.
5. **"Wildfire stopped"** shows the logo (`FireDimMark`), not the coal.
6. **A backup before every update,** as the guide says. Open question to Paul: the guide's rule keeps the newest ten backups. Wildfire has no weekly backup and deletes none today, so the rule would delete older ones, also those made with "Back up now".
7. **"Going back by going forward"** goes into `CLAUDE.md`.

## Open faults

- **Scroll bar:** the engine's own bar shows, and its ends may be cut a little by the page's round corners. GeckoView tells an app only the scroll position and the zoom, not the page's height, and has no setting that keeps the bar away from the corners.

## What only Paul can try

No result from a device is known here for these. Drop what works.
- **Updates:** rc11 has to find rc12, also when GitHub lists it lower.
- **Setup** on a real phone upright and on 4:3: start by touch, then press a button on a controller. Next stays where it is.
- **Downloads** on real sites: pause and continue, Wi-Fi off and on, leaving Wildfire, the notification, the percent with several files; no lit ember or coal in the address bar after tapping a download link.
- **Fast scrolling** on a real stick, R3 pressed short and held, and a list with several choices on a real page (no test covers the handover to the page).
- **The frame:** the cursor at the page's edges, on the download button and between the hints; hints sliding in "With the cursor".
- **Ember's keyboard** over a question a website asks: a line of the question has to show.
- Older ones: learning the confirm button on a controller with swapped letters; a backup restored on another device; downloads to an SD card, also with the card out.

## Decisions that stand neither in the guide nor in the code's comments

- Fast scrolling: normal pace for half a second, then up to 5 times after 3 seconds. Paul judges it on the device; the numbers stand together in `ScrollPace.kt`.
- R3 held hides the bars until it is held again. They still show on the start page, without a controller, and while something is open over the page. The message comes every time.
- Bookmarks, History and Downloads are windows, not pages. No search field on the start page. The quick menu looks like Hearth's, not like the old boards. A web page itself is never restyled.
- Of several messages that come while Wildfire is away, only the last one shows. "Download finished" waits while anything plays in the open tab, music too.
- Every question starts on its way out ("Cancel"), because it deletes something or a website brought it up.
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

**The full 0.3.0,** only on Paul's word: one section `## 0.3.0` in `CHANGELOG.md` made from the rc sections; in `README.md` the notes about test versions and about `main` go; then pull request #1 is merged, and the push to `main` releases. Everyone on a test version has to find it.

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
- Pictures that aren't named `real_*` are samples of the design, not Wildfire's screens.
- The icon is only drawn (`ic_launcher_*.xml`); there are no ready-made `mipmap-*dpi` pictures.
- A download without a known size can't be checked for its size at the end.
- The build names the branch `firelight-kit` for the tests, pictures and the alpha. If the branch gets another name, change `.github/workflows/build.yml` with it.
- A new chat needs GitHub connected to its Claude account, with the right to push to this repo.
- A new Firefox: raise `geckoviewVersion` in `app/build.gradle.kts`.
