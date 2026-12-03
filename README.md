<p align="center"><img src="web/static/logo.png" width="96" alt="Swan logo"></p>

<h1 align="center">Swan</h1>

<p align="center">
  A personal Android app for saving Instagram posts, carousels, reels and stories to your phone's gallery.<br>
  Clean, minimal design · light &amp; dark themes · in-app updates · runs entirely on your phone.
</p>

<p align="center">
  <a href="../../releases/latest"><b>⬇ Download the latest APK</b></a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

<p align="center">
  <img src="screenshots/home.png" width="200" alt="Home, light">
  <img src="screenshots/results.png" width="200" alt="Results, light">
  <img src="screenshots/results_dark.png" width="200" alt="Results, dark">
  <img src="screenshots/update_dark.png" width="200" alt="Update banner, dark">
</p>

---

## Contents

- [Features](#features)
- [Install](#install)
- [Using Swan](#using-swan)
- [Logging in](#logging-in)
- [Updates](#updates)
- [How Swan fetches media](#how-swan-fetches-media)
- [Account safety](#account-safety)
- [Privacy and security](#privacy-and-security)
- [Troubleshooting](#troubleshooting)
- [Building from source](#building-from-source)
- [Releases](#releases)
- [Project structure](#project-structure)
- [Desktop web version](#desktop-web-version)
- [Disclaimer](#disclaimer)

---

## Features

| | |
|---|---|
| **Posts & carousels** | Every photo and video in a post, at the highest resolution Instagram serves |
| **Reels** | The reel video, with its length shown |
| **Stories** | Paste a story link or `@username` to get that account's current stories (needs login) |
| **Share → Swan** | In the Instagram app tap **Share → Swan** and the link loads straight away |
| **Preview** | Full-screen photo view and video playback before saving, plus **Share** and **Copy link** |
| **Save one or all** | Per-item save buttons that turn into a progress ring and then a check, or **Save all** |
| **Gallery folders** | Photos go to `Pictures/Swan`, videos to `Movies/Swan`, visible in any gallery app |
| **Recent** | Your last links with type, account and time, e.g. *Carousel (6 items) · @studio · 48 min ago* |
| **Details on errors** | Every failed fetch can show exactly what Instagram returned at each step |
| **In-app updates** | Swan checks this repo's releases and installs new versions for you |
| **Light & dark** | Follows your system theme. Palette taken from the Swan logo |

Requires **Android 10 or newer**. The APK is about 4.5 MB.

## Install

1. On your phone, open the [latest release](../../releases/latest) and download `Swan-vX.Y.Z.apk` from **Assets**.
2. Open the downloaded file. If Android asks, allow your browser or file manager to **install unknown apps**.
3. Tap **Install**.

Every release is signed with the same key, so new versions install over old ones and keep your login and recent links.

> Play Protect may warn about an app from outside the Play Store. That's expected for a personal app. Tap **Install anyway**.

## Using Swan

**From Instagram (fastest):** on any post or reel tap **Share**, pick **Swan**, and Swan opens with it already loading.

**By pasting:**
1. In Instagram, tap **⋯ → Copy link** (or **Share → Copy link**).
2. Open Swan and tap **Paste**. Swan fetches automatically.

**What you can paste:**

| Input | Example |
|---|---|
| Post or carousel | `https://www.instagram.com/p/ABC123/` |
| Reel | `https://www.instagram.com/reel/ABC123/` |
| Share link | `https://www.instagram.com/share/reel/…` |
| Story link | `https://www.instagram.com/stories/username/1234567890/` |
| Account's current stories | `@username` or `https://www.instagram.com/username/` |

Extra parameters such as `?igsh=…` or `?fqnt=…` are ignored.

**Saving:** tap the round button on any tile, or **Save all** for carousels. Tap a tile to preview it full screen. **Clear** on the result card takes you back to the start.

## Logging in

Public posts and reels often work without logging in. You need to log in for:

- **Stories**, which Instagram only shows to logged-in accounts
- **Private accounts you follow**
- **When Instagram limits logged-out requests** on your network (the error says so)

Tap **Log in** at the top right. Swan opens **Instagram's own login page** inside the app:

- You type your password into Instagram's page. **Swan never sees or stores your password.**
- Two-factor codes and security checks work, because Instagram handles them itself.
- Only Instagram's session cookie is kept, on your phone. **Log out** (tap your @name) deletes it along with the page's stored data.

If the login page doesn't load, Swan shows the reason with **Retry** and **Try desktop page**. The desktop page is Instagram's desktop login, which often works when the mobile one doesn't.

> Tip: if you're worried about your main account, log in with a secondary account.

## Updates

On launch Swan checks this repository's latest GitHub release. When a newer version with an APK is available:

1. An **Update available** card shows the version, size and release notes.
2. **Download & install** downloads it with progress.
3. The first time, Android asks you to allow installs from Swan (**Allow from this source**). Come back and the install continues on its own.

You can also check manually: tap the **Swan logo** → **About** → **Check for updates**.

Before installing, Swan verifies that the downloaded APK really is Swan, is newer, and is signed with the same key as the installed app.

## How Swan fetches media

Swan talks to Instagram directly from your phone. There is no Swan server.

For a post or reel it tries, in order:

1. **Instagram's web query** (logged out), the same request instagram.com makes in a browser.
2. **The public embed page** (`/p/<code>/embed/captioned/`), the page websites use to embed posts.
3. **The post's own page** (`/p/<code>/`), reading the post data Instagram embeds in it.
4. **Your account**, only if you're logged in and steps 1–3 failed.

Stories always use your account.

Swan reads the result into one list of photos and videos and picks the highest-resolution version of each. Downloads come straight from Instagram's media servers (`*.cdninstagram.com`, `*.fbcdn.net`).

> Online downloader websites (e.g. FastDL) work differently: your browser sends the link to **their** servers, which fetch from Instagram using their own accounts and proxies. That's why they sometimes work when your own network is rate-limited. Swan doesn't route anything through third-party servers.

## Account safety

No tool like this can be risk-free, because Instagram's terms don't allow automated downloading. Swan is built to keep your account's footprint small:

- **Logged out first.** Public posts and reels are fetched without your account. It's used only when needed.
- **One consistent identity.** Logged-in requests use the same browser identity as the login page you used.
- **Paced requests.** Logged-in requests are spaced at least 2.5 seconds apart.
- **Backs off.** If Instagram says "slow down" Swan pauses your account for 15 minutes; if it asks you to verify, for 1 hour. It doesn't retry in the meantime.
- **Caching.** Opening the same link within 15 minutes sends no new requests.
- **No background activity.** Swan only contacts Instagram when you fetch something. Your username is saved at login, not looked up on every launch.

## Privacy and security

- **No Swan server, analytics or ads.** The only other server Swan contacts is GitHub, to check for updates.
- **Stored only on your phone:** Instagram's session cookie, your username, recent links, and a cooldown timer. App backups are disabled.
- **Media only from Instagram's CDN.** Downloads and video playback are restricted to Instagram's media hosts over HTTPS, and they never carry your login cookies.
- **Locked-down login page.** It can only navigate to Instagram/Meta pages, has file access disabled, and doesn't reveal Swan's package name to Instagram.
- **Verified updates.** Update APKs are downloaded only from GitHub and installed only after their package name, version and signing key are checked.
- **Minimal permissions:** internet access, and permission to install updates (you're asked before it's used). No storage permission is needed: Swan writes to the gallery through Android's MediaStore.

## Troubleshooting

Every fetch error has a **Details** link listing what each step got back. Common cases:

| You see | What it means | What to do |
|---|---|---|
| `Web query: no media (Rate limit exceeded)` | Instagram is limiting logged-out requests from your network | Log in, try later, or switch networks (Wi-Fi ↔ mobile data) |
| `Embed page / Post page: no media data in page` | Instagram didn't include the post for a logged-out visitor | Log in |
| `HTTP 429` | Rate-limited | Wait a few minutes |
| `Login required` on a story | Stories need an account | Log in |
| "Instagram asked Swan to slow down… resting for N minutes" | Swan paused your account to protect it | Wait; public posts still work |
| "Instagram wants to verify your account" | Instagram triggered a security check | Open the Instagram app and complete it, then log in to Swan again |
| Login page blank or stuck | The mobile login page failed to load | Wait for the error screen, then **Try desktop page** |
| Update won't install | "Install unknown apps" is off for Swan | Allow it in the prompt, then come back |

If something still doesn't work, open an issue with a screenshot of the **Details**.

## Building from source

**Requirements:** JDK 17+, Android SDK with platform 36 and build-tools 36.

```bash
git clone https://github.com/shankumar7/Swan.git
cd Swan
```

Point Gradle at your SDK (or set `ANDROID_HOME`):

```bash
echo "sdk.dir=/path/to/Android/sdk" > local.properties
```

Debug build:

```bash
./gradlew assembleDebug
```

Signed release build: create `signing.properties` in the project root (it's git-ignored, never commit it):

```properties
storeFile=/absolute/path/to/swan-release.jks
storePassword=…
keyAlias=swan
keyPassword=…
```

```bash
./gradlew assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. Without `signing.properties`, release builds fall back to the debug key. Those can't update an installed release-signed Swan.

**Tests:**

```bash
./gradlew testDebugUnitTest
```

- `LogicTest`: link parsing, share links, the media-host allowlist, shortcode decoding, version comparison
- `EmbedParseTest`: reading posts from embed pages and from the data embedded in Instagram pages
- `ScreenshotTest`: renders the real Compose screens (light & dark) on the JVM with Robolectric into `screenshots/`

**Tech:** Kotlin, Jetpack Compose, OkHttp, Coil 3, Media3 ExoPlayer, AndroidX WebKit, Plus Jakarta Sans.

## Releases

Releases are published automatically by [`.github/workflows/release.yml`](.github/workflows/release.yml):

1. Bump `versionCode` / `versionName` in `app/build.gradle.kts`.
2. Add a `## vX.Y.Z — date` section at the top of `CHANGELOG.md`.
3. Build the signed APK and put it in `dist/` as `Swan-vX.Y.Z.apk`.
4. Commit and push to `main`.

The workflow creates a release for every APK in `dist/` that doesn't have one yet, uses that version's changelog section as the notes, and marks it **Latest**. The signing key never leaves the machine that builds the APK; GitHub only receives the signed file. Installed copies of Swan pick the release up through the in-app updater.

## Project structure

```
app/src/main/java/com/shankumar/swan/
├── MainActivity.kt          entry point, Share → Swan handling, clipboard
├── LoginActivity.kt         Instagram's login page in a hardened WebView
├── data/
│   ├── Instagram.kt         fetch routes, parsing, pacing, cooldowns, caching
│   ├── Models.kt            media models and the link parser
│   ├── Storage.kt           gallery downloader (MediaStore) and recent links
│   └── Updater.kt           GitHub release check, download, APK verification
└── ui/
    ├── Theme.kt             palette (light/dark) and typography
    ├── Components.kt        buttons, cards, inputs, progress, motion helpers
    ├── HomeScreen.kt        main screen
    ├── Preview.kt           full-screen photo/video preview
    ├── Updates.kt           update card and About dialog
    └── MainViewModel.kt     state, fetching, saving, updates
app/src/test/                unit and screenshot tests
dist/                        signed APKs waiting to be released
screenshots/                 rendered UI from ScreenshotTest
web/                         the original desktop version (Python + Flask)
```

## Desktop web version

`web/` holds Swan's first version: a small Flask app you run on a computer and use in its browser.

```bash
cd web
./start.sh          # macOS / Linux
start.bat           # Windows
```

Then open http://127.0.0.1:5000. `./start.sh --lan` makes it reachable from your phone on the same Wi-Fi through a per-start access link; logging in is only allowed on the computer itself. It uses [Instaloader](https://instaloader.github.io/) and [yt-dlp](https://github.com/yt-dlp/yt-dlp), which are updated on every start.

## Disclaimer

Swan is a personal project for saving content for your own offline use. It isn't affiliated with or endorsed by Instagram or Meta. Automated downloading is against Instagram's Terms of Use, and the content belongs to its creators: don't repost other people's work without permission. Use at your own risk.

## License

[MIT](LICENSE). The license covers Swan's code only, not any content you save with it.
