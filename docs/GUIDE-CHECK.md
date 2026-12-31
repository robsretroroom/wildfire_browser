# Guide check

31 December 2026. Wildfire **0.3.0-rc17** (commit `1dd999f`, kit 42 = `cbb11ad`) against `FIRELIGHT.md` on `main` of `firelight_kit` (`836da9d`). A report only: nothing in the app was changed.

**How it was checked:** the whole guide, the code of every screen and the pictures in `docs/firelight-pictures`. Nothing was tried on a device.

**How to read it:** "all shapes" is 16:9, 4:3, square, and a phone upright and sideways; where a shape has no picture, only the code was read (part D). Code without a folder is in `app/src/main/kotlin/app/hearth/wildfire/`. "My own decision" also means a chat for this app before this one. "Don't know" means that no reason stands in this chat, in `CLAUDE.md` or in `docs/STATUS.md`.

## A. Different on purpose (22)

### A1 Quick menu, tab This page: Reload, Bookmark, Back, Forward

- **Shapes:** 4:3 and square; touch and controller
- **The guide:** Screens, "The tiles of a quick menu": 74 high, a long name takes two lines. Nothing about four in a row
- **The app now:** All four stand in one row where every word fits (4:3), else two by two (16:9, square). The words decide, not the shape. "Stop loading" takes two lines
- **Why:** Paul decided it, 31 December (this chat)
- **Picture:** real_menu_page_43, real_menu_page_11, real_menu_loading_43, real_menu_loading_11
- **Code:** Qam.kt PageTiles, fourFit, ActTile
- **Suggestion:** Keep; add the rule to the guide if another app gets such a row

### A2 Quick menu: two shorter lines

- **Shapes:** 4:3, square, phone
- **The guide:** Screens, "What a quick menu says and does": the same names everywhere; nothing about these lines
- **The app now:** "Nothing leaves this device" under Translate page and "Or L2 and R2" under Zoom, so nothing is cut
- **Why:** Paul decided it, 31 December (this chat)
- **Picture:** real_qam_page, real_menu_page_phone
- **Code:** Qam.kt PageTab, ZoomRow
- **Suggestion:** Keep

### A3 Setup, first step: the card "Confirm button"

- **Shapes:** Square, controller
- **The guide:** Screens, "The confirm button is learned by pressing it": "A confirms. Press to change"
- **The app now:** The sentence takes two lines on the half-wide card
- **Why:** Paul decided it, 31 December (this chat)
- **Picture:** real_setup_confirm_11
- **Code:** Setup.kt Welcome, Option
- **Suggestion:** Keep

### A4 Setup, message for closing the app

- **Shapes:** 4:3 and square
- **The guide:** Screens, "A message in the setup": it may lie over text or a card for 3 seconds, never over the large buttons
- **The app now:** It lies over the card. This follows the guide; it is here because it looks like a fault in the picture
- **Why:** Paul decided it, 31 December (this chat)
- **Picture:** real_closing_setup_43, real_closing_setup_11
- **Code:** Screens.kt BrowserScreen, ClosingMessage
- **Suggestion:** Keep

### A5 Settings, System: "Notification access"

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Permissions": first our own dialog says why, then Android asks
- **The app now:** While the access is off a window with the steps opens first. While it is on, Android's list opens at once
- **Why:** My own decision: there is nothing to explain any more when somebody only wants to turn it off. Told to Paul in the report of rc17
- **Picture:** real_access, real_set_notifications
- **Code:** Settings.kt SystemPage; Dialogs.kt AccessDialog, AccessView
- **Suggestion:** Keep

### A6 Quick menu, tab Notifications with access, but Android has not connected yet

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Screens, "Quick menus": a tab that can't work isn't there; one that is only empty stays
- **The app now:** The tab is there and reads as empty until Android connects
- **Why:** My own decision: it lasts a moment, and a tab that comes and goes would move the focus. Told to Paul in the report of rc17
- **Picture:** no picture
- **Code:** MainActivity.kt qamTabs; Qam.kt NotificationsTab
- **Suggestion:** Keep

### A7 Quick menu, tab Wildfire: row "Downloads"

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Screens, "What a quick menu says and does": the line under the title says something useful
- **The app now:** "1 download running" stands under the title, and the row says "1 running" as well
- **Why:** My own decision: the row is where one goes to see it. Told to Paul in the report of rc17
- **Picture:** real_menu_wildfire_169, real_menu_wildfire_phone
- **Code:** Qam.kt WildfireRows, downloadsLine
- **Suggestion:** Keep

### A8 "Run the setup again", first step

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Closing an app": the setup's first step asks before closing only at the very first start. What B does later isn't said
- **The app now:** B does nothing there
- **Why:** My own decision: there is no step back, and leaving by accident would be worse. Told to Paul in the report of rc17
- **Picture:** no picture
- **Code:** MainActivity.kt back; Setup.kt SetupScreen (setupBack)
- **Suggestion:** Keep, or say in the guide that B leads back to Settings

### A9 Bookmarks, History, Downloads, saved passwords

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Downloads (Wildfire)" and "Empty screens" speak of screens and lists
- **The app now:** They are windows over the page, not pages of their own
- **Why:** Listed as a decision in docs/STATUS.md (written there on 30 December; no name and no day of the decision stand with it)
- **Picture:** real_bookmarks, real_history, real_downloads, real_passwords
- **Code:** Lists.kt ListWindow
- **Suggestion:** Keep

### A10 Hints of the list windows

- **Shapes:** Wide screens, and narrow ones with a controller
- **The guide:** Screen layout, hint bar: an open window shows "A Select" and "B Back"
- **The app now:** Own words: "A Open" (Copy, Pause, Continue), "X Remove", "B Close"; in a folder "B Back"; empty lists only "B Close"
- **Why:** Listed as a decision in docs/STATUS.md (written there on 31 December; no name and no day of the decision stand with it)
- **Picture:** real_bookmarks, real_downloads, real_passwords, real_history_empty
- **Code:** Lists.kt listHints
- **Suggestion:** Keep

