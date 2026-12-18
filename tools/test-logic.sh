#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
javac -d "$TMP" app/src/main/java/ch/overwatch/mobile/RouteMath.java tests/RouteMathTest.java
java -cp "$TMP" RouteMathTest
