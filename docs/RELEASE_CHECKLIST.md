# Release-Checkliste

- [ ] GitHub Actions: Standalone-Logiktests, assembleDebug, lintDebug.
- [ ] Debug-Signatur und SHA-256 kontrollieren.
- [ ] Gerätetest auf mindestens zwei Android-Versionen, insbesondere 10/12/16.
- [ ] Eigene berechtigte WLAN-/BLE-Testumgebung prüfen, keine unberechtigte Verbindung.
- [ ] Privatsphäre: kein öffentliches Log mit Standorten, SSIDs oder Geräteadressen; Online-Karte explizit einwilligen.
- [ ] Automatische Trennung: nur appseitige Vorschläge, Android-Verhalten prüfen; Hintergrundbetrieb beachten.
- [ ] Produktions-Keystore und unveränderliche App-ID für Release-Updates einrichten, nie Schlüssel einchecken.
