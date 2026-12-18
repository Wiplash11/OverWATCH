# Live Traffic Feed – Vertrag

OverWATCH erwartet von einem freigegebenen HTTPS-Endpoint ein GeoJSON FeatureCollection mit öffentlichen Strassenverkehrsmeldungen, nicht Personen-/Fahrzeugpositionen. Abruf im Vordergrund ca. alle 60 s. Die App entfernt abgelaufene Elemente und ersetzt den alten Stand vollständig; bei HTTP-Fehlern wird die Anzeige gelöscht. Zeitstempel sind UTC Unix-Millisekunden. Feed-Erstellung, Rechte und geographische Zuordnung liegen beim Provider.

Beispiel (Koordinaten/Meldung fiktiv, Zeitwerte illustrativ; Provider setzt aktuelle Werte):

    {
      "type": "FeatureCollection",
      "features": [{
        "type": "Feature",
        "geometry": {"type": "Point", "coordinates": [8.001,47.002]},
        "properties": {
          "kind": "roadwork",
          "title": "Beispiel: Baustelle",
          "updated_at_ms": 1797600000000,
          "expires_at_ms": 1797603600000
        }
      }]
    }

kind: accident, jam, roadwork, closure, hazard, flow.
Geometrie: Point oder LineString, Koordinaten [Längengrad, Breitengrad]. Abgelaufene oder ungültige Felder werden verworfen. Maximal 500 Einträge; keine personenbezogenen Inhalte, API-Keys oder HTML in den Feed. Dies ist ein Pull-, kein Push-Kanal.

## ASTRA (Schweiz)
Der offizielle Datensatz ist DATEX II über die Open Data Mobilitätsplattform. TMC/Alert-C-Referenzen müssen mit der korrekten TMC-Topologie in Koordinaten übersetzt werden. Ein zulässiger Serveradapter benötigt API-Zugang, Location-Referenzdaten, Aktualisierungs-/Aufhebungslogik und korrekte Georeferenzierung. Dieser Adapter ist noch nicht enthalten; die App erwartet den bereits umgesetzten GeoJSON-Feed. Schlüssel bleiben im Backend und nicht in der APK. Optional kann ein lizenzierter Verkehrsanbieter dieselbe Schnittstelle bereitstellen. Nutzungsbedingungen vorher prüfen.
