package ch.signalintel.mobile;
public final class AccessRulesTest {
 public static void main(String[] args){
  check(AccessRules.wifi("[ESS]")==AccessRules.State.OPEN);
  check(AccessRules.wifi("[WPA2-PSK-CCMP][ESS]")==AccessRules.State.PROTECTED);
  check(AccessRules.wifi("[SAE][ESS]")==AccessRules.State.PROTECTED);
  check(AccessRules.wifi("[OWE_TRANSITION][ESS]")==AccessRules.State.UNKNOWN);
  check(AccessRules.wifi(null)==AccessRules.State.UNKNOWN);
  check(AccessRules.wifi("[ESS][MYSTERY]")==AccessRules.State.UNKNOWN);
  check(AccessRules.removeSession(1,true,false,true));
  check(!AccessRules.removeSession(1,true,false,false));
  check(AccessRules.removeSession(120000,false,false,true));
  check(!AccessRules.removeSession(119999,false,false,true));
  System.out.println("AccessRules: all tests passed");
 }
 private static void check(boolean x){if(!x)throw new AssertionError();}
}
