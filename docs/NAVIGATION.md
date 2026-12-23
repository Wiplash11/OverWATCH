# OverWATCH 0.5.0 – GPS-first Navigation Preview

- Start ohne Demo: Android-Standortfreigabe beim ersten Öffnen. GPS/GNSS, Netzwerk und ab Android 12 der verfügbare Plattform-Fused-Provider liefern Standortupdates. Nur frische Messungen (≤15 s), schlechtere kurzfristige Messungen werden unterdrückt. Der sichtbare Genauigkeitskreis ist die gemeldete horizontale Unsicherheit, keine Garantie einer exakten Position.
- GPS-Taste aktiviert die Standortfolge wieder; manuelles Verschieben der Karte pausiert diese. Die Karte füllt standardmässig den Bildschirm, Diagnostik ist weiterhin unter Signale verfügbar.
- 2D/3D: OpenFreeMap/OSM. 3D-Extrusionen hängen von real vorhandenen Gebäude-/Höhendaten ab, keine erfundenen Gebäude im Live-Modus.
- Gelände CH: swisstopo Landeskarte mit topografischen Informationen und Höhenlinien. Luftbild CH: SWISSIMAGE Orthofotos (keine Live-Satellitenkamera). Beide Schweizer Dienste sind regional begrenzt; ausserhalb 2D/3D verwenden.
- Ziel: vollständig adressieren, z. B. Strasse, Hausnummer, Ort, Land (Android Geocoder), oder Koordinaten. OSRM für Auto mit Route, Anzeige des nächsten Manövers, Sprachausgabe optional, Entfernung/geschätzte Restzeit, Neuberechnung nach drei abweichenden gültigen Fixes mit mindestens 30 s Abstand. Keine Live-Staudaten, keine Garantie der Spurzuordnung, kein Hintergrundrouting.
- Default öffentlicher OSRM-Dienst für begrenzte private Tests; Start/Ziel werden nach Bestätigung übertragen. Für produktive Verfügbarkeit eigenen/lizenzierten OSRM-Dienst in Einstellungen hinterlegen. Online-Karte standardmässig an; Anbieter erhalten Kachelanfragen. Online-Aus in Einstellungen.
- Keine Anbindung an Google Maps, keine API-Schlüssel nötig. Signaldiagnostik bleibt separat in der App erhalten; sie bestimmt nicht den Standort fremder Sendegeräte.

## Abnahme auf einem realen Gerät
1. Präzisen Standort erlauben, GPS aktivieren; während des Standortaufbaus darf keine fiktive Stadt erscheinen. Im Freien Marker gegen bekannte Position vergleichen, angezeigte Genauigkeit prüfen.
2. Position zu Fuss und als Beifahrer verfolgen; Gebäude bei Zoom 16–18 in 3D, 2D und CH-Karten umschalten, Schwenken und GPS-Zentrieren prüfen.
3. Ein bekanntes reales Ziel eingeben, Ergebnis vor Bewegung kontrollieren; Karte zeigt Route samt Manövern, Stopp beendet Route, Sprachansagen prüfen.
4. Sichere Abweichung von Route testen; GPS-/Netzverlust, Berechtigungsentzug, Wechsel Hoch-/Querformat und Resume prüfen. Im Strassenverkehr gelten Verkehrsregeln und Beschilderung.

Quellen: https://docs.geo.admin.ch/visualize-data/xyz.html ; https://routing.openstreetmap.de/about.html ; https://maplibre.org/maplibre-native/android/examples/styling/building-layer/
