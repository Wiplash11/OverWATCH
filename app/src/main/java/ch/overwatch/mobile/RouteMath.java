package ch.overwatch.mobile;

import java.util.List;

/** Route projection for a preview navigation aid; the real road signs take precedence. */
public final class RouteMath {
    private RouteMath() {}
    public static final class Point {
        public final double lat, lon;
        public Point(double lat, double lon) {
            if (!Double.isFinite(lat) || !Double.isFinite(lon) || Math.abs(lat)>90 || Math.abs(lon)>180) throw new IllegalArgumentException("Invalid coordinate");
            this.lat=lat; this.lon=lon;
        }
    }
    public static double distance(Point a, Point b) {
        double p=Math.toRadians(b.lat-a.lat), q=Math.toRadians(b.lon-a.lon);
        double v=Math.sin(p/2)*Math.sin(p/2)+Math.cos(Math.toRadians(a.lat))*Math.cos(Math.toRadians(b.lat))*Math.sin(q/2)*Math.sin(q/2);
        return 6371000*2*Math.atan2(Math.sqrt(Math.max(0,Math.min(1,v))),Math.sqrt(Math.max(0,1-v)));
    }
    public static final class Projection {
        public final double along, offset, total;
        Projection(double along, double offset, double total){this.along=along;this.offset=offset;this.total=total;}
    }
    /** Nearest line segment; initial fix or small local route window. Does not promise map matching. */
    public static Projection project(List<Point> shape, Point p, double previous) {
        if (shape==null || shape.size()<2) throw new IllegalArgumentException("Route is empty");
        double best=Double.POSITIVE_INFINITY, along=0, total=0;
        double cos=Math.max(.0001,Math.cos(Math.toRadians(p.lat))), scale=111195.0;
        for(int i=1;i<shape.size();i++) {
            Point a=shape.get(i-1), b=shape.get(i);
            double ax=(a.lon-p.lon)*scale*cos, ay=(a.lat-p.lat)*scale;
            double bx=(b.lon-p.lon)*scale*cos, by=(b.lat-p.lat)*scale;
            double dx=bx-ax,dy=by-ay, den=dx*dx+dy*dy;
            double t=den==0?0:Math.max(0,Math.min(1,-(ax*dx+ay*dy)/den));
            double len=distance(a,b), offset=Math.hypot(ax+t*dx,ay+t*dy), candidate=total+t*len;
            // Avoid jumping to a distant crossing of the same route.
            boolean allowed=previous<0 || (candidate>=previous-120 && candidate<=previous+300);
            if(allowed && offset<best){best=offset;along=candidate;}
            total+=len;
        }
        return new Projection(along,best,total);
    }
    public static String distanceLabel(double meters) {
        if(!Double.isFinite(meters)||meters<0)return "—";
        if(meters>=1000)return String.format(java.util.Locale.GERMAN,"%.1f km",meters/1000);
        return Math.round(meters/10)*10+" m";
    }
}
