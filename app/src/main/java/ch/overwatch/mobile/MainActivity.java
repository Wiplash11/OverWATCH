package ch.overwatch.mobile;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.speech.tts.TextToSpeech;
import android.net.Uri;
import android.net.wifi.WifiNetworkSuggestion;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.maplibre.android.MapLibre;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.geometry.LatLng;

/** OverWATCH 0.5: live, map-first GPS navigation and optional signal diagnostics. */
public final class MainActivity extends Activity implements SensorHub.Listener {
    private static final int BG=Color.rgb(7,19,26), CARD=Color.rgb(15,39,47), EDGE=Color.rgb(45,72,80), TXT=Color.rgb(239,249,250), MUTED=Color.rgb(145,175,184), GREEN=Color.rgb(56,237,175), BLUE=Color.rgb(98,188,255), AMBER=Color.rgb(249,195,106);
    private static final int LOC=31,BLE=32,CELL=33,BLE_LOC=34,LAN=35;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private static final String DEFAULT_MAP="https://tiles.openfreemap.org/styles/liberty";
    private final ExecutorService worker=Executors.newFixedThreadPool(1);
    private final MapController map=new MapController();
    private SensorHub hub;
    private LanDiscovery lan;
    private AlertDialog lanDialog;
    private String pendingLanSsid;
    private android.net.Network pendingLanNetwork;
    private boolean lanPermissionReady=false;
    private MapView mapView;
    private FrameLayout scene;
    private SharedPreferences prefs;
    private TextView mapNotice, headingView, trafficView;
    private Button onlineBtn;
    private boolean online=true,follow=true,pitched=true,trafficBusy=false,diagnostics=false;
    private int mapMode=1;
    private TextView gpsBanner, navBanner, routeInfo;
    private Button centerBtn, diagnosticsBtn, routeStop, voiceBtn;
    private static final String DEFAULT_ROUTE="https://router.project-osrm.org";
    private final ExecutorService router=Executors.newSingleThreadExecutor();
    private RouteProvider.Route activeRoute;
    private RouteMath.Point routeTarget;
    private String targetLabel="", routeEndpoint=DEFAULT_ROUTE;
    private long routeRequestAt=-60000;
    private int routeGeneration,offRouteCount,lastSpoken=-1,lastBand=-1;
    private boolean routing,voice,ttsReady;
    private double routeProgress=-1;
    private TextToSpeech tts;
    private int trafficEpoch=0;
    private long lastTraffic=0;
    private Location fix;
    
