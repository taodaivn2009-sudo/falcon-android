package org.community.falcon;

import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import org.json.JSONObject;

public class ProfileTest {
    public static void main(String[] args)throws Exception{
        Path path=Paths.get("build",Java264.NAME);
        Files.write(path,Java264.profile());
        try(ZipFile zip=new ZipFile(path.toFile())){
            assert zip.size()==1;
            ZipEntry index=zip.getEntry("modrinth.index.json");
            try(DataInputStream in=new DataInputStream(zip.getInputStream(index))){
                byte[] raw=new byte[(int)index.getSize()];
                in.readFully(raw);
                JSONObject j=new JSONObject(new String(raw,"UTF-8"));
                assert j.getInt("formatVersion")==1;
                assert j.getString("game").equals("minecraft");
                assert j.getJSONArray("files").length()==0;
                assert j.getJSONObject("dependencies").length()==1;
                assert j.getJSONObject("dependencies").getString("minecraft").equals("26.4");
            }
        }
        assert !Java264.matches(path.toFile());
        System.out.println("PASS 26.4 profile, single manifest, no bundled game or mods");
        if(args.length>0){
            File descriptor=new File(args[0]);
            assert Java264.digest(descriptor).equals("939140a66838424aa7b3e2e2457bdfba2577f29c");
            JSONObject v=new JSONObject(new String(Files.readAllBytes(descriptor.toPath()),"UTF-8"));
            JSONObject c=v.getJSONObject("downloads").getJSONObject("client");
            assert v.getString("id").equals("26.4")&&v.getJSONObject("javaVersion").getInt("majorVersion")==25;
            assert c.getLong("size")==Java264.SIZE&&c.getString("sha1").equals(Java264.CLIENT);
            assert v.getJSONObject("assetIndex").getString("sha1").equals(Java264.INDEX);
            System.out.println("PASS official descriptor: Java 25, 26.4 client length and digest, asset index digest");
        }
    }
}
