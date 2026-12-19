package ch.signalintel.mobile;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Explicitly enabled HTTPS data sources, never a routing service. */
final class DataSource {
    static String httpsRoot(String input) throws IOException {
        try{URI u=URI.create(input.trim());if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||u.getQuery()!=null)throw new IOException("Eine HTTPS-Basis-URL ohne Zugangsdaten, Query oder Fragment ist erforderlich.");return u.toString().replaceAll("/+$","");}catch(IllegalArgumentException e){throw new IOException("Ungültige URL");}
    }
    static String read(URL url)throws IOException {
        if(!"https".equalsIgnoreCase(url.getProtocol()))throw new IOException("HTTPS erforderlich");
        HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","Signal Intel/0.3 (user-configured service)");c.setRequestProperty("Accept","application/json");
        try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>8*1024*1024)throw new IOException("Datenlimit überschritten");}return out.toString(StandardCharsets.UTF_8.name());}}finally{c.disconnect();}
    }
}
