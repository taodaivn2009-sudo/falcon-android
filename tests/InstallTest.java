package org.community.falcon;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.zip.*;
import org.json.JSONObject;

public class InstallTest {
    private static byte[] zip(Object... pairs)throws Exception{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(b)){
            for(int i=0;i<pairs.length;i+=2){
                z.putNextEntry(new ZipEntry((String)pairs[i]));
                z.write((byte[])pairs[i+1]);
            }
        }
        return b.toByteArray();
    }
    private static JSONObject spec(byte[] data,String field)throws Exception{
        StringBuilder hash=new StringBuilder();
        for(byte v:MessageDigest.getInstance("SHA-1").digest(data))hash.append(String.format("%02x",v));
        return new JSONObject().put(field,hash.toString()).put("size",data.length);
    }
    private static byte[] client(String id,String key)throws Exception{
        return zip("version.json",new JSONObject().put("id",id).put("world_version",1)
            .put("protocol_version",777).toString().getBytes(),
            "assets/minecraft/"+key,new byte[]{1},"data/minecraft/demo",new byte[]{2},
            "ignored.class",new byte[]{3});
    }
    private static byte[] bundle(byte[] jar,boolean broken)throws Exception{
        byte[] obj={5,6};
        JSONObject item=spec(obj,"hash");
        String hash=item.getString("hash");
        byte[] index=new JSONObject().put("objects",new JSONObject().put("minecraft/demo",item)).toString().getBytes();
        byte[] descriptor=new JSONObject().put("id","26.4").put("downloads",new JSONObject().put("client",spec(jar,"sha1")))
            .put("assetIndex",spec(index,"sha1").put("id","test")).toString().getBytes();
        return zip("versions/26.4/26.4.json",descriptor,"versions/26.4/26.4.jar",jar,
            "assets/indexes/test.json",index,"assets/objects/"+hash.substring(0,2)+"/"+hash,broken?new byte[]{4,5}:obj);
    }
    static void worldTest()throws Exception{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        DataOutputStream d=new DataOutputStream(buf);
        d.writeByte(10);d.writeUTF("");
        d.writeByte(10);d.writeUTF("Data");
        d.writeByte(8);d.writeUTF("LevelName");d.writeUTF("Đảo xanh");
        d.writeByte(3);d.writeUTF("DataVersion");d.writeInt(123);
        d.writeByte(3);d.writeUTF("GameType");d.writeInt(1);
        d.writeByte(10);d.writeUTF("Version");
        d.writeByte(8);d.writeUTF("Name");d.writeUTF("26.4");d.writeByte(0);
        d.writeByte(10);d.writeUTF("WorldGenSettings");
        d.writeByte(4);d.writeUTF("seed");d.writeLong(Long.MIN_VALUE);
        d.writeByte(0);d.writeByte(0);d.writeByte(0);
        byte[] raw=buf.toByteArray();
        buf.reset();
        try(GZIPOutputStream gz=new GZIPOutputStream(buf)){gz.write(raw);}
        byte[] zipped=buf.toByteArray();
        for(byte[] b:new byte[][]{raw,zipped}){
            String report=new String(Main.worldInfo(b),"UTF-8");
            assert report.contains("Đảo xanh")&&report.contains("26.4")&&report.contains("Sáng tạo");
            assert report.contains(Long.toString(Long.MIN_VALUE))&&report.contains("123");
        }
        zipped[zipped.length-8]^=1;
        assert Main.worldInfo(zipped)==null;
        assert Main.worldInfo(new byte[]{10,0,0,0})==null;
        System.out.println("PASS level.dat NBT, gzip, UTF-8, signed 64-bit seed, invalid CRC and missing Data");
    }
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory(Paths.get("build"),"import").toFile();
        byte[] jar=client("26.4","lang/en_us.json");
        LocalInstall.Reader reader=path->{
            try(InputStream in=new FileInputStream(path)){return JarInfo.read(in,dir).getBytes("UTF-8");}
        };
        if(args.length>0)reader=path->(byte[])Class.forName("org.community.falcon.Main")
            .getDeclaredMethod("nativeMetadata",String.class).invoke(null,path);
        LocalInstall store=new LocalInstall(dir,reader,msg->{});
        store.install(new ByteArrayInputStream(jar),false);
        assert store.status().contains("Thiếu");
        String first=store.install(new ByteArrayInputStream(bundle(jar,false)),true);
        assert first.contains("đối chiếu 1");
        for(byte[] bad:new byte[][]{client("26.3","base"),client("26.4","../../escape"),bundle(jar,true),new byte[]{1}}){
            try{store.install(new ByteArrayInputStream(bad),bad.length>jar.length*2);throw new AssertionError();}
            catch(IOException expected){}
            assert first.equals(store.status());
        }
        File active=new File(dir,"falcon-26.4/b");
        assert !new File(active,"ignored.class").exists();
        assert Files.readAllBytes(new File(active,"assets/minecraft/demo").toPath())[0]==5;
        assert new File(active,"data/minecraft/demo").isFile();
        if(args.length>0){
            assert Main.probeResources(active.getAbsolutePath())==1;
            assert store.inspect(Main::probeResources).contains("1/1");
            Path obj=new File(active,"assets/minecraft/demo").toPath();
            Files.write(obj,new byte[]{6,5});
            assert store.inspect(Main::probeResources).contains("0/1");
            Files.delete(obj);
            assert store.inspect(Main::probeResources).contains("Lỗi đầu tiên · minecraft/demo");
            System.out.println("PASS native resource source, post-install verification, changed and missing object");
            worldTest();
        }
        System.out.println("PASS JAR + indexed ZIP, version, paths, bad digest, damaged ZIP, rollback, class exclusion");
    }
}