### A11 Slider window and lists with several choices: hints

- **Shapes:** Wide screens, and narrow ones with a controller
- **The guide:** Screen layout, hint bar: "A Select" and "B Back"
- **The app now:** On the slider's bar "Change" and "B Cancel"; in lists with several choices also Unselect and "Start Done"
- **Why:** Listed as a decision in docs/STATUS.md (written there on 31 December; no name and no day of the decision stand with it)
- **Picture:** real_slider, real_several
- **Code:** Dialogs.kt SliderView, SeveralView
- **Suggestion:** Keep

### A12 A website's message with one button "OK"

- **Shapes:** Wide screens, and narrow ones with a controller
- **The guide:** Screen layout, hint bar: if Close is the only button, only "A Close"
- **The app now:** "A Select" and "B Back", because the button says OK, not Close
- **Why:** Listed as a decision in docs/STATUS.md (written there on 31 December; no name and no day of the decision stand with it)
- **Picture:** real_dialog_long
- **Code:** Dialogs.kt MessageView
- **Suggestion:** Keep

### A13 Tab view: hints

- **Shapes:** Wide screens, and narrow ones with a controller
- **The guide:** Screen layout, hint bar: an open window shows "A Select" and "B Back" in the bar
- **The app now:** Own hints: Private tabs, Switch, Close tab, New tab, "B Hide", inside the panel that slides down from the top
- **Why:** Don't know who decided; it was so before Firelight
- **Picture:** real_tabs, real_tabs_focus
- **Code:** Screens.kt TabsPanel
- **Suggestion:** Keep the words; for the place see C2

### A14 Hiding the bars while scrolling and with R3 held

- **Shapes:** All shapes; R3 only with a controller
- **The guide:** Screen layout: header and hint bar on every screen
- **The app now:** The page gets the room. On wide screens a slim strip with site and time stays. R3 held shows a message every time
- **Why:** Listed as a decision in docs/STATUS.md (written there on 30 December; no name and no day of the decision stand with it)
- **Picture:** real_bars_hidden, real_bars_hidden_phone, real_strip_loading
- **Code:** Screens.kt BrowserScreen, SlimStripView; Bars.kt
- **Suggestion:** Keep

### A15 Hints "With the cursor"

- **Shapes:** Wide web pages, controller
- **The guide:** Screen layout, "When hints show": always on a wide screen; Wildfire's "Button hints" stays and off wins
- **The app now:** The hints slide over the lower edge of the page only while the cursor moves
- **Why:** The guide keeps the setting; the sliding is don't know who decided
- **Picture:** real_browse_cursor, real_pick_hints
- **Code:** Screens.kt HintsOver
- **Suggestion:** Keep

### A16 Settings, Controls: text of "Controller"

- **Shapes:** 16:9 (where the panel "About this setting" stands)
- **The guide:** Screen layout, "When hints show": "Shows button hints or touch buttons on a narrow screen. On a wide screen the hints always stay."
- **The app now:** The second sentence says "the hints stay, unless Button hints under Look and sound hides them"
- **Why:** My own decision of a chat for this app: the guide's sentence would not be true in Wildfire. No word of Paul found
- **Picture:** real_set_controls
- **Code:** Settings.kt ControlsPage
- **Suggestion:** Keep; name the exception in the guide

### A17 Setup, step "Look"

- **Shapes:** 4:3 and square
- **The guide:** Screens, "Setup": every step has a title and a sentence
- **The app now:** The sentence is left out there, so all twelve accents are in view without scrolling
- **Why:** My own decision of a chat for this app, reason in the code. No word of Paul found
- **Picture:** real_setup_look_43
- **Code:** Setup.kt SetupScreen (low)
- **Suggestion:** Keep

### A18 Question with a text field above the keyboard

- **Shapes:** Phone held sideways
- **The guide:** Screen layout: 12 to the edges
- **The app now:** The card stands 6 from the edge while the keyboard is open, so the question can still be read
- **Why:** My own decision, reported, no objection from Paul (docs/STATUS.md)
- **Picture:** real_type_page
- **Code:** Dialogs.kt CloserWhenLow
- **Suggestion:** Keep

### A19 Downloads: the line under a name

- **Shapes:** Phone upright
- **The guide:** Shared parts, "A download looks the same in every app": name and one line under it
- **The app now:** The line may take two lines
- **Why:** My own decision, reported, no objection from Paul (docs/STATUS.md)
- **Picture:** real_downloads_phone
- **Code:** firelight/wildfire/WildfireFire.kt FireWildfireRow
- **Suggestion:** Keep; see B14 for what is still cut

### A20 Downloads button in the bar when downloads end or stand still

- **Shapes:** Wide screens
- **The guide:** Embers: fully lit for a second when done, a coal for a moment when it failed. Nothing about paused or waiting
- **The app now:** As the guide says, and paused or waiting shows only the icon
- **Why:** My own decision, reported, no objection from Paul (docs/STATUS.md)
- **Picture:** no picture
- **Code:** Screens.kt downloadsWork, DownloadsButton
- **Suggestion:** Keep; add "paused or waiting: only the icon" to the guide

### A21 Backup: what is left out

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** The Hearth folder, "Backups hold everything the player can't get back otherwise"
- **The app now:** Open tabs, history, downloads and passwords are not in it, and the row and its text say so for passwords only
- **Why:** Listed as a decision in docs/STATUS.md (written there on 30 December; no name and no day of the decision stand with it)
- **Picture:** real_set_weekly
- **Code:** Backup.kt json; Settings.kt SystemPage
- **Suggestion:** Keep; perhaps name all four in the text

### A22 Current tab in the tab view

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Focus: only the item with the focus stands out; Embers: a lit ember marks the current one
- **The app now:** The title and the letter of the current tab are in the accent, without an ember
- **Why:** Don't know
- **Picture:** real_tabs, real_tabs_phone
- **Code:** Screens.kt TabCard
- **Suggestion:** Keep, or put a lit ember before the title

