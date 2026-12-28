package org.community.falcon;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import org.json.JSONObject;

// Private, offline import. Only copy assets and data, never classes, accounts or saves.
final class LocalInstall {
    interface Reader { byte[] metadata(String file)throws Exception; }
    interface Progress { void show(String message); }
    static final String ID="26.4", BASE="versions/"+ID+"/"+ID;
    private final File root;
    private final Reader reader;
    private final Progress progress;
    private final byte[] buf=new byte[65536];
    private long remaining=1536L<<20;
    private int files;

    LocalInstall(File storage,Reader reader,Progress progress){
        root=new File(storage,"falcon-26.4");
        this.reader=reader;
        this.progress=progress;
    }
    private static void require(boolean ok,String msg)throws IOException{
        if(!ok)throw new IOException(msg);
    }
    private static void remove(File f)throws IOException{
        File[] children=f.listFiles();
        if(children!=null)for(File child:children)remove(child);
        Files.deleteIfExists(f.toPath());
    }
    private File current()throws IOException{
        File pointer=new File(root,"active");
        if(!pointer.exists())return null;
        String id=new String(Files.readAllBytes(pointer.toPath()),"UTF-8");
        require(id.equals("a")||id.equals("b"),"Không đọc được trạng thái cài đặt");
        return new File(root,id);
    }
    String status()throws IOException{
        File dir=current();
        if(dir==null)return "Chưa nhập dữ liệu 26.4";
        return new String(Files.readAllBytes(new File(dir,"report").toPath()),"UTF-8");
    }
    private void transfer(InputStream in,OutputStream out,long max)throws IOException{
        int n;
        while((n=in.read(buf))!=-1){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Đã hủy");
            require((max-=n)>=0,"Vượt giới hạn dữ liệu");
            out.write(buf,0,n);
        }
    }
    private byte[] small(ZipFile z,String name,int limit)throws IOException{
        ZipEntry e=z.getEntry(name);
        require(e!=null,"Thiếu "+name);
        try(InputStream in=z.getInputStream(e)){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            transfer(in,out,limit);
            return out.toByteArray();
        }
    }
    private static JSONObject json(byte[] b)throws Exception{
        return new JSONObject(new String(b,"UTF-8"));
    }
    private static void verify(byte[] digest,long length,JSONObject spec)throws Exception{
        String key=spec.has("hash")?"hash":"sha1";
        StringBuilder hex=new StringBuilder();
        for(byte b:digest)hex.append(Integer.toHexString(256+(b&255)).substring(1));
        require(spec.getLong("size")==length && hex.toString().equalsIgnoreCase(spec.getString(key)),
                "Kích thước hoặc SHA-1 không khớp danh mục");
    }
    private static void safe(String name)throws IOException{
        require(name.length()<=512 && name.split("/",-1).length<=32 && name.matches("[a-zA-Z0-9_./+ -]+"),
                "Đường dẫn tài nguyên không hợp lệ");
        for(String part:name.split("/",-1))
            require(!part.isEmpty()&&!part.equals(".")&&!part.equals(".."),"Đường dẫn tài nguyên không an toàn");
    }
    private void extract(ZipFile zip,ZipEntry e,File out,JSONObject spec)throws Exception{
        require(e!=null&&!e.isDirectory(),"Thiếu tệp trong kho tài nguyên");
        require(++files<=90000,"Quá nhiều tệp");
        if(files%500==0)progress.show("Đã kiểm tra "+files+" tệp");
        File parent=out.getParentFile();
        require(parent.isDirectory()||parent.mkdirs(),"Không tạo được thư mục");
        CRC32 crc=new CRC32();
        MessageDigest sha=spec==null?null:MessageDigest.getInstance("SHA-1");
        try(InputStream in=zip.getInputStream(e);
            OutputStream raw=new FileOutputStream(out);
            CheckedOutputStream checked=new CheckedOutputStream(raw,crc)){
            transfer(in,sha==null?checked:new DigestOutputStream(checked,sha),Math.min(128L<<20,remaining));
        }
        long size=out.length();
        remaining-=size;
        require(e.getSize()==size&&crc.getValue()==e.getCrc(),"Tệp ZIP bị hỏng");
        if(sha!=null)verify(sha.digest(),size,spec);
    }
    private int[] client(File input,File dest)throws Exception{
        try(ZipFile jar=new ZipFile(input)){
            byte[] metadata=small(jar,"version.json",65536);
            require(Arrays.equals(metadata,reader.metadata(input.getAbsolutePath())),"Falcon không đọc được JAR");
            JSONObject v=json(metadata);
            require(ID.equals(v.getString("id"))&&v.getInt("protocol_version")==777,"Cần client 26.4 giao thức 777");
            int assets=0,data=0;
            Enumeration<? extends ZipEntry> entries=jar.entries();
            while(entries.hasMoreElements()){
                ZipEntry e=entries.nextElement();
                String name=e.getName();
                if(e.isDirectory()||!(name.startsWith("assets/")||name.startsWith("data/")))continue;
                safe(name);
                File out=new File(dest,name);
                require(!out.exists(),"Trùng tệp trong JAR");
                extract(jar,e,out,null);
                if(name.startsWith("assets/minecraft/"))assets++;
                if(name.startsWith("data/minecraft/"))data++;
            }
            require(assets>0&&data>0,"Thiếu assets hoặc data của client");
            Files.write(new File(dest,"version.json").toPath(),metadata);
            return new int[]{assets,data,v.getInt("world_version")};
        }
    }
    private int objects(ZipFile zip,JSONObject spec,File dest)throws Exception{
        String id=spec.getString("id");
        require(id.matches("[a-zA-Z0-9_-]{1,64}"),"Sai tên danh mục");
        byte[] index=small(zip,"assets/indexes/"+id+".json",8<<20);
        verify(MessageDigest.getInstance("SHA-1").digest(index),index.length,spec);
        JSONObject list=json(index).getJSONObject("objects");
        require(list.length()>0&&list.length()<=40000,"Danh mục trống hoặc quá lớn");
        Iterator<String> keys=list.keys();
        while(keys.hasNext()){
            String key=keys.next();
            safe(key);
            JSONObject item=list.getJSONObject(key);
            String hash=item.getString("hash");
            require(hash.matches("[0-9a-f]{40}"),"Mã tài nguyên không hợp lệ");
            ZipEntry e=zip.getEntry("assets/objects/"+hash.substring(0,2)+"/"+hash);
            require(e!=null,"Thiếu tài nguyên "+key);
            extract(zip,e,new File(dest,"assets/"+key),item);
        }
        Files.write(new File(dest,"asset-index.json").toPath(),index);
        return list.length();
    }
    interface Probe { int open(String path); }

