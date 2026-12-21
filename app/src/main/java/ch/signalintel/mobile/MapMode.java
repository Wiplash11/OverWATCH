package ch.signalintel.mobile;
/** Distinguishes real geography, rendered building geometry and raster imagery. */
enum MapMode {
    OFFLINE("Nur GPS","asset://blank.json","Offline","Nur eigener GPS-Punkt",false,false),
    CITY("3D-Stadt","https://tiles.openfreemap.org/styles/liberty","OpenFreeMap · © OpenStreetMap contributors","Weltweite Gebäude aus Kartendaten, ohne Fassadentexturen",true,false),
    STREET("Landkarte","https://tiles.openfreemap.org/styles/positron","OpenFreeMap · © OpenStreetMap contributors","Weltweite gezeichnete 2D-Strassenkarte",false,false),
    REAL("Real · CH","asset://swissimage.json","© swisstopo","Echte Luftbilder der Schweiz und Umgebung, in 2D",false,true),
    TERRAIN("Gelände · CH","asset://swisstopo.json","© swisstopo","Topografische Schweizer Landeskarte mit Relief und Höhenlinien, in 2D",false,true);
    final String label,uri,attribution,description;final boolean threeD,swiss;
    MapMode(String label,String uri,String attribution,String description,boolean threeD,boolean swiss){this.label=label;this.uri=uri;this.attribution=attribution;this.description=description;this.threeD=threeD;this.swiss=swiss;}
    static MapMode parse(String value){try{return valueOf(value);}catch(Exception e){return OFFLINE;}}
    /** Bounding box is a coverage hint only, not a precise national border. */
    static boolean swissArea(double lat,double lon){return lat>=45.35&&lat<=48.3&&lon>=5.1&&lon<=11.5;}
}
