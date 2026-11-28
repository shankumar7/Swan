#!/usr/bin/env bash
# macOS / Linux launcher. First run sets everything up.
cd "$(dirname "$0")"
if [ ! -d .venv ]; then
  python3 -m venv .venv && .venv/bin/pip install -q -r requirements.txt
fi
.venv/bin/pip install -q -U yt-dlp instaloader   # Instagram changes often; keep these fresh
.venv/bin/python app.py "$@"
