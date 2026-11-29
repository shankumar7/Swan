# Changelog

## v2.3.3 — 2026-11-29

### Fixed
- Logged-out fetching: Swan now reads the post data that Instagram embeds in its pages in the current format (the same data its web app uses), with proper JSON parsing, instead of only the old embed format
- Added a third logged-out route, the post's own page, tried before asking you to log in
- When Instagram rate-limits logged-out requests from your network, the error now says so and suggests logging in

## v2.3.2 — 2026-11-29

### Fixed
- Login page freezing part-way: Swan now clears Instagram's cached web data before showing the login page, stops waiting after 25 seconds, and offers **Try desktop page** (Instagram's desktop login) when the mobile page won't load. Logged-in requests then use the same desktop identity

### Added
- **Details** under fetch errors and on the login error screen, showing exactly what Instagram returned at each step, to make problems easy to diagnose

## v2.3.1 — 2026-11-29

### Fixed
- Login page showed a blank white box. Swan now presents itself to Instagram as the phone's normal Chrome (not an embedded browser), lets the page's own frames load, and shows a clear message with Retry if the page still fails
- Public reels and posts could fail with "Post not found" when Instagram hid them from logged-out requests. Swan now also tries Instagram's public embed page before asking you to log in, and explains what happened if both routes fail

### Changed
- Removed the link-status line and the decorative dots
- Login screen has a Reload button

## v2.3.0 — 2026-11-28

### Changed
- New clean, minimal design based on the Swan Stitch mockups: calm charcoal/white palette, solid cards, no blur or clay
- Headline "Save Instagram reels." with the last word rotating through reels, posts, stories and carousels
- Input card with a live link-detection status, and errors (like "Login required") shown inline
- Recent list shows the type, account and how long ago, e.g. "Carousel (6 items) · @studio.minimal · 48 min ago"
- Results: the headline folds away; a source card shows the account (with verified badge), item count, caption and a Clear button
- Full-bleed tiles with "1 of 4" and video length badges, the resolution, and a save button that turns into a progress ring and then a check
- Shimmering placeholders and a "Fetching from Instagram…" status while loading
- Preview: position pill, resolution, Save to gallery, Share and Copy link
- Update card shows MB downloaded; About shows a short description

## v2.2.0 — 2026-11-28

### Added
- In-app updates: Swan checks GitHub releases on launch, downloads the new APK with progress and opens the installer
- About & updates screen (tap the logo)
- Plus Jakarta Sans typeface, glossy clay highlights, staggered hero animation

### Account safety
- Public posts and reels are now fetched logged out; your account is only used when it's actually needed (private posts, stories)
- Logged-in requests use the same browser identity as the login page, instead of a mismatched desktop one
- Logged-in requests are spaced out, and when Instagram says "slow down" or asks to verify, Swan pauses the account (15 min / 1 hour) instead of retrying
- Results are cached for 15 minutes, so opening the same link again sends no requests
- Your username is saved at login instead of being looked up on every launch
- The login page no longer reveals Swan's package name to Instagram

### Security
- Media is only downloaded or played from Instagram's CDN over HTTPS; downloads never carry account cookies
- Updates are only downloaded from GitHub, and installed only if the APK is Swan, newer, and signed with Swan's key
- The login page can only navigate to Instagram and Meta; file access is disabled
- Logging out also clears the login page's stored data
- Web version: `--lan` mode now needs a per-start access link, login is only allowed on the computer itself, and cross-site/DNS-rebinding requests are blocked

### Fixed
- `instagram.com/share/…` links were mistaken for normal post links
- "Save all" miscounted items that were already downloading

## v2.1.0 — 2026-11-28

### Changed
- New colour palette taken from the Swan logo: charcoal `#1F2124`, white, and cool silvers and graphites in between
- Light theme: pearl and silver glass with charcoal clay buttons
- Dark theme: the logo's charcoal with white/silver clay buttons
- The logo's pinwheel now turns slowly behind the glass panels

## v2.0.0 — 2026-11-28

Swan is now a native Android app (APK).

### Added
- Native Kotlin + Jetpack Compose app for Android 10+
- New clay + glass design: puffy clay buttons, chips and tiles on frosted-glass panels over a slowly drifting colour backdrop
- Spring-physics animations: squishy press feedback, staggered results entrance, animated save progress
- Light and dark themes, following the system setting
- Share → Swan from the Instagram app
- In-app login on Instagram's own page (2FA supported)
- Full-screen photo preview and video playback
- Saves straight to the gallery (Pictures/Swan, Movies/Swan)
- Swan logo as the app icon (adaptive and themed)

### Changed
- The Python web version moved to `web/`

## v1.0.0 — 2026-11-28

### Features
- Download photos, videos and full carousels from post links
- Download reels
- Download a user's current stories (log in with your own account, 2FA supported)
- Preview everything before saving, then save one item or all of them
- Recent links, clipboard paste, and automatic link-type detection
- Works on your phone over Wi-Fi (`--lan`) and installs to the home screen
- Demo mode (`--demo`) for trying the UI offline
