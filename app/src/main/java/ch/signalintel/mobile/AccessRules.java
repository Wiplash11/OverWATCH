package ch.signalintel.mobile;
import java.util.Locale;
/** Conservative interpretation of beacon security. An open radio link does not prove Internet access. */
final class AccessRules {
    enum State { OPEN, PROTECTED, UNKNOWN }
    static State wifi(String raw){
        String cap=raw==null?"":raw.trim().toUpperCase(Locale.ROOT);
        if(cap.equals("[ESS]"))return State.OPEN;
        if(cap.contains("OWE_TRANSITION")||cap.contains("OWE"))return State.UNKNOWN;
        if(cap.contains("WPA")||cap.contains("WEP")||cap.contains("SAE")||cap.contains("EAP")||cap.contains("DPP")||cap.contains("PSK")||cap.contains("WAPI"))return State.PROTECTED;
        return State.UNKNOWN;
    }
    static String quality(int dbm){return dbm>=-55?"Sehr gut":dbm>=-67?"Gut":dbm>=-78?"Mittel":"Schwach";}
    static boolean removeSession(long ageMs, boolean previouslyConnected, boolean nowConnected, boolean auto){return ageMs>=120000&&!previouslyConnected||auto&&previouslyConnected&&!nowConnected;}
}
