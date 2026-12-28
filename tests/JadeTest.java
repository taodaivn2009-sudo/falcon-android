package org.community.falcon;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

public class JadeTest {
    public static void main(String[] args)throws Exception{
        Class.forName("org.community.falcon.Main");
        try(InputStream in=new FileInputStream("build/Falcon-Jade.mca")){
            Region r=Region.read(in,new File("build"),true);
            assert r.good==9 && r.skipped==0;
            int baseY=r.heights[256*512+256]-23;
            int stride=48*48;
            int floor=(3-baseY)*stride+24*48+24;
            assert r.volume[floor]==1;
            for(int dy=1;dy<7;dy++)assert r.volume[floor+dy*stride]==0;
            assert r.volume[floor+7*stride]==1;
            System.out.println("PASS Jade fixture: nine chunks, floor, open passage and arch roof");
        }
    }
}
