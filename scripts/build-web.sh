#!/usr/bin/env bash
# Build the web version of the app into app/dist: compile the Java planner to JavaScript, then the app.
# Re-run after changing Java or app code.
set -euo pipefail
cd "$(dirname "$0")/.."
(cd planner && ./mvnw -q -DskipTests package)
cd app && npx expo export --platform web
