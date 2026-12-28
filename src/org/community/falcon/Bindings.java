package org.community.falcon;

import org.json.*;

// Layout units are ten-thousandths of the available travel, as in Zalith 2.
final class Bindings {
    static final String[] LABEL={"Cần ảo","Lên","Xuống","Nhanh","W","A","S","D"};
    static final String[] KEY={"","SPACE","LEFT_SHIFT","LEFT_CONTROL","W","A","S","D"};
    final int[] x={850,9200,8100,9100,4100,3200,4100,5000};
    final int[] y={8100,8200,8200,5650,5900,8100,8100,8100};
    final int[] size={3300,1650,1650,1650,1500,1500,1500,1500};
    final boolean[] visible={true,true,true,true,false,false,false,false};
    static int limit(int n,int min,int max){return Math.max(min,Math.min(max,n));}
    void set(int i,int px,int py,int diameter) {
        x[i]=limit(px,0,10000);
        y[i]=limit(py,0,10000);
        size[i]=i==0?limit(diameter,1600,5500):limit(diameter,1100,2600);
        visible[i]=true;
    }
    private boolean read(int i,JSONObject b,int diameter){
        JSONObject pos=b.optJSONObject("position");
        if(pos==null||diameter<=0||diameter>10000)return false;
        int px=pos.optInt("x",-1),py=pos.optInt("y",-1);
        if(px<0||py<0||px>10000||py>10000)return false;
        set(i,px,py,diameter);
        return true;
    }
    int merge(String json) throws JSONException {
        JSONArray layers=new JSONObject(json).getJSONArray("layers");
        boolean[] found=new boolean[KEY.length];
        int count=0;
        for(int i=0;i<layers.length();i++){
            JSONObject layer=layers.optJSONObject(i);
            if(layer==null||layer.optBoolean("hide"))continue;
            JSONArray sticks=layer.optJSONArray("joystickButtons");
            if(sticks!=null&&!found[0]){
                for(int j=0;j<sticks.length();j++){
                    JSONObject b=sticks.optJSONObject(j);
                    if(b!=null&&read(0,b,b.optInt("sizePercentage"))){
                        found[0]=true;count++;break;
                    }
                }
            }
            JSONArray buttons=layer.optJSONArray("normalButtons");
            if(buttons==null)continue;
            for(int j=0;j<buttons.length();j++){
                JSONObject b=buttons.optJSONObject(j);
                if(b==null)continue;
                JSONArray events=b.optJSONArray("clickEvents");
                if(events==null||events.length()!=1)continue;
                JSONObject e=events.optJSONObject(0);
                if(e==null||!"key".equals(e.optString("type")))continue;
                JSONObject sz=b.optJSONObject("buttonSize");
                int diameter=1650;
                if(sz!=null&&"percentage".equals(sz.optString("type"))&&
                    "screen_height".equals(sz.optString("heightReference")))
                    diameter=sz.optInt("heightPercentage",1650);
                for(int k=1;k<KEY.length;k++){
                    if(!found[k]&&("GLFW_KEY_"+KEY[k]).equals(e.optString("key"))&&read(k,b,diameter)){
                        found[k]=true;count++;break;
                    }
                }
            }
        }
        if(count==0)throw new JSONException("Unsupported layout");
        return count;
    }
}
