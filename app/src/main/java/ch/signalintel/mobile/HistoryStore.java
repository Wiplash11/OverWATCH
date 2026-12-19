package ch.signalintel.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Local, bounded, opt-in records. No addresses, GPS coordinates, payloads or credentials. */
final class HistoryStore {
    static final int LIMIT=500;
    private final SharedPreferences prefs;
    HistoryStore(Context ctx){prefs=ctx.getSharedPreferences("signal_history",Context.MODE_PRIVATE);}
    boolean enabled(){return prefs.getBoolean("enabled",false);}
    void enabled(boolean enabled){prefs.edit().putBoolean("enabled",enabled).apply();}
    JSONArray records(){try{return new JSONArray(prefs.getString("records","[]"));}catch(Exception ex){return new JSONArray();}}
    int size(){return records().length();}
    void clear(){prefs.edit().remove("records").apply();}
    static JSONObject entry(String kind,String name,Integer dbm,Integer mhz,String state){
        JSONObject item=new JSONObject();
        try{
            item.put("time",Instant.now().toString());
            item.put("kind",kind);item.put("name",SignalMath.clean(name));item.put("state",state);
            if(dbm!=null)item.put("dbm",dbm);
            if(mhz!=null)item.put("mhz",mhz);
        }catch(Exception ignored){}
        return item;
    }
    void add(List<JSONObject> items){
        if(!enabled()||items.isEmpty())return;
        JSONArray previous=records(), next=new JSONArray();
        int from=HistoryFormat.retainFrom(previous.length(),items.size(),LIMIT);
        for(int i=from;i<previous.length();i++){JSONObject item=previous.optJSONObject(i);if(item!=null)next.put(item);}
        for(int i=Math.max(0,items.size()-LIMIT);i<items.size();i++)next.put(items.get(i));
        prefs.edit().putString("records",next.toString()).apply();
    }
    void add(JSONObject item){List<JSONObject> batch=new ArrayList<>();batch.add(item);add(batch);}
    String csv(){
        JSONArray data=records();StringBuilder out=new StringBuilder("timestamp_utc,type,name,rssi_dbm,frequency_mhz,status\r\n");
        for(int i=0;i<data.length();i++){JSONObject row=data.optJSONObject(i);if(row==null)continue;
            out.append(HistoryFormat.cell(row.optString("time"))).append(',')
               .append(HistoryFormat.cell(row.optString("kind"))).append(',')
               .append(HistoryFormat.cell(row.optString("name"))).append(',')
               .append(row.has("dbm")?Integer.toString(row.optInt("dbm")):"").append(',')
               .append(row.has("mhz")?Integer.toString(row.optInt("mhz")):"").append(',')
               .append(HistoryFormat.cell(row.optString("state"))).append("\r\n");
        }return out.toString();
    }
}
