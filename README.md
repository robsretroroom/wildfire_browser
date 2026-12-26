# Wildfire

A controller-first web browser for Android handhelds, in [Hearth](https://github.com/robsretroroom/hearth_frontend)'s design.

Wildfire runs on Firefox's engine (GeckoView) and comes with uBlock Origin built in. Every part of it works with the controller: the D-pad jumps from link to link, the left stick moves a cursor, the right stick scrolls. Touch works too.

Wildfire is in beta. Please report what works and what does not.

## Buttons

| Button | On a page | In Wildfire's panels |
|---|---|---|
| A | Open the focused link (with the cursor showing: click) | Choose |
| B | Back a page | Close |
| X | Address bar; held: find in page | Close a tab (Tabs), remove a bookmark, visit, download or notification |
| Y | Bookmarks | New tab (Tabs) |
| D-pad | Jump from link to link | Move |
| Left stick | Cursor (tilt further to move faster) | Move, like the D-pad |
| Right stick | Scroll (tilt further to scroll faster) | |
| L3 | Click at the cursor | |
| R3 | Back to the top of the page | |
| L1 or R1, held | The D-pad moves the cursor (for devices without sticks) | |
| L1 / R1 | | Normal or private tabs (Tabs), the quick menu's tabs, the pages of Settings |
| L2 / R2 | Zoom the page out / in, both together back to 100% | |
| Select | Quick menu | Close the quick menu |
| Start | Tabs, sliding down from the top | Close the tabs |

If you confirm with B, A and B swap places. Wildfire can also take the confirm button from Hearth (Settings › Hearth). Holding A on an item does what a long press does.

A video in full screen: A plays and pauses (with the cursor showing: clicks), left and right seek, up and down change the volume, B leaves full screen. With Controller to the page on (quick menu, for web games), every button goes to the page; hold Select for a second to get it back.

## Match Hearth

Like Cauldron and Ember, Wildfire can follow Hearth's theme and accent colour (Settings › Hearth › Match Hearth). It needs Hearth 0.2.0 or newer. While it is on, Wildfire's own theme and accent are locked; they stay saved for when you turn it off.

## Privacy

- uBlock Origin blocks ads and trackers. It comes with the app and needs no setup.
- Firefox's tracking protection is set to Strict. Settings › Privacy can set it to Standard for sites that break.
- Private tabs keep no history, and their cookies are gone when they close.
- Wildfire has no account, no sync and no telemetry of its own.

## Not in this version yet

Filling in addresses and payment cards of its own (Android's password managers can fill them), and lists where several entries can be ticked. They are planned.

## Building

Every push to `main` builds the APK on GitHub (see `.github/workflows/build.yml`). The build puts uBlock Origin's latest Firefox release into the app. Builds are arm64 only. The APK is about 100 MB, nearly all of it Firefox's engine, about the same as Firefox Focus.

Firefox's engine comes as a ready-made library, so the build takes minutes. To move to a new Firefox version, raise `geckoviewVersion` in `app/build.gradle.kts`.

## Firelight

This app uses Firelight, the design shared by Hearth, Cauldron, Ember and Wildfire. How every screen should look and
behave is written down in [docs/FIRELIGHT.md](docs/FIRELIGHT.md); the shared building blocks (sizes, colours, focus,
surfaces, hints and logos) are the Firelight kit in `app/src/main/kotlin/app/hearth/wildfire/firelight`. Both are the same in all four apps. Change them in
Hearth first, then copy them unchanged to the others: the build checks this and fails when a copy differs.

## Licence

Wildfire is free software under the GNU General Public License, version 3. See `LICENSE`, and `NOTICE.md` for the parts by others. Firefox's engine is under the Mozilla Public License 2.0 (`MPL-2.0.txt`).

Copyright © 2026 Paul Ghimboasa
