package org.community.falcon;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;

final class TerrainMap extends View {
    private final Region region;
    private final Bitmap image;
    private final Paint paint=new Paint();
    private final TextView details;
    private final GestureDetector gestures;
    private final ScaleGestureDetector pinch;
    private float left,top,base,scale;
    private int col=-1,row;
    private boolean multi;

    static void open(Activity host,Region data){
        Dialog dialog=new Dialog(host,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        LinearLayout root=new LinearLayout(host);
        root.setBackgroundColor(0xff0b1220);
        int dp=Math.round(host.getResources().getDisplayMetrics().density*12);
        LinearLayout panel=new LinearLayout(host);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp,dp,dp,dp);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        TextView info=new TextView(host);
        info.setTextSize(15);
        info.setTextColor(0xffffcf98);
        TerrainMap map=new TerrainMap(host,data,info);
        root.addView(map,new LinearLayout.LayoutParams(0,-1,1));
        root.addView(panel,new LinearLayout.LayoutParams(dp*17,-1));
        TextView title=new TextView(host);
        title.setTextSize(16);
        title.setTextColor(0xfff4f6ff);
        title.setText("BẢN ĐỒ ĐỘ CAO\n"+data.good+" chunk · Bỏ qua "+data.skipped+"\nY "+data.min+" … "+data.max+"\n");
        panel.addView(title);
        info.setText("Chạm để xem tọa độ\nKéo hoặc chụm hai ngón");
        panel.addView(info);
        Button reset=new Button(host);
        reset.setText("Toàn vùng");
        reset.setOnClickListener(v->map.fit());
        Button close=new Button(host);
        close.setText("Đóng");
        close.setOnClickListener(v->dialog.dismiss());
        panel.addView(reset,-1,-2);
        panel.addView(close,-1,-2);
        dialog.setContentView(root);
        dialog.show();
    }

    private TerrainMap(Activity host,Region data,TextView info){
        super(host);
        region=data;details=info;
        image=Bitmap.createBitmap(data.colors(),512,512,Bitmap.Config.ARGB_8888);
        gestures=new GestureDetector(host,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){
                if(!multi){left-=dx;top-=dy;clamp();}
                return true;
            }
            @Override public boolean onSingleTapUp(MotionEvent e){
                int x=(int)Math.floor((e.getX()-left)/scale);
                int z=(int)Math.floor((e.getY()-top)/scale);
                if(x<0||z<0||x>=512||z>=512)return true;
                col=x;row=z;
                int y=region.heights[z*512+x];
                details.setText("X "+(region.baseX+x)+"   Z "+(region.baseZ+z)+"\n"+
                    (y==Region.EMPTY?"Không có độ cao":"Y "+y));
                invalidate();return true;
            }
        });
        pinch=new ScaleGestureDetector(host,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){
                float next=Math.max(base,Math.min(base*32,scale*d.getScaleFactor()));
                left=d.getFocusX()-(d.getFocusX()-left)*next/scale;
                top=d.getFocusY()-(d.getFocusY()-top)*next/scale;
                scale=next;clamp();return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
    }
    private void fit(){
        base=scale=Math.min(getWidth(),getHeight())/512f;
        left=top=0;clamp();
    }
    private float bound(float x,int size){
        float extra=size-512*scale;
        return extra>=0?extra/2:Math.max(extra,Math.min(0,x));
    }
    private void clamp(){
        left=bound(left,getWidth());top=bound(top,getHeight());invalidate();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){fit();}
    @Override public boolean onTouchEvent(MotionEvent event){
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN)multi=false;
        if(event.getPointerCount()>1)multi=true;
        pinch.onTouchEvent(event);
        gestures.onTouchEvent(event);
        return true;
    }
    @Override protected void onDraw(Canvas c){
        c.drawBitmap(image,null,new RectF(left,top,left+512*scale,top+512*scale),paint);
        if(col>=0){
            float x=left+(col+.5f)*scale,y=top+(row+.5f)*scale;
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(Color.BLACK);paint.setStrokeWidth(6);
            c.drawCircle(x,y,12,paint);
            paint.setColor(Color.WHITE);paint.setStrokeWidth(3);
            c.drawCircle(x,y,12,paint);
        }
    }
}
