package ch.signalintel.mobile;
public final class MapModesTest {
    static void check(boolean ok){if(!ok)throw new AssertionError("Map test failed");}
    public static void main(String[] args){
        check(MapMode.parse("CITY")==MapMode.CITY);
        check(MapMode.parse("unknown")==MapMode.OFFLINE);
        check(MapMode.parse(null)==MapMode.OFFLINE);
        check(MapMode.CITY.threeD&&!MapMode.REAL.threeD&&!MapMode.STREET.threeD);
        check(MapMode.REAL.swiss&&MapMode.TERRAIN.swiss&&!MapMode.CITY.swiss);
        check(MapMode.swissArea(47.37,8.55)&&!MapMode.swissArea(51.5,-0.12));
        double[][] ring=MapGeometry.accuracyRing(47.37,8.55,10);
        check(ring.length==65&&ring[0][0]==ring[64][0]&&ring[0][1]==ring[64][1]);
        check(Math.abs((ring[0][1]-47.37)*111195-10)<0.1);
        check(MapGeometry.accuracyRing(47,8,Float.NaN).length==0);
        check(MapGeometry.accuracyRing(0,179.99999,100).length==0);
        check(MapGeometry.accuracyRing(47,8,0).length==0);
        System.out.println("MapModesTest OK");
    }
}