    // Keep the read lock until the last file is closed, even during replacement.
    String inspect(Probe probe)throws Exception{
        synchronized(LocalInstall.class){
            File dir=current();
            require(dir!=null,"Chưa nhập dữ liệu. Chọn Nhập để thêm JAR hoặc ZIP.");
            JSONObject v=json(Files.readAllBytes(new File(dir,"version.json").toPath()));
            require(ID.equals(v.getString("id"))&&v.getInt("protocol_version")==777,"Phiên bản không khớp");
            int mask=probe.open(dir.getAbsolutePath());
            require(mask>=0,"Falcon không đọc được thư mục tài nguyên");
            StringBuilder report=new StringBuilder("26.4 · Giao thức 777 · DataVersion "+v.getInt("world_version"));
            String[] names={"Ngôn ngữ Anh","Ngôn ngữ Việt","Danh mục âm thanh"};
            for(int i=0;i<names.length;i++)report.append((mask&(1<<i))==0?"\n–  ":"\n✓  ").append(names[i]);
            File index=new File(dir,"asset-index.json");
            if(index.isFile()){
                require(index.length()<=8<<20,"Danh mục quá lớn");
                JSONObject items=json(Files.readAllBytes(index.toPath())).getJSONObject("objects");
                Iterator<String> keys=items.keys();
                int failed=0,count=0;
                String first="";
                MessageDigest digest=MessageDigest.getInstance("SHA-1");
                while(keys.hasNext()){
                    String key=keys.next();
                    safe(key);
                    File file=new File(dir,"assets/"+key);
                    JSONObject spec=items.getJSONObject(key);
                    digest.reset();
                    try{
                        require(file.length()==spec.getLong("size"),"Sai kích thước");
                        try(InputStream in=new FileInputStream(file)){
                            int n;
                            while((n=in.read(buf))!=-1)digest.update(buf,0,n);
                        }
                        verify(digest.digest(),file.length(),spec);
                    }catch(IOException error){if(failed++==0)first=key;}
                    if(++count%250==0)progress.show("Đã đọc "+count+"/"+items.length()+" mục");
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Đã hủy");
                }
                report.append("\nKho ngoài JAR · ").append(count-failed).append("/").append(count).append(" mục khớp");
                if(failed>0)report.append("\nLỗi đầu tiên · ").append(first);
            }else report.append("\nChưa có kho ngoài JAR");
            File data=new File(dir,"data/minecraft");
            String[] entries=data.list();
            report.append(entries!=null&&entries.length>0?"\n✓  Có data/minecraft":"\n–  Thiếu data/minecraft");
            return report.toString();
        }
    }
    String install(InputStream in,boolean bundle)throws Exception{
        synchronized(LocalInstall.class){
            require(root.isDirectory()||root.mkdirs(),"Không tạo được kho dữ liệu");
            File old=current();
            File next=new File(root,old!=null&&old.getName().equals("a")?"b":"a");
            remove(next);
            require(next.mkdir(),"Không tạo được vùng tạm");
            File source=new File(root,"import.tmp"),jar=new File(root,"client.tmp");
            boolean committed=false;
            files=0;
            remaining=1536L<<20;
            try{
                progress.show("Đang sao chép vào thư mục riêng…");
                try(OutputStream out=new FileOutputStream(source)){transfer(in,out,bundle?1536L<<20:128L<<20);}
                progress.show("Kiểm tra phiên bản và dữ liệu…");
                int[] counts;
                int extra=0;
                if(bundle){
                    try(ZipFile zip=new ZipFile(source)){
                        JSONObject v=json(small(zip,BASE+".json",8<<20));
                        require(ID.equals(v.getString("id")),"Sai phiên bản");
                        extract(zip,zip.getEntry(BASE+".jar"),jar,v.getJSONObject("downloads").getJSONObject("client"));
                        counts=client(jar,next);
                        extra=objects(zip,v.getJSONObject("assetIndex"),next);
                    }
                }else counts=client(source,next);
                boolean original=Java264.matches(bundle?jar:source);
                String stamp=original?"JAR khớp bản gốc Mojang":"JAR không khớp bản gốc Mojang";
                if(bundle)stamp+=Java264.INDEX.equals(Java264.digest(new File(next,"asset-index.json")))?
                    " · Danh mục khớp 26.4":" · Danh mục khác 26.4";
                String report="26.4 · Giao thức 777 · Dữ liệu thế giới "+counts[2]+
                    "\nJAR · "+counts[0]+" tệp assets, "+counts[1]+" tệp data"+
                    (bundle?"\nĐã đối chiếu "+extra+" mục trong danh mục":"\nThiếu danh mục và kho tài nguyên ngoài JAR")+"\n"+stamp;
                Files.write(new File(next,"report").toPath(),report.getBytes("UTF-8"));
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Đã hủy");
                File temp=new File(root,"pending");
                Files.write(temp.toPath(),next.getName().getBytes("UTF-8"));
                Files.move(temp.toPath(),new File(root,"active").toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                committed=true;
                return report;
            }finally{
                source.delete(); jar.delete();
                try{if(!committed)remove(next);else if(old!=null)remove(old);}catch(IOException ignored){}
            }
        }
    }
}
