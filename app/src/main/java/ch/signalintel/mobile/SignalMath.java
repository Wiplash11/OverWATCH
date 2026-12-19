package ch.signalintel.mobile;

import java.util.Locale;

/** Pure presentation helpers; no Android or network dependency. */
final class SignalMath {
    private SignalMath(){}
    static boolean fresh(long now,long timestamp){return timestamp>=0&&timestamp<=now&&now-timestamp<=15000;}
    static int cn0Bar(float cn0){return Float.isFinite(cn0)?Math.max(0,Math.min(60,Math.round(cn0))):0;}
    static String cn0Label(float cn0){return Float.isFinite(cn0)&&cn0>=0?String.format(Locale.GERMAN,"%.1f",cn0):"—";}
    static String clean(String value){
        if(value==null)return "Unbekannt";
        String safe=value.replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
        return safe.isEmpty()?"Unbekannt":safe.length()>200?safe.substring(0,200):safe;
    }
}
