package org.community.falcon;

import android.app.*;
import android.os.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.concurrent.CountDownLatch;

public final class Main extends Activity implements SurfaceHolder.Callback {
    private static native String start(Surface surface);
    private static native void frame(float time, float pan, float night);
    private static native void stop();

    private final HandlerThread thread = new HandlerThread("Falcon Vulkan");
    private Handler render;
    private SurfaceView surface;
    private LinearLayout menu, controls;
    private TextView device, fps, play, toggle, mode, rate;
    private volatile float pan, night;
    private volatile boolean paused;
    private volatile int cap;
    private boolean ready, active, exploring;
    private int generation;
    private String gpu = "";
    private float lastX;

    private int dp(int d) { return Math.round(getResources().getDisplayMetrics().density*d); }
    private TextView label(String s, int size, int color) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    private TextView button(String text, boolean primary, View.OnClickListener action) {
        TextView b = label(text, 15, primary?0xff181329:0xfff7f4ff);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(18),0,dp(18),0);
        b.setMinHeight(dp(48));
        b.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary?0xffffb572:0xc621253b);
        bg.setCornerRadius(dp(14));
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x35ffffff),bg,null));
        b.setOnClickListener(action);
        return b;
    }
    private void put(LinearLayout box, View v, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2,-2);
        if(box.getOrientation()==LinearLayout.VERTICAL) lp.topMargin=dp(gap);
        else lp.leftMargin=dp(gap);
        box.addView(v,lp);
    }
    private void anchor(FrameLayout box, View v, int gravity, int x, int y) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2,-2,gravity);
        lp.setMargins(dp(x),dp(y),dp(x),dp(y));
        box.addView(v,lp);
    }
    private void fullScreen() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(focus) fullScreen();
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        fullScreen();
        cap=getPreferences(0).getInt("cap",30);
        night=getPreferences(0).getBoolean("night",false)?1:0;
        thread.start();
        render=new Handler(thread.getLooper());
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(0xff101428);
        surface=new SurfaceView(this);
        surface.getHolder().addCallback(this);
        surface.setOnTouchListener((v,e)->{
            if(!exploring)return false;
            if(e.getActionMasked()==MotionEvent.ACTION_MOVE)
                pan=Math.max(-2,Math.min(2,pan+(lastX-e.getX())*3/v.getWidth()));
            lastX=e.getX();
            return true;
        });
        root.addView(surface);
        menu=new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setGravity(Gravity.CENTER_VERTICAL);
        menu.setPadding(dp(46),0,dp(26),0);
        menu.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xf40a0e20,0x990e1127,0x000c142a}));
        root.addView(menu);
        TextView badge=label("ANDROID    /    COMMUNITY   0.1",12,0xffffbc80);
        badge.setLetterSpacing(.16f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        put(menu,badge,0);
        TextView title=label("FALCON",52,0xfffff7ec);
        title.setTypeface(Typeface.create("sans-serif-black",Typeface.ITALIC));
        title.setLetterSpacing(.04f);
        title.setPadding(0,0,dp(10),0);
        put(menu,title,2);
        device=label("Đang khởi động Vulkan…",14,0xffece6ff);
        device.setMaxLines(3);
        device.setMaxWidth(dp(390));
        put(menu,device,4);
        play=button("Khám phá cảnh     →",true,v->showScene(true));
        play.setEnabled(false);
        play.setAlpha(.5f);
        put(menu,play,22);
        LinearLayout row=new LinearLayout(this);
        rate=button(cap+" FPS",false,v->{
            cap=cap==30?60:30;
            getPreferences(0).edit().putInt("cap",cap).apply();
            rate.setText(cap+" FPS");
            Toast.makeText(this,"Giới hạn "+cap+" FPS",Toast.LENGTH_SHORT).show();
        });
        put(row,rate,0);
        put(row,button("Giới thiệu",false,v->about()),10);
        put(menu,row,10);
        controls=new LinearLayout(this);
        put(controls,button("‹   Menu",false,v->showScene(false)),0);
        mode=button(night==0?"Ban đêm":"Ban ngày",false,v->{
            night=1-night;
            getPreferences(0).edit().putBoolean("night",night==1).apply();
            mode.setText(night==0?"Ban đêm":"Ban ngày");
        });
        put(controls,mode,8);
        toggle=button("Tạm dừng",false,v->{
            paused=!paused;
            toggle.setText(paused?"Tiếp tục":"Tạm dừng");
        });
        put(controls,toggle,8);
        anchor(root,controls,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0,18);
        fps=label("",13,0xffffffff);
        fps.setTypeface(Typeface.MONOSPACE);
        fps.setBackgroundColor(0xb3101428);
        fps.setPadding(dp(12),dp(7),dp(12),dp(7));
        anchor(root,fps,Gravity.TOP|Gravity.RIGHT,32,16);
        showScene(false);
        setContentView(root);
    }
    private void about() {
        new AlertDialog.Builder(this).setTitle("Falcon Android   /   0.1.0")
            .setMessage("Bản thử đồ họa Vulkan cho Android ARM64. Vuốt ngang để di chuyển góc nhìn. Nút FPS đổi giới hạn tốc độ khung hình.\n\nChưa hỗ trợ mở thế giới hoặc kết nối máy chủ.\n\nMã nguồn Apache 2.0 · Dựa trên itarqos5/Falcon.\n"+gpu)
            .setPositiveButton("Đóng",null)
            .setNeutralButton("Mã nguồn",(d,w)->{
                try { startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://github.com/taodaivn2009-sudo/falcon-android"))); }
                catch(android.content.ActivityNotFoundException e){
                    Toast.makeText(this,"Chưa có trình duyệt",Toast.LENGTH_SHORT).show();
                }
            }).show();
    }
    private void showScene(boolean show) {
        exploring=show;
        menu.setVisibility(show?View.GONE:View.VISIBLE);
        controls.setVisibility(show?View.VISIBLE:View.GONE);
        fps.setVisibility(show?View.VISIBLE:View.GONE);
        if(show) Toast.makeText(this,"Vuốt ngang để ngắm cảnh",Toast.LENGTH_SHORT).show();
        else {paused=false;pan=0;toggle.setText("Tạm dừng");}
    }
    @Override public void onBackPressed(){
        if(exploring)showScene(false); else super.onBackPressed();
    }

    // Only this worker touches the upstream singleton, including teardown.
    private class Loop implements Runnable {
        final int id;
        final Surface target;
        boolean loaded;
        long last, since;
        int count;
        float time, lighting=night;
        Loop(Surface s,int id){this.id=id;target=s;}
        @Override public void run(){
            long now=SystemClock.elapsedRealtimeNanos();
            try {
                if(!loaded){
                    System.loadLibrary("falcon");
                    loaded=true;
                    String name=start(target);
                    runOnUiThread(()->{
                        if(id!=generation)return;
                        gpu=name;
                        device.setText(name);
                        play.setEnabled(true);play.setAlpha(1);
                    });
                    since=last=now;
                }
                if(!paused)time+=Math.min(.1f,(now-last)*1e-9f);
                last=now;
                lighting+=(night-lighting)*.14f;
                frame(time,pan,lighting);
                count++;
                if(now-since>=1000000000L){
                    String value=Math.round(count*1e9/(now-since))+" FPS";
                    runOnUiThread(()->{if(id==generation)fps.setText(value);});
                    count=0;since=now;
                }
                long delay=1000000000L/cap-(SystemClock.elapsedRealtimeNanos()-now);
                render.postDelayed(this,Math.max(0,(delay+500000)/1000000));
            } catch(RuntimeException|LinkageError error){
                runOnUiThread(()->{
                    if(id!=generation)return;
                    showScene(false);play.setEnabled(false);play.setAlpha(.5f);
                    device.setText("Không thể chạy Vulkan · "+error.getMessage());
                });
            }
        }
    }
    private Loop loop;
    private void begin(){
        if(!active||!ready||loop!=null)return;
        loop=new Loop(surface.getHolder().getSurface(),++generation);
        render.post(loop);
    }
    private void end(){
        if(loop==null)return;
        ++generation;
        Loop old=loop; loop=null;
        CountDownLatch done=new CountDownLatch(1);
        render.postAtFrontOfQueue(()->{
            try {render.removeCallbacks(old);if(old.loaded)stop();}
            finally {done.countDown();}
        });
        boolean interrupted=false;
        for(;;)try{done.await();break;}catch(InterruptedException e){interrupted=true;}
        if(interrupted)Thread.currentThread().interrupt();
    }
    @Override public void surfaceCreated(SurfaceHolder holder){}
    @Override public void surfaceChanged(SurfaceHolder holder,int format,int w,int h){
        end(); ready=w>0&&h>0;begin();
    }
    @Override public void surfaceDestroyed(SurfaceHolder holder){ready=false;end();}
    @Override protected void onResume(){super.onResume();active=true;begin();}
    @Override protected void onPause(){active=false;end();super.onPause();}
    @Override protected void onDestroy(){end();thread.quitSafely();super.onDestroy();}
}
