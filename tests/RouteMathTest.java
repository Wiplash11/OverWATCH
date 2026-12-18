import ch.overwatch.mobile.RouteMath;
import java.util.List;
public class RouteMathTest {
 public static void main(String[] args){
  RouteMath.Point a=new RouteMath.Point(47,8), b=new RouteMath.Point(47.001,8), c=new RouteMath.Point(47.002,8);
  double d=RouteMath.distance(a,b); if(d<110||d>112)throw new AssertionError(d);
  RouteMath.Projection p=RouteMath.project(List.of(a,b,c),new RouteMath.Point(47.0005,8.0001),-1);
  if(Math.abs(p.along-55.6)>2 || p.offset<5 || p.offset>10)throw new AssertionError("Projection failed");
  if(RouteMath.project(List.of(a,b,c),new RouteMath.Point(47.0015,8),55).offset>1)throw new AssertionError("Progress failed");
  if(!"500 m".equals(RouteMath.distanceLabel(501)))throw new AssertionError("Distance label");
  boolean invalid=false;try{new RouteMath.Point(100,0);}catch(IllegalArgumentException x){invalid=true;}if(!invalid)throw new AssertionError("Coordinates");
  System.out.println("RouteMath tests passed");
 }
}
