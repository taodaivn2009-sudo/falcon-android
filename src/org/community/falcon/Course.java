package org.community.falcon;

final class Course {
    private static final float[][] ROUTE={
        {0,10,15},{5,11,32},{12,14,49},{6,12,65},
        {-3,9,82},{-9,12,98},{-4,14,114},{3,10,132}
    };
    int passed;
    long elapsed;
    long lastHud;
    boolean done(){return passed==ROUTE.length;}
    float[] target(){return ROUTE[passed];}

    // Intersect the whole movement segment with the ring plane in either direction.
    boolean move(float x,float y,float z,float nx,float ny,float nz,long nanos){
        if(done())return false;
        elapsed+=nanos;
        float[] g=target();
        if(nz==z)return false;
        float t=(g[2]-z)/(nz-z);
        if(t<=0 || t>1)return false;
        float dx=x+t*(nx-x)-g[0], dy=y+t*(ny-y)-g[1];
        if(dx*dx+dy*dy>2.25f*2.25f)return false;
        passed++;
        return true;
    }
    String hud(float x,float y,float z,float yaw){
        float[] g=target();
        double angle=Math.atan2(g[0]-x,g[2]-z)-yaw;
        angle=Math.atan2(Math.sin(angle),Math.cos(angle));
        String turn=Math.abs(angle)>2.7?"↶":Math.abs(angle)<.12?"↑":angle>0?"→":"←";
        String lift=Math.abs(g[1]-y)<1.3?"":g[1]>y?"  Lên":"  Xuống";
        return (passed+1)+"/"+ROUTE.length+"   "+turn+" "+Math.round(Math.hypot(g[0]-x,g[2]-z))+" m"+lift+"   ·   "+elapsed/1000000000L+" s";
    }
}
