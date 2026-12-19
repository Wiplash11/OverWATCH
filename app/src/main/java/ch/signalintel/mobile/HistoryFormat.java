package ch.signalintel.mobile;
final class HistoryFormat {
    private HistoryFormat(){}
    static int retainFrom(int oldSize,int added,int limit){return Math.min(oldSize,Math.max(0,oldSize+added-limit));}
    static String cell(String value){
        if(value==null)value="";
        // Prevent spreadsheet formula interpretation on export, including whitespace-prefixed names.
        int first=0;while(first<value.length()&&(Character.isWhitespace(value.charAt(first))||Character.isSpaceChar(value.charAt(first))))first++;
        String trimmed=value.substring(first);
        if(!trimmed.isEmpty()&&"=+-@".indexOf(trimmed.charAt(0))>=0)value="'"+value;
        if(!value.isEmpty()&&Character.isISOControl(value.charAt(0)))value="'"+value;
        return "\""+value.replace("\"","\"\"")+"\"";
    }
}
