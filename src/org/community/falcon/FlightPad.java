package org.community.falcon;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import org.json.*;

final class FlightPad extends View {
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SharedPreferences prefs;
    private float cx,cy,r,lastX,lastY;
    float sensitivity=1;
    private int move=-1,look=-1;
    volatile float strafe,forward,yaw,pitch=-.28f;

    FlightPad(Context c,SharedPreferences p){
        super(c);
        prefs=p;
    }
    private void geometry(){
        r=getHeight()*prefs.getInt("size",3300)/20000f;
        cx=r+(getWidth()-2*r)*prefs.getInt("jx",850)/10000f;
        cy=r+(getHeight()-2*r)*prefs.getInt("jy",8100)/10000f;
        invalidate();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){geometry();}
    void reset(){
        prefs.edit().remove("jx").remove("jy").remove("size").apply();
        geometry();
    }
    void load(String json) throws JSONException {
        JSONArray layers=new JSONObject(json).getJSONArray("layers");
        for(int i=0;i<layers.length();i++){
            JSONObject layer=layers.getJSONObject(i);
            JSONArray sticks=layer.optJSONArray("joystickButtons");
            if(layer.optBoolean("hide")||sticks==null||sticks.length()==0)continue;
            JSONObject stick=sticks.getJSONObject(0),pos=stick.getJSONObject("position");
            int x=pos.getInt("x"), y=pos.getInt("y"),size=stick.getInt("sizePercentage");
            if(x<0||y<0||x>10000||y>10000||size<1||size>10000)break;
            prefs.edit().putInt("jx",x).putInt("jy",y)
                .putInt("size",Math.min(5500,Math.max(1600,size))).apply();
            geometry();
            return;
        }
        throw new JSONException("No visible joystick");
    }
    void release(){
        move=look=-1;
        strafe=forward=0;
        invalidate();
    }
    @Override protected void onDraw(Canvas c){
        brush.setColor(0x55111d32);
        c.drawCircle(cx,cy,r,brush);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(3);
        brush.setColor(0x99ffffff);
        c.drawCircle(cx,cy,r,brush);
        brush.setStyle(Paint.Style.FILL);
        brush.setColor(0xcffff2c9);
        c.drawCircle(cx+strafe*r*.65f,cy-forward*r*.65f,r*.33f,brush);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked(),j=e.getActionIndex(),id=e.getPointerId(j);
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){release();return true;}
        if(action==MotionEvent.ACTION_POINTER_UP){
            if(id==move){move=-1;strafe=forward=0;invalidate();}
            if(id==look)look=-1;
            return true;
        }
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
            float x=e.getX(j),y=e.getY(j);
            if(move==-1&&Math.hypot(x-cx,y-cy)<=r*1.15) move=id;
            else if(look==-1){look=id;lastX=x;lastY=y;}
        }
        for(int i=0;i<e.getPointerCount();i++){
            float x=e.getX(i),y=e.getY(i);
            if(e.getPointerId(i)==move){
                float length=(float)Math.hypot(x-cx,y-cy);
                float scale=length<r*.1f?0:1/Math.max(length,r*.65f);
                strafe=(x-cx)*scale;forward=(cy-y)*scale;invalidate();
            }
            if(e.getPointerId(i)==look){
                yaw+=(x-lastX)*2.1f*sensitivity/getHeight();
                pitch=Math.max(-1.42f,Math.min(.8f,pitch+(lastY-y)*2.1f*sensitivity/getHeight()));
                lastX=x;lastY=y;
            }
        }
        return true;
    }
}
