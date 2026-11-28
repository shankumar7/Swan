<p align="center"><img src="static/logo.png" width="120" alt="Swan logo"></p>

<h1 align="center">Swan</h1>
<p align="center">A personal Instagram downloader for posts, carousels, reels and stories, with a glassmorphism UI.</p>

---

Swan runs on your own computer. Paste a link, preview everything in it, and save one item or all of them.

| Paste | Downloads |
|---|---|
| `instagram.com/p/…` | Photo, video or every slide of a carousel |
| `instagram.com/reel/…` | The reel video |
| `instagram.com/stories/user/…` or `@user` | That account's current stories (needs login) |

## Run it

You need **Python 3.9+** ([python.org](https://www.python.org/downloads/)). On Windows, tick *Add Python to PATH* during install.

**Windows:** double-click `start.bat`.

**macOS / Linux:**

```bash
./start.sh
```

The first run installs everything into a local `.venv` folder. Your browser then opens at http://127.0.0.1:5000.

### Use it from your phone

```bash
./start.sh --lan
```

(Windows: `start.bat --lan`.) The terminal prints an address like `http://192.168.1.20:5000`. Open it on your phone over the same Wi-Fi, then choose **Add to Home screen** to get the Swan icon.

### Try the UI without Instagram

```bash
./start.sh --demo
```

## Logging in

Instagram limits anonymous requests, and stories always need an account. Click the account button (top right) and log in with your own account. 2FA is supported.

- Your password goes straight to Instagram. Swan keeps only Instaloader's session file on your computer, plus the username in `config.json`.
- If the in-app login is refused (Instagram sometimes asks for a checkpoint), log in once from the terminal instead, then type your username in Swan:

  ```bash
  .venv/bin/instaloader --login YOUR_USERNAME
  ```

- Optional: put a Netscape-format `cookies.txt` exported from your browser in this folder, and the yt-dlp fallback will use it.

Use a secondary account if you can. Instagram may challenge or temporarily restrict accounts that make a lot of automated requests.

## When it stops working

Instagram changes its internals often. The launchers upgrade `instaloader` and `yt-dlp` on every start, which fixes most breakages. If it still fails, wait a few hours (rate limits) or log in again.

## Note

This is for personal use. Downloading with automated tools is against Instagram's Terms of Use, and the content belongs to its creators. Don't repost other people's media without permission.
