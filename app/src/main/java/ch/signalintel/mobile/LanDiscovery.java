package ch.signalintel.mobile;

import android.app.Activity;
import android.content.Context;
import android.net.*;
import android.net.nsd.*;
import android.net.wifi.*;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** User-initiated DNS-SD / SSDP only; no port sweep, peer login, service payload retrieval, or router login. */
@SuppressWarnings("deprecation")
final class LanDiscovery {
    interface Listener { void update(String status,List<LanInventory.Entry> entries); }
    static final class Snapshot {
        final Network network;
        final String ssid;
        final List<LinkAddress> addresses;
        final List<RouteInfo> routes;
        Snapshot(Network network,String ssid,LinkProperties properties){
            this.network=network;this.ssid=ssid;
            addresses=new ArrayList<>(properties.getLinkAddresses());routes=new ArrayList<>(properties.getRoutes());
        }
    }
    private static final String[] TYPES={"_http._tcp.","_https._tcp.","_ipp._tcp.","_ipps._tcp.","_googlecast._tcp.","_airplay._tcp.","_smb._tcp.","_workstation._tcp."};
    private final Activity activity;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final NsdManager nsd;
    private final WifiManager wifi;
    private final LanInventory inventory=new LanInventory();
    private final List<NsdManager.DiscoveryListener> searches=new ArrayList<>();
    private final ArrayDeque<NsdServiceInfo> resolveQueue=new ArrayDeque<>();
    private final Set<String> seen=new HashSet<>();
    private Snapshot session;
    private Listener listener;
    private boolean running,resolving;
    private int generation,failures;
    private WifiManager.MulticastLock lock;
    private volatile DatagramSocket ssdpSocket;
    LanDiscovery(Activity activity){
        this.activity=activity;nsd=activity.getSystemService(NsdManager.class);
        wifi=activity.getApplicationContext().getSystemService(WifiManager.class);
    }
    /** Find the current Wi-Fi network only. Do not bypass active VPN or ambiguous multiple Wi-Fi links. */
    static Snapshot current(Context context){
        try{
            ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
            WifiManager wm=context.getApplicationContext().getSystemService(WifiManager.class);
            if(cm==null||wm==null)return null;
            Network active=cm.getActiveNetwork();
            NetworkCapabilities activeCaps=active==null?null:cm.getNetworkCapabilities(active);
            if(activeCaps!=null&&activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))return null;
            Network chosen=null;
            for(Network n:cm.getAllNetworks()){
                NetworkCapabilities cap=cm.getNetworkCapabilities(n);
                if(cap==null||!cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN))continue;
                if(chosen!=null&&!chosen.equals(n))return null;
                chosen=n;
            }
            if(chosen==null)return null;
            WifiInfo info=wm.getConnectionInfo();String ssid=info==null?null:info.getSSID();
            if(ssid==null||ssid.isEmpty()||"<unknown ssid>".equalsIgnoreCase(ssid))return null;
            if(ssid.length()>=2&&ssid.startsWith("\"")&&ssid.endsWith("\""))ssid=ssid.substring(1,ssid.length()-1);
            LinkProperties props=cm.getLinkProperties(chosen);
            if(props==null||props.getLinkAddresses().isEmpty())return null;
            return new Snapshot(chosen,ssid,props);
        }catch(RuntimeException e){return null;}
    }
    private boolean valid(){
        Snapshot now=current(activity);
        return running&&now!=null&&session!=null&&session.network.equals(now.network)&&session.ssid.equals(now.ssid);
    }
    private boolean local(InetAddress addr){
        if(!LanInventory.usable(addr)||session==null)return false;
        for(LinkAddress p:session.addresses)
            if(LanInventory.sameSubnet(addr.getAddress(),p.getAddress().getAddress(),p.getPrefixLength()))return true;
        return false;
    }
    private void publish(String status){if(listener!=null)listener.update(status,inventory.entries());}
    void start(Snapshot selected,Listener cb){
        stop();
        session=selected;listener=cb;inventory.clear();
        Snapshot now=current(activity);
        if(now==null||!now.network.equals(selected.network)||!now.ssid.equals(selected.ssid)){
            publish("WLAN hat sich geändert. Erneut auswählen.");return;
        }
        session=now;
        for(LinkAddress p:session.addresses)if(LanInventory.usable(p.getAddress()))
            inventory.add(p.getAddress().getHostAddress(),"Eigenes Smartphone","Eigene WLAN-Adresse");
        for(RouteInfo r:session.routes)if(r.isDefaultRoute()&&local(r.getGateway()))
            inventory.add(r.getGateway().getHostAddress(),"Gateway / Router","Vom Android-Netz gemeldet");
        running=true;int token=++generation;failures=0;
        if(wifi!=null)try{
            lock=wifi.createMulticastLock("Signal Intel-LAN");lock.setReferenceCounted(false);lock.acquire();
        }catch(RuntimeException ignored){lock=null;}
        publish("Suche 18 Sekunden · lokale DNS-SD-/SSDP-Dienste");
        if(Build.VERSION.SDK_INT>=33&&nsd!=null)for(String type:TYPES)startType(type,token);
        startSsdp(token,session.network);
        handler.postDelayed(guard,1000);
        handler.postDelayed(finish,18000);
    }
    private void startSsdp(int token,Network network){
        // Standard UPnP discovery request, bound to the selected Wi-Fi interface;
        // never follow LOCATION URLs or authenticate to discovered devices.
        DatagramSocket candidate=null;
        try{candidate=new DatagramSocket();network.bindSocket(candidate);candidate.setSoTimeout(900);ssdpSocket=candidate;}
        catch(Exception ex){if(candidate!=null)candidate.close();failures++;return;}
        final DatagramSocket socket=candidate;
        new Thread(()->{
            try {
                byte[] query=("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 3\r\nST: ssdp:all\r\n\r\n").getBytes(StandardCharsets.US_ASCII);
                socket.send(new DatagramPacket(query,query.length,InetAddress.getByName("239.255.255.250"),1900));
                long end=android.os.SystemClock.elapsedRealtime()+6500;
                int replies=0;
                while(!socket.isClosed()&&android.os.SystemClock.elapsedRealtime()<end&&replies<128){
                    byte[] b=new byte[2048];DatagramPacket packet=new DatagramPacket(b,b.length);
                    try{socket.receive(packet);}catch(SocketTimeoutException timeout){continue;}
                    replies++;InetAddress address=packet.getAddress();
                    String data=new String(packet.getData(),0,packet.getLength(),StandardCharsets.US_ASCII);
                    if(!data.startsWith("HTTP/1.1 200")&&!data.startsWith("HTTP/1.0 200"))continue;
                    String label=ssdpLabel(data);
                    handler.post(()->{if(token==generation&&valid()&&local(address)){inventory.add(address.getHostAddress(),label,"SSDP · Dienst angekündigt");publish("Suche läuft · "+inventory.entries().size()+" lokale IP-Einträge");}});
                }
            }catch(Exception e){handler.post(()->{if(token==generation&&running)failures++;});}
            finally{socket.close();}
        },"Signal Intel-SSDP").start();
    }
    static String ssdpLabel(String response){
        String type="";
        for(String line:response.split("\\r?\\n"))if(line.regionMatches(true,0,"ST:",0,3)){type=line.substring(3).toLowerCase(Locale.ROOT);break;}
        if(type.contains("mediarenderer")||type.contains("mediaserver"))return "Multimediagerät";
        if(type.contains("internetgatewaydevice")||type.contains("wanipconnection"))return "Router / Gateway-Dienst";
        if(type.contains("printer"))return "Druckdienst";
        if(type.contains("basic")||type.contains("upnp:rootdevice"))return "UPnP-Gerät";
        return "SSDP-Gerät";
    }
    @android.annotation.TargetApi(33)
    private void startType(String type,int token){
        NsdManager.DiscoveryListener d=new NsdManager.DiscoveryListener(){
            @Override public void onDiscoveryStarted(String t){}
            @Override public void onDiscoveryStopped(String t){}
            @Override public void onStartDiscoveryFailed(String t,int error){if(token==generation&&running){failures++;searches.remove(this);}}
            @Override public void onStopDiscoveryFailed(String t,int error){}
            @Override public void onServiceLost(NsdServiceInfo info){}
            @Override public void onServiceFound(NsdServiceInfo info){
                if(token!=generation||!valid()||!session.network.equals(info.getNetwork()))return;
                String key=info.getServiceType()+"/"+info.getServiceName();
                if(seen.size()>=128||!seen.add(key))return;
                resolveQueue.add(info);resolveNext(token);
            }
        };
        searches.add(d);
        try{nsd.discoverServices(type,NsdManager.PROTOCOL_DNS_SD,session.network,activity.getMainExecutor(),d);}
        catch(RuntimeException e){searches.remove(d);failures++;}
    }
    @android.annotation.TargetApi(33)
    private void resolveNext(int token){
        if(token!=generation||!valid()||resolving||resolveQueue.isEmpty())return;
        NsdServiceInfo pending=resolveQueue.remove();resolving=true;
        try{nsd.resolveService(pending,activity.getMainExecutor(),new NsdManager.ResolveListener(){
            @Override public void onResolveFailed(NsdServiceInfo info,int code){if(token==generation){resolving=false;failures++;resolveNext(token);}}
            @Override public void onServiceResolved(NsdServiceInfo info){
                if(token!=generation)return;
                resolving=false;
                if(valid()&&session.network.equals(info.getNetwork())){
                    List<InetAddress> found=Build.VERSION.SDK_INT>=34?info.getHostAddresses():Collections.singletonList(info.getHost());
                    for(InetAddress addr:found)if(local(addr))inventory.add(addr.getHostAddress(),info.getServiceName(),typeLabel(info.getServiceType())+" · "+info.getPort());
                    publish("Suche läuft · "+inventory.entries().size()+" lokale IP-Einträge");
                }
                resolveNext(token);
            }
        });}catch(RuntimeException e){resolving=false;failures++;handler.post(()->resolveNext(token));}
    }
    private static String typeLabel(String service){
        if(service==null)return "Netzwerkdienst";
        String s=service.toLowerCase(Locale.ROOT);
        if(s.contains("_ipp"))return "Druckdienst";
        if(s.contains("_googlecast")||s.contains("_airplay"))return "Mediendienst";
        if(s.contains("_smb"))return "Dateidienst";
        if(s.contains("_workstation"))return "Computer-Dienst";
        if(s.contains("_http"))return "Webdienst";
        return "Netzwerkdienst";
    }
    private final Runnable guard=new Runnable(){@Override public void run(){
        if(!running)return;
        if(!valid()){stopSearches();inventory.clear();publish("WLAN-Wechsel erkannt · Suche beendet.");return;}
        handler.postDelayed(this,1000);
    }};
    private final Runnable finish=()->{
        if(!running)return;
        if(!valid()){stopSearches();inventory.clear();publish("WLAN-Wechsel erkannt · Suche beendet.");return;}
        stopSearches();publish("Messung beendet · "+inventory.entries().size()+" IP-Einträge"+(failures>0?" · einzelne Dienste nicht lesbar":"")+(Build.VERSION.SDK_INT<33?" · SSDP-Suche (DNS-SD ab Android 13)":"")+". Keine vollständige Router-Clientliste.");
    };
    private void stopSearches(){
        running=false;generation++;resolving=false;resolveQueue.clear();seen.clear();
        handler.removeCallbacks(guard);handler.removeCallbacks(finish);
        for(NsdManager.DiscoveryListener d:new ArrayList<>(searches))try{nsd.stopServiceDiscovery(d);}catch(RuntimeException ignored){}
        searches.clear();
        DatagramSocket socket=ssdpSocket;ssdpSocket=null;if(socket!=null)socket.close();
        if(lock!=null){try{if(lock.isHeld())lock.release();}catch(RuntimeException ignored){}lock=null;}
    }
    void stop(){stopSearches();listener=null;session=null;inventory.clear();}
}
