package org.community.falcon;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class RegionTest {
    private static int elevation(int x,int z){
        double a=(x-256)/180.,b=(z-256)/180.;
        double r=Math.hypot(a,b),theta=Math.atan2(b,a);
        double ridge=r-.63+.14*Math.cos(3*theta)+.04*Math.sin(9*theta);
        return (int)(-15+11*Math.sin(x*.06)*Math.cos(z*.043)+
                170*Math.exp(-ridge*ridge*24)*(1+.22*Math.sin(theta*5))+
                80*Math.exp(-r*r*30));
    }
    static byte[] make()throws Exception{
        byte[] region=new byte[1026*4096];
        for(int k=0;k<1024;k++){
            int cx=k%32,cz=k/32;
            int method=1+k%3;
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            OutputStream stream=method==1?new GZIPOutputStream(out):method==2?new DeflaterOutputStream(out):out;
            try(DataOutputStream d=new DataOutputStream(stream)){
                d.writeByte(10);d.writeUTF("");
                for(String key:new String[]{"xPos","zPos","yPos"}){
                    d.writeByte(3);d.writeUTF(key);
                    d.writeInt(key.equals("xPos")?cx-32:key.equals("zPos")?cz+32:-4);
                }
                d.writeByte(10);d.writeUTF("Heightmaps");
                d.writeByte(12);d.writeUTF("WORLD_SURFACE");d.writeInt(37);
                for(int i=0;i<37;i++){
                    long word=0;
                    for(int j=0;j<7;j++){
                        int p=i*7+j;
                        if(p<256)word|=(long)(elevation(cx*16+p%16,cz*16+p/16)+65)<<(9*j);
                    }
                    d.writeLong(word);
                }
                d.writeByte(0);d.writeByte(0);
            }
            int pos=(k+2)*4096;
            java.nio.ByteBuffer bb=java.nio.ByteBuffer.wrap(region);
            bb.putInt(4*k,(k+2)*256+1);
            bb.putInt(pos,out.size()+1);
            region[pos+4]=(byte)method;
            System.arraycopy(out.toByteArray(),0,region,pos+5,out.size());
        }
        return region;
    }
    static Region read(byte[] b,File tmp)throws Exception{
        return Region.read(new ByteArrayInputStream(b),tmp);
    }
    static void checkVolume(byte[] bytes,File tmp)throws Exception{
        // Chunk 16,16 has its own gzip payload in this synthetic region.
        int slot=16*32+16,pos=(slot+2)*4096;
        java.nio.ByteBuffer header=java.nio.ByteBuffer.wrap(bytes);
        int length=header.getInt(pos)-1;
        ByteArrayOutputStream payload=new ByteArrayOutputStream();
        try(InputStream in=new GZIPInputStream(new ByteArrayInputStream(bytes,pos+5,length))){
            int n;while((n=in.read())!=-1)payload.write(n);
        }
        byte[] old=payload.toByteArray();
        payload.reset();
        payload.write(old,0,old.length-1);
        DataOutputStream d=new DataOutputStream(payload);
        d.writeByte(9);d.writeUTF("sections");d.writeByte(10);d.writeInt(1);
        d.writeByte(1);d.writeUTF("Y");d.writeByte(4);
        d.writeByte(10);d.writeUTF("block_states");
        d.writeByte(9);d.writeUTF("palette");d.writeByte(10);d.writeInt(2);
        for(String name:new String[]{"minecraft:air","test:basalt"}){
            d.writeByte(8);d.writeUTF("Name");d.writeUTF(name);d.writeByte(0);
        }
        d.writeByte(12);d.writeUTF("data");d.writeInt(256);
        for(int i=0;i<256;i++)d.writeLong(i<16?0x1111111111111111L:i==33?0x10L:0L);
        d.writeByte(0);d.writeByte(0);d.writeByte(0);
        byte[] raw=payload.toByteArray();
        header.putInt(pos,raw.length+1);bytes[pos+4]=3;
        System.arraycopy(raw,0,bytes,pos+5,raw.length);
        Region r=Region.read(new ByteArrayInputStream(bytes),tmp,true);
        int y=64-(elevation(256,256)-23);
        int base=(y*48+16)*48+16;
        assert r.volume[base]==1&&r.volume[base+48*48]==0;
        assert r.volume[base+2*48*48+49]==1;
        int count=0;
        for(byte cell:r.volume)count+=cell;
        assert count==257;
        System.out.println("PASS 3D chunk section: 257 occupied cells, air gap and isolated voxel");
    }
    public static void main(String[] args)throws Exception{
        Class.forName("org.community.falcon.Main");
        File tmp=Files.createTempDirectory(Paths.get("build"),"map").toFile();
        byte[] bytes=make();
        Region map=read(bytes,tmp);
        assert map.good==1024&&map.skipped==0&&map.baseX==-512&&map.baseZ==512;
        for(int i=0;i<512*512;i++)assert map.heights[i]==elevation(i%512,i/512);
        System.out.println("PASS 1024 chunks, 262144 heights, negative X, raw/zlib/gzip, Y "+map.min+".."+map.max);
        if(args.length>0){
            Files.write(Paths.get("build/Falcon-Demo.mca"),bytes);
            try(DataOutputStream out=new DataOutputStream(new FileOutputStream("build/demo.i32"))){
                for(int h:map.heights)out.writeInt(Integer.reverseBytes(h));
            }
            try(DataOutputStream out=new DataOutputStream(new FileOutputStream("build/map.argb"))){
                for(int color:map.colors())out.writeInt(color);
            }
        }
        checkVolume(bytes.clone(),tmp);
        Arrays.fill(bytes,0,4,(byte)0);
        bytes[3*4096+4]=4;
        bytes[4*4096]=127;
        bytes[12]=127;
        map=read(bytes,tmp);
        assert map.good==1020&&map.skipped==3&&map.heights[0]==Region.EMPTY;
        assert map.colors()[0]==0xff121c2c;
        for(byte[] bad:new byte[][]{new byte[8192],new byte[8200],new byte[10]}){
            try{read(bad,tmp);throw new AssertionError();}catch(IOException expected){}
        }
        InputStream endless=new InputStream(){
            @Override public int read(){return 0;}
            @Override public int read(byte[] b,int off,int len){return len;}
        };
        try{Region.read(endless,tmp);throw new AssertionError();}
        catch(IOException error){assert error.getMessage().contains("64 MiB");}
        Thread.currentThread().interrupt();
        try{Region.read(endless,tmp);throw new AssertionError();}
        catch(InterruptedIOException expected){Thread.interrupted();}
        assert tmp.delete();
        System.out.println("PASS 64 MiB cap, cancellation, temporary file cleanup");
        System.out.println("PASS missing, unsupported, invalid length, invalid offset, truncated files and cache cleanup");
    }
}
