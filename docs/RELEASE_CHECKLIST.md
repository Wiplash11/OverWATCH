# Release-Checkliste

0.1.0 ist ein Entwicklungs-/Testkandidat. Nicht freigeben, bevor die folgenden Prüfungen abgeschlossen sind.

- [ ] GitHub Actions: Debug-APK erfolgreich kompiliert und Lint ohne Blocker.
- [ ] Installieren, Demo offline, Hoch-/Querformat, Karte/Status erhalten, keine UI-Fehler.
- [ ] Live ohne und mit Standortfreigabe: echte Fix/Satellitenwerte, Fehleranzeige bei Verlust, kein erfundener Fix.
- [ ] Scans nur im Vordergrund; App in Hintergrund, Sensoren stoppen; Rückkehr und Berechtigung testen.
- [ ] WLAN-Scanlimits, Standort/WLAN deaktiviert, Captive Portal, bekannte erlaubte öffentliche Testnetze, Ablehnen bestätigen, Mobilfunk-Fallback.
- [ ] BLE-Empfang mit eigenem Test-Beacon; Bluetooth aus oder Berechtigung verweigert. Keine Geräte-ID-Historie.
- [ ] Online-Karte nach Einwilligung, Attribution, Gebäudehöhen, Offline-Fehler.
- [ ] Geocoder/Koordinaten, Routingdienst, Manöver, Abseits-Warnung, GPS-Verlust, Schleifen und Kreuzungen auf ungefährlichem Testpfad prüfen. Sprache EIN/AUS testen. Reale Schilder haben Vorrang.
- [ ] Traffic mit frischen, abgelaufenen, defekten und aufgehobenen Meldungen. Ein fehlender Feed darf nicht als verkehrsfrei gelten.
- [ ] VPN-Status und Datenschutz separat prüfen. Keine Zugangsdaten im APK, Git oder Logs.
- [ ] Android 8 bis Android 16, insbesondere 16-KiB-Speicherseiten für native MapLibre-Libs prüfen; ggf. SDK-Abhängigkeit aktualisieren.
- [ ] Daten-, Rechte-, Marken- und Lizenzprüfung vor öffentlicher Verbreitung.
- [ ] Eigener sicher gesicherter Signing-Key, Version/Tag, apksigner verify, SHA256, signiertes Pre-release auf Testgerät installieren und prüfen.
- [ ] Erst danach Pre-release zum Release erklären. Google Play erfordert ggf. weitere Vorgaben (AAB, Store-Eintrag, Datenschutz etc.), nicht enthalten.
