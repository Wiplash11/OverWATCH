package ch.signalintel.mobile;
/** Geodesic 64-segment error boundary on a spherical earth. No fake accuracy. */
final class MapGeometry {
    private MapGeometry(){}
    static double[][] accuracyRing(double lat,double lon,double metres){
        if(!Double.isFinite(lat)||!Double.isFinite(lon)||!Double.isFinite(metres)||lat<-85||lat>85||lon<-180||lon>180||metres<=0||metres>10000)return new double[0][0];
        double a=Math.toRadians(lat),b=Math.toRadians(lon),dist=metres/6371008.8;
        double[][] ring=new double[65][2];
        for(int i=0;i<64;i++){
            double az=-2*Math.PI*i/64;
            double p=Math.asin(Math.sin(a)*Math.cos(dist)+Math.cos(a)*Math.sin(dist)*Math.cos(az));
            double q=b+Math.atan2(Math.sin(az)*Math.sin(dist)*Math.cos(a),Math.cos(dist)-Math.sin(a)*Math.sin(p));
            double longitude=Math.toDegrees(q),latitude=Math.toDegrees(p);
            if(longitude<-180||longitude>180||!Double.isFinite(latitude))return new double[0][0];
            ring[i][0]=longitude;ring[i][1]=latitude;
        }
        ring[64]=ring[0].clone();return ring;
    }
}
