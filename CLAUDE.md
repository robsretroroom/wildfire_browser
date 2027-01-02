# Wildfire

**To take over: read this file, then `docs/STATUS.md`, then wait for Paul.** He starts a new chat with: "Work on the branch `firelight-kit`, read `CLAUDE.md` and `docs/STATUS.md` there, then wait for me."

Before you change anything on screen, read `firelight_kit/FIRELIGHT.md`. Use the kit's parts and values. Never change the kit or the guide here. If a rule is missing or unclear, stop and tell Paul, so he can ask the guide chat.

`firelight_kit` is a submodule: `git submodule update --init firelight_kit` fetches it. Its own `CLAUDE.md` and `docs/STATUS.md` are for the guide chat, not for you.

## The app

A web browser for Android handhelds, made for a controller, touch works too: Kotlin, Compose, GeckoView (Firefox's engine), uBlock Origin built in. It is one of the Firelight apps, all with one design. What every button does is in `README.md`.

| Branch | For |
|---|---|
| `firelight-kit` | the work branch, everything for 0.3.0. A push builds and tests, and releases nothing. Draft pull request #1 to `main` starts its builds |
| `release-0.3.0` | releases test versions (rc), nothing else |
| `main` | the last full version. **A push releases** |

The code is in `app/src/main/kotlin/app/hearth/wildfire/`:
- `MainActivity.kt` keys, cursor, scrolling. `Screens.kt` the page with its bars, start page, tabs. `ScaleSpec.kt` the app's own units
- `Browser.kt`, `Prompts.kt` tabs and what a page asks. `Address.kt`, `Lists.kt`, `Bookmarks.kt`, `Passwords.kt`, `Dialogs.kt` the windows
- `Downloads.kt`, `DownloadService.kt`. `Data.kt` history and updates. `Prefs.kt`, `Settings.kt`, `Backup.kt`. `Setup.kt`, `Tour.kt`. `Qam.kt` the quick menu
- `Licences.kt` every part of the app with its licence: a new part needs a row there and a line in `NOTICE.md`
- `Kit.kt` and `firelight/wildfire/` Wildfire's own parts, drawn with the kit. The kit is written in at build time

## How we work

- Paul writes and reads English, often on a phone: short, plain words, the answer first. Messages from the guide chat come through him; one for it is complete and ready to paste. At most one question, alone at the end.
- **Nothing is built, pushed or released without his word.** What he reports or wishes goes on the list in `docs/STATUS.md` until he says "start". New ideas go on a list, too.
- **On "start: <version>"** you build, test and release it as a pre-release yourself, when every test ran and passed and only the expected pictures changed. Ask only if data could get lost or something contradicts one of his decisions.
- **Stop before the release and report first** when a version changes backups, restoring, saves, or deleting and moving files, or when data could get lost. Paul shows that report to the guide chat. Downloads may delete their own unfinished parts.
- **A full release and any push to `main`** need his word.
- **Going back by going forward:** Wildfire offers no older version, because Android refuses it without root and an older version may not read the newer data. When a version is bad, the last good one is released again under a higher number, after checking that it reads what the bad one wrote. Everyone then gets it through "Update".
- New instructions come on top of earlier decisions. If they clash, stop at that point and ask.
- In the guide read only what is new since the last kit. Check once, claim only what you checked, say plainly what you couldn't do.
- The report has ten lines at most: version, tests, which pictures changed and why, what only Paul can try.
- The repo is public: no keys, no passwords, nothing private. The signing key is in GitHub's secrets.

## Build and test

GitHub Actions builds, in 5 to 6 minutes. In a chat there was no Android build so far: Google's and Mozilla's servers were blocked. **Android's SDK:** Paul accepts Google's licence for it. Every chat for this app may download the SDK into its own workspace, outside the repo, without asking again. If Google's servers can't be reached from there, don't look for a way around it: GitHub builds, as before. `gh api` works, GraphQL (`gh release download`, `gh pr`) doesn't.
1. Commit, push to `firelight-kit`. Find the run: `gh api "repos/robsretroroom/wildfire_browser/actions/runs?head_sha=$(git rev-parse HEAD)" --jq '.workflow_runs[0].id'`. No run after a minute: the pull request clashes with `main`; merge `main` into the work branch.
2. `bash tools/wait-for-build.sh <run id> <folder>` waits and shows failed tests, "Tests: … ran" and every changed picture (`FIRECHANGE`).
3. `python3 tools/firelight-pictures.py decode <folder>/pictures.log <pictures> wildfire`, look at the changed ones. The log has only the changed and the new ones. Two runs of the same code are alike to the last pixel, so every change has a reason. When they are right: `python3 tools/firelight-pictures.py update <pictures> docs/firelight-pictures`.

**After a run that failed** ("Testing without waiting" in `FIRELIGHT.md` on the kit's `main`): find everything that is wrong, put it right in one go, then run only the classes that failed, with `[only WaysTest ReachTest]` in the message of the commit. The full run comes once, at the end. Only a full run counts before a release. `tools/firelight-pictures.py`, `QuickClock.kt`, `FreshFrames.kt` and `NoPixelCopy.java` come from the kit's repo: change nothing in them here.

The tests are in `app/src/test/`: `FirelightShotsTest` (screens, `real_*` are the app's own), `DownloadsTest` (with a small server), `ListsFadeTest`. Every visible change gets a picture, every behaviour a test.

## Release a test version

1. A new kit: `git -C firelight_kit fetch origin; git -C firelight_kit checkout <commit>; git add firelight_kit`. Read its part of `CHANGES.md`.
2. In `app/build.gradle.kts` raise versionCode and versionName. In `CHANGELOG.md` add the section: an introduction, first three points of at most 48 characters (the update window shows them), then the details, last the kit with its link.
3. Build and test as above, save the new pictures, build once more: no failed test, no changed picture.
4. Push that same commit: `git push origin <sha>:refs/heads/release-0.3.0`. Never put `[skip ci]` on it.
5. Check the release: a pre-release, the APK's checksum, and the key: `python3 -I tools/compare-apk-signatures.py <old apk> <new apk>`. Fetch the files with `gh api -H "Accept: application/octet-stream" repos/robsretroroom/wildfire_browser/releases/assets/<id>`.
6. Bring `docs/STATUS.md` up to date in a commit with `[skip ci]` on `firelight-kit`. Change it with every version and every decision of Paul's; what is done goes out, git keeps it.