## B. Still to correct (43)

### B1 About Wildfire: the button "Close"

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Dialogs": a button that stands alone and only closes is quiet
- **The app now:** "Close" has the accent (it shows when the focus is away; with the focus it is cream like every button)
- **Why:** The rule is newer than kit 42
- **Picture:** real_about, real_about_phone
- **Code:** Dialogs.kt AboutView
- **Suggestion:** Change it

### B2 A website's message: the button "OK"

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Dialogs": the same rule, OK is named there
- **The app now:** "OK" has the accent
- **Why:** The rule is newer than kit 42
- **Picture:** real_dialog_long
- **Code:** Dialogs.kt MessageView
- **Suggestion:** Change it

### B3 Test for the buttons of windows

- **Shapes:** No screen
- **The guide:** Shared parts, "Dialogs": each app has a test that no window has a glass button
- **The app now:** There is none. The windows use only Accent and Quiet, the tour card Primary and Quiet
- **Why:** The rule is newer than kit 42
- **Picture:** no picture
- **Code:** Dialogs.kt DialogButton; Tour.kt TourView
- **Suggestion:** Add the test

### B4 Tour card: the button "Next"

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Dialogs": the main action on a tour's card is `Accent`; `Primary` is for pages
- **The app now:** "Next" and "Start browsing" are `Primary`. Both kinds are in the accent
- **Why:** Don't know
- **Picture:** real_tour_page, real_tour_bookmarks
- **Code:** Tour.kt TourView
- **Suggestion:** Change it to Accent

### B5 "Wildfire stopped": the button "Continue"

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Focus: a main button, Continue too, is in the accent without the focus
- **The app now:** "Continue" is glass like the other two; without the focus nothing shows which one is the main one
- **Why:** Don't know
- **Picture:** real_crash, real_crash_43, real_crash_phone
- **Code:** Dialogs.kt CrashView, CrashButton
- **Suggestion:** Change it to Primary; the other two see C3

### B6 Tour, card "Tabs": the hint "Start Tabs"

- **Shapes:** Every shape with hints, controller
- **The guide:** Screens, "Tours": the matching button in the hint bar glows too
- **The app now:** It stays dim. The card's own "Start Skip tour" takes the same name (hint-Start), so the light goes to the place under the card. The cards for X, Y and Select are right
- **Why:** A fault, found in this check
- **Picture:** real_tour_tabs, real_tour_43
- **Code:** Kit.kt HintOf; Tour.kt TourOverlay, TourView
- **Suggestion:** Change it: the hint on the card gets no tour target

### B7 Tour, card "The quick menu": the hint "Select Menu"

- **Shapes:** 4:3 and square, controller
- **The guide:** Screens, "Tours": the matching button in the hint bar glows too; Screen layout: Select goes first when there is not enough room
- **The app now:** The hint is not in the bar, because "Click" is longer than "Open", so only the button in the header is lit
- **Why:** Follows from two rules together
- **Picture:** real_tour_menu_43, real_tour_menu_11
- **Code:** Screens.kt BrowserScreen (hints); Tour.kt TourOverlay
- **Suggestion:** Keep, or keep the explained hint in the bar during the tour

### B8 Tour, card "The quick menu": words

- **Shapes:** All shapes, controller
- **The guide:** Screens, "Tours": a card that explains the menu says "After the tour, Start opens the menu", never only "Start opens the menu"
- **The app now:** "Select opens it: this page, ..." and "Start slides your tabs down", without "After the tour"
- **Why:** Don't know
- **Picture:** real_tour_menu, real_tour_tabs
- **Code:** Tour.kt tourSteps
- **Suggestion:** Change it on both cards

### B9 Every choice window: engine, theme, text size, homepage, folders ...

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Pickers": a lit ember on the current choice and coals on the others
- **The app now:** The current one has the ember, the others have nothing. Only the question for the letter has coals
- **Why:** Don't know
- **Picture:** real_pick, real_pick_43, real_pick_phone, real_letter
- **Code:** Dialogs.kt PickView (coals), ChoiceRows; Settings.kt pick
- **Suggestion:** Change it wherever there is a current choice

### B10 Long press on a link or picture

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Long-press": a small solid card next to the item, list rows, focus on the first row; "Dialogs": it dims about half as much
- **The app now:** A large window in the middle with the address as its title and the full dimming. The rows have no icons
- **Why:** Don't know
- **Picture:** no picture
- **Code:** MainActivity.kt onContextMenu (Dlg.Pick)
- **Suggestion:** Change it to FirePopupMenu, with a picture

### B11 Start page without bookmarks

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Empty screens": centred icon or logo, dim, a serif title, one sentence, one button
- **The app now:** The bright logo, the heading BOOKMARKS and one quiet line at the left. No title, no button; nothing visible has the focus
- **Why:** Don't know
- **Picture:** real_newtab_empty
- **Code:** Screens.kt StartPageView
- **Suggestion:** Change it, or name the start page as an exception

### B12 Bookmarks, History, Downloads, passwords when empty

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Empty screens"
- **The app now:** A title and one quiet line in a small window
- **Why:** Don't know; perhaps because they are windows
- **Picture:** real_history_empty, real_bookmarks_empty
- **Code:** Lists.kt ListWindow
- **Suggestion:** Guide first: does the rule count inside a window?

### B13 Notifications when empty

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Empty screens"
- **The app now:** The line under the title says "Nothing new" and below it stands "No notifications", the same thing twice; no icon
- **Why:** Don't know
- **Picture:** no picture
- **Code:** Qam.kt NotificationsTab, qamHeader
- **Suggestion:** One line is enough; add a picture

### B14 Downloads: long lines

