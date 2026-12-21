package ch.signalintel.mobile;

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
    private String position=EMPTY,accuracy=EMPTY;
    private LatLng last;
    private float bearing;
    private boolean follow=true, pitched=true;
    private boolean cameraInitialized;
    void attach(MapLibreMap map) {this.map=map;map.setMaxZoomPreference(20);}
    void load(String uri, boolean showBuildings, Runnable loaded) {
        if(map==null)return;
        int id=++generation; style=null;cameraInitialized=false;
        map.setStyle(new Style.Builder().fromUri(uri), st -> {
            if(id!=generation)return;
            style=st;
            try {
                boolean hasExtrusion=false;
                for(Layer l:st.getLayers()) if(l instanceof FillExtrusionLayer)hasExtrusion=true;
                if(showBuildings && !hasExtrusion && st.getSource("openmaptiles")!=null){
                    FillExtrusionLayer buildings=new FillExtrusionLayer("si-building-3d","openmaptiles");
                    buildings.setSourceLayer("building"); buildings.setMinZoom(14f);
                    buildings.setFilter(Expression.all(Expression.has("render_height"),Expression.has("render_min_height")));
                    buildings.setProperties(fillExtrusionColor(Color.rgb(67,105,120)),fillExtrusionHeight(Expression.get("render_height")),fillExtrusionBase(Expression.get("render_min_height")),fillExtrusionOpacity(.85f));
                    st.addLayer(buildings);
                }
                if(!showBuildings)for(Layer layer:st.getLayers())if(layer instanceof FillExtrusionLayer)layer.setProperties(visibility(Property.NONE));
            } catch(RuntimeException e){android.util.Log.w("Signal Intel","Building layer creation failed",e);}
            try{
                st.addSource(new GeoJsonSource("si-accuracy",accuracy));
                st.addLayer(new FillLayer("si-accuracy-fill","si-accuracy").withProperties(fillColor(Color.rgb(73,168,246)),fillOpacity(.16f),fillOutlineColor(Color.rgb(73,168,246))));
                st.addSource(new GeoJsonSource("si-own",position));
                st.addLayer(new CircleLayer("si-own-halo","si-own").withProperties(circleColor(Color.rgb(73,168,246)),circleRadius(17f),circleOpacity(.25f)));
                st.addLayer(new CircleLayer("si-own-dot","si-own").withProperties(circleColor(Color.rgb(73,168,246)),circleRadius(7f),circleStrokeWidth(2f),circleStrokeColor(Color.WHITE)));
            } catch(RuntimeException e){android.util.Log.w("Signal Intel","Map layer creation failed",e);}
            if(last!=null)camera(last,bearing); loaded.run();
        });
    }
    void setFollow(boolean value){follow=value;if(value && last!=null)camera(last,bearing);}
    void setPitched(boolean value){pitched=value;if(last!=null)camera(last,bearing);}
    void setPosition(LatLng p,float heading){setPosition(p,heading,Float.NaN);}
    void setPosition(LatLng p,float heading,float accuracyM){
        last=p;bearing=heading;
        try{position=feature(new JSONObject().put("type","Point").put("coordinates",new JSONArray().put(p.getLongitude()).put(p.getLatitude())));}catch(JSONException e){position=EMPTY;}
        accuracy=EMPTY;
        try{
            double[][] points=MapGeometry.accuracyRing(p.getLatitude(),p.getLongitude(),accuracyM);
            if(points.length>0){
                JSONArray ring=new JSONArray();for(double[] pt:points)ring.put(new JSONArray().put(pt[0]).put(pt[1]));
                accuracy=feature(new JSONObject().put("type","Polygon").put("coordinates",new JSONArray().put(ring)));
            }
        }catch(JSONException ignored){}
        update("si-accuracy",accuracy);update("si-own",position);if(follow)camera(p,heading);
    }
    void recenter(){follow=true;cameraInitialized=false;if(last!=null)camera(last,bearing);}
    void clearPosition(){if(last==null)return;last=null;position=EMPTY;accuracy=EMPTY;update("si-own",position);update("si-accuracy",accuracy);}
    private void camera(LatLng p,float bearing){
        if(style==null||map==null)return;
        CameraPosition cp=new CameraPosition.Builder().target(p).zoom(cameraInitialized?Math.max(14.5,map.getCameraPosition().zoom):17.4).tilt(pitched?55:0).bearing(bearing).build();
        if(!cameraInitialized){map.moveCamera(CameraUpdateFactory.newCameraPosition(cp));cameraInitialized=true;}else map.animateCamera(CameraUpdateFactory.newCameraPosition(cp),350);
    }
    private void update(String id,String data){if(style!=null){GeoJsonSource src=style.getSourceAs(id);if(src!=null)src.setGeoJson(data);}}
    private static String feature(JSONObject geometry)throws JSONException{return new JSONObject().put("type","FeatureCollection").put("features",new JSONArray().put(new JSONObject().put("type","Feature").put("geometry",geometry).put("properties",new JSONObject()))).toString();}
}
