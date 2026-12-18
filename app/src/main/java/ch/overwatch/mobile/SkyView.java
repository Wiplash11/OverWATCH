package ch.overwatch.mobile;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;

/** True GNSS skyplot: azimuth/elevation are angular, never mapped as ground devices. */
final class SkyView extends View {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);List<SensorHub.Sat> satellites=Collections.emptyList();float heading=0;
    SkyView(Context c){super(c);setContentDescription("Satellitenradar: Azimut, Höhe und Empfang");}
    void update(List<SensorHub.Sat> s,float h){satellites=new ArrayList<>(s);heading=h;invalidate();}
    void updateHeading(float h){heading=h;invalidate();}
    static int color(int system){switch(system){case 1:return Color.rgb(56,237,175);case 3:return Color.rgb(255,119,94);case 5:return Color.rgb(249,195,106);case 6:return Color.rgb(98,188,255);case 4:return Color.rgb(193,154,255);case 7:return Color.rgb(251,128,188);default:return Color.rgb(180,214,221);}}
    static String code(int sys){switch(sys){case 1:return "G";case 2:return "S";case 3:return "R";case 4:return "J";case 5:return "C";case 6:return "E";case 7:return "I";default:return "?";}}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight(),scale=getResources().getDisplayMetrics().density;
        p.setColor(Color.argb(235,8,29,37));p.setStyle(Paint.Style.FILL);c.drawRoundRect(0,0,w,h,10*scale,10*scale,p);
        float cx=w/2,cy=h*.49f,r=Math.min(w*.37f,h*.33f);
        p.setColor(Color.rgb(79,126,137));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(scale*.8f);for(int j=1;j<=3;j++)c.drawCircle(cx,cy,r*j/3,p);c.drawLine(cx-r,cy,cx+r,cy,p);c.drawLine(cx,cy-r,cx,cy+r,p);
        p.setStyle(Paint.Style.FILL);p.setTextSize(10*scale);p.setColor(Color.rgb(120,213,221));p.setTextAlign(Paint.Align.CENTER);c.drawText("GNSS SKY PLOT",cx,13*scale,p);c.drawText("N",cx,cy-r-3*scale,p);c.drawText("S",cx,cy+r+12*scale,p);
        int used=0;for(SensorHub.Sat s:satellites){if(s.used)used++;if(s.el<0||s.el>90||!Float.isFinite(s.az))continue;double a=Math.toRadians(s.az);float dist=r*(90-s.el)/90;float x=cx+(float)Math.sin(a)*dist,y=cy-(float)Math.cos(a)*dist;p.setColor(color(s.system));c.drawCircle(x,y,(s.used?3.6f:2.4f)*scale,p);}
        p.setColor(Color.rgb(56,237,175));p.setTextSize(10*scale);c.drawText(used+" / "+satellites.size()+" · "+Math.round(heading)+"°",cx,h-7*scale,p);
    }
}
