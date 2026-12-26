#!/usr/bin/env bash
# Serve the built app (app/dist) on port 8080, with the small file server that comes with Java.
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f app/dist/index.html ] || bash scripts/build-web.sh
pkill -f "jwebserver" 2>/dev/null || true
setsid nohup jwebserver -p 8080 -d "$PWD/app/dist" > /tmp/mealplan-web.log 2>&1 < /dev/null &
sleep 2
curl -sf -o /dev/null http://localhost:8080/ && echo "Meal Plan is running on port 8080."
