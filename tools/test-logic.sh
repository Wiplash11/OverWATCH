#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
javac -d "$TMP" app/src/main/java/ch/signalintel/mobile/SignalMath.java tests/SignalMathTest.java app/src/main/java/ch/signalintel/mobile/LanInventory.java tests/LanInventoryTest.java app/src/main/java/ch/signalintel/mobile/AccessRules.java tests/AccessRulesTest.java app/src/main/java/ch/signalintel/mobile/HistoryFormat.java tests/HistoryFormatTest.java app/src/main/java/ch/signalintel/mobile/MapMode.java app/src/main/java/ch/signalintel/mobile/MapGeometry.java tests/MapModesTest.java
java -cp "$TMP" ch.signalintel.mobile.SignalMathTest
java -cp "$TMP" ch.signalintel.mobile.LanInventoryTest
java -cp "$TMP" ch.signalintel.mobile.AccessRulesTest
java -cp "$TMP" ch.signalintel.mobile.HistoryFormatTest
java -cp "$TMP" ch.signalintel.mobile.MapModesTest
