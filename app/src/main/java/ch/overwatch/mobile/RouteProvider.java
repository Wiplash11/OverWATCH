package ch.overwatch.mobile;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class RouteProvider {
    static final class Step {
        final double along; final String text, sign, lanes, arrow;
        Step(double along,String text,String sign,String lanes,String arrow){this.along=along;this.text=text;this.sign=sign;this.lanes=lanes;this.arrow=arrow;}
    }
    static final class Route {
        final List<RouteMath.Point> points; final List<Step> steps; final String destination; final double meters, seconds;
        Route(List<RouteMath.Point> p,List<Step> s,String d,double meters,double seconds){points=p;steps=s;destination=d;this.meters=meters;this.seconds=seconds;}
    }
    static RouteMath.Point geocode(Context ctx,String input) throws Exception {
        String[] split=input.trim().split("\\s*[,;]\\s*");
        if(split.length==2)try{double lat=Double.parseDouble(split[0]),lon=Double.parseDouble(split[1]);return new RouteMath.Point(lat,lon);}catch(NumberFormatException ignored){}
        if(!Geocoder.isPresent())throw new IOException("Kein Android-Geocoder; Koordinaten als Breitengrad, Längengrad eingeben.");
        List<Address> out=new Geocoder(ctx,Locale.GERMAN).getFromLocationName(input,1);
        if(out==null||out.isEmpty())throw new IOException("Adresse nicht gefunden. Koordinaten eingeben oder Adresse prüfen.");
        return new RouteMath.Point(out.get(0).getLatitude(),out.get(0).getLongitude());
    }
    static Route request(String endpoint,RouteMath.Point a,RouteMath.Point b,String dest) throws Exception {
        String root=httpsRoot(endpoint);
        String coords=String.format(Locale.US,"%.6f,%.6f;%.6f,%.6f",a.lon,a.lat,b.lon,b.lat);
        URL url=new URL(root+"/route/v1/driving/"+coords+"?overview=full&geometries=geojson&steps=true&generate_hints=false");
        return parse(new JSONObject(read(url)),dest);
    }
    static Route parse(JSONObject body,String destination)throws JSONException {
        if(!"Ok".equals(body.optString("code")))throw new JSONException("Routing-Dienst liefert keine Route.");
        JSONObject r=body.getJSONArray("routes").getJSONObject(0);
        JSONArray cs=r.getJSONObject("geometry").getJSONArray("coordinates");
        if(cs.length()<2||cs.length()>100000)throw new JSONException("Ungültige Route");
        List<RouteMath.Point> points=new ArrayList<>();for(int i=0;i<cs.length();i++){JSONArray c=cs.getJSONArray(i);points.add(new RouteMath.Point(c.getDouble(1),c.getDouble(0)));}
        List<Step> steps=new ArrayList<>();JSONArray legs=r.optJSONArray("legs");double previous=0;
        if(legs!=null)for(int j=0;j<legs.length();j++){
            JSONArray ss=legs.getJSONObject(j).optJSONArray("steps");if(ss==null)continue;
            for(int k=0;k<ss.length();k++){
                JSONObject x=ss.getJSONObject(k), m=x.optJSONObject("maneuver");if(m==null)continue;
                String type=m.optString("type"), mod=m.optString("modifier"), name=x.optString("name"), ref=x.optString("ref"), exits=x.optString("exits"), destinations=x.optString("destinations");
                if("depart".equals(type))continue;
                JSONArray loc=m.optJSONArray("location");if(loc==null||loc.length()<2)continue;
                RouteMath.Point point=new RouteMath.Point(loc.getDouble(1),loc.getDouble(0));
                double along=RouteMath.project(points,point,-1).along;
                if(along+15<previous)continue;previous=along;
                String direction=mod.contains("right")?"Rechts":mod.contains("left")?"Links":mod.contains("uturn")?"Wenden":"Geradeaus";
                String arrow=mod.contains("right")?"↗":mod.contains("left")?"↖":mod.contains("uturn")?"↶":"↑";
                String text="arrive".equals(type)?"Ziel erreichen":("roundabout".equals(type)||"rotary".equals(type)?"Kreisverkehr, Ausfahrt "+m.optInt("exit",1):"off ramp".equals(type)?"Ausfahrt "+direction.toLowerCase(Locale.ROOT):direction);
                if(!name.isEmpty())text+=" · "+name;
                String sign=(ref.isEmpty()?"":ref)+(destinations.isEmpty()?"":" · "+destinations)+(exits.isEmpty()?"":" · Ausfahrt "+exits);
                if(sign.isEmpty())sign=name.isEmpty()?"Navigationshinweis":name;
                steps.add(new Step(along,clean(text),clean(sign),laneText(x),arrow));
            }
        }
        return new Route(Collections.unmodifiableList(points),Collections.unmodifiableList(steps),destination,r.optDouble("distance",0),r.optDouble("duration",0));
    }
    private static String laneText(JSONObject step)throws JSONException {
        JSONArray ints=step.optJSONArray("intersections");
        if(ints==null)return "Spurdaten nicht verfügbar";
        for(int i=0;i<ints.length();i++){
            JSONArray lanes=ints.getJSONObject(i).optJSONArray("lanes");if(lanes==null||lanes.length()==0)continue;
            StringBuilder sb=new StringBuilder("Spuren links → rechts: ");
            for(int j=0;j<Math.min(lanes.length(),12);j++){
                JSONObject l=lanes.getJSONObject(j);JSONArray dirs=l.optJSONArray("indications");String a="↑";
                String d=dirs==null?"":dirs.toString();if(d.contains("left"))a="←";if(d.contains("right"))a=d.contains("left")?"↔":"→";
                if(j>0)sb.append("  ");sb.append(l.optBoolean("valid")?"["+a+"]":a);
            }
            return sb.toString();
        }
        return "Spurdaten nicht verfügbar";
    }
    static String clean(String text){String x=text.replaceAll("[\\p{Cntrl}]", " ");return x.length()>200?x.substring(0,200):x;}
    static String httpsRoot(String input) throws IOException {
        try{URI u=URI.create(input.trim());if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||u.getQuery()!=null)throw new IOException("Eine HTTPS-Basis-URL ohne Zugangsdaten, Query oder Fragment ist erforderlich.");return u.toString().replaceAll("/+$","");}catch(IllegalArgumentException e){throw new IOException("Ungültige URL");}
    }
    static String read(URL url)throws IOException {
        if(!"https".equalsIgnoreCase(url.getProtocol()))throw new IOException("HTTPS erforderlich");
        HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","OverWATCH/0.5 (personal navigation; https://github.com/Wiplash11/OverWATCH)");c.setRequestProperty("Accept","application/json");
        try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>8*1024*1024)throw new IOException("Datenlimit überschritten");}return out.toString(StandardCharsets.UTF_8.name());}}finally{c.disconnect();}
    }
}