- **Shapes:** Phone upright
- **The guide:** Shared parts, "Downloads (Wildfire)": the line says how much is there
- **The app now:** "Waiting for the connection · 31 ..." is cut even with two lines, and names lose most of their letters beside the percent, the button and the X
- **Why:** Not enough room; known from the picture
- **Picture:** real_downloads_phone
- **Code:** WildfireFire.kt FireWildfireRow; Downloads.kt line; Lists.kt WindowRow
- **Suggestion:** Change it: "Waiting · 31 MB of 48 MB", or the button below

### B15 Downloads: "Tap to open" on a finished file

- **Shapes:** All shapes, with a controller
- **The guide:** Screen layout, hint bar: words fit what the button does; the guide has other words for touch and controller elsewhere ("by touch ...")
- **The app now:** "Tap to open" also stands there with a controller, beside the hint "A Open"
- **Why:** Don't know
- **Picture:** real_downloads
- **Code:** Downloads.kt line
- **Suggestion:** Change it: only the size with a controller

### B16 A web page that doesn't load

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Errors": icon or logo, title, sentence, Try again and Back
- **The app now:** Nothing of Wildfire's own: the ember in the address bar turns to a coal for a moment and the engine shows what it has
- **Why:** On the list "Later" in docs/STATUS.md (7)
- **Picture:** no picture
- **Code:** Browser.kt onPageStop
- **Suggestion:** Change it after 0.3.0, as listed

### B17 Android's question about notifications in the setup

- **Shapes:** All shapes, Android 13 and newer
- **The guide:** Shared parts, "Permissions": first our own dialog says why (Not now, Continue); "What a setup asks": notifications belong to Extras
- **The app now:** Next in the step Search opens Android's question at once. Only a small note in that step announces it
- **Why:** Don't know
- **Picture:** real_setup_search
- **Code:** Setup.kt askNotificationsOnce, Search
- **Suggestion:** Change it: a task in Extras, or our own dialog first

