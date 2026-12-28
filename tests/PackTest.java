package org.community.falcon;

import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import org.json.JSONException;

public class PackTest {
    private static byte[] zip(String entry,byte[] data,boolean extra) throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(out)){
            zip.putNextEntry(new ZipEntry(entry));zip.write(data);
            if(extra)zip.putNextEntry(new ZipEntry("other.txt"));
        }
        return out.toByteArray();
    }
    private static void reject(byte[] data)throws Exception{
        try{ScenePack.load(new ByteArrayInputStream(data));throw new AssertionError("Bad input accepted");}
        catch(IOException|JSONException expected){}
    }
    public static void main(String[] args)throws Exception{
        for(String id:new String[]{"aurora","ember"}){
            byte[] raw=Files.readAllBytes(Paths.get("packs/"+id+".json"));
            ScenePack p=ScenePack.load(new ByteArrayInputStream(raw));
            ScenePack q=ScenePack.load(new ByteArrayInputStream(zip("falcon.json",raw,false)));
            if(!java.util.Arrays.equals(p.words,q.words)||!p.name.equals(new ScenePack(p.json).name))
                throw new AssertionError("Round trip failed");
            if(id.equals("aurora")&&(p.words[0]!=0x34317c||p.words[8]!=0x98887888))
                throw new AssertionError("Wrong material order");
            reject(zip("../falcon.json",raw,false));
            reject(zip("falcon.json",raw,true));
            reject(zip("falcon.json",new byte[17000],false));
            reject(new byte[65537]);
            reject(p.json.replace("#","!").getBytes("UTF-8"));
            reject((p.json+" trailing").getBytes("UTF-8"));
            reject("{}".getBytes("UTF-8"));
            try(DataOutputStream out=new DataOutputStream(new FileOutputStream("build/"+id+".bin"))){
                for(int word:p.words)out.writeInt(Integer.reverseBytes(word));
            }
            System.out.println("PASS "+p.name+" JSON, ZIP, round trip and invalid inputs");
        }
    }
}
