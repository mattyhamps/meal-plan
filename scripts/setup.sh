#!/usr/bin/env bash
# One-time setup: install app packages, then build the planner and the web app.
set -euo pipefail
cd "$(dirname "$0")/.."
(cd app && npm ci)
bash scripts/build-web.sh
echo "Setup done. Start everything with: bash scripts/start.sh"
