package ch.signalintel.mobile;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
/** Display overlay only: no RF transmission and no range or direction inference. */
final class PulseView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private long start=-1;
    private boolean pitched=true;
    PulseView(Context c){super(c);setClickable(false);setFocusable(false);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void pulse(){start=SystemClock.elapsedRealtime();invalidate();}
    void reset(){start=-1;invalidate();}
    void pitch(boolean value){pitched=value;invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float x=getWidth()/2f,y=getHeight()/2f,m=Math.min(getWidth(),getHeight())*.48f,aspect=pitched?.52f:1f;
        if(m<=0)return;long elapsed=start<0?Long.MAX_VALUE:SystemClock.elapsedRealtime()-start;
        boolean active=elapsed>=0&&elapsed<4200;
        paint.setStyle(Paint.Style.STROKE);float dp=getResources().getDisplayMetrics().density;
        for(int i=0;i<4;i++){
            float f=active?((elapsed/1700f+i*.25f)%1f):(.25f+i*.23f);
            float r=m*f,alpha=(1-f)*.75f;paint.setColor(Color.argb((int)(alpha*190),113,255,220));paint.setStrokeWidth((active&&i==0?2.4f:1f)*dp);c.drawOval(x-r,y-r*aspect,x+r,y+r*aspect,paint);
            if(active){paint.setColor(Color.argb((int)(alpha*47),63,230,222));paint.setStrokeWidth(6*dp);c.drawOval(x-r,y-r*aspect,x+r,y+r*aspect,paint);}
        }
        paint.setStrokeWidth(1.5f*dp);paint.setColor(Color.rgb(156,255,231));c.drawCircle(x,y,14*dp,paint);
        paint.setStyle(Paint.Style.FILL);paint.setColor(Color.argb(185,100,251,219));c.drawCircle(x,y,5*dp,paint);
        if(active)postInvalidateOnAnimation();
    }
}
