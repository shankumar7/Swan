"""Swan - a personal Instagram post / reel / story downloader.

Run:  python app.py            -> http://127.0.0.1:5000
      python app.py --lan      -> also reachable from your phone on the same Wi-Fi
      python app.py --demo     -> fake data, for trying the UI offline
"""
import argparse
import json
import os
import hmac
import re
import secrets
import sys
import webbrowser
from pathlib import Path
from urllib.parse import urlparse

import requests
from flask import Flask, Response, abort, jsonify, render_template, request, stream_with_context

BASE = Path(__file__).resolve().parent
CONFIG_FILE = BASE / "config.json"
COOKIES_FILE = BASE / "cookies.txt"  # optional, Netscape format, used by the yt-dlp fallback

UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/131.0 Safari/537.36")

# The media proxy only fetches from Instagram's own CDNs, so it can't be abused as an open proxy.
ALLOWED_MEDIA_HOSTS = ("cdninstagram.com", "fbcdn.net")

app = Flask(__name__)
DEMO = False
PORT = 5000
LAN_IP = None
ACCESS_KEY = None  # set in --lan mode: other devices need it, this computer doesn't


@app.before_request
def guard():
    """Protect the logged-in account.

    - Host check: blocks DNS-rebinding, where a website tricks the browser into calling this server.
    - POSTs must be same-origin JSON: blocks other websites from submitting requests (CSRF).
    - In --lan mode, other devices on the network need the access key printed at startup.
    """
    allowed_hosts = {f"127.0.0.1:{PORT}", f"localhost:{PORT}"}
    if LAN_IP:
        allowed_hosts.add(f"{LAN_IP}:{PORT}")
    if request.host not in allowed_hosts:
        abort(403)
    if request.method == "POST":
        origin = request.headers.get("Origin")
        if origin and urlparse(origin).netloc != request.host:
            abort(403)
        if not request.is_json and request.path != "/api/logout":
            abort(415)
    local = request.remote_addr in ("127.0.0.1", "::1")
    # Over LAN the connection is plain HTTP, so the Instagram password must never travel over it.
    if not local and request.path == "/api/login":
        return jsonify(ok=False, error="For safety, log in on the computer running Swan, not over Wi-Fi."), 403
    if ACCESS_KEY and not local:
        given = request.args.get("key") or request.cookies.get("swan_key") or ""
        if not hmac.compare_digest(given, ACCESS_KEY):
            abort(403)


@app.after_request
def remember_key(resp):
    if ACCESS_KEY and request.args.get("key") == ACCESS_KEY:
        resp.set_cookie("swan_key", ACCESS_KEY, httponly=True, samesite="Strict", max_age=30 * 24 * 3600)
    resp.headers.setdefault("X-Content-Type-Options", "nosniff")
    resp.headers.setdefault("X-Frame-Options", "DENY")
    resp.headers.setdefault("Referrer-Policy", "no-referrer")
    return resp


# ---------------------------------------------------------------- helpers
class FetchError(Exception):
    pass


def load_config():
    try:
        return json.loads(CONFIG_FILE.read_text())
    except Exception:
        return {}


def save_config(cfg):
    CONFIG_FILE.write_text(json.dumps(cfg, indent=2))


def parse_input(text):
    """Work out what the user pasted: a post/reel link, a story link, or a username."""
    text = text.strip()
    if not text:
        raise FetchError("Paste an Instagram link first.")
    m = re.search(r"instagram\.com/(?:[\w.]+/)?(p|reel|reels|tv)/([\w-]+)", text)
    if m:
        return {"kind": "reel" if m.group(1) in ("reel", "reels", "tv") else "post",
                "shortcode": m.group(2)}
    m = re.search(r"instagram\.com/stories/([\w.]+)(?:/(\d+))?", text)
    if m:
        return {"kind": "story", "username": m.group(1), "story_id": m.group(2)}
    m = re.fullmatch(r"@?([\w.]{1,30})", text)
    if m:
        return {"kind": "story", "username": m.group(1), "story_id": None}
    m = re.search(r"instagram\.com/([\w.]+)/?(?:\?|$)", text)
    if m:
        return {"kind": "story", "username": m.group(1), "story_id": None}
    raise FetchError("That doesn't look like an Instagram post, reel, story link or username.")


def get_loader():
    import instaloader
    L = instaloader.Instaloader(quiet=True, download_pictures=False, download_videos=False,
                                save_metadata=False, max_connection_attempts=1)
    user = load_config().get("username")
    if user:
        try:
            L.load_session_from_file(user)
        except FileNotFoundError:
            pass
    return L


def logged_in(L):
    return L.context.is_logged_in


def item(kind, url, thumb, name):
    return {"type": kind, "url": url, "thumb": thumb or url, "filename": name}


# ---------------------------------------------------------------- fetchers
def fetch_post(shortcode):
    try:
        return fetch_post_instaloader(shortcode)
    except Exception as first_err:
        try:
            return fetch_post_ytdlp(shortcode)
        except Exception:
            raise FetchError(friendly(first_err))


