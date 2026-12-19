package ch.signalintel.mobile;

import java.net.InetAddress;
import java.util.*;

/** An ephemeral, bounded list of locally observed addresses, not a client registry. */
final class LanInventory {
    static final int MAX=64;
    static final class Entry {
        final String ip;
        final LinkedHashSet<String> labels=new LinkedHashSet<>();
        final LinkedHashSet<String> services=new LinkedHashSet<>();
        Entry(String ip){this.ip=ip;}
    }
    private final LinkedHashMap<String,Entry> entries=new LinkedHashMap<>();
    void add(String ip,String label,String service){
        if(ip==null||ip.isEmpty())return;
        Entry e=entries.get(ip);
        if(e==null){if(entries.size()>=MAX)return;e=new Entry(ip);entries.put(ip,e);}
        if(label!=null&&e.labels.size()<6)e.labels.add(SignalMath.clean(label));
        if(service!=null&&e.services.size()<12)e.services.add(SignalMath.clean(service));
    }
    List<Entry> entries(){return new ArrayList<>(entries.values());}
    void clear(){entries.clear();}
    static boolean sameSubnet(byte[] a,byte[] b,int prefix){
        if(a==null||b==null||a.length!=b.length||prefix<1||prefix>a.length*8)return false;
        int full=prefix/8,rest=prefix%8;
        for(int i=0;i<full;i++)if(a[i]!=b[i])return false;
        if(rest==0)return true;
        int mask=(0xff<<(8-rest))&0xff;
        return ((a[full]&0xff)&mask)==((b[full]&0xff)&mask);
    }
    static boolean usable(InetAddress addr){
        return addr!=null&&!addr.isAnyLocalAddress()&&!addr.isLoopbackAddress()&&!addr.isMulticastAddress();
    }
}
