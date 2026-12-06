#!/usr/bin/env bash
# Runs the tests against the reference solution WITHOUT touching your src/.
set -euo pipefail
cd "$(dirname "$0")"
tmp="$(mktemp -d)"
cp -r pom.xml src "$tmp"/
cp solution/com/ratelimiter/*.java "$tmp/src/main/java/com/ratelimiter/"
(cd "$tmp" && mvn -q test)
rm -rf "$tmp"