    private String demoNetwork="Demo · 5G";
    private SkyView sky;
    private LinearLayout root, body, sidebar, wifiChips, satRows;
    private ScrollView scroll;
    private TextView modeLabel, fixView, coordsView, speedView, altitudeView, satView, satSignal, networkView, cellView, bleView, wifiState;
    private Button modeBtn;
    private boolean demo=false,resumed=false,blePending=false;
    private long lastWifi=0,lastFixTime=-1;
    private int demoTick=0;
    private List<SensorHub.Net> nearby=Collections.emptyList();
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("ow_display",MODE_PRIVATE);MapLibre.getInstance(this);hub=new SensorHub(this,this);lan=new LanDiscovery(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buildUi();mapView.onCreate(state);mapView.getMapAsync(m->{map.attach(m);map.onPan=()->centerBtn.setText("◎ GPS");loadMap();});
        mapView.addOnDidFailLoadingMapListener(error->mapNotice.setText("Karte konnte nicht geladen werden · Online / Einstellungen"));
        tts=new TextToSpeech(this,status->{ttsReady=status==TextToSpeech.SUCCESS;if(ttsReady&&tts!=null)tts.setLanguage(Locale.GERMAN);});
        setDemo(false);
        if(!hub.hasAnyLocation())requestLocation(LOC);
        applyOrientation(getResources().getConfiguration());
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int border,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));if(border!=0)g.setStroke(dp(1),border);return g;}
    private TextView text(String s,int sp,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(sp);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setPadding(dp(3),dp(3),dp(3),dp(3));return v;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setTextColor(TXT);b.setTextSize(12);b.setAllCaps(false);b.setMinHeight(dp(42));b.setMinimumHeight(dp(42));b.setPadding(dp(8),dp(2),dp(8),dp(2));b.setBackground(bg(CARD,EDGE,8));b.setOnClickListener(v->action.run());return b;}
    private void addWeighted(LinearLayout parent,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);p.setMargins(dp(2),dp(2),dp(2),dp(2));parent.addView(v,p);}
    private void add(LinearLayout parent,View v){parent.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private LinearLayout card(String title){LinearLayout c=vertical();c.setBackground(bg(CARD,EDGE,12));c.setPadding(dp(9),dp(7),dp(9),dp(7));TextView header=text(title,12,GREEN,true);add(c,header);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(3),0,dp(5));sidebar.addView(c,p);return c;}
    private void buildUi(){
        root=vertical();root.setPadding(dp(8),dp(5),dp(8),dp(5));root.setBackgroundColor(BG);setContentView(root);
        if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(8)+b.left,dp(5)+b.top,dp(8)+b.right,dp(5)+b.bottom);return insets;});
        LinearLayout header=row();TextView title=text("OverWATCH",25,GREEN,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));modeLabel=text("LIVE",11,GREEN,true);header.addView(modeLabel);add(root,header);
        LinearLayout tools=row();modeBtn=button("Demo",this::switchMode);onlineBtn=button("Online",this::switchOnline);
        addWeighted(tools,button("⌕  Ziel eingeben",this::routeDialog));diagnosticsBtn=button("Signale",()->{diagnostics=!diagnostics;diagnosticsBtn.setText(diagnostics?"Karte":"Signale");applyOrientation(getResources().getConfiguration());});addWeighted(tools,diagnosticsBtn);addWeighted(tools,button("Einstellungen",this::settingsDialog));add(root,tools);
        navBanner=text("Navigation · Ziel eingeben",16,TXT,true);navBanner.setBackground(bg(CARD,EDGE,10));add(root,navBanner);
        LinearLayout navActions=row();routeInfo=text("Keine Route",12,MUTED,false);navActions.addView(routeInfo,new LinearLayout.LayoutParams(0,-2,1));voiceBtn=button("Ton aus",()->{voice=!voice;voiceBtn.setText(voice?"Ton an":"Ton aus");if(!voice&&tts!=null)tts.stop();});navActions.addView(voiceBtn);routeStop=button("Stopp",this::clearRoute);routeStop.setVisibility(View.GONE);navActions.addView(routeStop);add(root,navActions);
        body=vertical();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        scene=new FrameLayout(this);scene.setBackground(bg(Color.rgb(14,36,46),EDGE,10));scene.setClipToOutline(true);
        mapView=new MapView(this);scene.addView(mapView,new FrameLayout.LayoutParams(-1,-1));
        sky=new SkyView(this);FrameLayout.LayoutParams skyP=new FrameLayout.LayoutParams(dp(145),dp(155),Gravity.TOP|Gravity.END);skyP.setMargins(dp(4),dp(5),dp(5),dp(5));scene.addView(sky,skyP);sky.setVisibility(View.GONE);
        mapNotice=text("DEMO: fiktive 3D-Gebäude",11,BLUE,true);mapNotice.setBackground(bg(Color.argb(235,7,25,32),EDGE,7));mapNotice.setMaxWidth(dp(205));FrameLayout.LayoutParams pNotice=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);pNotice.setMargins(dp(4),dp(5),dp(4),dp(5));scene.addView(mapNotice,pNotice);
        LinearLayout mapTools=vertical();centerBtn=button("◎ GPS",this::centerGps);add(mapTools,centerBtn);
        add(mapTools,button("2D",()->selectMap(0)));add(mapTools,button("3D",()->selectMap(1)));add(mapTools,button("Gelände CH",()->selectMap(2)));add(mapTools,button("Luftbild CH",()->selectMap(3)));
        FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(dp(105),-2,Gravity.CENTER_VERTICAL|Gravity.END);mp.setMargins(dp(5),dp(5),dp(5),dp(5));scene.addView(mapTools,mp);
        gpsBanner=text("GPS wird gesucht …",14,TXT,true);gpsBanner.setBackground(bg(Color.argb(235,7,25,32),EDGE,8));gpsBanner.setPadding(dp(8),dp(6),dp(8),dp(6));gpsBanner.setOnClickListener(v->centerGps());FrameLayout.LayoutParams gp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.START);gp.setMargins(dp(6),dp(6),dp(6),dp(28));scene.addView(gpsBanner,gp);
        TextView credit=text("© OpenStreetMap · OpenFreeMap · swisstopo · OSRM/FOSSGIS | Karte korrigieren",10,TXT,false);credit.setBackgroundColor(Color.argb(220,7,19,26));credit.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/fixthemap")));}catch(RuntimeException ignored){}});FrameLayout.LayoutParams cr=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);scene.addView(credit,cr);
        scroll=new ScrollView(this);scroll.setFillViewport(true);sidebar=vertical();sidebar.setPadding(dp(3),0,dp(3),dp(4));scroll.addView(sidebar,new ScrollView.LayoutParams(-1,-2));
        LinearLayout gs=card("GPS · GNSS");fixView=text("Kein Fix",20,BLUE,true);coordsView=text("Koordinaten: —",15,TXT,true);speedView=text("Geschwindigkeit: —",13,MUTED,false);altitudeView=text("Höhe (WGS84): —",13,MUTED,false);satView=text("Satelliten: —",14,GREEN,true);satSignal=text("C/N₀: —",12,MUTED,false);
        add(gs,fixView);add(gs,coordsView);add(gs,speedView);add(gs,altitudeView);headingView=text("Kompass: —",13,MUTED,false);add(gs,headingView);add(gs,satView);add(gs,satSignal);add(gs,button("GPS-Einstellungen",()->openIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        LinearLayout radio=card("SMART CONNECT · RF");networkView=text("Netzstatus: —",14,GREEN,true);cellView=text("Mobilfunkstatus: —",13,TXT,false);bleView=text("BLE: —",13,TXT,false);wifiState=text("WLAN: —",12,MUTED,false);add(radio,networkView);add(radio,cellView);add(radio,bleView);add(radio,wifiState);
        LinearLayout rs=row();addWeighted(rs,button("WLAN-Scan",this::scanWifi));addWeighted(rs,button("BLE-Test · 8 s",this::scanBle));add(radio,rs);
        LinearLayout networkTools=row();addWeighted(networkTools,button("Mobilfunk",this::enableCell));addWeighted(networkTools,button("VPN-Einstellungen",()->openIntent(Settings.ACTION_VPN_SETTINGS)));add(radio,networkTools);
        add(radio,button("Geräte im verbundenen WLAN",()->requestLan(null)));
        HorizontalScrollView chips=new HorizontalScrollView(this);chips.setHorizontalScrollBarEnabled(true);wifiChips=row();chips.addView(wifiChips,new ViewGroup.LayoutParams(-2,-2));add(radio,chips);
        LinearLayout traffic=card("VERKEHRSINFO · Optional");trafficView=text("Kein Feed eingerichtet",13,MUTED,false);add(traffic,trafficView);add(traffic,button("Feed abrufen",()->fetchTraffic(true)));
        LinearLayout gnss=card("SATELLITENSIGNALE");add(gnss,text("G GPS · E Galileo · R GLONASS · C BeiDou · J QZSS · S SBAS · I NavIC",11,MUTED,false));satRows=vertical();add(gnss,satRows);
        add(sidebar,text("GPS und Routenführung im Vordergrund. Funkmessungen sind lokale Empfangswerte, keine Senderpositionen. Strassenschilder und Verkehrsregeln haben Vorrang.",11,MUTED,false));
    }
    private void applyOrientation(Configuration config){
        body.removeAllViews();boolean landscape=config.orientation==Configuration.ORIENTATION_LANDSCAPE;
        body.setOrientation(landscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);body.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams rp=landscape?new LinearLayout.LayoutParams(0,-1,1f):new LinearLayout.LayoutParams(-1,0,1f);
        LinearLayout.LayoutParams sp=landscape?new LinearLayout.LayoutParams(0,-1,1.15f):new LinearLayout.LayoutParams(-1,0,1.15f);
        rp.setMargins(0,dp(3),landscape?dp(5):0,dp(3));body.addView(scene,rp);if(diagnostics)body.addView(scroll,sp);sky.setVisibility(diagnostics?View.VISIBLE:View.GONE);
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);applyOrientation(c);}
    private void orientationDialog(){String[] opts={"Automatisch","Hochformat","Querformat"};new AlertDialog.Builder(this).setTitle("Bildschirmausrichtung").setItems(opts,(d,w)->setRequestedOrientation(w==1?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:w==2?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)).show();}
    private void selectMap(int mode){
        if(demo){toast("Bitte Live-Modus wählen");return;}mapMode=mode;pitched=mode==1;map.setPitched(pitched);if(!online&&!demo){switchOnline();return;}loadMap();
    }
    private void centerGps(){
        if(demo)setDemo(false);
        if(!hub.hasLocation()){requestLocation(LOC);return;}
        if(!hub.locationEnabled()){openIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);return;}
        follow=true;map.setFollow(true);centerBtn.setText("◎ GPS folgt");
        if(fix==null)gpsBanner.setText("GPS sucht Standort …");
    }
    private void loadMap(){
        String uri=demo?"asset://demo.json":!online?"asset://blank.json":mapMode==2?"asset://terrain.json":mapMode==3?"asset://satellite.json":prefs.getString("map_style",DEFAULT_MAP);
        String label=demo?"DEMO · fiktiv":!online?"Offline · nur GPS":mapMode==2?"Geländekarte CH · swisstopo":mapMode==3?"Luftbild CH · swisstopo":mapMode==1?"3D · OpenStreetMap":"2D · OpenStreetMap";
        mapNotice.setText(label+" lädt …");map.setPitched(pitched);map.load(uri,()->mapNotice.setText(label));
    }
    private void switchMode(){
        if(demo){setDemo(false);if(!hub.hasAnyLocation())requestLocation(LOC);}
        else new AlertDialog.Builder(this).setTitle("Demo anzeigen?").setMessage("Die Demo verwendet fiktive Daten und beendet die Live-Navigation.").setNegativeButton("Nein",null).setPositiveButton("Demo",(d,w)->setDemo(true)).show();
    }
    private void requestLocation(int code){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},code);}
    private void setDemo(boolean d){
        closeLan();pendingLanSsid=null;pendingLanNetwork=null;lanPermissionReady=false;hub.stop();demo=d;blePending=false;demoTick=0;lastWifi=0;nearby=Collections.emptyList();
        trafficEpoch++;trafficBusy=false;lastTraffic=0;online=!d&&prefs.getBoolean("online",true);follow=true;map.setFollow(true);clearRoute();map.clearPosition();map.setTraffic(MapController.EMPTY);headingView.setText("Kompass: —");demoNetwork="Demo · 5G";onlineBtn.setText(online?"Online":"Offline");trafficView.setText(d?"Demo · fiktive Verkehrsinformation":"Kein Live-Feed aktiv");prefs.edit().putBoolean("traffic_enabled",false).apply();loadMap();
        resetFix();onSatellites(Collections.emptyList());
        modeLabel.setText(d?"DEMO · FIKTIV":"LIVE · EIGENMESSUNG");modeLabel.setTextColor(d?AMBER:GREEN);
        modeBtn.setText(d?"Live starten":"Demo anzeigen");bleView.setText(d?"Demo · BLE ungemessen":"BLE: Test starten");
        wifiState.setText(d?"Demo · WLAN":"WLAN: Scan starten");refreshChips();
        if(d)demoUpdate();
        else{networkView.setText(hub.networkStatus());cellView.setText(hub.cellularStatus());if(resumed)hub.start();}
    }
    private void resetFix(){lastFixTime=-1;fix=null;map.clearPosition();gpsBanner.setText("GPS · Standort wird gesucht");if(activeRoute!=null){navBanner.setText("GPS wartet · Route pausiert");if(tts!=null)tts.stop();}fixView.setText("Kein aktueller GPS-Fix");coordsView.setText("Koordinaten: —");speedView.setText("Geschwindigkeit: —");altitudeView.setText("Höhe (WGS84): —");}
    private void switchOnline(){if(demo){toast("Zuerst Live-Modus wählen");return;}if(online){online=false;prefs.edit().putBoolean("online",false).apply();clearRoute();loadMap();onlineBtn.setText("Offline");return;}new AlertDialog.Builder(this).setTitle("Online-Karte aktivieren?").setMessage("Der eingestellte Kartenanbieter erhält Internetanfragen für den sichtbaren Kartenbereich. Eine Online-Karte kann Gebäude und Strassen in 3D anzeigen, je nach Daten. Anbieter: "+prefs.getString("map_style",DEFAULT_MAP)).setNegativeButton("Abbrechen",null).setPositiveButton("Aktivieren",(d,w)->{online=true;prefs.edit().putBoolean("online",true).apply();onlineBtn.setText("Online");loadMap();}).show();}
    private void settingsDialog(){
        LinearLayout list=vertical();list.setPadding(dp(16),dp(6),dp(16),dp(6));
        EditText ms=input(prefs.getString("map_style",DEFAULT_MAP),"HTTPS Kartenstil"),ts=input(prefs.getString("traffic_endpoint",""),"HTTPS GeoJSON-URL"),rs=input(prefs.getString("route_endpoint",DEFAULT_ROUTE),"HTTPS OSRM-Basis-URL");
        add(list,text("Online-Kartenstil (optional)",13,TXT,true));add(list,ms);add(list,text("Öffentlicher Verkehrsfeed (optional)",13,TXT,true));add(list,ts);add(list,text("OSRM-Routingdienst (Privat-/Testnutzung, keine Live-Staus)",12,TXT,true));add(list,rs);
        add(list,button(online?"Online-Karte ausschalten":"Online-Karte einschalten",this::switchOnline));add(list,button("GPS-Einstellungen",()->openIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));add(list,button("Bildschirmausrichtung",this::orientationDialog));add(list,button(demo?"Live starten":"Demo anzeigen",this::switchMode));add(list,text("Online-Kartenanbieter erhalten Anfragen für den sichtbaren Bereich. Zielführung sendet Start und Ziel erst nach Bestätigung. Keine Zugangsdaten in URLs.",12,MUTED,false));
        ScrollView settingsScroll=new ScrollView(this);settingsScroll.addView(list);AlertDialog d=new AlertDialog.Builder(this).setTitle("Datenquellen").setView(settingsScroll).setNegativeButton("Abbrechen",null).setPositiveButton("Speichern",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{try{
            String mapUrl=DataSource.httpsRoot(ms.getText().toString());String routeUrl=DataSource.httpsRoot(rs.getText().toString());String t=ts.getText().toString().trim();if(!t.isEmpty())t=DataSource.httpsRoot(t);
            prefs.edit().putString("map_style",mapUrl).putString("route_endpoint",routeUrl).putString("traffic_endpoint",t).putBoolean("traffic_enabled",false).apply();
            clearRoute();trafficEpoch++;trafficBusy=false;map.setTraffic(MapController.EMPTY);loadMap();trafficView.setText("Feed nicht aktiviert");d.dismiss();
        }catch(Exception e){toast(e.getMessage());}}));d.show();
    }
    private EditText input(String value,String hint){EditText e=new EditText(this);e.setText(value);e.setHint(hint);e.setSingleLine(true);return e;}
    private boolean goodFix(){return hub.hasLocation()&&fix!=null&&SignalMath.fresh(SystemClock.elapsedRealtime(),lastFixTime)&&fix.hasAccuracy()&&fix.getAccuracy()<=50;}
    private void routeDialog(){
        if(demo){toast("Bitte zuerst Live-Modus starten");return;}
        if(!goodFix()){centerGps();toast("Für eine Route wird ein frischer Standort mit höchstens ±50 m benötigt.");return;}
        if(routing){toast("Route wird berechnet");return;}
        EditText address=input("","Strasse, Hausnummer, Ort oder lat, lon");
        String endpoint=prefs.getString("route_endpoint",DEFAULT_ROUTE);
        new AlertDialog.Builder(this).setTitle("Fahrziel eingeben").setMessage("Autonavigation: Adresssuche über Android; Start/Ziel für Berechnung und Neuberechnung an "+endpoint+". Öffentlicher Testdienst ohne Verfügbarkeitsgarantie, keine Live-Verkehrszeiten.").setView(address)
            .setNegativeButton("Abbrechen",null).setPositiveButton("Route starten",(d,w)->{
                String target=address.getText().toString().trim();if(target.isEmpty()){toast("Bitte eine Adresse eingeben");return;}
                clearRoute();routeEndpoint=endpoint;targetLabel=target;requestNavigation(null);
            }).show();
    }
    private void requestNavigation(RouteMath.Point knownTarget){
        if(!goodFix()||routing||!resumed){toast("GPS-Fix nicht aktuell");return;}
        RouteMath.Point origin=new RouteMath.Point(fix.getLatitude(),fix.getLongitude());int token=++routeGeneration;String label=targetLabel,endpoint=routeEndpoint;
        routeRequestAt=SystemClock.elapsedRealtime();routing=true;routeStop.setVisibility(View.VISIBLE);navBanner.setText("Route wird berechnet …");routeInfo.setText(label);
        router.execute(()->{try{
            RouteMath.Point dest=knownTarget==null?RouteProvider.geocode(this,label):knownTarget;
            RouteProvider.Route result=RouteProvider.request(endpoint,origin,dest,label);
            ui.post(()->{if(token!=routeGeneration||isDestroyed())return;routing=false;activeRoute=result;routeTarget=dest;routeProgress=-1;offRouteCount=0;lastSpoken=-1;lastBand=-1;map.setRoute(result.points);map.setFollow(true);centerBtn.setText("◎ GPS folgt");if(!online){online=true;onlineBtn.setText("Online");loadMap();}navBanner.setText("Route bereit · "+RouteMath.distanceLabel(result.meters));if(goodFix()&&resumed)updateNavigation(fix);});
        }catch(Exception e){ui.post(()->{if(token!=routeGeneration||isDestroyed())return;routing=false;navBanner.setText("Route nicht verfügbar · Ziel / Internet prüfen");routeInfo.setText(label);if(activeRoute==null)routeStop.setVisibility(View.GONE);});}});
    }
    private void clearRoute(){
        ++routeGeneration;routing=false;activeRoute=null;routeTarget=null;routeProgress=-1;lastSpoken=-1;lastBand=-1;offRouteCount=0;map.setRoute(null);if(tts!=null)tts.stop();
        if(navBanner!=null){navBanner.setText("Navigation · Ziel eingeben");routeInfo.setText("Keine Route");routeStop.setVisibility(View.GONE);}
    }
    private void updateNavigation(Location l){
        if(activeRoute==null||routing)return;
        if(!goodFix()){if(tts!=null)tts.stop();navBanner.setText("GPS ungenau · Zielführung pausiert");return;}
        RouteMath.Point point=new RouteMath.Point(l.getLatitude(),l.getLongitude());RouteMath.Projection q=RouteMath.project(activeRoute.points,point,routeProgress);
        if(!Double.isFinite(q.offset)||q.offset>Math.max(40,l.getAccuracy()*2)){
            if(tts!=null)tts.stop();navBanner.setText("Route verlassen · Neuberechnung");offRouteCount++;
            if(offRouteCount>=3&&SystemClock.elapsedRealtime()-routeRequestAt>30000&&routeTarget!=null)requestNavigation(routeTarget);return;
        }
        offRouteCount=0;routeProgress=routeProgress<0?q.along:Math.max(routeProgress,q.along);
        double remaining=Math.max(0,q.total-routeProgress);
        if(remaining<20&&l.getAccuracy()<=25&&RouteMath.distance(point,activeRoute.points.get(activeRoute.points.size()-1))<30){String destination=targetLabel;clearRoute();navBanner.setText("Ziel erreicht");routeInfo.setText(destination);return;}
        int i=0;while(i<activeRoute.steps.size()&&activeRoute.steps.get(i).along<routeProgress-8)i++;
        long min=Math.round(activeRoute.seconds*(q.total>0?remaining/q.total:0)/60);
        routeInfo.setText(RouteMath.distanceLabel(remaining)+" · ca. "+min+" Min. · "+targetLabel);
        if(i>=activeRoute.steps.size()){navBanner.setText("↑  Route folgen");return;}
        RouteProvider.Step step=activeRoute.steps.get(i);double left=Math.max(0,step.along-routeProgress);
        navBanner.setText(step.arrow+"  "+(left<=25?"Jetzt":RouteMath.distanceLabel(left))+" · "+step.text);
        int band=left<=30?0:left<=150?1:left<=500?2:3;
        if(voice&&ttsReady&&tts!=null&&band<3&&(i!=lastSpoken||band<lastBand)){tts.speak((band==0?"Jetzt ":"In "+Math.round(left)+" Metern ")+step.text,TextToSpeech.QUEUE_FLUSH,null,"ow-turn");lastSpoken=i;lastBand=band;}
    }
    private void demoUpdate(){
        if(!demo)return;gpsBanner.setText("DEMO · kein echter GPS-Fix");demoTick++;if(demoTick==1){map.setPosition(new LatLng(47,8),0);}if(demoTick%30==1)demoTraffic();headingView.setText("Kompass: 0° (Demo)");fixView.setText("Demo · ±2,8 m");coordsView.setText("47.00000°, 8.00000° (Demo)");speedView.setText("Geschwindigkeit: 0 km/h (Demo)");altitudeView.setText("Höhe (WGS84): 450 m (Demo)");
        ArrayList<SensorHub.Sat> list=new ArrayList<>();int[] sys={1,6,1,3,5,6,4,1,7,5,2,3};for(int i=0;i<12;i++)list.add(new SensorHub.Sat(i+1,sys[i],(i*31+demoTick*.4f)%360,25+i%6*9,30+i%4*4,i<9));onSatellites(list);
        networkView.setText(demoNetwork);cellView.setText("Demo · LTE −87 dBm");if(nearby.isEmpty()){nearby=Arrays.asList(new SensorHub.Net("Demo WLAN","Geschützt",-52,5180,false),new SensorHub.Net("Demo Gastnetz","Offen",-72,2412,true));wifiState.setText("Demo · fiktive WLAN-Messung");refreshChips();}
    }
    @Override public void onFix(Location l){
        if(demo||!resumed)return;
        long now=SystemClock.elapsedRealtime(),received=l.getElapsedRealtimeNanos()/1000000L;
        if(!SignalMath.fresh(now,received))return;
        if(fix!=null&&SignalMath.fresh(now,lastFixTime)){
            float old=fix.hasAccuracy()?fix.getAccuracy():Float.POSITIVE_INFINITY,newAccuracy=l.hasAccuracy()?l.getAccuracy():Float.POSITIVE_INFINITY;
            if(received<lastFixTime||received-lastFixTime<5000&&newAccuracy>Math.max(30,old*2))return;
        }
        lastFixTime=received;fix=new Location(l);
        LatLng here=new LatLng(l.getLatitude(),l.getLongitude());
        float bearing=activeRoute!=null&&l.hasSpeed()&&l.getSpeed()>1.5&&l.hasBearing()?l.getBearing():0;
        map.setPosition(here,bearing);map.setAccuracy(here,l.hasAccuracy()?l.getAccuracy():0);
        String provider=!hub.hasLocation()?"Ungefähr":LocationManager.GPS_PROVIDER.equals(l.getProvider())?"GPS":"Standort";
        gpsBanner.setText(provider+" · "+(l.hasAccuracy()?String.format(Locale.GERMAN,"±%.0f m",l.getAccuracy()):"Genauigkeit unbekannt")+"  |  "+(l.hasSpeed()?Math.round(l.getSpeed()*3.6)+" km/h":"— km/h"));
        if((mapMode==2||mapMode==3)&&(l.getLatitude()<45.7||l.getLatitude()>47.9||l.getLongitude()<5.8||l.getLongitude()>10.7))mapNotice.setText("CH-Karte ausserhalb der Abdeckung · 2D wählen");
        updateNavigation(l);
        fixView.setText(l.hasAccuracy()?String.format(Locale.GERMAN,"%s · ±%.1f m",provider,l.getAccuracy()):provider);
        coordsView.setText(String.format(Locale.US,"%.5f°, %.5f°",l.getLatitude(),l.getLongitude()));
        speedView.setText(l.hasSpeed()?String.format(Locale.GERMAN,"Geschwindigkeit: %.1f km/h",l.getSpeed()*3.6):"Geschwindigkeit: —");
        altitudeView.setText(l.hasAltitude()?String.format(Locale.GERMAN,"Höhe (WGS84): %.1f m",l.getAltitude()):"Höhe (WGS84): —");
    }
    @Override public void onSatellites(List<SensorHub.Sat> list){
        sky.update(list);int used=0;float max=Float.NaN;
        for(SensorHub.Sat s:list){if(s.used)used++;if(Float.isFinite(s.cn0)&&s.cn0>=0)max=Float.isNaN(max)?s.cn0:Math.max(max,s.cn0);}
        satView.setText(list.isEmpty()?"Keine Satellitenmessung":(demo?"Demo · ":"")+used+" / "+list.size()+" im Fix / sichtbar");
        satSignal.setText(Float.isNaN(max)?"C/N₀ max.: —":String.format(Locale.GERMAN,"C/N₀ max.: %.1f dB-Hz",max));
        satRows.removeAllViews();
        if(list.isEmpty()){add(satRows,text("Satellitensignale noch nicht verfügbar",13,MUTED,false));return;}
        ArrayList<SensorHub.Sat> sorted=new ArrayList<>(list);sorted.sort((a,b)->Float.compare(b.cn0,a.cn0));
        add(satRows,text("SATELLIT · C/N₀ (dB-Hz) · FIX",11,GREEN,true));
        for(SensorHub.Sat s:sorted){
            LinearLayout r=row();TextView id=text(SkyView.code(s.system)+s.id,13,SkyView.color(s.system),true);r.addView(id,new LinearLayout.LayoutParams(dp(52),-2));
            ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(60);bar.setProgress(SignalMath.cn0Bar(s.cn0));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(SkyView.color(s.system)));r.addView(bar,new LinearLayout.LayoutParams(0,dp(12),1));
            TextView val=text(SignalMath.cn0Label(s.cn0)+(s.used?" · Fix":""),12,TXT,false);val.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);r.addView(val,new LinearLayout.LayoutParams(dp(95),-2));add(satRows,r);
        }
    }
    @Override public void onHeading(float h){if(!demo&&resumed){headingView.setText(String.format(Locale.GERMAN,"Kompass (magnetisch): %.0f°",h));}}
    @Override public void onWifi(List<SensorHub.Net> list,String status){if(demo||!resumed)return;nearby=list;wifiState.setText(status);refreshChips();}
    @Override public void onBle(String status){if(!demo&&resumed)bleView.setText(status);}
    private void refreshChips(){
        wifiChips.removeAllViews();
        if(nearby.isEmpty()){wifiChips.addView(text("Keine WLAN-Signale",12,MUTED,false));return;}
        for(SensorHub.Net n:nearby){
            String name=SignalMath.clean(n.ssid);
            Button b=button(name+"  "+n.dbm+" dBm",()->chooseWifi(n));
            b.setTextColor(n.open?GREEN:BLUE);wifiChips.addView(b);
        }
    }
    private boolean stationary(){return demo||fix!=null&&SystemClock.elapsedRealtime()-lastFixTime<10000&&fix.hasSpeed()&&fix.getSpeed()<1.5f;}
    private void chooseWifi(SensorHub.Net n){AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(SignalMath.clean(n.ssid)).setMessage("Signal: "+n.dbm+" dBm\nFrequenz: "+n.mhz+" MHz\nSicherheit: "+n.security+"\n"+(demo?"Fiktives Demo-Netz. Es werden keine Geräteverbindungen aufgebaut.":"Nur nutzen, wenn du berechtigt bist. Offene Netze können unsicher sein. Android verwaltet MAC-Adresse, Anmeldung und Wechsel auf Mobilfunk. VPN wird nicht automatisch gestartet."));dialog.setNegativeButton("Schliessen",null);dialog.setNeutralButton("Geräte anzeigen",(d,w)->requestLan(n.ssid));if(demo)dialog.setPositiveButton("Demo verbinden",(d,w)->{demoNetwork="Demo · WLAN verbunden";networkView.setText(demoNetwork);});else dialog.setPositiveButton(n.open?"Ja, Android bestätigen":"WLAN-Einstellungen",(d,w)->connect(n));dialog.show();}
    private void connect(SensorHub.Net n){if(!stationary()){toast("Bitte erst im Stand verbinden");return;}try{if(!n.open||Build.VERSION.SDK_INT<30){openIntent(Settings.ACTION_WIFI_SETTINGS);return;}ArrayList<WifiNetworkSuggestion> list=new ArrayList<>();list.add(new WifiNetworkSuggestion.Builder().setSsid(n.ssid).build());Intent i=new Intent(Settings.ACTION_WIFI_ADD_NETWORKS);i.putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST,list);startActivity(i);toast("Android entscheidet über Verbindung und Netzwechsel");}catch(RuntimeException ex){openIntent(Settings.ACTION_WIFI_SETTINGS);}}
    private void closeLan(){lan.stop();if(lanDialog!=null){AlertDialog d=lanDialog;lanDialog=null;d.dismiss();}}
    private void requestLan(String tapped){
        if(demo){showDemoLan();return;}
        if(!hub.hasLocation()){
            toast("Präzise Standortfreigabe für die WLAN-Zuordnung erforderlich. Danach erneut auswählen.");
            requestLocation(LOC);return;
        }
        LanDiscovery.Snapshot now=LanDiscovery.current(this);
        if(now==null){toast("Kein eindeutig verbundenes WLAN verfügbar oder VPN aktiv. WLAN-Verbindung prüfen.");return;}
        if(tapped!=null&&!now.ssid.equals(tapped)){
            new AlertDialog.Builder(this).setTitle("Nur verbundenes WLAN").setMessage("Du bist nicht mit dem ausgewählten WLAN verbunden. Die Signalwerte bleiben sichtbar, eine Geräteerkennung ist hier nicht möglich.").setPositiveButton("OK",null).show();return;
        }
        final String selected=now.ssid;
        new AlertDialog.Builder(this).setTitle("Geräteerkennung · "+SignalMath.clean(selected))
            .setMessage("Lokale DNS-SD- und SSDP-Anfragen können sichtbare Geräte und freiwillig veröffentlichte Dienste anzeigen. Nicht alle Geräte antworten; Gast-WLANs können Anfragen blockieren. Nur starten, wenn du zur Geräteerkennung in diesem WLAN berechtigt bist. Keine Portsuche, keine Passwörter, keine Datenübermittlung an externe Server.")
            .setNegativeButton("Abbrechen",null).setPositiveButton("Berechtigt · suchen",(d,w)->{
                pendingLanSsid=selected;pendingLanNetwork=now.network;
                if(Build.VERSION.SDK_INT>=33&&!hub.has(Manifest.permission.NEARBY_WIFI_DEVICES)){
                    lanPermissionReady=false;requestPermissions(new String[]{Manifest.permission.NEARBY_WIFI_DEVICES},LAN);
                }else{lanPermissionReady=true;openPendingLan();}
            }).show();
    }
    private void openPendingLan(){
        if(!resumed||demo||!lanPermissionReady||pendingLanSsid==null)return;
        String selected=pendingLanSsid;android.net.Network selectedNetwork=pendingLanNetwork;pendingLanSsid=null;pendingLanNetwork=null;lanPermissionReady=false;
        LanDiscovery.Snapshot now=LanDiscovery.current(this);
        if(now==null||!now.ssid.equals(selected)||!now.network.equals(selectedNetwork)){toast("WLAN hat sich geändert. Geräteerkennung erneut bestätigen.");return;}
        closeLan();
        LinearLayout content=vertical();content.setPadding(dp(16),dp(8),dp(16),dp(10));
        TextView status=text("Geräteerkennung startet …",13,GREEN,true);add(content,status);
        TextView disclaimer=text("Gefundene IP-Adressen und Dienste, keine vollständige Liste verbundener Geräte. Gateway und eigene IP stammen aus der Android-Netzkonfiguration.",12,MUTED,false);add(content,disclaimer);
        ScrollView sv=new ScrollView(this);LinearLayout results=vertical();sv.addView(results,new ScrollView.LayoutParams(-1,-2));content.addView(sv,new LinearLayout.LayoutParams(-1,dp(270)));
        AlertDialog d=new AlertDialog.Builder(this).setTitle("NETZWERK · "+SignalMath.clean(selected)).setView(content).setPositiveButton("Schliessen",null).create();
        lanDialog=d;
        d.setOnDismissListener(v->{if(lanDialog==d){lan.stop();lanDialog=null;}});
        d.show();
        lan.start(now,(message,entries)->{
            if(lanDialog!=d||!d.isShowing()||!resumed)return;
            status.setText(message);results.removeAllViews();
            if(entries.isEmpty()){add(results,text("Keine lokal sichtbaren Einträge",13,MUTED,false));return;}
            for(LanInventory.Entry entry:entries){
                LinearLayout item=vertical();item.setPadding(dp(7),dp(5),dp(7),dp(8));item.setBackground(bg(CARD,EDGE,8));
                add(item,text(String.join(" · ",entry.labels),14,GREEN,true));add(item,text(entry.ip,13,TXT,true));
                if(!entry.services.isEmpty())add(item,text(String.join(" • ",entry.services),12,MUTED,false));
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(3),0,dp(3));results.addView(item,p);
            }
        });
    }
    private void showDemoLan(){
        new AlertDialog.Builder(this).setTitle("DEMO · Netzwerkgeräte").setMessage("Fiktive Beispieldaten – keine tatsächliche Messung.\n\nGateway · 192.168.1.1\nEigenes Smartphone · 192.168.1.15\nDruckdienst · 192.168.1.22\nMultimediagerät · 192.168.1.30").setPositiveButton("Schliessen",null).show();
    }
    private void scanWifi(){
        if(demo){wifiState.setText("Demo · Beispiel-WLANs (keine Funkmessung)");refreshChips();return;}
        if(!hub.hasLocation()){requestLocation(LOC);return;}lastWifi=SystemClock.elapsedRealtime();hub.scanWifi();
    }
    private void scanBle(){
        if(demo){bleView.setText("Demo · 8 Werbesignale · −64 dBm max.");return;}
        if(!hub.blePermitted()){
            if(Build.VERSION.SDK_INT>=31)requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},BLE);
            else requestLocation(BLE_LOC);
            return;
        }
        if(resumed)hub.scanBle();else blePending=true;
    }
    private void enableCell(){if(demo){cellView.setText("Demo · LTE −87 dBm");return;}if(!hub.has(Manifest.permission.READ_PHONE_STATE))requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE},CELL);else cellView.setText(hub.cellularStatus());}
    private void demoTraffic(){try{long now=System.currentTimeMillis();String json="{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[8.001,47.002]},\"properties\":{\"kind\":\"roadwork\",\"title\":\"DEMO · Baustelle Nebenstrecke\",\"updated_at_ms\":"+now+",\"expires_at_ms\":"+(now+120000)+"}}]}";TrafficFeed.Result r=TrafficFeed.parse(json);map.setTraffic(r.geojson);trafficView.setText(r.summary);}catch(Exception ignored){}}
    private void fetchTraffic(boolean manual){if(demo){demoTraffic();return;}if(trafficBusy)return;String endpoint=prefs.getString("traffic_endpoint","");if(endpoint.isEmpty()){if(manual){toast("HTTPS-GeoJSON-Verkehrsfeed in Einstellungen eintragen");settingsDialog();}return;}if(!prefs.getBoolean("traffic_enabled",false)){if(manual)new AlertDialog.Builder(this).setTitle("Verkehrsfeed aktivieren?").setMessage("Der konfigurierte HTTPS-Feed wird im Vordergrund alle 60 Sekunden abgerufen. Keine eigenen Koordinaten im Request.").setNegativeButton("Nein",null).setPositiveButton("Ja",(d,w)->{prefs.edit().putBoolean("traffic_enabled",true).apply();fetchTraffic(true);}).show();return;}if(!resumed)return;lastTraffic=SystemClock.elapsedRealtime();trafficBusy=true;int session=trafficEpoch;worker.execute(()->{try{TrafficFeed.Result r=TrafficFeed.fetch(endpoint);ui.post(()->{if(session!=trafficEpoch||isDestroyed())return;trafficBusy=false;if(demo||!resumed)return;map.setTraffic(r.geojson);trafficView.setText(r.count+" gültige Meldungen · "+new java.text.SimpleDateFormat("HH:mm:ss",Locale.GERMAN).format(new Date())+"\n"+r.summary);});}catch(Exception e){ui.post(()->{if(session!=trafficEpoch||isDestroyed())return;trafficBusy=false;map.setTraffic(MapController.EMPTY);trafficView.setText("Feed nicht verfügbar · keine aktuellen Meldungen");});}});}
    private final Runnable tick=new Runnable(){@Override public void run(){
        if(!resumed)return;
        if(demo)demoUpdate();
        else{
            networkView.setText(hub.networkStatus());cellView.setText(hub.cellularStatus());long now=SystemClock.elapsedRealtime();
            if(!SignalMath.fresh(now,lastFixTime))resetFix();
            if(!hub.hasLocation()){fixView.setText("Präzise Standortfreigabe nötig");if(fix==null)gpsBanner.setText("GPS · Standortfreigabe antippen");}else if(!hub.locationEnabled())gpsBanner.setText("GPS aus · hier aktivieren");
            if(hub.hasLocation()&&now-lastWifi>31000){lastWifi=now;hub.scanWifi();}if(now-lastTraffic>60000)fetchTraffic(false);
        }
        ui.postDelayed(this,1000);
    }};
    private void openIntent(String action){try{startActivity(new Intent(action));}catch(RuntimeException e){toast("Android-Einstellungen nicht verfügbar");}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] results){
        super.onRequestPermissionsResult(req,permissions,results);if(demo)return;
        if(req==LOC||req==BLE_LOC){hub.stop();if(resumed)hub.start();if(hub.hasLocation()){if(resumed)scanWifi();}else toast("Präziser Standort ist für GNSS und WLAN-Scan erforderlich");}
        if(req==BLE||req==BLE_LOC){if(hub.blePermitted())scanBle();else bleView.setText("BLE-Freigabe fehlt");}
        if(req==CELL)cellView.setText(hub.cellularStatus());
        if(req==LAN){if(Build.VERSION.SDK_INT>=33&&hub.has(Manifest.permission.NEARBY_WIFI_DEVICES)){lanPermissionReady=true;openPendingLan();}else{pendingLanSsid=null;pendingLanNetwork=null;lanPermissionReady=false;toast("Gerätefreigabe fehlt · Geräteerkennung nicht gestartet");}}
    }
    @Override protected void onStart(){super.onStart();mapView.onStart();}
    @Override protected void onResume(){super.onResume();mapView.onResume();resumed=true;if(!demo){hub.start();if(blePending){blePending=false;hub.scanBle();}}ui.removeCallbacks(tick);ui.post(tick);openPendingLan();}
    @Override protected void onPause(){resumed=false;closeLan();ui.removeCallbacks(tick);hub.stop();if(tts!=null)tts.stop();mapView.onPause();trafficEpoch++;trafficBusy=false;lastTraffic=0;if(!demo){map.setTraffic(MapController.EMPTY);trafficView.setText("Verkehrsinfo pausiert");headingView.setText("Kompass: —");resetFix();onSatellites(Collections.emptyList());nearby=Collections.emptyList();wifiState.setText("WLAN: Messung pausiert");refreshChips();bleView.setText("BLE: Test starten");}super.onPause();}
    @Override protected void onStop(){mapView.onStop();super.onStop();}
    @Override public void onLowMemory(){super.onLowMemory();mapView.onLowMemory();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);mapView.onSaveInstanceState(b);}
    @Override protected void onDestroy(){trafficEpoch++;routeGeneration++;router.shutdownNow();if(tts!=null){tts.stop();tts.shutdown();}ui.removeCallbacksAndMessages(null);closeLan();hub.stop();worker.shutdownNow();mapView.onDestroy();super.onDestroy();}
}
