# OverWATCH — 3D Navigation · GNSS · RF Diagnostics

**Version 0.1.0 / Release Candidate** — natives Android-Projekt (Java) für GitHub Actions. Eigenständiges OverWATCH-HUD, Hoch- und Querformat. Android 8+ (API 26), Ziel-SDK 36. Kein Root.

> Status: Quellcode und CI-Konfiguration. Java-Syntax, XML/JSON/YAML und reine Routenlogik lokal geprüft. Der Android-Gradle-Build und die Ausführung auf realer Hardware sind noch nicht verifiziert. Kein zertifiziertes Navigationsprodukt, keine militärische Aufklärung. Vor Veröffentlichung docs/RELEASE_CHECKLIST.md abarbeiten.

## 1. APK in GitHub Actions bauen

1. ZIP entpacken. In GitHub ein privates Repository OverWATCH initialisieren. Die Inhalte des Projektordners inkl. .github/ und .gitignore in den Root des Repositorys übernehmen (settings.gradle muss oben liegen). Keine Schlüssel oder Zugangsdaten committen.
2. Auf main pushen. GitHub → Actions → OverWATCH APK (Debug). Alternativ Run workflow. Der Workflow installiert JDK 17, Gradle 8.13 und Android SDK 36, prüft Routenlogik, kompiliert/lintet und lädt OverWATCH-debug.apk als Artifact hoch.
3. Nach erfolgreichem Build den Workflow öffnen und Artifact OverWATCH-debug entpacken. Auf einem Android-Testgerät installieren. Das APK ist mit einem Debug-Schlüssel signiert, nicht für den produktiven Vertrieb. Es gelten die normalen Android-Sicherheitsabfragen.
4. Für eine dauerhafte signierte Veröffentlichung die Schritte unten ausführen. Ein Release wird zunächst als Pre-release markiert, bis die Gerätetests abgeschlossen sind.

Alternative per Git (im ausgepackten Projektordner, nach Anlegen eines Repositorys):

    git init -b main
    git add .
    git commit -m "OverWATCH Android 0.1.0"
    git remote add origin https://github.com/<DEIN-KONTO>/OverWATCH.git
    git push -u origin main

Der Projektordner enthält bewusst keinen unvollständigen Gradle-Wrapper und keine fremden APKs. GitHub Actions provisioniert die feste Gradle-Version per offizieller Gradle Action. Lokal sind JDK 17, Android SDK 36, Build Tools 35.0.0 und Gradle 8.13 nötig; dann: gradle :app:assembleDebug. Android Studio kann das Gradle-Projekt importieren. Optional einen Wrapper mit installiertem Gradle erzeugen: gradle wrapper --gradle-version 8.13.

## 2. Signiertes Release OverWATCH.apk

Privaten Signaturschlüssel selbst erstellen und sicher sichern. Derselbe Schlüssel wird für alle zukünftigen Updates gebraucht. Niemals Schlüssel, Passwort oder API-Token in Git oder Chat veröffentlichen.

    keytool -genkeypair -v -keystore overwatch-release.jks -alias overwatch -keyalg RSA -keysize 3072 -validity 10000

GitHub → Settings → Secrets and variables → Actions → New repository secret. Vier Secrets im eigenen Repository setzen:

| Secret | Inhalt |
|---|---|
| RELEASE_KEYSTORE_BASE64 | Base64 der eigenen .jks-Datei, z. B. base64 -w0 overwatch-release.jks (Linux) |
| RELEASE_STORE_PASSWORD | Keystore-Passwort |
| RELEASE_KEY_ALIAS | Alias, z. B. overwatch |
| RELEASE_KEY_PASSWORD | Key-Passwort |

Der Release-Workflow vergleicht Tag mit versionName, baut mit dem Schlüssel, prüft die Signatur mit apksigner, berechnet SHA-256 und veröffentlicht als Pre-release. Secrets gehören nicht in die APK. Die temporäre JKS-Datei wird gelöscht. Nach geprüftem Debug-Build und Gerätetest:

    git tag v0.1.0
    git push origin v0.1.0

Unter Releases findest du bei Erfolg OverWATCH.apk und OverWATCH.apk.sha256. Für Updates versionCode und versionName in app/build.gradle erhöhen, dasselbe Signaturmaterial verwenden.

## 3. Funktionen und Grenzen

