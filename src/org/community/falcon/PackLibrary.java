package org.community.falcon;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.json.JSONException;

final class PackLibrary {
    static final int PICK=51;
    private final Main host;
    private final SharedPreferences store;
    private final Map<String,ScenePack> packs=new LinkedHashMap<>();
    private String active, pending;
    private ScenePack candidate;
    private boolean busy;
    volatile int[] materials;

    PackLibrary(Main host){
        this.host=host;
        store=host.getSharedPreferences("scene_library",Context.MODE_PRIVATE);
        packs.put("default",null);
        for(String id:new String[]{"aurora","ember"}){
            try(InputStream in=host.getAssets().open(id+".json")){
                packs.put(id,ScenePack.load(in));
            }catch(Exception e){message("Không đọc được gói mẫu "+id);}
        }
        for(Map.Entry<String,?> e:store.getAll().entrySet()){
            if(e.getKey().startsWith("user.")&&e.getValue() instanceof String){
                try{packs.put(e.getKey(),new ScenePack((String)e.getValue()));}
                catch(JSONException invalid){store.edit().remove(e.getKey()).apply();}
            }
        }
        active=store.getString("active","default");
        if(!packs.containsKey(active))active="default";
        restore();
    }
    private void restore(){
        ScenePack p=packs.get(active);
        materials=p==null?null:p.words;
        pending=null;
        candidate=null;
    }
    boolean previewing(){return pending!=null;}
    private void message(String s){Toast.makeText(host,s,Toast.LENGTH_LONG).show();}
    private int dp(int n){return Math.round(n*host.getResources().getDisplayMetrics().density);}
    private static String title(ScenePack p){return p==null?"Quần đảo mặc định":p.name;}

    private void preview(String id,ScenePack pack){
        pending=id;
        candidate=pack;
        materials=pack==null?null:pack.words;
        host.previewPack(title(pack));
    }
    void finish(boolean apply){
        if(apply&&pending!=null){
            SharedPreferences.Editor change=store.edit();
            if(!packs.containsKey(pending)){
                packs.put(pending,candidate);
                change.putString(pending,candidate.json);
            }
            active=pending;
            change.putString("active",active).apply();
        }
        restore();
    }
    private void delete(String id){
        new AlertDialog.Builder(host).setTitle("Gỡ "+title(packs.get(id))+"?")
            .setMessage("Tệp gốc vẫn được giữ trên máy. Nếu gói đang dùng bị gỡ, ứng dụng sẽ dùng màu mặc định.")
            .setNegativeButton("Hủy",(d,w)->open())
            .setPositiveButton("Gỡ",(d,w)->{
                packs.remove(id);
                if(id.equals(active))active="default";
                store.edit().remove(id).putString("active",active).apply();
                restore();
                open();
            }).show();
    }
    void open(){
        if(busy){message("Đang đọc gói…");return;}
        ScrollView scroll=new ScrollView(host);
        LinearLayout list=new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(18),0,dp(18),0);
        scroll.addView(list);
        AlertDialog dialog=new AlertDialog.Builder(host)
            .setTitle("Tài nguyên · Chọn để xem thử")
            .setView(scroll)
            .setNegativeButton("Đóng",null)
            .setPositiveButton("Nhập JSON / ZIP",(d,w)->pick()).create();
        for(String id:packs.keySet()){
            ScenePack p=packs.get(id);
            LinearLayout row=new LinearLayout(host);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout card=new LinearLayout(host);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(12),dp(10),dp(12),dp(10));
            card.setMinimumHeight(dp(58));
            boolean selected=active.equals(id);
            card.setBackgroundColor(selected?0xff333852:0xff1c2034);
            TextView text=new TextView(host);
            text.setText((selected?"✓  ":"")+title(p));
            text.setTextColor(selected?0xffffbd84:Color.WHITE);
            text.setTextSize(16);
            card.addView(text);
            if(p!=null){
                LinearLayout strip=new LinearLayout(host);
                for(int i=0;i<8;i++){
                    View swatch=new View(host);
                    swatch.setBackgroundColor(0xff000000|p.words[i]);
                    strip.addView(swatch,new LinearLayout.LayoutParams(0,dp(9),1));
                }
                card.addView(strip);
            }
            card.setOnClickListener(v->{dialog.dismiss();preview(id,p);});
            row.addView(card,new LinearLayout.LayoutParams(0,-2,1));
            if(id.startsWith("user.")){
                Button remove=new Button(host);
                remove.setText("Gỡ");
                remove.setOnClickListener(v->{dialog.dismiss();delete(id);});
                row.addView(remove);
            }
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
            lp.topMargin=dp(6);
            list.addView(row,lp);
        }
        dialog.show();
    }
    private void pick(){
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try{host.startActivityForResult(picker,PICK);}
        catch(ActivityNotFoundException e){message("Thiếu trình chọn tệp");}
    }
    void read(Uri uri){
        if(busy||uri==null||!"content".equals(uri.getScheme()))return;
        busy=true;
        new Thread(()->{
            ScenePack loaded=null;
            try(InputStream in=host.getContentResolver().openInputStream(uri)){
                loaded=ScenePack.load(in);
            }catch(Exception|StackOverflowError invalid){loaded=null;}
            final ScenePack p=loaded;
            host.runOnUiThread(()->{
                busy=false;
                if(host.isDestroyed()||host.isFinishing())return;
                if(p==null){
                    message("Gói không hợp lệ. Chọn JSON Falcon tối đa 16 KiB hoặc ZIP chỉ chứa falcon.json.");
                    return;
                }
                if(!host.canPreview()){message("Hãy mở lại gói từ menu chính.");return;}
                int users=0;
                for(String id:packs.keySet()){
                    ScenePack other=packs.get(id);
                    if(other!=null&&java.util.Arrays.equals(p.words,other.words)){
                        preview(id,other);
                        return;
                    }
                    if(id.startsWith("user."))users++;
                }
                if(users>=16){message("Đã đủ 16 gói. Hãy gỡ một gói trước khi nhập thêm.");return;}
                preview("user."+UUID.randomUUID(),p);
            });
        },"Falcon pack import").start();
    }
}
