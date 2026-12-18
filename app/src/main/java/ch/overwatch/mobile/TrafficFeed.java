package ch.overwatch.mobile;
import org.json.*;
import java.net.URL;
import java.util.*;

/** User-configured HTTPS GeoJSON feed. No private vehicle or device locations. */
final class TrafficFeed {
    static final class Result { final String geojson, summary; final int count; Result(String geojson,String summary,int count){this.geojson=geojson;this.summary=summary;this.count=count;} }
    static Result fetch(String url)throws Exception{return parse(RouteProvider.read(new URL(RouteProvider.httpsRoot(url))));}
    static Result parse(String raw)throws JSONException {
        JSONObject root=new JSONObject(raw);if(!"FeatureCollection".equals(root.optString("type")))throw new JSONException("FeatureCollection erwartet");
        JSONArray input=root.getJSONArray("features"), accepted=new JSONArray();StringBuilder summary=new StringBuilder();long now=System.currentTimeMillis();
        for(int i=0;i<Math.min(input.length(),500);i++){
            JSONObject f=input.optJSONObject(i);if(f==null)continue;JSONObject g=f.optJSONObject("geometry"), p=f.optJSONObject("properties");if(g==null||p==null)continue;
            String kind=p.optString("kind"), title=RouteProvider.clean(p.optString("title",kind));
            if(!Arrays.asList("accident","jam","roadwork","closure","hazard","flow").contains(kind))continue;
            long updated=p.optLong("updated_at_ms",0),expires=p.optLong("expires_at_ms",0);
            if(updated<=0||updated>now+300000||expires<=now)continue;
            String t=g.optString("type");if(!"Point".equals(t)&&!"LineString".equals(t))continue;
            JSONArray coordinates=g.optJSONArray("coordinates");if(coordinates==null)continue;
            if("Point".equals(t)){if(!validPoint(coordinates))continue;}else{
                if(coordinates.length()<2||coordinates.length()>5000)continue;boolean good=true;for(int j=0;j<coordinates.length();j++)if(!validPoint(coordinates.optJSONArray(j))){good=false;break;}if(!good)continue;
            }
            accepted.put(new JSONObject().put("type","Feature").put("geometry",new JSONObject().put("type",t).put("coordinates",coordinates)).put("properties",new JSONObject().put("kind",kind).put("title",title)));
            if(accepted.length()<=5){if(summary.length()>0)summary.append("\n");summary.append("• ").append(title);}
        }
        if(accepted.length()==0)summary.append("Keine gültigen Meldungen im Feed.");
        return new Result(new JSONObject().put("type","FeatureCollection").put("features",accepted).toString(),summary.toString(),accepted.length());
    }
    private static boolean validPoint(JSONArray p){if(p==null||p.length()<2||p.length()>3)return false;double x=p.optDouble(0),y=p.optDouble(1);return Double.isFinite(x)&&Double.isFinite(y)&&Math.abs(x)<=180&&Math.abs(y)<=90;}
}
