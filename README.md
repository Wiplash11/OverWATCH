# Signal Intel · Smart Pulse (0.2.0)

Eigenständige native Android-App auf Basis des eigenen OverWATCH-Quellcodes (0.4.0).
App-ID: `ch.signalintel.mobile` (Debug: `ch.signalintel.mobile.debug`). OverWATCH wird nicht ersetzt.

## Funktionen
- **Smart Pulse:** konzentrische Lichtimpulse über einer 2D/3D-Kartenansicht; kein rotierender Radarstrahl, keine Navigation. Die Welle ist eine Darstellung des Scanvorgangs, kein ausgesendeter Radarimpuls.
- **GPS/GNSS:** Live-Position nach Freigabe, Genauigkeit, Höhe, Geschwindigkeit, magnetischer Kompass; Skyplot mit Azimut, Elevation und C/N₀.
- **2D/3D-Karte:** Offline nur GPS-Punkt; fiktive Gebäude nur im klar gekennzeichneten Demo-Modus. Optional online Gebäude aus Kartendaten (OpenFreeMap/MapLibre), abhängig vom gewählten Kartenstil und verfügbaren Daten. Kartenanbieter sieht die Kartenanfragen. Symbole am Rand sind nicht geortete Funkquellen.
- **WLAN:** manuell ausgelöste Scans, SSID, RSSI, Frequenz und Sicherheitsklasse; stärkste drei im Modell, weitere in der Liste. Grün = erkanntes Netz ohne WLAN-Passwort; Rot = geschütztes Netz; Gelb = unbekannt/OWE. Offenes WLAN kann trotzdem eine Anmeldung verlangen. Android begrenzt Scanfrequenz und Verfügbarkeit.
- **BLE:** acht Sekunden Empfangstest, erkannte Werbesignale, Name falls öffentlich beworben, RSSI, gemeldete Verbindbarkeit; Adressen nur flüchtig im RAM zur Deduplizierung während des Scans, keine Anzeige oder Speicherung von Geräteadressen. Gelb = Zugriff unbekannt, Rot = Werbesignal nicht verbindbar. BLE-Werbung kann keine Kopplungsberechtigung beweisen; Verbindung über Android-Systemeinstellungen bzw. entsprechende berechtigte Dienste.
- **Smart Connect:** regelbasierte Auswahl des stärksten als offen klassifizierten WLANs, Ja/Nein-Anfrage. Ab Android 10 wird nach Ja nur ein temporärer WLAN-Vorschlag an Android übergeben; Android wählt das Netz und kann eine weitere Freigabe verlangen. Android 8/9: Systemeinstellungen. Keine Zugangssperren oder Captive-Portals werden umgangen. Kein KI-Modell nötig; keine Zugangsdaten werden gespeichert. Bei gemeldetem Captive Portal wird der eigene Vorschlag entfernt.
- **Privacy Guard:** Anzeige des System-VPN-Netzstatus und Sprung in Android-VPN-Einstellungen. MAC-Randomisierung über Android (kein Erzwingen), keine automatische VPN-Aktivierung, keine Anonymitätsgarantie. Auto-Trennen entfernt vom Programm verwaltete WLAN-Vorschläge bei Verlust, nach wiederholt schwachem Empfang oder beim Verlassen der App; unbestätigte Anfragen laufen im Vordergrund nach zwei Minuten ab. Keine Garantie für das Entfernen anderweitig gespeicherter Netze. System/Netzgerät bestimmt tatsächliche Verbindung.
- **Lokale Geräteerkennung:** Zustimmung nur für das aktuell verbundene und berechtigte WLAN, DNS-SD/SSDP, eigene IP und Gateway; keine vollständige Clientliste, keine Portsuche oder Umgehung von Client-Isolation. Bei VPN oder mehrdeutigem Netz keine lokale Suche.
- **Mobilfunk** optional nach Berechtigung. Keine Navigation und kein Verkehrsfeed.

## Bedienung
Die App startet im Live-Modus ohne fiktive Messungen. Auf **Impuls** tippen und Android-Berechtigungen freigeben. GPS-Freigabe auch separat möglich. Der Demo-Modus ist optional. Das Antippen von Signalmarkern oder Listen öffnet die Details. Für verfügbare offene WLANs erscheint eine Ja/Nein-Anfrage. Auf einem echten Gerät können Betriebssystem und Netz weitere Bestätigungen verlangen. Auto-Trennen ist standardmässig aktiv. Keine Hintergrundmessung.

**Messhistorie:** Auf Wunsch lokal bis zu 500 Einträge, WLAN- und BLE-Messwerte, Scanstatus (einschliesslich Cache/Scanlimit), eigener Netzwerkstatus. UTC-Zeit, keine GPS-Koordinaten, Geräteadressen, Zugangsdaten oder Kommunikationsinhalte. Keine Demo-Daten in der Historie. CSV-Export nur nach eigener Dateiauswahl. Verlauf kann gelöscht werden.

## APK-Build
Voraussetzungen: JDK 17, Gradle 8.13, Android SDK Platform 36/Build Tools 35.0.0. API 26+, targetSdk 36.
Projekt in Android Studio öffnen oder per GitHub Actions bauen. Die mitgelieferte CI führt Standalone-Tests, assembleDebug und lintDebug aus und stellt einen signierten Debug-APK-Artifact mit SHA-256 bereit. Debug-APK nur zur Prüfung auf eigenen Geräten; kein produktiv signiertes Release.

    bash tools/test-logic.sh
    gradle --no-daemon :app:assembleDebug :app:lintDebug

Ausgabe: app/build/outputs/apk/debug/app-debug.apk. CI-Artifact: Signal-Intel-debug.

## Einschränkungen
Android-Schnittstellen und Hardware bestimmen die Sichtbarkeit. Kein SDR, kein Root, keine versteckten Scanmethoden, kein Umgehen von Authentifizierung oder Netzisolierung, keine fremde Geräteortung. Bei unklarer BLE-Berechtigung wird nicht automatisch gekoppelt. Tatsächliche 3D-Gebäude hängen von Kartendaten ab.

## Gerätetest
Vor produktivem Einsatz: Demo-Impuls, Android-Berechtigungen, GPS-Fix, Scan mit WLAN/Bluetooth aus, erneuter Scan innerhalb des Scanlimits, geschütztes und offenes autorisiertes Testnetz, Captive Portal, geringer Empfang, App-Hintergrund, WLAN-Wechsel, BLE-Werbung/Kopplung, Geräteinventar, Offline-/Online-Karte, UI bei kleinem Bildschirm. Kein Test auf fremden Netzen ohne Erlaubnis.
