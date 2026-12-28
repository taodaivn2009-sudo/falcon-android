package org.community.falcon;

import java.io.FileOutputStream;
import java.util.zip.GZIPOutputStream;

public class DemoAsset {
    public static void main(String[] args) throws Exception {
        try(GZIPOutputStream out=new GZIPOutputStream(new FileOutputStream(args[0]))){
            out.write(RegionTest.make());
        }
    }
}
