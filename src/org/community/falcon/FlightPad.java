package org.community.falcon;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import org.json.JSONException;
import java.util.Arrays;

final class FlightPad extends View {
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SharedPreferences prefs;
    private final int[] owners=new int[Bindings.KEY.length];
    private final float[] cx=new float[owners.length],cy=cx.clone(),radius=cx.clone();
    private float lastX,lastY,offsetX,offsetY;
    float sensitivity=1;
    private int look=-1,drag=-1;
    volatile float strafe,forward,yaw,pitch=-.28f;
    volatile int held;
    private Bindings layout;
    int selected;
    boolean editing,walking;

    FlightPad(Context c,SharedPreferences p){
        super(c);
        prefs=p;
        restore();
    }
    private void restore(){
        layout=new Bindings();
        for(int k=0;k<owners.length;k++){
            layout.x[k]=prefs.getInt(k==0?"jx":"x"+k,layout.x[k]);
            layout.y[k]=prefs.getInt(k==0?"jy":"y"+k,layout.y[k]);
            layout.size[k]=prefs.getInt(k==0?"size":"size"+k,layout.size[k]);
            layout.visible[k]=prefs.getInt("show"+k,layout.visible[k]?1:0)==1;
        }
        release();
        geometry();
    }
    private void save(){
        SharedPreferences.Editor editor=prefs.edit();
        for(int k=0;k<owners.length;k++){
            editor.putInt(k==0?"jx":"x"+k,layout.x[k]);
            editor.putInt(k==0?"jy":"y"+k,layout.y[k]);
            editor.putInt(k==0?"size":"size"+k,layout.size[k]);
            editor.putInt("show"+k,layout.visible[k]?1:0);
        }
        editor.apply();
    }
    private float top(){
        return Math.min(getHeight()*.32f,64*getResources().getDisplayMetrics().density);
    }
    private void geometry(){
        for(int k=0;k<owners.length;k++){
            float r=radius[k]=Math.min(getWidth()*.4f,getHeight()*layout.size[k]/20000f);
            cx[k]=r+(getWidth()-2*r)*layout.x[k]/10000f;
            cy[k]=Math.max(top()+r,r+(getHeight()-2*r)*layout.y[k]/10000f);
        }
        invalidate();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){geometry();}
    void edit(){release();editing=true;selected=0;invalidate();}
    void finish(boolean commit){
        if(commit)save();
        editing=false;
        restore();
    }
    void reset(){layout=new Bindings();selected=0;geometry();}
    void resize(int delta){
        int k=selected;
        layout.set(k,layout.x[k],layout.y[k],layout.size[k]+delta);
        geometry();
    }
    boolean visible(int k){return layout.visible[k];}
    void showKey(int k,boolean show){
        if(k==0)return;
        layout.visible[k]=show;
        selected=show?k:0;
        geometry();
    }
    int load(String json) throws JSONException {
        int count=layout.merge(json);
        save();geometry();
        return count;
    }
    void release(){
        Arrays.fill(owners,-1);
        look=drag=-1;
        strafe=forward=0;
        held=0;
        invalidate();
    }
    @Override protected void onDraw(Canvas c){
        brush.setTextAlign(Paint.Align.CENTER);
        for(int k=0;k<owners.length;k++){
            if(!layout.visible[k])continue;
            float x=cx[k],y=cy[k],r=radius[k];
            boolean active=editing?k==selected:owners[k]>=0;
            brush.setColor(active?0xebffb572:0x99111d32);
            c.drawCircle(x,y,r,brush);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeWidth(active?5:2);
            brush.setColor(active?0xfffff3cd:0xaaffffff);
            c.drawCircle(x,y,r,brush);
            brush.setStyle(Paint.Style.FILL);
            brush.setColor(active?0xff161b31:0xfffff2dd);
            if(k==0)c.drawCircle(x+strafe*r*.65f,y-forward*r*.65f,r*.33f,brush);
            else{
                brush.setTextSize(r*(walking&&k<=2?.48f:k==2||k==3?.52f:.74f));
                c.drawText(walking&&k==1?"Nhảy":walking&&k==2?"Đèn":Bindings.LABEL[k],x,y-(brush.ascent()+brush.descent())*.5f,brush);
            }
        }
    }
    private int hit(float x,float y){
        for(int k=owners.length-1;k>=0;k--){
            if(layout.visible[k]&&Math.hypot(x-cx[k],y-cy[k])<=radius[k])return k;
        }
        return -1;
    }
    private void dragControl(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            float x=e.getX(0),y=e.getY(0);
            drag=hit(x,y);
            if(drag>=0){
                selected=drag;offsetX=x-cx[drag];offsetY=y-cy[drag];invalidate();
            }
        }else if(action==MotionEvent.ACTION_MOVE&&drag>=0){
            float r=radius[drag];
            int x=Math.round((e.getX(0)-offsetX-r)*10000/Math.max(1,getWidth()-2*r));
            int y=Math.round((e.getY(0)-offsetY-r)*10000/Math.max(1,getHeight()-2*r));
            layout.set(drag,x,y,layout.size[drag]);geometry();
        }else drag=-1;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(editing){dragControl(e);return true;}
        int action=e.getActionMasked(),j=e.getActionIndex(),id=e.getPointerId(j);
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){release();return true;}
        if(action==MotionEvent.ACTION_POINTER_UP){
            for(int k=0;k<owners.length;k++)if(owners[k]==id){
                owners[k]=-1;held&=~(1<<k);
                if(k==0)strafe=forward=0;
                invalidate();
            }
            if(id==look)look=-1;
            return true;
        }
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
            float x=e.getX(j),y=e.getY(j);
            int k=hit(x,y);
            if(k>=0){
                if(owners[k]<0){owners[k]=id;held|=1<<k;invalidate();}
            }else if(look==-1){look=id;lastX=x;lastY=y;}
        }
        for(int i=0;i<e.getPointerCount();i++){
            float x=e.getX(i),y=e.getY(i);
            if(e.getPointerId(i)==owners[0]){
                float length=(float)Math.hypot(x-cx[0],y-cy[0]);
                float scale=length<radius[0]*.1f?0:1/Math.max(length,radius[0]*.65f);
                strafe=(x-cx[0])*scale;forward=(cy[0]-y)*scale;invalidate();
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
