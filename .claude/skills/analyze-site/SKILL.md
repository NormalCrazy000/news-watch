---
name: analyze-site
description: Analyze a website page the user wants to follow in NewsWatch and produce (and verify) the change-detection config for it; extend the app with a new strategy only when no existing one fits. Use when the user gives a URL to monitor, says a site isn't detected well, gets false/missing notifications, or invokes /analyze-site.
---

# Analyze a site for NewsWatch

Goal: find the most **deterministic** signal that "something new was published" on the page, express
it as a NewsWatch config, prove it works with the app's own code, and hand it to the phone.
AI judgment is used here, once, at setup — never at check time.

## The config format

```json
{
  "name": "Short human name",
  "url": "https://page/the/user/opens",
  "config": { "strategy": "...", "source": "https://what/we/fetch", ... }
}
```

Strategies (implemented in `app/src/main/java/com/newswatch/check/Checker.kt`; the doc comment on
`WatchConfig` is the reference):

| strategy | fields | fingerprint |
|---|---|---|
| `rss` | `source` = feed URL | id/link of newest item (+ date, title) |
| `json` | `source`, `idPath`, optional `datePath`, `titlePath` (dotted, numbers index arrays: `0.title.rendered`) | value at `idPath` |
| `css` | `source`, `selector`, `mode` = `text` / `count` / `first`, optional `attr` (e.g. `href`), optional `remove` (selectors dropped first) | hash of text / number of matches / first match's text or attr |
| `header` | `source` | `ETag` or `Last-Modified` |

## Procedure

Prefer, in order: **rss > json (API) > css `first` > css `count` > css `text` > header**. Items with an
id and a date give a real "last news day"; page hashes only say "something changed".

1. **Fetch the page** with a browser UA and look at it:
   `curl -sL -A "Mozilla/5.0 (Linux; Android 14) Chrome/128.0 Mobile Safari/537.36" URL`
   Also fetch it twice and `diff` — note anything that changes on every request (tokens, obfuscated
   emails, timestamps, random ads): it must be excluded.
2. **Feed?** `<link rel="alternate" type="application/rss+xml|atom+xml">`, then try `/feed`, `/rss`,
   `/feed.xml`, `/atom.xml`, `/rss.xml`, `?format=feed` (Joomla). Check it really returns XML with items
   (some sites redirect `/feed` to HTML) and that it covers *this* section, not the whole site.
3. **API?**
   - WordPress (`wp-json`, `wp-content`): `/wp-json/wp/v2/posts?per_page=1&_fields=id,date,title,link`,
     filtered by `categories=<id>` (body class `category-<id>`, or `/wp-json/wp/v2/categories?slug=<slug>`)
     or `tags=`. Events plugins: try `/wp-json/tribe/events/v1/events?per_page=1` (The Events Calendar)
     or a custom post type listed in `/wp-json/wp/v2/types`.
   - Drupal `/jsonapi`, Ghost `/ghost/api/content/`, Squarespace `?format=json`, Wix/others: look in the
     page's scripts and the browser network calls for a JSON endpoint behind the list.
4. **HTML list.** Find the container of the news/event items and a selector for one item. Prefer
   `css` + `mode: first` with the newest item's link (`attr: "href"`) — notifications then show the
   title. If order isn't newest-first, use `count` or `text` on just the list container. Put noisy
   parts in `remove`. Avoid selectors that depend on generated class names (`.css-1x2y3z`).
5. **JavaScript-rendered?** If the HTML has no items but the browser shows them, the data comes from
   an XHR/JSON call: find it (inline `<script>` JSON, `__NEXT_DATA__`, network calls) and use `json`.
6. **Write the config** to `sites/<short-name>.json`.
7. **Verify with the app's code** (`ConfigCheckTest` fetches twice and fails if unstable):
   ```
   ./gradlew :app:testDebugUnitTest --tests '*ConfigCheckTest*' -Pconfig="$PWD/sites/<name>.json" --console=plain 2>&1 | grep RESULT
   ```
   Expect `RESULT stable=true` and a sensible title/date. To see what the app's own auto-detection
   would pick, put just the URL in a scratch file and pass that file instead.
8. **Send it to the phone** (USB debugging on, app installed) — same as "Share → NewsWatch":
   ```
   json="$(tr -d '\n' < sites/<name>.json)"
   adb shell am start -a android.intent.action.SEND -t text/plain -n com.newswatch/.ui.MainActivity \
       --es android.intent.extra.TEXT "'${json//\'/\'\\\'\'}'"
   ```
   (adb runs it through the phone's shell, hence the single quotes.) The app opens the dialog
   prefilled; the user taps *Salva*. A config for a URL already watched replaces its config.
   Without adb: give the user the JSON to paste into *+* in the app.
9. Tell the user in one or two lines which signal you chose and why, and any caveat.

## When no strategy fits

Only then extend the app — the official app gets it only with the next release, so say so first:
1. Add the strategy to `WatchConfig` (`STRATEGIES`, fields, JSON, `label()`) and to `Checker.check`.
2. Keep it deterministic and throw an `IOException` with an Italian message when the expected data
   is missing (a silent "no change" hides a broken watch).
3. Add the site to `LiveSitesTest`, run `./gradlew testDebugUnitTest`, then the config check above.
4. Try it on the phone: `./gradlew installDebug` installs "NewsWatch Debug" next to the official app.
   Send the config as in step 8, but to `com.newswatch.debug/com.newswatch.ui.MainActivity`.
5. Once released (`./release.sh`, run by the user) and updated on the phone, send it to the official app.
