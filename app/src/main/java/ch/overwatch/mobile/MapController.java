package ch.overwatch.mobile;

import android.graphics.Color;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.layers.*;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.android.style.expressions.Expression;
import org.json.*;
import static org.maplibre.android.style.layers.PropertyFactory.*;

final class MapController {
    static final String EMPTY="{\"type\":\"FeatureCollection\",\"features\":[]}";
    MapLibreMap map;
    Style style;
    private int generation;
    private String position=EMPTY, traffic=EMPTY, route=EMPTY, area=EMPTY;
    Runnable onPan;
    private LatLng last;
    private float bearing;
    private boolean follow=true, pitched=true;
    private boolean cameraInitialized;
    void attach(MapLibreMap map) {this.map=map;map.setMaxZoomPreference(20);map.addOnCameraMoveStartedListener(reason->{if(reason==MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE){follow=false;if(onPan!=null)onPan.run();}});}
    void load(String uri, Runnable loaded) {
        if(map==null)return;
        int id=++generation; style=null;cameraInitialized=false;
        map.setStyle(new Style.Builder().fromUri(uri), st -> {
            if(id!=generation)return;
            style=st;
            try {
                boolean hasExtrusion=false;
                for(Layer l:st.getLayers()) if(l instanceof FillExtrusionLayer)hasExtrusion=true;
                if(!hasExtrusion && st.getSource("openmaptiles")!=null){
                    FillExtrusionLayer buildings=new FillExtrusionLayer("ow-building-3d","openmaptiles");
                    buildings.setSourceLayer("building"); buildings.setMinZoom(14f);
                    buildings.setFilter(Expression.all(Expression.has("render_height"),Expression.has("render_min_height")));
                    buildings.setProperties(fillExtrusionColor(Color.rgb(67,105,120)),fillExtrusionHeight(Expression.get("render_height")),fillExtrusionBase(Expression.get("render_min_height")),fillExtrusionOpacity(.85f));
                    st.addLayer(buildings);
                }
                st.addSource(new GeoJsonSource("ow-traffic",traffic));
                st.addLayer(new LineLayer("ow-traffic-lines","ow-traffic").withProperties(lineColor(Color.rgb(255,176,64)),lineWidth(5f)));
                st.addLayer(new CircleLayer("ow-traffic-points","ow-traffic").withProperties(circleColor(Color.rgb(255,176,64)),circleRadius(7f),circleStrokeColor(Color.rgb(44,30,12)),circleStrokeWidth(2f)));
                st.addSource(new GeoJsonSource("ow-route",route));
                st.addLayer(new LineLayer("ow-route-border","ow-route").withProperties(lineColor(Color.rgb(12,44,81)),lineWidth(11f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)));
                st.addLayer(new LineLayer("ow-route-line","ow-route").withProperties(lineColor(Color.rgb(65,179,255)),lineWidth(6f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)));
                st.addSource(new GeoJsonSource("ow-accuracy",area));
                st.addLayer(new FillLayer("ow-accuracy-fill","ow-accuracy").withProperties(fillColor(Color.rgb(73,168,246)),fillOpacity(.18f),fillOutlineColor(Color.rgb(73,168,246))));
                st.addSource(new GeoJsonSource("ow-own",position));
                st.addLayer(new CircleLayer("ow-own-halo","ow-own").withProperties(circleColor(Color.rgb(73,168,246)),circleRadius(17f),circleOpacity(.25f)));
                st.addLayer(new CircleLayer("ow-own-dot","ow-own").withProperties(circleColor(Color.rgb(73,168,246)),circleRadius(7f),circleStrokeWidth(2f),circleStrokeColor(Color.WHITE)));
            } catch(RuntimeException e){android.util.Log.w("OverWATCH","Map layer creation failed",e);}
            if(last!=null&&follow)camera(last,bearing); loaded.run();
        });
    }
    void setFollow(boolean value){follow=value;if(value && last!=null)camera(last,bearing);}
    void setPitched(boolean value){pitched=value;if(last!=null&&follow)camera(last,bearing);else if(map!=null)map.animateCamera(CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder(map.getCameraPosition()).tilt(value?50:0).build()),300);}
    void setRoute(java.util.List<RouteMath.Point> pts){
        try{JSONArray coords=new JSONArray();if(pts!=null)for(RouteMath.Point p:pts)coords.put(new JSONArray().put(p.lon).put(p.lat));
            route=coords.length()<2?EMPTY:feature(new JSONObject().put("type","LineString").put("coordinates",coords));
        }catch(JSONException e){route=EMPTY;}update("ow-route",route);
    }
    void setAccuracy(LatLng p,float radius){
        try{if(!Float.isFinite(radius)||radius<=0){area=EMPTY;}else{
            JSONArray ring=new JSONArray();double lat=Math.toRadians(p.getLatitude()),lon=Math.toRadians(p.getLongitude()),a=Math.min(radius,100000)/6371000d;
            for(int i=0;i<=64;i++){double t=2*Math.PI*i/64;double y=Math.asin(Math.sin(lat)*Math.cos(a)+Math.cos(lat)*Math.sin(a)*Math.cos(t));double x=lon+Math.atan2(Math.sin(t)*Math.sin(a)*Math.cos(lat),Math.cos(a)-Math.sin(lat)*Math.sin(y));ring.put(new JSONArray().put((Math.toDegrees(x)+540)%360-180).put(Math.toDegrees(y)));}
            area=feature(new JSONObject().put("type","Polygon").put("coordinates",new JSONArray().put(ring)));
        }}catch(JSONException e){area=EMPTY;}update("ow-accuracy",area);
    }
    void setTraffic(String geo){traffic=geo==null?EMPTY:geo;update("ow-traffic",traffic);}
    void setPosition(LatLng p,float heading){last=p;bearing=heading;try{position=feature(new JSONObject().put("type","Point").put("coordinates",new JSONArray().put(p.getLongitude()).put(p.getLatitude())));}catch(JSONException e){position=EMPTY;}update("ow-own",position);if(follow)camera(p,heading);}
    void clearPosition(){if(last==null)return;last=null;position=EMPTY;area=EMPTY;update("ow-own",position);update("ow-accuracy",area);}
    private void camera(LatLng p,float bearing){
        if(style==null||map==null)return;
        CameraPosition cp=new CameraPosition.Builder().target(p).zoom(cameraInitialized?map.getCameraPosition().zoom:17.2).tilt(pitched?50:0).bearing(bearing).build();
        if(!cameraInitialized){map.moveCamera(CameraUpdateFactory.newCameraPosition(cp));cameraInitialized=true;}else map.animateCamera(CameraUpdateFactory.newCameraPosition(cp),350);
    }
    private void update(String id,String data){if(style!=null){GeoJsonSource src=style.getSourceAs(id);if(src!=null)src.setGeoJson(data);}}
    private static String feature(JSONObject geometry)throws JSONException{return new JSONObject().put("type","FeatureCollection").put("features",new JSONArray().put(new JSONObject().put("type","Feature").put("geometry",geometry).put("properties",new JSONObject()))).toString();}
}