| Funktion | Umsetzung in 0.1.0 |
|---|---|
| Hoch-/Querformat-HUD | Natives Layout, automatisch/manuell; Karte bleibt bei Rotation im Activity-Prozess erhalten |
| Demo-Modus | Gebündelte fiktive 3D-Stadt, simulierte Satelliten, Signalchips, Beispielroute und Baustelle, ohne Internet |
| GNSS live | Eigener GPS-Fix, Geschwindigkeit, Genauigkeit, Kompass, Azimut/Höhe, Satelliten im Fix, C/N₀-Maximum |
| 3D-Karte | MapLibre Native; offline zunächst eigene Position/Demo; explizit aktivierbarer Online-Stil (OpenFreeMap / OSM), Gebäudeextrusion sofern unterstützt |
| Routenführung | Adresse per Android-Geocoder oder Koordinaten; HTTPS-Abfrage beim eigenen/freigegebenen OSRM-kompatiblen Dienst; GeoJSON-Linie, Distanzprojektion, Abseits-Warnung, Manöver, verfügbare Wegweiser/Spuren, optionale TTS |
| WLAN | Vordergrund-Scans mit Android-Limit; SSID, Frequenz, RSSI und Sicherheit; anklickbare Signalchips am HUD, keine georteten Sender und keine BSSID-Sammlung |
| Smart Connect | Details und ausdrückliche Auswahl im Stand; Android-Systemdialog zum Hinzufügen eines berechtigten offenen Hotspots ab API 30, sonst WLAN-Einstellungen; Internetstatus über Android. Netzwechsel und Mobilfunk-Fallback sind Systemaufgabe, nicht erzwungen |
| Bluetooth / RF | Manueller 8-s-BLE-Test, aggregierte Anzahl Werbesignale und maximaler RSSI ohne IDs, Namen oder Paketinhalte; optionaler Mobilfunkstatus und Signalstärke des eigenen Geräts; kein SDR |
| VPN | System-VPN-Status, Öffnen der VPN-Einstellungen; Proton VPN separat einrichten, keine automatische Aktivierung; MAC-Randomisierung unter Systemkontrolle |
| Verkehr | Konfigurierbarer HTTPS-GeoJSON-Feed, nach Freigabe ca. alle 60 s im Vordergrund; neue/abgelaufene Meldungen, Fehler anzeigen. Kein ASTRA-Schlüssel und keine eingebaute DATEX-II/TMC-Konvertierung |
| KI, Offline-Routing und Satellitenorbits | Noch nicht implementiert; kein zertifiziertes Map-Matching/Rerouting, keine Live-Satellitenbilder |

## 4. Bedienung und Datenquellen

Erster Start im klar markierten Demo-Modus. Route erzeugt eine fiktive Route; Signalchips sind anklickbar. Live starten fordert Standortfreigabe an. Online-Karte und externe Dienste sind standardmässig deaktiviert. Scans laufen nur im Vordergrund; keine IMSI, IMEI, fremde Geräteposition, BSSID-Historie oder Kommunikationsinhalte.

Unter Einstellungen kannst du Kartenstil-URL, OSRM-Basis-URL und Verkehrs-GeoJSON-URL eintragen. Nur HTTPS ohne eingebettete Zugangsdaten. Einen eigenen oder ausdrücklich freigegebenen Routingdienst und Traffic-Proxy verwenden; öffentliche Testserver sind keine zugesicherten Produktionsdienste. Routing übermittelt Start/Ziel erst nach ausdrücklicher Bestätigung. Texteingabe nutzt den Android-Geocoder; Eingabe von Koordinaten (lat, lon) vermeidet die Adressabfrage. Die Online-Karte fragt den sichtbaren Kartenbereich beim Kartenanbieter ab. Echte Gebäudehöhen, Routen und Fahrspuren hängen von der Datengrundlage ab. Reale Strassenschilder und Verkehrsregeln haben Vorrang. Nicht während der Fahrt bedienen.

## Architektur

- MainActivity: responsives HUD und Modal
- SkyView: GNSS-Skyplot
- SensorHub: eigene Position, WLAN, BLE-Aggregate, Mobilfunk, Android-Netzstatus
- MapController: MapLibre 2D/3D, eigene Position, Route, Verkehr
- RouteProvider: Geocoding + HTTPS/OSRM
- RouteMath: geometrischer Fortschritt (Vorschau, kein zertifiziertes Map Matching)
- TrafficFeed: validierte GeoJSON-Verkehrsmeldungen
- .github/workflows: Debug-Artefakt und signiertes Tag-Pre-release

## Technische Referenzen

- https://developer.android.com/build/releases/agp-8-13-0-release-notes
- https://maplibre.org/maplibre-native/android/examples/getting-started/
- https://maplibre.org/maplibre-native/android/examples/styling/building-layer/
- https://openfreemap.org/ (OpenStreetMap-Daten, Attribution im Kartenstil beibehalten)
- https://project-osrm.org/docs/v5.24.0/api/
- https://opentransportdata.swiss/de/cookbook/road-traffic-cookbook/traffic-situations/
- https://developer.android.com/develop/connectivity/wifi/wifi-save-network-passpoint-config
- https://developer.android.com/develop/connectivity/wifi/wifi-scan

## Lokale Tests

bash tools/test-logic.sh (JDK notwendig). Java-Syntax, XML/JSON/YAML und Tests der Routenlogik wurden in der Bereitstellung geprüft. SDK-Build, MapLibre-Abhängigkeiten, Signatur, Installierbarkeit und Gerätetests stehen noch aus. Details in docs/RELEASE_CHECKLIST.md.
