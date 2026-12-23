#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
javac -d "$TMP" app/src/main/java/ch/overwatch/mobile/SignalMath.java tests/SignalMathTest.java app/src/main/java/ch/overwatch/mobile/LanInventory.java tests/LanInventoryTest.java app/src/main/java/ch/overwatch/mobile/RouteMath.java tests/RouteMathTest.java
java -cp "$TMP" ch.overwatch.mobile.SignalMathTest
java -cp "$TMP" ch.overwatch.mobile.LanInventoryTest
java -cp "$TMP" RouteMathTest
