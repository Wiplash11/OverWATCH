package ch.signalintel.mobile;

public final class LanInventoryTest {
    private static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        byte[] a=java.net.InetAddress.getByName("192.168.1.4").getAddress();
        byte[] b=java.net.InetAddress.getByName("192.168.1.5").getAddress();
        byte[] c=java.net.InetAddress.getByName("192.168.2.5").getAddress();
        check(LanInventory.sameSubnet(a,b,24));check(!LanInventory.sameSubnet(a,c,24));
        check(!LanInventory.sameSubnet(a,b,32));check(!LanInventory.sameSubnet(a,b,0));
        check(LanInventory.sameSubnet(a,c,22));check(!LanInventory.sameSubnet(a,c,23));
        check(!LanInventory.usable(java.net.InetAddress.getByName("127.0.0.1")));
        check(!LanInventory.usable(java.net.InetAddress.getByName("224.0.0.251")));
        check(LanInventory.usable(java.net.InetAddress.getByName("192.168.1.10")));
        LanInventory list=new LanInventory();list.add("192.168.1.1","Router","Gateway");
        list.add("192.168.1.1","Router","Webdienst");
        check(list.entries().size()==1&&list.entries().get(0).services.size()==2);
        for(int i=0;i<100;i++)list.add("x"+i,"Test","Demo");
        check(list.entries().size()==64);list.clear();check(list.entries().isEmpty());
        System.out.println("LanInventory: all tests passed");
    }
}
