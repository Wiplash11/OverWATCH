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
import java.util.List;
import static org.maplibre.android.style.layers.PropertyFactory.*;

final class MapController {
    static final String EMPTY="{\"type\":\"FeatureCollection\",\"features\":[]}";
    MapLibreMap map;
    Style style;
    private int generation;
    private String route=EMPTY, position=EMPTY, traffic=EMPTY;
    private RouteMath.Point last;
    private float bearing;
    private boolean follow=true, pitched=true;
    private boolean cameraInitialized;
    void attach(MapLibreMap map) {this.map=map;map.setMaxZoomPreference(20);}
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
                st.addSource(new GeoJsonSource("ow-route",route));
                st.addLayer(new LineLayer("ow-route-halo","ow-route").withProperties(lineColor(Color.rgb(10,48,91)),lineWidth(10f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)));
                st.addLayer(new LineLayer("ow-route-line","ow-route").withProperties(lineColor(Color.rgb(86,184,255)),lineWidth(5f),lineCap(Property.LINE_CAP_ROUND),lineJoin(Property.LINE_JOIN_ROUND)));
                st.addSource(new GeoJsonSource("ow-traffic",traffic));
                st.addLayer(new LineLayer("ow-traffic-lines","ow-traffic").withProperties(lineColor(Color.rgb(255,176,64)),lineWidth(5f)));
                st.addLayer(new CircleLayer("ow-traffic-points","ow-traffic").withProperties(circleColor(Color.rgb(255,176,64)),circleRadius(7f),circleStrokeColor(Color.rgb(44,30,12)),circleStrokeWidth(2f)));
                st.addSource(new GeoJsonSource("ow-own",position));
                st.addLayer(new CircleLayer("ow-own-halo","ow-own").withProperties(circleColor(Color.rgb(73,168,246)),circleRadius(17f),circleOpacity(.25f)));
                st.addLayer(new CircleLayer("ow-own-dot","ow-own").withProperties(circleColor(Color.rgb(73,168,246)),circleRadius(7f),circleStrokeWidth(2f),circleStrokeColor(Color.WHITE)));
            } catch(RuntimeException e){android.util.Log.w("OverWATCH","Map layer creation failed",e);}
            if(last!=null)camera(last,bearing); loaded.run();
        });
    }
    void setFollow(boolean value){follow=value;if(value && last!=null)camera(last,bearing);}
    void setPitched(boolean value){pitched=value;if(last!=null)camera(last,bearing);}
    void setRoute(List<RouteMath.Point> p){
        if(p==null || p.size()<2){route=EMPTY;} else try{
            JSONArray c=new JSONArray();for(RouteMath.Point x:p)c.put(new JSONArray().put(x.lon).put(x.lat));
            route=feature(new JSONObject().put("type","LineString").put("coordinates",c));
        }catch(JSONException e){route=EMPTY;}
        update("ow-route",route);
    }
    void setTraffic(String geo){traffic=geo==null?EMPTY:geo;update("ow-traffic",traffic);}
    void setPosition(RouteMath.Point p,float heading){last=p;bearing=heading;try{position=feature(new JSONObject().put("type","Point").put("coordinates",new JSONArray().put(p.lon).put(p.lat)));}catch(JSONException e){position=EMPTY;}update("ow-own",position);if(follow)camera(p,heading);}
    void clearPosition(){last=null;position=EMPTY;update("ow-own",position);}
    private void camera(RouteMath.Point p,float bearing){
        if(style==null||map==null)return;
        CameraPosition cp=new CameraPosition.Builder().target(new LatLng(p.lat,p.lon)).zoom(cameraInitialized?Math.max(14.5,map.getCameraPosition().zoom):16.4).tilt(pitched?55:0).bearing(bearing).build();
        if(!cameraInitialized){map.moveCamera(CameraUpdateFactory.newCameraPosition(cp));cameraInitialized=true;}else map.animateCamera(CameraUpdateFactory.newCameraPosition(cp),350);
    }
    private void update(String id,String data){if(style!=null){GeoJsonSource src=style.getSourceAs(id);if(src!=null)src.setGeoJson(data);}}
    private static String feature(JSONObject geometry)throws JSONException{return new JSONObject().put("type","FeatureCollection").put("features",new JSONArray().put(new JSONObject().put("type","Feature").put("geometry",geometry).put("properties",new JSONObject()))).toString();}
}