def fetch_post_instaloader(shortcode):
    import instaloader
    L = get_loader()
    post = instaloader.Post.from_shortcode(L.context, shortcode)
    owner = post.owner_username
    items = []
    if post.typename == "GraphSidecar":
        for i, node in enumerate(post.get_sidecar_nodes(), 1):
            if node.is_video:
                items.append(item("video", node.video_url, node.display_url, f"{owner}_{shortcode}_{i}.mp4"))
            else:
                items.append(item("image", node.display_url, None, f"{owner}_{shortcode}_{i}.jpg"))
    elif post.is_video:
        items.append(item("video", post.video_url, post.url, f"{owner}_{shortcode}.mp4"))
    else:
        items.append(item("image", post.url, None, f"{owner}_{shortcode}.jpg"))
    return {"owner": owner, "caption": (post.caption or "")[:300], "items": items}


def fetch_post_ytdlp(shortcode):
    import yt_dlp
    opts = {"quiet": True, "no_warnings": True, "skip_download": True}
    if COOKIES_FILE.exists():
        opts["cookiefile"] = str(COOKIES_FILE)
    with yt_dlp.YoutubeDL(opts) as ydl:
        info = ydl.extract_info(f"https://www.instagram.com/p/{shortcode}/", download=False)
    entries = info.get("entries") or [info]
    owner = info.get("uploader_id") or info.get("channel") or "instagram"
    items = []
    for i, e in enumerate(entries, 1):
        url = e.get("url")
        if not url:
            fmts = [f for f in e.get("formats", []) if f.get("vcodec") != "none" and f.get("acodec") != "none"]
            fmts = fmts or e.get("formats", [])
            if fmts:
                url = max(fmts, key=lambda f: (f.get("height") or 0))["url"]
        if url:
            suffix = f"_{i}" if len(entries) > 1 else ""
            items.append(item("video", url, e.get("thumbnail"), f"{owner}_{shortcode}{suffix}.mp4"))
    if not items:
        raise FetchError("No downloadable media found.")
    return {"owner": owner, "caption": (info.get("description") or "")[:300], "items": items}


def fetch_stories(username, story_id=None):
    import instaloader
    L = get_loader()
    if not logged_in(L):
        raise FetchError("Stories need you to be logged in. Open Settings (top right) to connect your account.")
    try:
        profile = instaloader.Profile.from_username(L.context, username)
        items = []
        for story in L.get_stories([profile.userid]):
            for s in story.get_items():
                if story_id and str(s.mediaid) != story_id:
                    continue
                ts = s.date_local.strftime("%Y%m%d_%H%M")
                if s.is_video:
                    items.append(item("video", s.video_url, s.url, f"{username}_story_{ts}.mp4"))
                else:
                    items.append(item("image", s.url, None, f"{username}_story_{ts}.jpg"))
    except FetchError:
        raise
    except Exception as e:
        raise FetchError(friendly(e))
    if not items:
        raise FetchError(f"@{username} has no active stories right now (or the account is private).")
    return {"owner": username, "caption": f"{len(items)} active stor{'y' if len(items) == 1 else 'ies'}", "items": items}


def friendly(err):
    msg = str(err)
    low = msg.lower()
    if "login" in low or "401" in low or "403" in low or "please wait" in low:
        return ("Instagram refused the request without a login (it rate-limits anonymous access). "
                "Connect your account in Settings and try again.")
    if "not found" in low or "404" in low:
        return "Post not found. It may be deleted, or from a private account you don't follow."
    if "private" in low:
        return "This account is private."
    return f"Couldn't fetch that: {msg[:200]}"


# ---------------------------------------------------------------- demo data
def demo_result(parsed):
    colors = [("#ff7eb3", "#7afcff"), ("#a18cd1", "#fbc2eb"), ("#f6d365", "#fda085")]
    items = []
    n = 1 if parsed["kind"] == "reel" else 3
    for i in range(n):
        a, b = colors[i % 3]
        kind = "video" if parsed["kind"] == "reel" else "image"
        items.append(item(kind, f"/demo/{i}.svg?a={a[1:]}&b={b[1:]}", f"/demo/{i}.svg?a={a[1:]}&b={b[1:]}",
                          f"demo_{parsed['kind']}_{i + 1}.{'mp4' if kind == 'video' else 'jpg'}"))
    return {"owner": parsed.get("username") or "demo.account",
            "caption": "Demo mode: this is sample data so you can try the interface.", "items": items}


@app.get("/demo/<int:i>.svg")
def demo_svg(i):
    a = request.args.get("a", "ff7eb3")
    b = request.args.get("b", "7afcff")
    if not (re.fullmatch(r"[0-9a-fA-F]{6}", a) and re.fullmatch(r"[0-9a-fA-F]{6}", b)):
        abort(400)
    svg = f"""<svg xmlns="http://www.w3.org/2000/svg" width="1080" height="1350" viewBox="0 0 1080 1350">
<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#{a}"/>
<stop offset="1" stop-color="#{b}"/></linearGradient></defs><rect width="1080" height="1350" fill="url(#g)"/>
<text x="540" y="700" font-family="sans-serif" font-size="120" fill="white" text-anchor="middle">#{i + 1}</text></svg>"""
    return Response(svg, mimetype="image/svg+xml")


