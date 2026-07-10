#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
if [ ! -x .venv/bin/python ]; then
  python3 -m venv .venv
fi
if [ ! -f .venv/.dependencies-installed ]; then
  .venv/bin/python -m pip install --upgrade pip
  .venv/bin/python -m pip install -r requirements.txt
  touch .venv/.dependencies-installed
fi
echo "Laptop: http://127.0.0.1:5000"
.venv/bin/python app.py --host 0.0.0.0 --port 5000