### B18 Camera, microphone and place for a website; default browser; do not disturb

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Permissions": our own dialog first; after a no a coal and "Allow in Android settings"
- **The app now:** Wildfire asks for the website ("wants to ..."), but Android's own permission, the default browser and do not disturb open without a word of ours. After a no nothing says how to allow it
- **Why:** Don't know
- **Picture:** real_dialog_allow (the website's question only)
- **Code:** MainActivity.kt onAndroidPermissions, onPermission; Settings.kt askDefaultBrowser; Qam.kt QuickTab
- **Suggestion:** Change it for camera and microphone; the rest as Paul likes

### B19 Settings, System: "Notification access" when off

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Permissions": when the answer is no, a coal and "Allow in Android settings"
- **The app now:** The row says "Off" without a coal
- **Why:** Don't know
- **Picture:** real_set_notifications, real_set_system_end
- **Code:** Settings.kt SystemPage
- **Suggestion:** Change it

### B20 Phone held sideways with a camera at the side

- **Shapes:** Phone sideways, touch and controller
- **The guide:** Further decisions, "Phones keep clear of the camera": a gap of 8 next to it (`FIRE_CAMERA_GAP`), once with `fireClearOfCamera()`
- **The app now:** The app leaves exactly the camera's room, without the 8
- **Why:** Don't know; own code, older than the kit's part
- **Picture:** no picture (tested by cameraSideways)
- **Code:** Screens.kt BrowserScreen (windowInsetsPadding)
- **Suggestion:** Change it

### B21 Quick menu on a phone sideways with a camera on the menu's side

- **Shapes:** Phone sideways
- **The guide:** Further decisions, "Panels at the screen's edge": the glass goes on to the edge, only the content keeps clear
- **The app now:** The menu and its dimmed layer lie inside the padding and end beside the camera; tab view, windows and tour too
- **Why:** Don't know
- **Picture:** no picture
- **Code:** Screens.kt BrowserScreen; Qam.kt QuickPanel
- **Suggestion:** Change it together with B20

### B22 Quick menu button in the header

- **Shapes:** 4:3; touch and controller
- **The guide:** Screen layout, header: the turned symbol where the menu comes from below
- **The app now:** On 4:3 the menu comes from below, but the button shows the symbol for the side. Square and phone upright are right
- **Why:** Don't know; the code asks for the screen's orientation, not for where the menu comes from
- **Picture:** real_menu_page_43, real_newtab_43
- **Code:** Screens.kt BrowseTop (upright)
- **Suggestion:** Change it

### B23 Tab view and quick menu: the page's old hints

- **Shapes:** Wide screens
- **The guide:** Screen layout, hint bar: the page's old hints never stand dimmed behind
- **The app now:** They stay dimmed at the bottom while the tab view is open, and beside the open quick menu
- **Why:** Don't know
- **Picture:** real_tabs, real_menu_page_169
- **Code:** Screens.kt BrowserScreen, TabsPanel; Qam.kt QuickPanel
- **Suggestion:** Change it for the tab view; for the quick menu see C1

### B24 Long names on tab cards and bookmark tiles

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Further decisions, "Long names": the focused item shows the full name by scrolling it
- **The app now:** Only the rows of the list windows do it. Tab cards and the tiles of the start page stay cut
- **Why:** Don't know
- **Picture:** real_tabs, real_tabs_phone
- **Code:** Screens.kt TabCard, StartPageView; WildfireFire.kt FireWildfireRow does it
- **Suggestion:** Change it with fireLongName

### B25 Bookmarks on the start page

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Screens, "Tiles with an icon or a picture": `FireIconTile` also for sites: the picture on top, a quiet bar with the name
- **The app now:** Own glass tiles: icon, name below, the whole tile turns cream
- **Why:** Don't know
- **Picture:** real_newtab, real_newtab_focus, real_newtab_phone
- **Code:** Screens.kt StartPageView
- **Suggestion:** Change it, or take sites out of the guide's line

### B26 Buttons with only an icon, for TalkBack

- **Shapes:** All shapes, touch
- **The guide:** Further decisions, "TalkBack": every icon-only button gets a spoken label
- **The app now:** None on: up and down in the find bar, the X on tab cards, the X on notifications. The accent colours have none either, only the chosen one says "Chosen"
- **Why:** Don't know
- **Picture:** real_find, real_tabs, real_menu_notifications_169, real_set_look
- **Code:** Screens.kt FindBarView, TabCard; Qam.kt NotifRow; Kit.kt HButton, SvgIcon; Settings.kt Swatches
- **Suggestion:** Change it

### B27 Row of four: Reload, Back, Forward, for TalkBack

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Further decisions, "TalkBack"
- **The app now:** The kit's row gets an empty title beside the real one, so an empty text stands in what is read out
- **Why:** My own decision: the kit has no such tile and must not be changed here
- **Picture:** real_menu_page_43
- **Code:** Qam.kt ActTile
- **Suggestion:** A small tile without a second line in the kit

### B28 Icons in the accent without the focus

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Icons in rows": never the accent colour without the focus
- **The app now:** The search icon in the start page's address bar, the shield beside "blocked", the lock in the slim strip and "to confirm" in an unlocked slider are in the accent
- **Why:** Don't know
- **Picture:** real_newtab, real_browse, real_bars_hidden, real_qam_moving
- **Code:** WildfireFire.kt FireWildfireHeader; Screens.kt SlimStripView; Qam.kt SliderRow
- **Suggestion:** Guide first: does the rule count for the header? Then change it

### B29 Colours written into the app

- **Shapes:** Mostly all shapes
- **The guide:** Colours, type and logos, and checklist 14: no colours of the app's own
- **The app now:** Cursor (white and near black), diagnostic line (black, yellow, 11 instead of a kit size), white behind site icons; the old palette in Theme.kt is still there under the kit's
- **Why:** Older than Firelight
- **Picture:** real_browse_cursor
- **Code:** Screens.kt BrowserScreen, DiagLine; Dialogs.kt SiteIcon; Theme.kt palette
- **Suggestion:** Keep the cursor and the white; change the diagnostic line

### B30 Quick menu: own copies of kit parts

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** The Firelight kit: use the kit's parts (`FireQuickPanel`, `FireSliderCard`, `FireNoticeRow`, `FireMediaCard`)
- **The app now:** Panel, slider, notifications and music card are Wildfire's own, drawn like the kit's; the play sign is slimmer than the kit's
- **Why:** Don't know; older than those kit parts, as far as I can see
- **Picture:** real_qam_music, real_menu_quick_169, real_menu_notifications_169
- **Code:** Qam.kt QuickPanel, SliderRow, NotifRow, MediaView, playIcon
- **Suggestion:** Change it after 0.3.0; much risk, little to see

### B31 Own icons beside the kit's

- **Shapes:** No single screen
- **The guide:** The Firelight kit: icons come from `FireIcons`
- **The app now:** The app has its own set for back, close, plus, sun, moon, bell and more. Several of them are not used at all
- **Why:** Older than the kit
- **Picture:** no picture
- **Code:** Kit.kt Icons
- **Suggestion:** Change it: kit icons where there is one, delete the unused ones

### B32 Text field in a question

- **Shapes:** All shapes
- **The guide:** The Firelight kit: `FireField` for text fields
- **The app now:** The field is drawn by the app itself
- **Why:** Don't know
- **Picture:** real_type, real_type_page
- **Code:** Dialogs.kt DialogField, TypeView
- **Suggestion:** Change it when that window is touched

### B33 Music card: the button for the last track, for TalkBack

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Further decisions, "TalkBack": a spoken label that says what it does
- **The app now:** It is called "Back", the same word as for leaving the menu
- **Why:** Don't know
- **Picture:** real_qam_music
- **Code:** Qam.kt MediaView
- **Suggestion:** Change it to "Previous"

### B34 Settings, Hearth: signs for on and off

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Embers: one sign for on and off; "Hearth" page: Match Hearth, Use Hearth's button layout, Hearth folder
- **The app now:** Coal and switch stand in the same row, on this page only; without Hearth both rows can still be switched though they do nothing. There is no row "Hearth folder"
- **Why:** Don't know for the two signs; no folder row because Wildfire doesn't use the Hearth folder (see C4)
- **Picture:** real_set_hearth
- **Code:** Settings.kt HearthPage
- **Suggestion:** One sign; for the folder row see C4

### B35 Setup, step "Look": the theme row

- **Shapes:** 16:9, 4:3, square
- **The guide:** Screens, "Setup": Look has the theme (one row) and the accent; nothing else about it
- **The app now:** The theme row begins at the words' edge, the heading "Accent colour" and the colours 18 further right
- **Why:** Don't know
- **Picture:** real_setup_look, real_setup_look_43
- **Code:** Setup.kt LookPicker, ThemeRow; Settings.kt AccentColours
- **Suggestion:** Change it: one left edge

### B36 Setup, last step: its list

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Screens, "What a setup asks", Done: says what is still missing and how to get it
- **The app now:** What is missing (Default browser, Notification access) stands last and is out of view at first; above it stand rows that are fine. Those two rows are also indented by their ember, the others not
- **Why:** Don't know
- **Picture:** real_setup_done, real_setup_done_411
- **Code:** Setup.kt Done
- **Suggestion:** Change it: what is missing first

### B37 List windows and other high windows: the time behind them

- **Shapes:** 4:3 and square; touch and controller
- **The guide:** Screen layout: 12 to the edges; "Dialogs": never taller than the screen
- **The app now:** A high window ends in the middle of the strip, so half of the dimmed time and battery looks out above it
- **Why:** A fault, found in this check
- **Picture:** real_bookmarks_43, real_downloads_43
- **Code:** Lists.kt ListWindow; Dialogs.kt DialogFrame; Screens.kt BrowserScreen (LocalStrip is set only on a phone held upright)
- **Suggestion:** Change it: end below the strip there too

### B38 Saving a file a page made itself

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Messages at the bottom": says what to do
- **The app now:** Long press, then "Download link" on such a file only says "Save this file from the page itself"
- **Why:** The engine gives no address for it
- **Picture:** no picture
- **Code:** MainActivity.kt downloadUrl
- **Suggestion:** Keep; the entry could be left out of the menu there

### B39 Update: when Android must first allow installing

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Update": the download runs in the row, pressing always gets an answer; "Permissions": our own dialog first
- **The app now:** Android's screen opens without our own dialog; back in Wildfire a message says "Now press Update again"
- **Why:** Don't know
- **Picture:** no picture
- **Code:** Data.kt Updater.allowed, install
- **Suggestion:** Change it: go on by itself after the yes

### B40 Web pages: the scroll bar

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Screen layout: the corners of the page are clear
- **The app now:** The engine's own bar shows, its ends can be cut by the round corners
- **Why:** Known fault, no way without a script in every page, which was decided against (docs/STATUS.md)
- **Picture:** no picture
- **Code:** the engine's own; WildfireFire.kt FireWildfireSheet
- **Suggestion:** Keep for now; list "Later" (2)

### B41 Google Play services parts in the engine

- **Shapes:** No screen; the page Licences names them
- **The guide:** Shared parts, "Licences": every part with its real name and licence. It is listed, so the guide is met
- **The app now:** Four parts that are not free software come with the engine, while Wildfire is under the GPL 3.0
- **Why:** Open; Paul decides before the full 0.3.0 (docs/STATUS.md)
- **Picture:** real_licences
- **Code:** Licences.kt
- **Suggestion:** Paul decides

### B42 Test pictures that show something the app doesn't do

- **Shapes:** 4:3
- **The guide:** Picture comparison: the pictures show the app
- **The app now:** real_address_43 shows the hints dimmed, in the app they are bright; in real_tabs_43 the cards push the hints out of the picture, in the app the cards scroll and the hints stay
- **Why:** The tests build these two screens a little differently from the app
- **Picture:** real_address_43, real_tabs_43
- **Code:** app/src/test FirelightShotsTest.kt Addressing, Tabs
- **Suggestion:** Change the test

### B43 The list "Later, after the full 0.3.0"

- **Shapes:** No single screen
- **The guide:** Not in the guide, or for later
- **The app now:** Filling in addresses and cards, own scroll bar, a notification when a download finishes, add-ons, Android's text size, sync, own error page
- **Why:** On the list in docs/STATUS.md. The list for the next version is empty
- **Picture:** no picture
- **Code:** none yet
- **Suggestion:** Keep on the list

## C. Unclear in the guide (15)

### C1 Quick menu: the page's hints beside it

- **Shapes:** 16:9 and phone sideways
- **The guide:** Screen layout, hint bar: "The page's old hints never stand dimmed behind it", right after a sentence about quick menus; two sentences later "Menus that open from the bar keep it as it is"
- **The app now:** The page's hints stay, dimmed, left of the open menu
- **Why:** Read as a rule for windows only
- **Picture:** real_menu_page_169
- **Code:** Qam.kt QuickPanel; Screens.kt BrowserScreen
- **Suggestion:** Change the guide: say it for the quick menu

### C2 Tab view: window, menu or panel?

- **Shapes:** All shapes, controller
- **The guide:** Screen layout, hint bar: a window and its dimmed layer end above the bar, its hints stand in the bar
- **The app now:** The tab view covers the bar and has its hints inside, at its own lower edge
- **Why:** Don't know
- **Picture:** real_tabs
- **Code:** Screens.kt TabsPanel, TabsFrame
- **Suggestion:** Change the guide: name Wildfire's tab view, with the place of its hints

### C3 "Wildfire stopped": glass buttons, header and hint

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Crash": the error layout; "Dialogs": glass is for pages; Screen layout: every screen has a header; an open window says "B Back"
- **The app now:** A full screen without header and time. Copy details and Report on GitHub are glass, the hint says "B Close". The kit's status page counts it as a window
- **Why:** Read as a page (docs/STATUS.md calls it one)
- **Picture:** real_crash, real_crash_phone
- **Code:** Dialogs.kt CrashView
- **Suggestion:** Change the guide: page or window, and what B says

### C4 Backups without a Hearth folder

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** The Hearth folder, "Weekly backup": without the folder only Hearth saves, the other apps make none. Shared parts, "A backup before every update": Hearth and Wildfire save where "Back up now" does
- **The app now:** Wildfire never looks for the Hearth folder. Weekly backup, backup before an update and "Back up now" all go to Documents/Hearth/Wildfire, also when a Hearth folder with Backups/ is there
- **Why:** The weekly backup is listed as a decision in docs/STATUS.md (written there on 30 December; no name and no day of the decision stand with it). The place is don't know
- **Picture:** real_set_weekly, real_set_system
- **Code:** Backup.kt FOLDER, weekly, beforeUpdate
- **Suggestion:** Change the guide: name Wildfire in both places, or Wildfire learns the Hearth folder

### C5 Questions that delete something

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Dialogs": the main action has the accent, focus on Cancel when it deletes, "a button that deletes something on the side stays quiet". Screen layout, action buttons: one that can't be undone never has the accent
- **The app now:** Focus on Cancel, and "Remove" or "Clear" in the accent
- **Why:** Read so that the second rule is only for rows at the bottom of pages
- **Picture:** real_downloads_remove, real_history_remove
- **Code:** Dialogs.kt ConfirmView, ConfirmDialog
- **Suggestion:** Change the guide: say it for windows

### C6 Window "Notification access"

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Permissions": Not now and Continue. "Pickers": embers and coals. Neither fits two steps in Android's settings
- **The app now:** Two rows, one for each step, without embers and without buttons; it closes by itself once the access is there
- **Why:** My own decision how it looks; the window itself came with the task for rc17
- **Picture:** real_access, real_access_android12, real_access_phone
- **Code:** Dialogs.kt AccessView
- **Suggestion:** Change the guide: describe it for all apps with this access

### C7 Quick menu tiles: grow or ring

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Focus: Grow for tiles, Dense for menu rows and buttons in a row
- **The app now:** In the same row Bookmark is the kit's tile and Reload, Back and Forward are drawn with the kit's row, so their focus can differ
- **Why:** No own tile in the kit for them
- **Picture:** real_menu_page_169, real_qam_tile
- **Code:** Qam.kt Tile, ActTile
- **Suggestion:** Change the guide or the kit: one kind for this row

### C8 List windows: "B Close" or "B Back"

- **Shapes:** Wide screens, and narrow ones with a controller
- **The guide:** Screen layout, hint bar: windows say "B Back"; quick menus say "Close" on the tabs
- **The app now:** Lists say "Close" on the first level and "Back" in a folder. About says only "A Close", though B closes it too
- **Why:** See A10
- **Picture:** real_bookmarks, real_bookmarks_folder, real_about
- **Code:** Lists.kt listHints; Dialogs.kt AboutView
- **Suggestion:** Change the guide: allow it for lists

### C9 Buttons for a whole list

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Nothing about their words
- **The app now:** "Clear all" in History and Notifications, "Clear finished" in Downloads, "Remove all" in passwords
- **Why:** Don't know
- **Picture:** real_history, real_downloads, real_passwords
- **Code:** Lists.kt HistoryView, DownloadsView, PasswordsView; Qam.kt NotificationsTab
- **Suggestion:** Keep; one line in the guide would help all apps

### C10 Tour, last card with a controller

- **Shapes:** All shapes with hints
- **The guide:** Screens, "Tours": no hint for Start there, but Start still ends it
- **The app now:** So it is. Nothing on the screen says that Start works, and the word on the button is "Start browsing", beside a key called Start
- **Why:** Follows the guide
- **Picture:** real_tour_bookmarks
- **Code:** Tour.kt TourView
- **Suggestion:** Keep; perhaps "Browse" as the word

### C11 Private tabs and the start page: focus when nothing can have it

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Screen layout: a hint is only there while its button does something; the focus is always visible in the setup, elsewhere nothing is said
- **The app now:** On an empty start page the focus sits on something that can't be seen; "A" has no hint there
- **Why:** Don't know
- **Picture:** real_newtab_empty
- **Code:** Screens.kt StartPageView, startHints
- **Suggestion:** See B11

### C12 Loading a web page and the word for stopping it

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Shared parts, "Closing an app": stop in the quick menu or by touch
- **The app now:** "Stop loading" in the quick menu, "Stop" in the phone's bar, an X in the address bar on wide screens. On 4:3 and square there is no button for a finger outside the menu
- **Why:** No room in the header there
- **Picture:** real_menu_loading_43, real_strip_loading
- **Code:** Screens.kt BrowseTop (reload), TouchBarView
- **Suggestion:** Keep; the guide could name 4:3

### C13 Setup, rows with embers and rows without

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Embers: setup steps still to come are coals. Screens, "Tasks inside a setup step": cards with `task`
- **The app now:** In Extras the tasks are cards with coals. In Done the same tasks are rows with coal and "Later", beside rows without any
- **Why:** The guide describes no list for the last step
- **Picture:** real_setup_extras, real_setup_done
- **Code:** Setup.kt Extras, Done
- **Suggestion:** Change the guide: how the last step lists things

### C14 Row "Sites" that are remembered

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Nothing about rows that are forgotten by a press
- **The app now:** "example.org", under it "Desktop site · press to forget", at the right "On". One press forgets it without asking
- **Why:** Don't know
- **Picture:** real_set_sites_saved
- **Code:** Settings.kt SitesPage
- **Suggestion:** Keep; a line in the guide if other apps have it

### C15 Window "Get Ember" and links out of the setup

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Screens, "What a setup asks", Extras: nothing about other apps of the family
- **The app now:** A card "Get Ember" opens its page after the setup; a second press takes it back
- **Why:** Don't know
- **Picture:** real_setup_extras
- **Code:** Setup.kt Extras
- **Suggestion:** Keep; name it in the guide

## D. Not checked (20)

### D1 Long-press menu; "Page crashed" message; find bar with nothing found; empty notifications

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Checklist, 15
- **The app now:** Read in the code only
- **Why:** No test draws them
- **Picture:** no picture
- **Code:** MainActivity.kt onContextMenu; Browser.kt onCrash; Screens.kt FindBarView; Qam.kt NotificationsTab
- **Suggestion:** Add pictures

### D2 Settings pages Privacy, Sites, Hearth, Controls, System

- **Shapes:** 4:3 and square
- **The guide:** Shared parts and Further decisions
- **The app now:** Only Look and sound was looked at in these shapes; the others use the same page
- **Why:** No test draws them
- **Picture:** real_set_look_43, real_set_look_11
- **Code:** Settings.kt SettingsDetail
- **Suggestion:** Add pictures of one long page

### D3 Settings, windows and lists

- **Shapes:** Phone held sideways
- **The guide:** Screen layout
- **The app now:** Only the notification window, the question with a text field, the setup and one tour card have pictures there
- **Why:** No test draws them
- **Picture:** real_access_sideways, real_type_page, real_setup_sideways, real_tour_menu_sideways
- **Code:** Settings.kt; Lists.kt; Dialogs.kt
- **Suggestion:** Add a few pictures

### D4 Page, address, find bar, tab view, bookmarks, history, downloads, passwords, questions, choices, "Wildfire stopped"

- **Shapes:** Square
- **The guide:** Screen layout
- **The app now:** Read in the code and seen in 4:3 only
- **Why:** No test draws them
- **Picture:** no picture
- **Code:** Screens.kt; Lists.kt; Dialogs.kt
- **Suggestion:** Add pictures; most room is missing there

### D5 History, passwords, slider, several choices, text question, update, what changed, about

- **Shapes:** 4:3
- **The guide:** Shared parts
- **The app now:** Every window opens there in a test and its buttons keep their height; not looked at
- **Why:** The test windowsOnASquare measures only
- **Picture:** no picture
- **Code:** Dialogs.kt; Lists.kt
- **Suggestion:** Add pictures

### D6 Setup: steps Search and Done on 4:3, Search, Look, Done and Extras on square; steps on a phone sideways

- **Shapes:** 4:3, square, phone sideways
- **The guide:** Screens, "Setup"
- **The app now:** Read in the code; Welcome, the confirm button and (4:3) Look have pictures
- **Why:** No test draws them
- **Picture:** real_setup_43, real_setup_11, real_setup_sideways
- **Code:** Setup.kt
- **Suggestion:** Add pictures

### D7 Tour cards other than the menu and the tabs

- **Shapes:** 4:3, square, phone sideways
- **The guide:** Screens, "Tours"
- **The app now:** A test measures that no card covers what it explains; not looked at
- **Why:** WaysTest tour*
- **Picture:** real_tour_menu_43, real_tour_menu_11, real_tour_menu_sideways
- **Code:** Tour.kt
- **Suggestion:** Keep the test, no more pictures needed

### D8 Quick menu

- **Shapes:** Phone held sideways; the start page's menu on Light and AMOLED
- **The guide:** Screens, "Quick menus"
- **The app now:** A test finds no cut word there; not looked at
- **Why:** WaysTest nothingIsCut
- **Picture:** no picture
- **Code:** Qam.kt
- **Suggestion:** Add one picture

### D9 Music card

- **Shapes:** 4:3, square and phone
- **The guide:** Screens, "What a quick menu says and does"
- **The app now:** Only seen on 16:9
- **Why:** No test draws them
- **Picture:** real_qam_music
- **Code:** Qam.kt MediaView
- **Suggestion:** Add one picture

### D10 Wide screens used by touch without a controller

- **Shapes:** 16:9, 4:3
- **The guide:** Screen layout, "When hints show"
- **The app now:** Only the setup has pictures; the rest is the same picture with the hints as buttons
- **Why:** No test draws them
- **Picture:** real_setup_welcome_touch, real_setup_43_touch
- **Code:** Screens.kt BrowserScreen
- **Suggestion:** Keep

### D11 A tablet held upright, a split screen, a foldable

- **Shapes:** Wide and upright
- **The guide:** Further decisions, "Screen shapes"
- **The app now:** Read in the code only
- **Why:** No device, no test
- **Picture:** no picture
- **Code:** Screens.kt BrowserScreen
- **Suggestion:** Only on a device

### D12 A real web page in the frame, video in full screen, picture-in-picture, zoom, translation, reader view

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Screen layout, "With or without the band"
- **The app now:** The engine doesn't run in the tests; pictures show a drawn page
- **Why:** Only Paul on a device
- **Picture:** real_browse (drawn page)
- **Code:** Browser.kt; Screens.kt BrowserScreen
- **Suggestion:** Only on a device

### D13 Android's own parts: start screen, app icon and its one-colour version, installer, notification of a download, permission questions, file picker

- **Shapes:** All shapes
- **The guide:** Screens, "Android's start screen" and "App icons"
- **The app now:** Colours and files read; how Android shows them not seen
- **Why:** Only Paul on a device
- **Picture:** real_start, real_icon
- **Code:** res/values; DownloadService.kt; Data.kt Updater
- **Suggestion:** Only on a device

### D14 Sounds, vibration, animations, how fast the focus follows

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Sounds; Screens, "The quick menu moves"
- **The app now:** Which sound is called was read and partly tested; nothing was heard or seen moving
- **Why:** Only Paul on a device
- **Picture:** no picture
- **Code:** Sounds.kt; Kit.kt; ScrollPace.kt
- **Suggestion:** Only on a device

### D15 TalkBack as it reads the screens

- **Shapes:** All shapes, by touch and with a controller
- **The guide:** Further decisions, "TalkBack"
- **The app now:** Labels read in the code (B26, B27, B33); never listened to
- **Why:** Only on a device
- **Picture:** no picture
- **Code:** Kit.kt; Qam.kt
- **Suggestion:** Only on a device

### D16 Closing (rc17)

- **Shapes:** All shapes
- **The guide:** Shared parts, "Closing an app"
- **The app now:** Tested with key presses; the real back gesture, music and downloads that go on, and a link from a mail app are not
- **Why:** Only Paul on a device
- **Picture:** real_closing_start, real_closing_start_android
- **Code:** MainActivity.kt back
- **Suggestion:** Only on a device

### D17 Quick menu and notification access (rc17) on real 4:3, square and Android 13

- **Shapes:** 4:3, square
- **The guide:** Screens, "Quick menus"
- **The app now:** Pictures and tests only
- **Why:** Only Paul on a device
- **Picture:** real_menu_page_43, real_menu_page_11, real_access
- **Code:** Qam.kt; Dialogs.kt AccessDialog
- **Suggestion:** Only on a device

### D18 Backups and updates on a real device; restoring on another one; SD card

- **Shapes:** No single shape
- **The guide:** The Hearth folder; Shared parts, "Update"
- **The app now:** Tested with a folder in memory and made-up releases
- **Why:** Only Paul on a device
- **Picture:** real_set_weekly, real_no_backup
- **Code:** Backup.kt; Data.kt Updater
- **Suggestion:** Only on a device

### D19 Downloads on real sites: pause, lost Wi-Fi, several at once

- **Shapes:** All shapes
- **The guide:** Shared parts, "Downloads (Wildfire)"
- **The app now:** Tested with a small server only
- **Why:** Only Paul on a device
- **Picture:** real_downloads_paused
- **Code:** Downloads.kt; DownloadService.kt
- **Suggestion:** Only on a device

### D20 Setup, header held upright, hints and their touch areas, licences, Ember's keyboard over a question, the cursor at the page's edges, fast scrolling, a controller with swapped letters

- **Shapes:** As in docs/STATUS.md, "What only Paul can try"
- **The guide:** Screen layout; Screens, "Setup"
- **The app now:** Pictures and tests only
- **Why:** Only Paul on a device
- **Picture:** real_camera_setup, real_camera_page, real_licences
- **Code:** see docs/STATUS.md
- **Suggestion:** Only on a device