# ---------------------------------------------------------------- routes
@app.get("/")
def index():
    return render_template("index.html")


@app.post("/api/fetch")
def api_fetch():
    text = (request.get_json(silent=True) or {}).get("url", "")
    try:
        parsed = parse_input(text)
        if DEMO:
            data = demo_result(parsed)
        elif parsed["kind"] == "story":
            data = fetch_stories(parsed["username"], parsed["story_id"])
        else:
            data = fetch_post(parsed["shortcode"])
        data["kind"] = parsed["kind"]
        return jsonify(ok=True, **data)
    except FetchError as e:
        return jsonify(ok=False, error=str(e)), 400


@app.get("/api/media")
def api_media():
    """Stream a file from Instagram's CDN through this server (the CDN blocks direct browser use)."""
    url = request.args.get("u", "")
    name = re.sub(r"[^\w.\-]", "_", request.args.get("name", "instagram_media"))[:120]
    host = urlparse(url).hostname or ""
    if urlparse(url).scheme != "https" or not any(host == h or host.endswith("." + h) for h in ALLOWED_MEDIA_HOSTS):
        abort(400)
    upstream = requests.get(url, headers={"User-Agent": UA, "Referer": "https://www.instagram.com/"},
                            stream=True, timeout=30)
    if upstream.status_code != 200:
        abort(502)
    headers = {"Content-Type": upstream.headers.get("Content-Type", "application/octet-stream"),
               "Cache-Control": "private, max-age=3600"}
    if upstream.headers.get("Content-Length"):
        headers["Content-Length"] = upstream.headers["Content-Length"]
    if request.args.get("dl") == "1":
        headers["Content-Disposition"] = f'attachment; filename="{name}"'
    return Response(stream_with_context(upstream.iter_content(64 * 1024)), headers=headers)


@app.get("/api/session")
def api_session():
    if DEMO:
        return jsonify(username="demo.account", logged_in=True)
    user = load_config().get("username")
    ok = False
    if user:
        try:
            ok = logged_in(get_loader())
        except Exception:
            ok = False
    return jsonify(username=user, logged_in=ok)


@app.post("/api/login")
def api_login():
    """Log in with your own account; Instaloader stores only a session file on this computer."""
    import instaloader
    body = request.get_json(silent=True) or {}
    user, pw, code = body.get("username", "").strip().lstrip("@"), body.get("password", ""), body.get("code", "").strip()
    if not user:
        return jsonify(ok=False, error="Enter your username."), 400
    L = get_loader()
    try:
        if code:
            pending = app.config.get("pending_2fa")
            if not pending:
                return jsonify(ok=False, error="Start the login again."), 400
            L = pending
            L.two_factor_login(code)
        else:
            L.login(user, pw)
    except instaloader.TwoFactorAuthRequiredException:
        app.config["pending_2fa"] = L
        return jsonify(ok=False, need_2fa=True, error="Enter the 6-digit code from your authenticator / SMS.")
    except instaloader.BadCredentialsException:
        return jsonify(ok=False, error="Wrong username or password."), 400
    except Exception as e:
        return jsonify(ok=False, error=f"Login failed: {str(e)[:200]}. Tip: you can also log in from the "
                                       f"terminal with  instaloader --login {user}"), 400
    app.config.pop("pending_2fa", None)
    L.save_session_to_file()
    save_config({"username": L.context.username})
    return jsonify(ok=True, username=L.context.username)


@app.post("/api/logout")
def api_logout():
    user = load_config().get("username")
    if user:
        try:
            import instaloader
            os.remove(instaloader.get_default_session_filename(user))
        except Exception:
            pass
    save_config({})
    return jsonify(ok=True)


# ---------------------------------------------------------------- main
if __name__ == "__main__":
    ap = argparse.ArgumentParser(description="Swan")
    ap.add_argument("--lan", action="store_true", help="listen on your local network (use from your phone)")
    ap.add_argument("--port", type=int, default=5000)
    ap.add_argument("--demo", action="store_true", help="use sample data instead of Instagram")
    ap.add_argument("--no-browser", action="store_true")
    args = ap.parse_args()
    DEMO = args.demo
    PORT = args.port
    host = "0.0.0.0" if args.lan else "127.0.0.1"
    if args.lan:
        import socket
        ACCESS_KEY = secrets.token_urlsafe(16)
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            s.connect(("10.255.255.255", 1))
            LAN_IP = s.getsockname()[0]
        except Exception:
            pass
        finally:
            s.close()
        if LAN_IP:
            print(f"\n  On your phone, open:  http://{LAN_IP}:{args.port}/?key={ACCESS_KEY}")
            print("  Only devices with this link can use Swan (and your Instagram login). It changes every start.\n")
    if not args.no_browser:
        webbrowser.open(f"http://127.0.0.1:{args.port}")
    app.run(host=host, port=args.port, debug=False, threaded=True)
    sys.exit(0)
