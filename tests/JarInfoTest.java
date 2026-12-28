package org.community.falcon;
import java.io.*;
import java.util.zip.*;
public class JarInfoTest {
    static ByteArrayInputStream sample(String name,int size)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(out)){
            zip.putNextEntry(new ZipEntry(name));
            zip.write(new byte[size]);
        }
        return new ByteArrayInputStream(out.toByteArray());
    }
    public static void main(String[] args)throws Exception{
        File cache=java.nio.file.Files.createTempDirectory(new File("build").toPath(),"check").toFile();
        assert JarInfo.read(sample("version.json",11),cache).length()==11;
        for(InputStream in:new InputStream[]{sample("wrong",2),sample("version.json",65537),new ByteArrayInputStream(new byte[5])}){
            try{JarInfo.read(in,cache);throw new AssertionError();}
            catch(IOException expected){}
        }
        assert cache.delete();
        System.out.println("PASS JAR member, missing, oversized, malformed and cleanup");
    }
}
