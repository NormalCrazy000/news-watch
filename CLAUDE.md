# NewsWatch

Android page-change notifier ("a newsletter for sites without one"): checks pages periodically, notifies on new content, shows "last news N days ago". Personal project, distributed publicly only on GitHub Releases; all on-device, no server. Kotlin + Jetpack Compose, package `com.newswatch`, minSdk 26.

- `README.md`: user guide (Italian). Update it when a user-visible feature, setting or limitation changes.
- `DESIGN.md`: architecture, decisions and ideas (Italian). Tick ideas with the date when done.
- `.claude/skills/analyze-site/SKILL.md`: how to turn a URL into a verified config and push it to the phone. Use it whenever the user gives a site to monitor or reports false/missing notifications.

The user is not an Android developer: Claude writes the code and guides building and installing. Android Studio is at `/opt/android-studio`, SDK at `~/Android/Sdk`, Java 17.

## Commands

```bash
./gradlew assembleDebug                 # build
./gradlew installDebug                  # install "NewsWatch Debug" on the USB-connected phone
./gradlew testDebugUnitTest             # offline JVM tests (what CI runs)
./gradlew testDebugUnitTest -Plive      # + LiveSitesTest against real sites
./gradlew :app:testDebugUnitTest --tests '*ConfigCheckTest*' -Pconfig="$PWD/sites/<name>.json" --console=plain | grep RESULT
                                        # run a config (or a file with just a URL) through the app's code, twice
./release.sh [RELEASE [NEXT_SNAPSHOT]]  # tag a release; asks for missing versions
```

The debug build is a separate app (`com.newswatch.debug`), installed next to the official one with its own watches. Release builds need the signing key, which only GitHub Actions has: `assembleRelease` fails locally by design.

## Code map

- `data/`: `WatchConfig` (strategy + params; its doc comment is the reference for the config format), `Watch` (config + state), `WatchImport` (parses a pasted/shared URL or skill JSON, exports a watch), `WatchStore` (all watches in `files/watches.json`, mutex + atomic rename, exposes a `StateFlow`)
- `check/`: `Checker` (one function per strategy: `rss`, `json`, `css`, `header` → `Snapshot`), `AutoDetect` (plain URL → feed, then WordPress API, then main-content text), `Http` (OkHttp with a mobile browser UA)
- `work/`: `Checks` (runs checks, `apply` decides changed/unseen), `CheckWorker` (periodic WorkManager job, interval in SharedPreferences `settings`), `AddWatch`, `Notifications`
- `ui/`: `MainActivity` (handles `ACTION_SEND` and notification taps), `WatchListScreen` (list, add/edit dialog, menus)
- `sites/`: configs produced by the skill, one JSON per site

## Conventions

- Code, comments and commit messages in English; `README.md`, `DESIGN.md` and everything the user sees (UI, error messages, notifications) in Italian. UI strings are hardcoded in Italian: there is no translation.
- Checks are deterministic: no AI or heuristics at check time. Judgment belongs in the analyze-site skill, at setup.
- Prefer a new **config** over new code. Add a strategy only when none fits (see the skill's last section): `WatchConfig.STRATEGIES`, fields, JSON, `label()`, `Checker.check`, plus a `LiveSitesTest` case.
- When expected data is missing (empty selector, no `idPath` value), throw an `IOException` with an Italian message. A silent "no change" hides a broken watch.
- `Watch`/`WatchConfig` JSON is persisted on the phone: new fields must be optional with a default, and never rename existing keys.
- Tests that hit the network go in `LiveSitesTest` (gated by `-Plive`), never in the default suite: CI must not depend on external sites.
- `MainActivity`'s `ACTION_SEND` filter is also how the skill pushes configs via adb: keep it.

## Releases

`release.sh` sets `versionName`/`versionCode` in `app/build.gradle.kts`, commits, tags `vX.Y.Z`, moves to the next `-SNAPSHOT`, and pushes (must be on a clean `main` in sync with `origin`). The tag triggers `.github/workflows/release.yml`, which fails if the tag does not match `versionName`, runs the tests, and builds the APK signed with the fixed release key (secrets `RELEASE_KEYSTORE_BASE64` and `RELEASE_KEYSTORE_PASSWORD`), checks its certificate fingerprint, and attaches `newswatch-vX.Y.Z.apk` to the GitHub release. The original key is in the user's KeePass: never regenerate it, or installed apps could not be updated. Remote: `git@github.com:NormalCrazy000/news-watch.git` (SSH; `gh` may not be authenticated).
