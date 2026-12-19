package ch.signalintel.mobile;
public final class HistoryFormatTest {
    private static void check(boolean b){if(!b)throw new AssertionError("History format failed");}
    public static void main(String[] args){
        check(HistoryFormat.retainFrom(499,4,500)==3);
        check(HistoryFormat.retainFrom(10,800,500)==10);
        check(HistoryFormat.retainFrom(10,1,500)==0);
        check(HistoryFormat.cell("WiFi, Test").equals("\"WiFi, Test\""));
        check(HistoryFormat.cell("a\"b").equals("\"a\"\"b\""));
        check(HistoryFormat.cell(" =1+1").equals("\"' =1+1\""));
        check(HistoryFormat.cell("@evil").equals("\"'@evil\""));
        check(HistoryFormat.cell("正常").equals("\"正常\""));
        System.out.println("HistoryFormatTest OK");
    }
}
