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
    private static native void frame(float time, float pan, float night,float x,float z,float pitch,boolean world,float altitude,int[] materials,float gx,float gy,float gz);
    private static native void reliefFrame(int[] grid,float t,float night,float yaw,float pitch,float dt,float side,float ahead,int keys,float[] pose);
    private static native void walkFrame(byte[] map,float t,float night,float yaw,float pitch,float dt,float side,float ahead,int keys,boolean reset);
    private volatile byte[] walkMap;
    private boolean resetWalk;
    private static native void stop();
    private volatile Region terrain3D;
    private final float[] camera={256,125,5};
    private TextView reliefButton;
    private static native int checkComponents();
    private static native long residentBytes();
    private static native boolean flight(String path,float[] pose,boolean save);

    private final HandlerThread thread = new HandlerThread("Falcon Vulkan");
    private Handler render;
    private SurfaceView surface;
    private LinearLayout menu, controls,editor;
    private TextView aboutButton, device, fps, play, toggle, mode, rate;
    private TextView race,position,hud;
    private volatile Course course;
    private volatile int physical;
    private volatile float night;
    private volatile boolean paused;
    private volatile int cap;
    private boolean ready, active;
    private volatile boolean exploring;
    private int generation;
    private String gpu = "";
    private FlightPad pad;
    private PackLibrary library;
    private LinearLayout previewBar;
    private TextView packsButton,previewTitle;
    boolean canPreview(){return !exploring;}
    void previewPack(String name){
        previewTitle.setText(name);
        showScene(true);
    }
    private void endPreview(boolean apply){
        library.finish(apply);
        showScene(false);
        if(!apply)library.open();
    }
    private int quality;
    private volatile boolean smooth;
    // Render-thread state survives activity pauses and surface replacements.
    private float altitude=8,x,z,time,yaw,pitch=-.28f;
    private final int[] widths={640,960,1280};
    private void resizeSurface(){
        int w=surface.getWidth(),h=surface.getHeight();
        if(w<=0||h<=0)return;
        float scale=Math.min(1f,Math.min((float)widths[quality]/w,widths[quality]*.5625f/h));
        surface.getHolder().setFixedSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));
    }
    private void settings(){
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(12),dp(20),dp(12));
        String[] sizes={"640 × 360","960 × 540","1280 × 720"};
        final int[] chosen={quality};
        TextView size=button("Tối đa  "+sizes[quality],false,v->{});
        size.setOnClickListener(v->{
            chosen[0]=(chosen[0]+1)%sizes.length;
            size.setText("Tối đa  "+sizes[chosen[0]]);
        });
        put(box,size,0);
        TextView desc=label("",15,Color.WHITE);
        put(box,desc,12);
        SeekBar speed=new SeekBar(this);
        speed.setMax(150);
        speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean user){
                desc.setText("Độ nhạy camera  "+(50+p)+"%");
            }
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        speed.setProgress(Math.round(100*pad.sensitivity)-50);
        desc.setText("Độ nhạy camera  "+(50+speed.getProgress())+"%");
        box.addView(speed,new LinearLayout.LayoutParams(-1,dp(42)));
        CheckBox glide=new CheckBox(this);
        glide.setText("Làm mượt góc nhìn");
        glide.setChecked(smooth);
        put(box,glide,0);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this).setTitle("Đồ họa và camera").setView(scroll)
            .setNegativeButton("Hủy",null)
            .setPositiveButton("Lưu",(d,w)->{
                quality=chosen[0];
                smooth=glide.isChecked();
                pad.sensitivity=(50+speed.getProgress())*.01f;
                getPreferences(0).edit().putInt("quality",quality).putBoolean("smooth",smooth)
                    .putFloat("sensitivity",pad.sensitivity).apply();
                resizeSurface();
            }).show();
    }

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
        if(focus) fullScreen(); else physical=0;
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        fullScreen();
        cap=getPreferences(0).getInt("cap",30);
        night=getPreferences(0).getBoolean("night",false)?1:0;
        library=new PackLibrary(this);
        thread.start();
        render=new Handler(thread.getLooper());
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(0xff101428);
        surface=new SurfaceView(this);
        surface.getHolder().addCallback(this);
        quality=getPreferences(0).getInt("quality",2);
        smooth=getPreferences(0).getBoolean("smooth",true);
        surface.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->resizeSurface());
        root.addView(surface);
        pad=new FlightPad(this,getPreferences(0));
        pad.sensitivity=getPreferences(0).getFloat("sensitivity",1f);
        root.addView(pad);
        menu=new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setGravity(Gravity.CENTER_VERTICAL);
        menu.setPadding(dp(46),0,dp(26),0);
        menu.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xf40a0e20,0x990e1127,0x000c142a}));
        root.addView(menu);
        TextView badge=label("ANDROID    /    COMMUNITY   0.9.0-alpha.3",12,0xffffbc80);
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
        play=button("Bay tự do",false,v->showScene(true));
        play.setEnabled(false);
        play.setAlpha(.5f);
        LinearLayout primary=new LinearLayout(this);
        reliefButton=button("Địa hình 3D",true,v->terrainMenu());
        reliefButton.setEnabled(false);
        put(primary,reliefButton,0);
        put(primary,play,8);
        race=button("Đua 8 vòng",false,v->raceIntro());
        race.setEnabled(false);
        put(primary,race,8);
        packsButton=button("Tài nguyên",false,v->library.open());
        put(primary,packsButton,10);
        put(menu,primary,22);
        LinearLayout row=new LinearLayout(this);
        rate=button(cap+" FPS",false,v->{
            cap=cap==30?60:30;
            getPreferences(0).edit().putInt("cap",cap).apply();
            rate.setText(cap+" FPS");
            Toast.makeText(this,"Giới hạn "+cap+" FPS",Toast.LENGTH_SHORT).show();
        });
        put(row,rate,0);
        put(row,button("Điều khiển",false,v->layoutDialog()),10);
        put(row,button("Cài đặt",false,v->settings()),10);
        put(row,button("Dữ liệu",false,v->dataMenu()),10);
        aboutButton=button("Giới thiệu",false,v->about());
        anchor(root,aboutButton,Gravity.BOTTOM|Gravity.RIGHT,32,14);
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
            pad.release();
            physical=0;
            paused=!paused;
            pad.setVisibility(paused?View.INVISIBLE:View.VISIBLE);
            mode.setEnabled(!paused);
            fps.setVisibility(paused?View.GONE:View.VISIBLE);
            toggle.setText(paused?"Tiếp tục":"Tạm dừng");
        });
        position=button("Vị trí",false,v->flightMenu());
        put(controls,position,8);
        hud=label("",15,0xffffedbf);
        hud.setBackgroundColor(0xca101428);
        hud.setPadding(dp(14),dp(6),dp(14),dp(6));
        anchor(root,hud,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0,12);
        put(controls,toggle,8);
        anchor(root,controls,Gravity.TOP|Gravity.CENTER_HORIZONTAL,0,12);
        fps=label("",13,0xffffffff);
        fps.setTypeface(Typeface.MONOSPACE);
        fps.setBackgroundColor(0xb3101428);
        fps.setPadding(dp(12),dp(7),dp(12),dp(7));
        anchor(root,fps,Gravity.TOP|Gravity.RIGHT,32,16);
        editor=new LinearLayout(this);
        put(editor,button("Hủy",false,v->finishEdit(false)),0);
        put(editor,button("Phím",false,v->chooseKeys()),6);
        put(editor,button("−",false,v->pad.resize(-200)),6);
        put(editor,button("+",false,v->pad.resize(200)),6);
        put(editor,button("Đặt lại",false,v->pad.reset()),6);
        put(editor,button("Lưu",true,v->finishEdit(true)),6);
        anchor(root,editor,Gravity.TOP|Gravity.CENTER_HORIZONTAL,0,8);
        previewBar=new LinearLayout(this);
        previewBar.setGravity(Gravity.CENTER_VERTICAL);
        previewTitle=label("",15,Color.WHITE);
        previewTitle.setMaxWidth(dp(190));
        previewTitle.setSingleLine();
        previewTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        previewTitle.setPadding(dp(10),dp(12),dp(10),dp(12));
        previewTitle.setBackgroundColor(0xcc161b31);
        put(previewBar,button("‹   Hủy",false,v->endPreview(false)),0);
        put(previewBar,previewTitle,8);
        put(previewBar,button("Áp dụng",true,v->endPreview(true)),8);
        anchor(root,previewBar,Gravity.TOP|Gravity.CENTER_HORIZONTAL,0,10);
        showScene(false);
        setContentView(root);
    }
    private void chooseKeys(){
        String[] names={"Bay lên · Space","Hạ xuống · Shift","Tăng tốc · Ctrl","Tiến · W","Trái · A","Lùi · S","Phải · D"};
        boolean[] visible=new boolean[names.length];
        for(int i=0;i<names.length;i++)visible[i]=pad.visible(i+1);
        new AlertDialog.Builder(this).setTitle("Phím hiển thị")
            .setMultiChoiceItems(names,visible,(d,i,checked)->pad.showKey(i+1,checked))
            .setPositiveButton("Xong",null).show();
    }
    private void finishEdit(boolean save){
        pad.finish(save);
        showScene(false);
    }
    private void layoutDialog(){
        new AlertDialog.Builder(this).setTitle("Điều khiển")
            .setMessage("Kéo để di chuyển, chạm chọn rồi dùng − hoặc + để đổi kích thước. Vào Phím để thêm hoặc ẩn nút.\n\nNhập JSON Zalith Launcher 2 hỗ trợ cần ảo, W/A/S/D, Space, Shift trái và Ctrl trái.")
            .setNegativeButton("Đóng",null)
            .setNeutralButton("Nhập JSON",(d,w)->pickFile(23))
            .setPositiveButton("Chỉnh sửa",(d,w)->{
                pad.edit();
                showScene(true);
            }).show();
    }
    private static native int probeResources(String path);
    private static native byte[] worldInfo(byte[] bytes);
    private static native byte[] nativeMetadata(String file);
    private static final java.util.concurrent.atomic.AtomicBoolean importing=new java.util.concurrent.atomic.AtomicBoolean();
    private void terrainMenu(){
        new AlertDialog.Builder(this).setTitle("Địa hình 3D · C++ / Vulkan")
            .setItems(new String[]{"Đi bộ · Thung lũng đèn","Đi bộ · Chọn .mca","Bay thử · Vùng mẫu","Bay · Chọn .mca"},(d,i)->{
                if(i==0)openWalk(new byte[0]);
                if(i==1)pickFile(93);
                if(i==2)terrain(null,true);
                if(i==3)pickFile(89);
            }).setNegativeButton("Đóng",null).show();
    }
    private void openWalk(byte[] map){
        pad.walking=true;
        render.post(()->{pad.yaw=0;pad.pitch=-.12f;walkMap=map;resetWalk=true;});
        showScene(true);
        position.setText("Đặt lại");
    }
    private void resetCamera(Region map){
        int closest=-1,best=Integer.MAX_VALUE;
        for(int i=0;i<map.heights.length;i++){
            if(map.heights[i]==Region.EMPTY)continue;
            int dx=i%512-256,dz=i/512-256;
            int dist=dx*dx+dz*dz;
            if(dist<best){best=dist;closest=i;}
        }
        camera[0]=closest%512;
        camera[1]=map.good<32?88:125;
        camera[2]=Math.max(-70,closest/512-(map.good<32?66:235));
        float ground=80f*((float)map.heights[closest]-map.min)/Math.max(1f,(float)map.max-map.min);
        pad.yaw=0;pad.pitch=-(float)Math.atan2(camera[1]-ground,closest/512-camera[2]);
    }
    private void openRelief(Region map){
        boolean connected=false;
        int[] h=map.heights;
        for(int i=0;i<h.length-513;i++){
            if(i%512<511&&h[i]!=Region.EMPTY&&h[i+513]!=Region.EMPTY&&(h[i+1]!=Region.EMPTY||h[i+512]!=Region.EMPTY)){
                connected=true;break;
            }
        }
        if(!connected){Toast.makeText(this,"Thiếu điểm liền kề để dựng địa hình",Toast.LENGTH_LONG).show();return;}
        render.post(()->{resetCamera(map);terrain3D=map;});
        showScene(true);
        position.setText("Đặt lại");
    }
    private void exportProfile(){
        android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(android.content.Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream").putExtra(android.content.Intent.EXTRA_TITLE,Java264.NAME);
        try{startActivityForResult(intent,90);}
        catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"Thiếu trình chọn tệp",Toast.LENGTH_SHORT).show();}
    }
    private void dataMenu(){
        String state;
        try {state=new LocalInstall(getFilesDir(),null,null).status();}
        catch(Exception error){state="Không đọc được trạng thái cài đặt";}
        new AlertDialog.Builder(this).setTitle("Dữ liệu Java 26.4")
            .setMessage(state+"\n\nCòn thiếu bảng Falcon 26.4 và phiên chơi Android. Chưa thể mở thế giới.\n\nChỉ dùng dữ liệu bạn sở hữu. Nhập thành công sẽ thay bộ dữ liệu cũ. Tệp gốc giữ nguyên.")
            .setPositiveButton("Nhập…",(d,w)->new AlertDialog.Builder(this)
                .setTitle("Chọn nguồn dữ liệu")
                .setItems(new String[]{"JAR 26.4 · chỉ assets và data","ZIP · phiên bản và kho tài nguyên"},(a,i)->
                    new AlertDialog.Builder(this).setTitle(i==0?"Nhập JAR":"Nhập ZIP")
                        .setMessage(i==0?"Chọn client 26.4.jar tối đa 128 MiB. Bộ dữ liệu mới sẽ thiếu kho ngoài JAR.":"ZIP tối đa 1,5 GiB. Đặt versions/26.4, assets/indexes và assets/objects ở gốc ZIP. Chỉ cần tệp của bản 26.4. Không thêm tài khoản hoặc thế giới.")
                        .setPositiveButton("Chọn tệp",(b,j)->pickFile(85+i)).setNegativeButton("Hủy",null).show())
                .setNegativeButton("Đóng",null).show())
            .setNeutralButton("Kiểm tra…",(d,w)->new AlertDialog.Builder(this)
                .setTitle("Kiểm tra dữ liệu")
                .setItems(new String[]{"Quét bộ đang cài","Đọc thế giới · level.dat","Xem phiên bản JAR","Bản đồ độ cao · .mca","Mở bản đồ mẫu","Xuất hồ sơ .mrpack"},(a,i)->{
                    if(i==0)inspect(null);else if(i==4)terrain(null,false);else if(i==5)exportProfile();else pickFile(i==1?87:i==3?88:28);
                }).setNegativeButton("Đóng",null).show())
            .setNegativeButton("Đóng",null).show();
    }
    private void terrain(android.net.Uri uri,boolean show3D){terrain(uri,show3D,false);}
    private void terrain(android.net.Uri uri,boolean show3D,boolean walking){
        if(uri!=null&&!"content".equals(uri.getScheme()))return;
        if(!importing.compareAndSet(false,true)){
            Toast.makeText(this,"Đang xử lý dữ liệu",Toast.LENGTH_SHORT).show();
            return;
        }
        AlertDialog busy=new AlertDialog.Builder(this).setTitle(show3D?"Địa hình 3D":"Bản đồ độ cao")
            .setMessage("Đang đọc các chunk trong vùng…").setCancelable(false)
            .setNegativeButton("Hủy",null).show();
        Thread worker=new Thread(()->{
            Region loaded=null;
            String message="Không đọc được tệp vùng";
            try(java.io.InputStream in=uri==null?new java.util.zip.GZIPInputStream(getAssets().open("demo.mca.gz")):getContentResolver().openInputStream(uri)){
                System.loadLibrary("falcon");
                loaded=Region.read(in,getCacheDir(),walking);
            }catch(Exception|LinkageError error){
                if(error instanceof java.io.IOException)message=error.getMessage();
            }finally{importing.set(false);}
            Region map=loaded;
            String error=message;
            Thread task=Thread.currentThread();
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                busy.dismiss();
                if(task.isInterrupted())return;
                if(map!=null){if(walking)openWalk(map.volume);else if(show3D)openRelief(map);else TerrainMap.open(this,map);}
                else Toast.makeText(this,error,Toast.LENGTH_LONG).show();
            });
        },"Falcon region");
        busy.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{v.setEnabled(false);worker.interrupt();});
        worker.start();
    }
    private void inspect(android.net.Uri uri){
        if(uri!=null&&!"content".equals(uri.getScheme()))return;
        if(!importing.compareAndSet(false,true)){
            Toast.makeText(this,"Đang xử lý dữ liệu",Toast.LENGTH_SHORT).show();
            return;
        }
        String title=uri==null?"Kiểm tra bộ đang cài":"Thông tin level.dat";
        AlertDialog busy=new AlertDialog.Builder(this).setTitle(title)
            .setMessage("Đang đọc…").setCancelable(false).setNegativeButton("Hủy",null).show();
        Thread worker=new Thread(()->{
            String result;
            try{
                System.loadLibrary("falcon");
                if(uri==null){
                    LocalInstall data=new LocalInstall(getFilesDir(),null,msg->runOnUiThread(()->{
                        if(busy.isShowing())busy.setMessage(msg);
                    }));
                    result=data.inspect(Main::probeResources)+"\n\nChỉ kiểm tra tệp. Chưa có phiên chơi.";
                }else{
                    try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                        byte[] block=new byte[32768];
                        int n;
                        while((n=in.read(block))!=-1){
                            if(Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException("Đã hủy");
                            if(out.size()+n>8<<20)throw new java.io.IOException("Tệp vượt 8 MiB");
                            out.write(block,0,n);
                        }
                        byte[] info=worldInfo(out.toByteArray());
                        if(info==null)throw new java.io.IOException("Không đọc được level.dat Java dạng NBT hoặc GZIP.");
                        result=new String(info,"UTF-8")+"\n\nChỉ đọc thông tin. Tệp gốc được giữ nguyên.";
                    }
                }
            }catch(Exception|LinkageError|StackOverflowError e){
                result=e instanceof java.io.IOException?e.getMessage():"Không đọc được dữ liệu.";
            }finally{importing.set(false);}
            String report=Thread.currentThread().isInterrupted()?"Đã hủy":result;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                busy.dismiss();
                new AlertDialog.Builder(this).setTitle(title).setMessage(report).setPositiveButton("Đóng",null).show();
            });
        },"Falcon inspect");
        busy.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{
            worker.interrupt();v.setEnabled(false);busy.setMessage("Đang hủy…");
        });
        worker.start();
    }
    private void importData(android.net.Uri uri,boolean full){
        if(!"content".equals(uri.getScheme()))return;
        if(!importing.compareAndSet(false,true)){
            Toast.makeText(this,"Đang nhập dữ liệu",Toast.LENGTH_SHORT).show();
            return;
        }
        AlertDialog busy=new AlertDialog.Builder(this).setTitle("Nhập dữ liệu 26.4")
            .setMessage("Đang mở tệp…").setCancelable(false).setNegativeButton("Hủy",null).show();
        Thread worker=new Thread(()->{
            String result;
            try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                System.loadLibrary("falcon");
                LocalInstall install=new LocalInstall(getFilesDir(),Main::nativeMetadata,
                    msg->runOnUiThread(()->{if(busy.isShowing())busy.setMessage(msg);}));
                result=install.install(in,full)+"\n\nĐã lưu vào thư mục riêng. Chưa có phiên chơi.";
            }catch(Exception|LinkageError|StackOverflowError e){
                result="Không thể hoàn tất. "+(e instanceof java.io.IOException?e.getMessage():"Kiểm tra cấu trúc gói và thông tin phiên bản.");
            }finally{importing.set(false);}
            String report=result;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                busy.dismiss();
                new AlertDialog.Builder(this).setTitle("Dữ liệu 26.4").setMessage(report)
                    .setPositiveButton("Đóng",null).show();
            });
        },"Falcon import");
        busy.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{
            worker.interrupt();v.setEnabled(false);busy.setMessage("Đang hủy…");
        });
        worker.start();
    }
    private void pickFile(int request){
                android.content.Intent picker=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
                picker.addCategory(android.content.Intent.CATEGORY_OPENABLE);
                picker.setType("*/*");
                try{startActivityForResult(picker,request);}
                catch(android.content.ActivityNotFoundException e){
                    Toast.makeText(this,"Thiếu trình chọn tệp",Toast.LENGTH_SHORT).show();
                }
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request==PackLibrary.PICK){
            if(result==RESULT_OK&&data!=null)library.read(data.getData());
            return;
        }
        if(request==90&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            android.net.Uri uri=data.getData();
            if(!"content".equals(uri.getScheme()))return;
            new Thread(()->{
                boolean saved=false;
                try{
                    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        out.write(Java264.profile());
                    }
                    saved=true;
                }catch(Exception ignored){}
                String message=saved?"Đã lưu hồ sơ 26.4":"Không lưu được hồ sơ";
                runOnUiThread(()->Toast.makeText(this,message,Toast.LENGTH_LONG).show());
            }).start();
            return;
        }
        if((request==88||request==89||request==93)&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            terrain(data.getData(),request!=88,request==93);
            return;
        }
        if(request==87&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            inspect(data.getData());
            return;
        }
        if((request==85||request==86)&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            importData(data.getData(),request==86);
            return;
        }
        if(request==28&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            android.net.Uri uri=data.getData();
            if(!"content".equals(uri.getScheme()))return;
            Toast.makeText(this,"Đang đọc thông tin JAR…",Toast.LENGTH_SHORT).show();
            new Thread(()->{
                String resultText;
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                    boolean[] match={false};
                    String raw=JarInfo.read(in,getCacheDir(),match);
                    org.json.JSONObject json=new org.json.JSONObject(raw);
                    String version=json.getString("id");
                    if(!version.matches("[A-Za-z0-9._ +-]{1,64}"))throw new java.io.IOException();
                    resultText="Phiên bản · "+version+"\nGiao thức · "+json.getInt("protocol_version")+
                        "\nDữ liệu thế giới · "+json.getInt("world_version")+"\n\n"+(match[0]?"Kích thước và SHA-1 khớp client 26.4 của Mojang.":"Không khớp JAR gốc 26.4 của Mojang.");
                }catch(Exception|StackOverflowError e){resultText="Không đọc được version.json hợp lệ. Chọn JAR client tối đa 128 MiB.";}
                String report=resultText;
                runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())new AlertDialog.Builder(this)
                    .setTitle("Thông tin JAR").setMessage(report).setPositiveButton("Đóng",null).show();});
            }).start();
            return;
        }
        if(request!=23||result!=RESULT_OK||data==null||data.getData()==null)return;
        android.net.Uri uri=data.getData();
        if(!"content".equals(uri.getScheme()))return;
        new Thread(()->{
            try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                byte[] block=new byte[8192];
                int n;
                while((n=in.read(block))!=-1){
                    if(out.size()+n>1048576)throw new java.io.IOException();
                    out.write(block,0,n);
                }
                String json=out.toString("UTF-8");
                runOnUiThread(()->{
                    try{
                        int count=pad.load(json);
                        Toast.makeText(this,"Đã nhập "+count+" mục điều khiển",Toast.LENGTH_SHORT).show();
                    }catch(org.json.JSONException|StackOverflowError e){
                        Toast.makeText(this,"Không tìm thấy nút được hỗ trợ",Toast.LENGTH_LONG).show();
                    }
                });
            }catch(Exception e){
                runOnUiThread(()->Toast.makeText(this,"Không đọc được tệp hoặc vượt 1 MB",Toast.LENGTH_LONG).show());
            }
        }).start();
    }
    private void flightMenu(){
        if(pad.walking){
            Loop current=loop;
            render.post(()->{pad.yaw=0;pad.pitch=-.12f;resetWalk=true;if(current!=null)current.drewPause=false;});
            return;
        }
        Region map=terrain3D;
        if(map!=null){
            Loop activeLoop=loop;
            render.post(()->{resetCamera(map);if(activeLoop!=null)activeLoop.drewPause=false;});
            return;
        }
        pad.release();
        String path=new java.io.File(getFilesDir(),"flight.txt").getAbsolutePath();
        new AlertDialog.Builder(this).setTitle("Vị trí bay")
            .setItems(new String[]{"Lưu tại đây (ghi đè điểm cũ)","Về điểm đã lưu","Về điểm xuất phát"},(dialog,action)->{
                Loop current=loop;
                render.post(()->{
                    float[] point=action==2 ? new float[]{0,0,8,0,-.28f} : new float[]{x,z,altitude,yaw,pitch};
                    boolean ok=action==2 || flight(path,point,action==0);
                    if(ok && action!=0){
                        x=point[0]; z=point[1]; altitude=point[2];
                        yaw=pad.yaw=point[3]; pitch=pad.pitch=point[4];
                        if(current!=null)current.drewPause=false;
                    }
                    String message=ok ? (action==0?"Đã lưu vị trí":action==1?"Đã về điểm đã lưu":"Đã về điểm xuất phát")
                        : (action==0?"Không lưu được vị trí":"Chưa có điểm lưu hợp lệ");
                    runOnUiThread(()->Toast.makeText(this,message,Toast.LENGTH_SHORT).show());
                });
            }).setNegativeButton("Đóng",null).show();
    }
    private void runChecks(){
        String[] names={"Phép biến đổi 2D và góc quay","Văn bản và đường dẫn UTF-8",
            "Đọc và ghi cấu hình trong bộ nhớ","Định danh tài nguyên","Đọc hai shader SPIR-V của bản thử","NBT và kiểm tra GZIP","Đọc ZIP nén Deflate"};
        int mask;
        try {
            System.loadLibrary("falcon");
            mask=checkComponents();
        } catch(LinkageError error){
            new AlertDialog.Builder(this).setTitle("Không tải được thư viện ARM64")
                .setMessage(error.getMessage()).setPositiveButton("Đóng",null).show();
            return;
        }
        StringBuilder report=new StringBuilder("Falcon Android 0.9.0-alpha.3 · arm64-v8a\n");
        report.append(Build.MODEL).append(" · Android ").append(Build.VERSION.RELEASE).append("\n");
        long rss=residentBytes();
        if(rss>0)report.append("RAM thường trú (RSS) · ").append(rss/1048576).append(" MiB\n");
        if(!gpu.isEmpty())report.append(gpu).append("\n");
        report.append("\n");
        for(int i=0;i<names.length;i++){
            report.append((mask&(1<<i))!=0?"✓  ":"✗  ").append(names[i]).append("\n");
        }
        report.append("\nChỉ kiểm tra 7 thành phần C++ trong APK. Chưa kiểm tra toàn bộ game.");
        new AlertDialog.Builder(this)
            .setTitle("Kiểm tra ARM64 · "+Integer.bitCount(mask)+"/7")
            .setMessage(report.toString())
            .setNeutralButton("Sao chép",(d,w)->{
                android.content.ClipboardManager clipboard=getSystemService(android.content.ClipboardManager.class);
                if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Falcon ARM64",report.toString()));
            })
            .setPositiveButton("Đóng",null).show();
    }
    private void about() {
        new AlertDialog.Builder(this).setTitle("Falcon Android   /   0.9.0-alpha.3")
            .setMessage("Bản thử đồ họa Vulkan cho Android ARM64. Dùng cần ảo để bay và vuốt màn hình để nhìn quanh. Nút FPS đổi giới hạn tốc độ khung hình.\n\nChưa hỗ trợ mở thế giới hoặc kết nối máy chủ.\n\nMã nguồn Apache 2.0 · Dựa trên itarqos5/Falcon.\n"+gpu)
            .setPositiveButton("Đóng",null)
            .setNegativeButton("Kiểm tra ARM64",(d,w)->runChecks())
            .setNeutralButton("Mã nguồn",(d,w)->{
                try { startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://github.com/taodaivn2009-sudo/falcon-android"))); }
                catch(android.content.ActivityNotFoundException e){
                    Toast.makeText(this,"Chưa có trình duyệt",Toast.LENGTH_SHORT).show();
                }
            }).show();
    }
    private void raceIntro(){
        long best=getPreferences(0).getLong("best8",0);
        new AlertDialog.Builder(this).setTitle("Đua qua 8 vòng")
            .setMessage("Bay xuyên tâm vòng sáng theo thứ tự. Theo mũi tên để chỉnh hướng. Nếu lỡ vòng, bạn có thể bay ngược lại.\n\nĐồng hồ chạy khi bắt đầu. Tạm dừng sẽ dừng tính giờ."+
                (best>0?"\n\nKỷ lục · "+seconds(best):""))
            .setPositiveButton("Bắt đầu",(d,w)->startRace()).setNegativeButton("Hủy",null).show();
    }
    private String seconds(long ns){return String.format(java.util.Locale.US,"%.2f s",ns/1e9);}
    private void startRace(){
        Course next=new Course();
        hud.setText("1/8   ↑ 15 m");
        render.post(()->{
            x=z=0; altitude=10;
            yaw=pad.yaw=pitch=pad.pitch=0;
            course=next;
        });
        showScene(true);
        position.setVisibility(View.GONE);
        hud.setVisibility(View.VISIBLE);
    }
    private void finishRace(Course run){
        if(course!=run||!exploring||isFinishing()||isDestroyed())return;
        long best=getPreferences(0).getLong("best8",Long.MAX_VALUE);
        boolean record=run.elapsed<best;
        if(record)getPreferences(0).edit().putLong("best8",run.elapsed).apply();
        showScene(false);
        new AlertDialog.Builder(this).setTitle(record?"Kỷ lục mới!":"Hoàn thành 8 vòng")
            .setMessage("Thời gian · "+seconds(run.elapsed)+"\nKỷ lục · "+seconds(Math.min(best,run.elapsed)))
            .setPositiveButton("Đua lại",(d,w)->startRace()).setNegativeButton("Menu",null).show();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(exploring&&!pad.editing&&!paused){
            int bit;
            switch(event.getKeyCode()){
                case KeyEvent.KEYCODE_SPACE:bit=2;break;
                case KeyEvent.KEYCODE_SHIFT_LEFT:bit=4;break;
                case KeyEvent.KEYCODE_CTRL_LEFT:bit=8;break;
                case KeyEvent.KEYCODE_W:bit=16;break;
                case KeyEvent.KEYCODE_A:bit=32;break;
                case KeyEvent.KEYCODE_S:bit=64;break;
                case KeyEvent.KEYCODE_D:bit=128;break;
                default:return super.dispatchKeyEvent(event);
            }
            if(event.getAction()==KeyEvent.ACTION_DOWN)physical|=bit;
            else physical&=~bit;
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    private void showScene(boolean show) {
        physical=0;
        if(!show){
            pad.walking=false;
            position.setText("Vị trí");
            course=null;
            render.post(()->{
                if(walkMap!=null||terrain3D!=null){pad.yaw=yaw;pad.pitch=pitch;}
                walkMap=null;terrain3D=null;course=null;
            });
        }
        position.setVisibility(View.VISIBLE);
        hud.setVisibility(View.GONE);
        pad.release();
        pad.setVisibility(show?View.VISIBLE:View.GONE);
        aboutButton.setVisibility(show?View.GONE:View.VISIBLE);
        exploring=show;
        menu.setVisibility(show?View.GONE:View.VISIBLE);
        editor.setVisibility(show&&pad.editing?View.VISIBLE:View.GONE);
        if(!show&&library.previewing())library.finish(false);
        boolean preview=library.previewing();
        previewBar.setVisibility(preview?View.VISIBLE:View.GONE);
        controls.setVisibility(show&&!preview&&!pad.editing?View.VISIBLE:View.GONE);
        fps.setVisibility(show&&!preview&&!pad.editing?View.VISIBLE:View.GONE);
        if(show) Toast.makeText(this,preview?"Xem thử · Vuốt để nhìn quanh":pad.editing?"Kéo nút để di chuyển · Chạm để chọn":pad.walking?"Vuốt để nhìn · Nhảy để vượt bậc · Đèn để chiếu sáng":"Giữ Lên hoặc Xuống để đổi độ cao",Toast.LENGTH_SHORT).show();
        else {mode.setEnabled(true);paused=false;toggle.setText("Tạm dừng");}
    }
    @Override public void onBackPressed(){
        if(library.previewing())endPreview(false); else if(pad.editing)finishEdit(false); else if(exploring)showScene(false); else super.onBackPressed();
    }

    // Only this worker touches the upstream singleton, including teardown.
    private class Loop implements Runnable {
        final int id;
        final Surface target;
        boolean loaded;
        long last, since;
        int count;
        float lighting=night;
        boolean drewPause;
        Region uploaded;
        byte[] loadedWalk;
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
                        reliefButton.setEnabled(true);race.setEnabled(true);play.setEnabled(true);play.setAlpha(1);
                    });
                    since=last=now;
                }
                boolean frozen=paused;
                if(frozen && drewPause){
                    since=last=now;
                    count=0;
                    render.postDelayed(this,80);
                    return;
                }
                drewPause=frozen;
                float dt=frozen?0:Math.min(.1f,(now-last)*1e-9f);
                time+=dt;
                boolean world=exploring;

                Course run=course;
                byte[] walking=world?walkMap:null;
                if(walking==null)loadedWalk=null;
                Region terrain=world?terrain3D:null;
                if(terrain==null)uploaded=null;
                if(walking==null&&terrain==null&&world&&!(run!=null&&run.done())){
                    float ox=x,oy=altitude,oz=z;
                    float blend=smooth?1-(float)Math.exp(-dt*22):1;
                    yaw+=(pad.yaw-yaw)*blend;
                    pitch+=(pad.pitch-pitch)*blend;
                    int keys=pad.held|physical;
                    altitude=Math.max(6.5f,Math.min(16f,altitude+dt*4*((keys>>1&1)-(keys>>2&1))));
                    float side=pad.strafe+(keys>>7&1)-(keys>>5&1);
                    float ahead=pad.forward+(keys>>4&1)-(keys>>6&1);
                    float step=dt*((keys&8)!=0?12:6)/Math.max(1f,(float)Math.hypot(side,ahead));
                    float c=(float)Math.cos(yaw),s=(float)Math.sin(yaw);
                    x+=step*(side*c+ahead*s);
                    z+=step*(ahead*c-side*s);
                    if(run!=null&&!frozen){
                        boolean hit=run.move(ox,oy,oz,x,altitude,z,now-last);
                        if(run.done())runOnUiThread(()->finishRace(run));
                        else if(hit||now-run.lastHud>100000000L){
                            run.lastHud=now;
                            String hint=run.hud(x,altitude,z,yaw);
                            runOnUiThread(()->{if(course==run)hud.setText(hint);});
                        }
                    }
                }
                last=now;
                lighting+=(night-lighting)*.14f;
                float[] gate=world&&run!=null&&!run.done()?run.target():null;
                if(walking!=null){
                    int keys=pad.held|physical;
                    float side=pad.strafe+(keys>>7&1)-(keys>>5&1);
                    float ahead=pad.forward+(keys>>4&1)-(keys>>6&1);
                    walkFrame(loadedWalk==walking?null:walking,time,lighting,pad.yaw,pad.pitch,dt,side,ahead,keys,resetWalk);
                    resetWalk=false;loadedWalk=walking;
                }else if(terrain!=null){
                    int buttons=pad.held|physical;
                    float strafe=pad.strafe+(buttons>>7&1)-(buttons>>5&1);
                    float forward=pad.forward+(buttons>>4&1)-(buttons>>6&1);
                    reliefFrame(uploaded==terrain?null:terrain.heights,time,lighting,pad.yaw,pad.pitch,dt,strafe,forward,buttons,camera);
                    uploaded=terrain;
                }else frame(time,world?yaw:0,lighting,x,z,pitch,world,altitude,library.materials,gate==null?0:gate[0],gate==null?0:gate[1],gate==null?0:gate[2]);
                count++;
                if(now-since>=1000000000L){
                    String value=Math.round(count*1e9/(now-since))+" FPS";
                    runOnUiThread(()->{if(id==generation)fps.setText(value);});
                    count=0;since=now;
                }
                long delay=1000000000L/(world?cap:Math.min(30,cap))-(SystemClock.elapsedRealtimeNanos()-now);
                render.postDelayed(this,Math.max(0,(delay+500000)/1000000));
            } catch(RuntimeException|LinkageError error){
                runOnUiThread(()->{
                    if(id!=generation)return;
                    showScene(false);reliefButton.setEnabled(false);race.setEnabled(false);play.setEnabled(false);play.setAlpha(.5f);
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
    @Override protected void onPause(){active=false;physical=0;pad.release();end();super.onPause();}
    @Override protected void onDestroy(){end();thread.quitSafely();super.onDestroy();}
}
