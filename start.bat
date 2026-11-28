@echo off
REM Windows launcher. Double-click it. First run sets everything up.
cd /d "%~dp0"
if not exist .venv (
  py -3 -m venv .venv || python -m venv .venv
  .venv\Scripts\pip install -q -r requirements.txt
)
.venv\Scripts\pip install -q -U yt-dlp instaloader
.venv\Scripts\python app.py %*
