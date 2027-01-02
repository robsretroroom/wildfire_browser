# Wildfire

[![Latest release](https://img.shields.io/github/v/release/robsretroroom/wildfire_browser?include_prereleases&label=release)](../../releases)
[![Build](https://img.shields.io/github/actions/workflow/status/robsretroroom/wildfire_browser/build.yml?branch=main&label=build)](../../actions)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84)

A controller-first web browser for Android handhelds, made to go with [Hearth](https://github.com/robsretroroom/hearth_frontend) and just as usable on its own.
Wildfire runs on Firefox's engine (GeckoView) and comes with uBlock Origin built in. The D-pad jumps from link to link, the left stick moves a cursor, the right stick scrolls. Touch works too.

> **Test versions.** 0.3.0 "Firelight" is out as test versions, and this page describes them. The last full version is 0.2.0. Please report what works and what does not.

## Install

1. Open the [Releases page](../../releases) and download `Wildfire-<version>.apk`.
2. Check the download against the `.sha256` file next to it.
3. Allow installs from your browser or file manager when Android asks, then install.

Wildfire needs **Android 12 or newer** (0.2.0: Android 8) on a 64-bit ARM device (arm64).

## Buttons

| Button | On a page | In Wildfire's panels |
|---|---|---|
| A | Open the focused link (with the cursor showing: click) | Choose |
| B | One step back, also while the page loads. Where none is left, a second press closes Wildfire | Back, or close |
| X | Address bar; held: find in page | Close a tab (Tabs), remove a bookmark, visit, download or notification |
| Y | Bookmarks | New tab (Tabs) |
| D-pad | Jump from link to link | Move |
| Left stick | Cursor (tilt further to move faster) | Move, like the D-pad |
| Right stick | Scroll (tilt further to scroll faster; held all the way, it gets faster and faster) | |
| L3 | Click at the cursor | |
| R3 | Back to the top of the page; held: hide the bars, or bring them back | |
| L1 or R1, held | The D-pad moves the cursor (for devices without sticks) | |
| L1 / R1 | | Normal or private tabs (Tabs), the quick menu's tabs, the pages of Settings |
| L2 / R2 | Zoom the page out / in; held: on and on; both together back to 100% | |
| Select | Quick menu | Close the quick menu |
| Start | Tabs, sliding down from the top | Close the tabs |

Android's back, as a gesture or a button, does the same as B. Closing only leaves Wildfire: tabs, downloads and what is playing carry on. A page that another app opened leads back to that app.

The quick menu has the tabs This page (only while a page is open), Wildfire (settings, bookmarks, history, downloads, a new private tab, the text size), Quick settings and Notifications (only with notification access, which you turn on in Settings › System). Stop loading is there too, in place of Reload.

If you confirm with B, A and B swap places. Wildfire can also take the confirm button from Hearth (Settings › Hearth). Holding A on an item does what a long press does.

A video in full screen: A plays and pauses (with the cursor showing: clicks), left and right seek, up and down change the volume, B leaves full screen. With Controller to the page on (quick menu, for web games), every button goes to the page; hold Select for a second to get it back.

## With Hearth

Like Cauldron and Ember, Wildfire can follow Hearth's theme and accent colour (Settings › Hearth › Match Hearth). It needs Hearth 0.2.0 or newer. While it is on, Wildfire's own theme and accent are locked; they stay saved for when you turn it off.

## Privacy

- uBlock Origin blocks ads and trackers. It comes with the app and needs no setup.
- Firefox's tracking protection is set to Strict. Settings › Privacy can set it to Standard for sites that break.
- Private tabs keep no history, and their cookies are gone when they close.
- Wildfire has no account, no sync and no telemetry of its own.

## Backups

Settings › System › Back up now saves your bookmarks and settings to Documents/Hearth/Wildfire. Wildfire also does it by itself once a week, when something changed, and before every update. The newest ten stay. Passwords, open tabs, history and downloads are not in a backup.

## Not in this version yet

Filling in addresses and payment cards of its own (Android's password managers can fill them). It is planned.

## The Firelight family

Wildfire is one of six Android apps that share one design, Firelight, and all work with a controller. Each one also works without the others.

| App | What it is |
| --- | --- |
| [Hearth](https://github.com/robsretroroom/hearth_frontend) | Launcher and library for retro games |
| [Cauldron](https://github.com/robsretroroom/cauldron_emulator) | Emulator for classic systems |
| [Skewer](https://github.com/robsretroroom/skewer_native) | Runs Switch games you dumped yourself, a fork of Peanuts Native |
| [Ember](https://github.com/robsretroroom/ember_keyboard) | On-screen keyboard |
| **Wildfire** | Web browser |
| [Woodpile](https://github.com/robsretroroom/woodpile_files) | File app |

The design guide and the shared building blocks have their own repository, [firelight_kit](https://github.com/robsretroroom/firelight_kit).

## Build

`main` still holds the last full version. The code of 0.3.0 is on the branch [`release-0.3.0`](../../tree/release-0.3.0). After cloning that branch, fetch the Firelight kit with `git submodule update --init firelight_kit`: the build needs it, and GitHub's ZIP files don't contain it.

GitHub builds the APK (see `.github/workflows/build.yml`). The build puts uBlock Origin's latest Firefox release into the app. Builds are arm64 only. The APK is about 100 MB, nearly all of it Firefox's engine, about the same as Firefox Focus.

Firefox's engine comes as a ready-made library, so the build takes minutes. To move to a new Firefox version, raise `geckoviewVersion` in `app/build.gradle.kts`.

## Licence

Wildfire is free software under the GNU General Public License, version 3. See [LICENSE](LICENSE), and [NOTICE.md](NOTICE.md) for the parts by others. Firefox's engine is under the Mozilla Public License 2.0 ([MPL-2.0.txt](MPL-2.0.txt)). The app shows them all under Settings › System › Licences.

Copyright © 2026 Paul Ghimboasa
