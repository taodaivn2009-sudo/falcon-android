package org.community.falcon;

import java.io.*;
import java.util.Arrays;

final class Region {
    static final int EMPTY=Integer.MIN_VALUE;
    final int[] heights=new int[512*512];
    int baseX,baseZ,good,skipped,min=Integer.MAX_VALUE,max=EMPTY;
    private static native int[] chunk(byte[] data,int codec);

    static native byte[] slice(byte[] data,int codec,int base);
    final int[] records=new int[1024];
    byte[] volume;
    private void loadVolume(RandomAccessFile file)throws IOException{
        int center=-1,best=Integer.MAX_VALUE;
        for(int i=0;i<heights.length;i++){
            if(heights[i]==EMPTY)continue;
            int dx=i%512-256,dz=i/512-256;
            int score=dx*dx+dz*dz;
            if(score<best){best=score;center=i;}
        }
        int base=heights[center]-23;
        int left=center%512/16-1,top=center/512/16-1;
        volume=new byte[48*48*48];
        boolean solid=false;
        for(int z=0;z<3;z++)for(int x=0;x<3;x++){
            if(top+z<0||top+z>=32||left+x<0||left+x>=32)continue;
            int sector=records[(top+z)*32+left+x];
            if(sector==0)continue;
            file.seek(4096L*sector);
            int length=file.readInt(),codec=file.readUnsignedByte();
            byte[] raw=new byte[length-1];
            file.readFully(raw);
            byte[] part=slice(raw,codec,base);
            if(part==null)continue;
            for(int y=0;y<48;y++)for(int j=0;j<16;j++){
                int dest=(y*48+z*16+j)*48+x*16;
                System.arraycopy(part,(y*16+j)*16,volume,dest,16);
            }
        }
        for(int i=0;i<48*48&&!solid;i++){
            for(int y=47;y>=0;y--)if(volume[y*48*48+i]!=0){
                solid=y<45&&i%48>0&&i%48<47&&i/48>0&&i/48<47;
                break;
            }
        }
        if(!solid)throw new IOException("Vùng này thiếu block_states hoặc không có điểm đứng. Hãy thử vùng khác.");
    }
    private Region(){Arrays.fill(heights,EMPTY);}
    static Region read(InputStream src,File cache)throws IOException{
        return read(src,cache,false);
    }
    static Region read(InputStream src,File cache,boolean walk)throws IOException{
        File temp=File.createTempFile("terrain-",".tmp",cache);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){
                byte[] buf=new byte[65536];
                int length=0,n;
                while((n=src.read(buf))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if((length+=n)>(64<<20))throw new IOException("Vùng vượt 64 MiB");
                    out.write(buf,0,n);
                }
            }
            try(RandomAccessFile file=new RandomAccessFile(temp,"r")){
                Region region=new Region();
                region.load(file);
                if(walk)region.loadVolume(file);
                return region;
            }
        }finally{temp.delete();}
    }
    private void load(RandomAccessFile file)throws IOException{
        long size=file.length();
        if(size<8192||size%4096!=0)throw new IOException("Tệp vùng không hợp lệ hoặc bị cắt ngắn");
        boolean[] used=new boolean[(int)(size/4096)];
        for(int slot=0;slot<1024;slot++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            file.seek(slot*4);
            int loc=file.readInt();
            if(loc==0)continue;
            skipped++;
            int start=loc>>>8,sectors=loc&255;
            if(start<2||sectors==0||start+sectors>used.length)continue;
            boolean overlap=false;
            for(int j=start;j<start+sectors;j++)overlap|=used[j];
            if(overlap)continue;
            file.seek(start*4096L);
            int len=file.readInt(),codec=file.readUnsignedByte();
            if(len<2||len>sectors*4096-4||codec<1||codec>3)continue;
            byte[] data=new byte[len-1];
            file.readFully(data);
            int[] values=chunk(data,codec);
            int cx=slot%32,cz=slot/32;
            if(values==null||(values[0]&31)!=cx||(values[1]&31)!=cz)continue;
            int bx=(values[0]-cx)*16,bz=(values[1]-cz)*16;
            if(good!=0&&(bx!=baseX||bz!=baseZ))continue;
            baseX=bx;baseZ=bz;
            Arrays.fill(used,start,start+sectors,true);
            for(int j=0;j<256;j++){
                int y=values[j+2];
                if(y==EMPTY)continue;
                heights[(cz*16+j/16)*512+cx*16+j%16]=y;
                min=Math.min(y,min);max=Math.max(y,max);
            }
            records[slot]=start;
            good++;skipped--;
        }
        if(max==EMPTY)throw new IOException("Không có WORLD_SURFACE phù hợp. Chọn tệp .mca trong thư mục region.");
    }

    // Hypsometric tint with northwest illumination. No inference about materials.
    private static final int[] RAMP={0xff203451,0xff257184,0xff53a890,0xffbecb83,0xffd19963,0xfff9ebd3};
    int[] colors(){
        int[] pixels=new int[heights.length];
        for(int i=0;i<heights.length;i++){
            int h=heights[i];
            if(h==EMPTY){pixels[i]=0xff121c2c;continue;}
            float u=max==min?2:5f*(h-min)/(max-min);
            int k=Math.min(4,(int)u);
            int west=i%512==0?EMPTY:heights[i-1],north=i<512?EMPTY:heights[i-512];
            int slope=(west==EMPTY?0:h-west)+(north==EMPTY?0:h-north);
            int shade=Math.max(-42,Math.min(32,slope*5));
            int rgb=0xff000000;
            for(int shift=0;shift<=16;shift+=8){
                int a=RAMP[k]>>shift&255,b=RAMP[k+1]>>shift&255;
                rgb|=Math.min(255,Math.max(0,Math.round(a+(b-a)*(u-k))+shade))<<shift;
            }
            pixels[i]=rgb;
        }
        return pixels;
    }
}
