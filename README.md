# OverWATCH — GPS · GNSS · Signal Diagnostics

**0.2.0** – Natives Android-HUD (Java), Android 8+ (API 26), Ziel-SDK 36. Die bestehende OverWATCH-App konzentriert sich auf den eigenen Standort und lokal am eigenen Gerät messbare Signale. Kein Root.

## Funktionen

- **GPS/GNSS:** aktueller eigener GPS-Fix, Koordinaten, horizontale Genauigkeit, vom GPS gelieferte Geschwindigkeit und Höhe (WGS84).
- **Satelliten:** GNSS-Skyplot (Azimut/Elevation), sichtbare und am Fix beteiligte Satelliten, C/N₀ (dB-Hz) pro Satellit, farblich nach Konstellation. Werte abhängig vom Gerät.
- **WLAN:** SSID, RSSI (dBm), Frequenz und Sicherheitsart; lokale Vordergrundmessungen bzw. letzte verfügbare Messung unter Android-Scanlimits. Antippen öffnet ausschliesslich die Messdetails.
- **Bluetooth LE:** manueller 8-Sekunden-Empfangstest; Anzahl Werbesignale (keine Anzahl eindeutiger Geräte) und maximaler RSSI. Keine Geräte-IDs, Namen oder Paketinhalte.
- **Mobilfunk:** optionaler eigener Netztyp, Signalstufe und verfügbare Signalstärke, zusätzlich System-Netzstatus.
- **Demo/Live:** klar gekennzeichnete fiktive Werte im Demo-Modus; Live nur nach ausdrücklicher Auswahl/Freigabe. Hoch-/Querformat wie im Original.

Keine Karte, Routenberechnung, Zielsuche, Geocodierung, Sprachansagen, Strassen-/Verkehrsdaten oder Kartenanbieter. Kein VPN-/WLAN-Verbindungsmanagement. Keine Internet-Berechtigung, externe API, Standortaufzeichnung, Fremdortung oder Hintergrundmessung. GPS und GNSS funktionieren ohne Internet, vorbehaltlich Geräteempfang und Standortfreigabe. Android kann eigene Systemdienste unabhängig betreiben. Kein SDR; nur Android-Schnittstellen und vorhandene Hardware.

## APK über GitHub Actions

1. Öffne [OverWATCH auf GitHub](https://github.com/Wiplash11/OverWATCH).
2. Unter Actions → **OverWATCH APK (Debug)** läuft bei Push auf den Standardbranch der Build mit JDK 17, Gradle 8.13 und SDK 36. Der Workflow prüft die Logik und führt assembleDebug sowie lintDebug aus.
3. Nach erfolgreichem Build: Artifact **OverWATCH-debug** herunterladen und entpacken. Das APK ist eine Debug-Testversion; Android-Freigaben sind beim Installieren erforderlich. Vorherige Releases bleiben unverändert.
4. Produktiv signierte Builds erfordern eigene Release-Signatur und Gerätetests.

Lokal (JDK 17, Android SDK 36, Build Tools 35.0.0, Gradle 8.13):

    git clone https://github.com/Wiplash11/OverWATCH.git
    cd OverWATCH
    bash tools/test-logic.sh
    gradle --no-daemon :app:assembleDebug :app:lintDebug

## Signiertes Release

Den eigenen Keystore sicher aufbewahren; für Updates denselben Schlüssel verwenden. Keine Schlüssel oder Passwörter ins Repository schreiben.

GitHub Actions Secrets: RELEASE_KEYSTORE_BASE64, RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD. Nach erfolgreichem Debug-Build und Gerätetest kann der passende Release-Tag v0.2.0 gesetzt werden. Der bestehende Release-Workflow prüft Version und Signatur, erstellt SHA-256 und veröffentlicht ein Pre-release.

## Architektur und Status

- MainActivity: responsives HUD, Modus- und Freigabesteuerung.
- SkyView: GNSS-Skyplot.
- SensorHub: GPS, GNSS, WLAN, BLE und Mobilfunk/Netzstatus.
- SignalMath: Aktualität, Signalbalken und Formatierung.
- Android-Build und Gerätetests: siehe Actions bzw. docs/RELEASE_CHECKLIST.md.
