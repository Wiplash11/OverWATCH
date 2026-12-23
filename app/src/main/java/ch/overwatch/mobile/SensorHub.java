package ch.overwatch.mobile;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.net.*;
import android.net.wifi.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.os.*;
import android.hardware.*;
import android.telephony.*;
import java.util.*;

/** Foreground, consent-driven own-position and radio diagnostics. No payload capture or device tracking. */
@android.annotation.SuppressLint("MissingPermission")
final class SensorHub {
    static final class Sat { final int id, system; final float az, el, cn0; final boolean used; Sat(int id,int system,float az,float el,float cn0,boolean used){this.id=id;this.system=system;this.az=az;this.el=el;this.cn0=cn0;this.used=used;} }
    static final class Net { final String ssid, security; final int dbm, mhz; final boolean open; Net(String s,String sec,int d,int f,boolean o){ssid=s;security=sec;dbm=d;mhz=f;open=o;} }
    interface Listener { void onFix(Location l); void onSatellites(List<Sat> sats); void onWifi(List<Net> networks,String state); void onBle(String state); void onHeading(float heading); }
    final Activity a; final Listener listener; final Handler h=new Handler(Looper.getMainLooper());
    final LocationManager location; final WifiManager wifi; final ConnectivityManager connectivity; final TelephonyManager phone; final SensorManager sensors;
    private boolean running,receiver,bleRunning; private long lastScan=-60000; private int bleCount,bleStrongest;
    private BluetoothLeScanner ble; private final ArrayList<Net> networks=new ArrayList<>();
    SensorHub(Activity a,Listener l){this.a=a;listener=l;location=a.getSystemService(LocationManager.class);wifi=a.getApplicationContext().getSystemService(WifiManager.class);connectivity=a.getSystemService(ConnectivityManager.class);phone=a.getSystemService(TelephonyManager.class);sensors=a.getSystemService(SensorManager.class);}
    boolean has(String p){return a.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    boolean hasLocation(){return has(Manifest.permission.ACCESS_FINE_LOCATION);}
    boolean hasAnyLocation(){return hasLocation()||has(Manifest.permission.ACCESS_COARSE_LOCATION);}
    boolean locationEnabled(){if(location==null)return false;try{return Build.VERSION.SDK_INT>=28?location.isLocationEnabled():location.isProviderEnabled(LocationManager.GPS_PROVIDER)||location.isProviderEnabled(LocationManager.NETWORK_PROVIDER);}catch(RuntimeException e){return false;}}
    private void startProvider(String provider){
        try{
            if(!location.getAllProviders().contains(provider))return;
            Location cached=location.getLastKnownLocation(provider);
            if(cached!=null && SignalMath.fresh(SystemClock.elapsedRealtime(),cached.getElapsedRealtimeNanos()/1000000L))listener.onFix(cached);
            location.requestLocationUpdates(provider,1000,0f,loc,Looper.getMainLooper());
        }catch(RuntimeException ignored){}
    }
    private final LocationListener loc=new LocationListener(){@Override public void onLocationChanged(Location l){if(running)listener.onFix(l);}@Override public void onProviderEnabled(String p){}@Override public void onProviderDisabled(String p){}@Override public void onStatusChanged(String p,int s,Bundle b){}};
    private final GnssStatus.Callback gnss=new GnssStatus.Callback(){@Override public void onStopped(){if(running)listener.onSatellites(Collections.emptyList());}@Override public void onSatelliteStatusChanged(GnssStatus status){if(!running)return;ArrayList<Sat> list=new ArrayList<>();for(int i=0;i<Math.min(status.getSatelliteCount(),100);i++)list.add(new Sat(status.getSvid(i),status.getConstellationType(i),status.getAzimuthDegrees(i),status.getElevationDegrees(i),status.getCn0DbHz(i),status.usedInFix(i)));listener.onSatellites(list);}};
    private final SensorEventListener rotation=new SensorEventListener(){@Override public void onSensorChanged(SensorEvent event){if(!running)return;float[] r=new float[9],v=new float[3];SensorManager.getRotationMatrixFromVector(r,event.values);SensorManager.getOrientation(r,v);listener.onHeading((float)((Math.toDegrees(v[0])+360)%360));}@Override public void onAccuracyChanged(Sensor s,int accuracy){}};
    private final BroadcastReceiver scanResult=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(running&&WifiManager.SCAN_RESULTS_AVAILABLE_ACTION.equals(i.getAction()))refreshWifi(i.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED,false)?"Scan aktualisiert":"Zuletzt verfügbare Messung");}};
    void start(){ if(running)return;running=true;
        if(hasAnyLocation()&&location!=null){
            if(hasLocation()){startProvider(LocationManager.GPS_PROVIDER);try{location.registerGnssStatusCallback(gnss,h);}catch(RuntimeException ignored){}}
            startProvider(LocationManager.NETWORK_PROVIDER);
            if(Build.VERSION.SDK_INT>=31)startProvider(LocationManager.FUSED_PROVIDER);
        }
        if(sensors!=null){Sensor s=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);if(s!=null)sensors.registerListener(rotation,s,SensorManager.SENSOR_DELAY_UI);}
        if(wifi!=null&&hasLocation())try{IntentFilter f=new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);if(Build.VERSION.SDK_INT>=33)a.registerReceiver(scanResult,f,Context.RECEIVER_EXPORTED);else a.registerReceiver(scanResult,f);receiver=true;refreshWifi("Zuletzt verfügbare Messung");}catch(RuntimeException e){listener.onWifi(Collections.emptyList(),"WLAN-Scan nicht verfügbar");}
    }
    void stop(){running=false;stopBle(); if(location!=null)try{location.removeUpdates(loc);location.unregisterGnssStatusCallback(gnss);}catch(RuntimeException ignored){}if(sensors!=null)sensors.unregisterListener(rotation);if(receiver){try{a.unregisterReceiver(scanResult);}catch(RuntimeException ignored){}receiver=false;}networks.clear();}
    void scanWifi(){
        if(!running||wifi==null||!hasLocation()){listener.onWifi(Collections.emptyList(),"Standortfreigabe und Live-Modus erforderlich");return;}
        long now=SystemClock.elapsedRealtime();if(now-lastScan<31000){refreshWifi("Scanlimit: letzte Messung angezeigt");return;}lastScan=now;
        try{boolean ok=wifi.startScan();refreshWifi(ok?"Scan angefragt · Ergebnis folgt":"Android begrenzt die Scans · letzte Messung");}catch(RuntimeException e){listener.onWifi(Collections.emptyList(),"WLAN-Scan verweigert oder deaktiviert");}
    }
    private void refreshWifi(String state){
        if(!running||wifi==null||!hasLocation())return;
        try{Map<String,Net> unique=new HashMap<>();long now=SystemClock.elapsedRealtime();for(android.net.wifi.ScanResult r:wifi.getScanResults()){
            if(r.SSID==null||r.SSID.trim().isEmpty()||r.timestamp<=0||now-r.timestamp/1000>120000)continue;
            String cap=r.capabilities==null?"":r.capabilities.toUpperCase(Locale.ROOT);
            boolean open=cap.trim().equals("[ESS]");
            String sec=open?"Offen":cap.contains("OWE")?"Enhanced Open":cap.contains("SAE")?"WPA3":cap.contains("WPA")?"WPA":cap.contains("WEP")?"WEP":"Geschützt";
            Net item=new Net(r.SSID,sec,r.level,r.frequency,open);String key=r.SSID+"/"+sec;Net old=unique.get(key);if(old==null||item.dbm>old.dbm)unique.put(key,item);
        }networks.clear();networks.addAll(unique.values());networks.sort((x,y)->Integer.compare(y.dbm,x.dbm));List<Net> limited=new ArrayList<>(networks.subList(0,Math.min(networks.size(),30)));listener.onWifi(limited,state+" · "+limited.size()+" Netze");}catch(RuntimeException e){listener.onWifi(Collections.emptyList(),"Kein Leserecht / Standort-WLAN deaktiviert");}
    }
    boolean blePermitted(){return Build.VERSION.SDK_INT<31?hasLocation():has(Manifest.permission.BLUETOOTH_SCAN)&&has(Manifest.permission.BLUETOOTH_CONNECT);}
    void scanBle(){if(!running||!blePermitted()){listener.onBle("BLE-Freigabe fehlt");return;}stopBle();try{BluetoothManager manager=a.getSystemService(BluetoothManager.class);BluetoothAdapter adapter=manager==null?null:manager.getAdapter();ble=adapter==null?null:adapter.getBluetoothLeScanner();if(ble==null){listener.onBle("Bluetooth ist ausgeschaltet oder nicht verfügbar");return;}bleCount=0;bleStrongest=-127;bleRunning=true;ble.startScan(bleCallback);listener.onBle("8 s BLE-Empfangsmessung …");h.postDelayed(bleEnd,8000);}catch(RuntimeException e){bleRunning=false;listener.onBle("BLE-Scan vom System nicht erlaubt");}}
    private final Runnable bleEnd=this::finishBle;
    private void finishBle(){int count=bleCount,s=bleStrongest;stopBle();listener.onBle(count+" Werbesignale (keine Geräte-IDs) · "+(count==0?"kein RSSI":s+" dBm max."));}
    private final ScanCallback bleCallback=new ScanCallback(){@Override public void onScanResult(int t,android.bluetooth.le.ScanResult result){if(!bleRunning)return;bleCount++;bleStrongest=Math.max(bleStrongest,result.getRssi());}@Override public void onScanFailed(int error){stopBle();listener.onBle("BLE-Fehler "+error);}};
    private void stopBle(){h.removeCallbacks(bleEnd);if(bleRunning&&ble!=null)try{ble.stopScan(bleCallback);}catch(RuntimeException ignored){}bleRunning=false;ble=null;}
    String networkStatus(){
        if(connectivity==null)return "Keine Netzwerkdaten";
        try{Network net=connectivity.getActiveNetwork();NetworkCapabilities c=net==null?null:connectivity.getNetworkCapabilities(net);if(c==null)return "Offline";
            String transport=c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"WLAN":c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"Mobilfunk":c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)?"Ethernet":"Netz";
            boolean vpn=c.hasTransport(NetworkCapabilities.TRANSPORT_VPN);return transport+(vpn?" · VPN aktiv":" · VPN nicht gemeldet")+(c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)?" · Anmeldung nötig":c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?" · Internet bestätigt":" · Internet nicht bestätigt");
        }catch(RuntimeException e){return "Netzstatus nicht verfügbar";}
    }
    String cellularStatus(){if(phone==null||!has(Manifest.permission.READ_PHONE_STATE))return "Mobilfunkmessung optional freigeben";try{
        int type=phone.getDataNetworkType();String tech=type==TelephonyManager.NETWORK_TYPE_NR?"5G":type==TelephonyManager.NETWORK_TYPE_LTE?"LTE":"Mobilfunk";
        if(Build.VERSION.SDK_INT>=28){SignalStrength ss=phone.getSignalStrength();if(ss!=null){String dbm="";if(Build.VERSION.SDK_INT>=29){for(CellSignalStrength s:ss.getCellSignalStrengths()){int d=s.getDbm();if(d>-200&&d<0){dbm=" · "+d+" dBm";break;}}}return tech+" · Signalstufe "+ss.getLevel()+"/4"+dbm;}}
        return tech+" · keine Signalwerte";
    }catch(RuntimeException e){return "Mobilfunkdaten nicht verfügbar";}}
}
