<p align="center"><img src="web/static/logo.png" width="110" alt="Swan logo"></p>

<h1 align="center">Swan</h1>
<p align="center">A personal Android app for saving Instagram posts, carousels, reels and stories.<br>Clay + glass design, smooth spring animations, light and dark themes.</p>

<p align="center">
  <img src="screenshots/home.png" width="240" alt="Home screen">
  <img src="screenshots/results.png" width="240" alt="Results">
  <img src="screenshots/results_dark.png" width="240" alt="Dark theme">
</p>

## Features

- **Posts and carousels:** every photo and video in a post, in full resolution
- **Reels**
- **Stories:** paste a story link or `@username` (needs login)
- **Share → Swan:** share any post or reel from the Instagram app and it loads instantly
- Preview photos and play videos before saving, then save one item or **save all**
- Files go to `Pictures/Swan` and `Movies/Swan`, so they show up in your gallery
- Login happens on Instagram's own page inside the app, so 2FA and security checks work, and Swan never sees your password

## Install

1. Download `Swan-vX.Y.Z.apk` from the [Releases](../../releases) page onto your phone.
2. Open it. If Android asks, allow installing apps from your browser or file manager.
3. Needs Android 10 or newer.

Updates install over the old version as long as they're signed with the same key.

## Build it yourself

Requirements: JDK 17+ and the Android SDK (platform 36). Then:

```bash
./gradlew assembleRelease
```

To sign release builds with your own key, create a `signing.properties` file in the project root (it's git-ignored):

```properties
storeFile=/path/to/swan-release.jks
storePassword=...
keyAlias=swan
keyPassword=...
```

Without it, release builds are signed with the debug key.

Screenshot tests render the real Compose UI on the JVM (Robolectric) into `screenshots/`:

```bash
./gradlew testDebugUnitTest
```

## Project layout

| Path | What |
|---|---|
| `app/src/main/java/.../data` | Instagram web API client, link parser, gallery downloader |
| `app/src/main/java/.../ui` | Clay + glass design system, home screen, preview player |
| `app/src/main/java/.../LoginActivity.kt` | Instagram login in a WebView |
| `web/` | The original desktop version (Python + Flask), see `web/start.sh` |

## Notes

- Instagram rate-limits heavy use. If you log in, a secondary account is safer.
- Instagram changes its internal API from time to time; if fetching breaks, an update to the client is usually needed.
- This is for personal use. Automated downloading is against Instagram's Terms of Use, and the content belongs to its creators.
