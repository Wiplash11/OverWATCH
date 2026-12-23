# OverWATCH — GPS · Navigation · Signal Diagnostics

**0.5.0 Navigation Preview** – Android 8+.

- Live-Standort standardmässig beim Start; keine fiktive Stadt im Live-Modus.
- Vollbildkarte mit GPS-Folge und Genauigkeitskreis, 2D/3D-Gebäude, Schweizer Geländekarte und SWISSIMAGE-Luftbilder.
- Auto-Routing mit OSRM, Adresseingabe, Routenlinie, Abbiegehinweisen, optionaler Sprache und Neuberechnung.
- Signaldiagnostik weiterhin über den Button Signale erreichbar.
- **Testversion:** eigener Standort, Internet und öffentliche Dienste erforderlich. Keine Live-Verkehrszeiten. Kein Produktiv- oder Strassentest erfolgt.
- [Navigation, Datenquellen, Datenschutz und Abnahme](docs/NAVIGATION.md)

## Vorherige Version (0.4.0)

Die nachfolgende Beschreibung dokumentiert den älteren Funktionsumfang; Aussagen zur fehlenden Navigation und zum Demo-Start sind durch 0.5.0 ersetzt.

# OverWATCH — GPS · GNSS · Signal Diagnostics

**0.4.0** – Natives Android-HUD (Java), Android 8+ (API 26), Ziel-SDK 36. Die bestehende OverWATCH-App behält GPS-Positionsanzeige, Karte und Signaldiagnostik – ohne Navigationssystem. Kein Root.

## Funktionen

- **Kartenanzeige:** optionaler online freigegebener 2D/3D-Kartenstil, eigene GPS-Position und Zentrieren; offline nur Positionspunkt bzw. fiktive Demo-Stadt. Kein Routing.
- **GPS/GNSS:** aktueller eigener GPS-Fix, Koordinaten, horizontale Genauigkeit, vom GPS gelieferte Geschwindigkeit und Höhe (WGS84), magnetischer Kompass.
- **Satelliten:** GNSS-Skyplot (Azimut/Elevation), sichtbare und am Fix beteiligte Satelliten, C/N₀ (dB-Hz) pro Satellit, farblich nach Konstellation. Werte abhängig vom Gerät.
- **WLAN:** SSID, RSSI (dBm), Frequenz und Sicherheitsart; lokale Vordergrundmessungen bzw. letzte verfügbare Messung unter Android-Scanlimits. Antippen öffnet Messdetails und die ausdrücklich gewählte Android-Verbindungsoption für berechtigte Netze.
- **Bluetooth LE:** manueller 8-Sekunden-Empfangstest; Anzahl Werbesignale (keine Anzahl eindeutiger Geräte) und maximaler RSSI. Keine Geräte-IDs, Namen oder Paketinhalte.
- **Mobilfunk:** optionaler eigener Netztyp, Signalstufe und verfügbare Signalstärke, zusätzlich System-Netzstatus.
- **Network Device Intelligence:** beim Antippen des tatsächlich verbundenen WLAN-Signals die Geräteübersicht öffnen; nach Berechtigungsbestätigung eine 18-Sekunden-Suche nach DNS-SD- (Android 13+) und SSDP-Diensten; eigene IP(s), Gateway und lokal antwortende IP-Adressen mit angebotenen Diensten anzeigen. Keine vollständige Router-Clientliste, keine Identifizierung gesperrter Geräte. WLAN-Wechsel, VPN und Mehrdeutigkeit stoppen bzw. verhindern die Suche.
- **Smart Connect/VPN:** Android-Systemdialog für berechtigte WLANs; System-VPN-Status und VPN-Einstellungen. Keine automatische VPN-Verbindung.
- **Verkehrsinformation:** optionaler öffentlicher HTTPS-GeoJSON-Feed, separat und ohne Routenbezug. Live-Feed standardmässig aus.
- **Demo/Live:** klar gekennzeichnete fiktive Werte im Demo-Modus; Live nur nach ausdrücklicher Auswahl/Freigabe. Hoch-/Querformat wie im Original.

Keine Routenberechnung, Zielsuche, Geocodierung, Sprachansagen, Abbiege- oder Fahrspurhinweise. Keine Standortaufzeichnung, Fremdortung oder Hintergrundmessung. GPS und GNSS funktionieren ohne Internet, vorbehaltlich Geräteempfang und Standortfreigabe. Online-Karte und Verkehrsinfo benötigen gesonderte Freigabe; Kartenanbieter erhalten Anfragen für den sichtbaren Kartenausschnitt. Kein SDR; nur Android-Schnittstellen und vorhandene Hardware.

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

GitHub Actions Secrets: RELEASE_KEYSTORE_BASE64, RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD. Nach erfolgreichem Debug-Build und Gerätetest kann der passende Release-Tag v0.4.0 gesetzt werden. Der bestehende Release-Workflow prüft Version und Signatur, erstellt SHA-256 und veröffentlicht ein Pre-release.

## Architektur und Status

- MainActivity: responsives HUD, Modus- und Freigabesteuerung.
- SkyView: GNSS-Skyplot.
- SensorHub: GPS, GNSS, WLAN, BLE und Mobilfunk/Netzstatus.
- MapController: Positionsdarstellung und optionaler Verkehrsinfo-Layer.
- DataSource/TrafficFeed: benutzerfreigegebene HTTPS-Informationsquellen.
- LanDiscovery/LanInventory: explizit freigegebene lokale Dienst-Erkennung (kein Portscan, keine Router-Anmeldung, kein Abruf von Dienstinhalten).
- SignalMath: Aktualität, Signalbalken und Formatierung.
- Android-Build und Gerätetests: siehe Actions bzw. docs/RELEASE_CHECKLIST.md.
