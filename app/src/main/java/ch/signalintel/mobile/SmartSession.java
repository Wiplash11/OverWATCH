package ch.signalintel.mobile;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;
import android.os.Build;
import android.os.SystemClock;
import java.util.Collections;
/** Only temporary app-owned open-WLAN suggestions. Android retains connection and approval control. */
@android.annotation.SuppressLint("MissingPermission")
@SuppressWarnings("deprecation")
final class SmartSession {
    private final WifiManager wifi;
    private final ConnectivityManager cm;
    private WifiNetworkSuggestion suggestion;
    private String ssid, message="Keine temporäre Verbindung";
    private long started;
    private boolean seen;
    private int weakTicks;
    SmartSession(Context c){wifi=c.getApplicationContext().getSystemService(WifiManager.class);cm=c.getSystemService(ConnectivityManager.class);}
    void cleanupStale(){if(Build.VERSION.SDK_INT>=29&&wifi!=null)try{wifi.removeNetworkSuggestions(Collections.emptyList());}catch(RuntimeException ignored){}}
    boolean active(){return suggestion!=null;}
    String status(){return message;}
    boolean start(SensorHub.Net n){
        if(!n.open||Build.VERSION.SDK_INT<29||wifi==null)return false;
        stop("Vorherige temporäre Anfrage beendet");
        if(active())return false;
        try{
            WifiNetworkSuggestion candidate=new WifiNetworkSuggestion.Builder().setSsid(n.ssid).setIsAppInteractionRequired(false).build();
            int code=wifi.addNetworkSuggestions(Collections.singletonList(candidate));
            if(code!=WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS){message="Android hat Anfrage abgelehnt ("+code+")";return false;}
            suggestion=candidate;ssid=n.ssid;started=SystemClock.elapsedRealtime();seen=false;weakTicks=0;
            message="Verbindung angefragt · Android-Freigabe/Netzwahl abwarten";return true;
        }catch(RuntimeException ex){message="Android konnte Anfrage nicht starten";return false;}
    }
    void update(boolean auto){
        if(!active()||wifi==null)return;
        boolean match=false,portal=false;int rssi=-127;
        try{
            WifiInfo info=wifi.getConnectionInfo();if(info!=null){String actual=info.getSSID();if(actual!=null&&actual.length()>1&&actual.startsWith("\"")&&actual.endsWith("\""))actual=actual.substring(1,actual.length()-1);match=ssid.equals(actual);rssi=info.getRssi();}
            if(match&&cm!=null)for(Network n:cm.getAllNetworks()){NetworkCapabilities cap=cm.getNetworkCapabilities(n);if(cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)){portal=true;break;}}
        }catch(RuntimeException ignored){}
        if(portal){stop("Anmeldeportal erkannt · Vorschlag entfernt, keine Anmeldung umgangen");return;}
        if(AccessRules.removeSession(SystemClock.elapsedRealtime()-started,seen,match,auto)){stop(seen?"Empfang verloren · temporärer Vorschlag entfernt":"Keine bestätigte Verbindung · Anfrage abgelaufen");return;}
        if(match){seen=true;weakTicks=rssi<=-86?weakTicks+1:0;if(auto&&weakTicks>=3){stop("Schwacher Empfang · temporärer Vorschlag entfernt");return;}message="WLAN verbunden · "+rssi+" dBm · Internet/VPN separat prüfen";}
        else message=seen?"WLAN getrennt · Auto-Trennen aus":"Android-Verbindungsfreigabe / Netzwahl ausstehend";
    }
    void stop(String reason){
        if(suggestion!=null&&Build.VERSION.SDK_INT>=29&&wifi!=null){
            try{int code=wifi.removeNetworkSuggestions(Collections.singletonList(suggestion));
                if(code!=WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS){message="Entfernen nicht bestätigt · WLAN-Einstellungen prüfen ("+code+")";return;}
            }catch(RuntimeException ex){message="Entfernen nicht bestätigt · WLAN-Einstellungen prüfen";return;}
        }
        suggestion=null;ssid=null;seen=false;weakTicks=0;message=reason;
    }
}
