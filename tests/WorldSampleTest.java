package org.community.falcon;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

public class WorldSampleTest {
    public static void main(String[] args)throws Exception{
        byte[] bytes=Files.readAllBytes(Paths.get("examples/inspection/Falcon-Demo-level.dat"));
        String report=new String(Main.worldInfo(bytes),"UTF-8");
        assert report.contains("Quần đảo thử nghiệm") && report.contains("-1234567890123456");
        for(int i=0;i<bytes.length;i++)assert Main.worldInfo(Arrays.copyOf(bytes,i))==null;
        System.out.println(report);
        System.out.println("PASS sample and "+bytes.length+" truncated inputs");
    }
}
