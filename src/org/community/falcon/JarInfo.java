package org.community.falcon;

import java.io.*;
import java.util.zip.*;

// Some document providers expose only a stream. Use a private seekable copy
// to read a single member without inflating every preceding archive entry.
final class JarInfo {
    private static void copy(InputStream in,OutputStream out,int limit)throws IOException{
        byte[] buf=new byte[32768];
        int n;
        while((n=in.read(buf))!=-1){
            if((limit-=n)<0)throw new IOException("Size limit");
            out.write(buf,0,n);
        }
    }
    static String read(InputStream in,File cache)throws IOException{
        return read(in,cache,null);
    }
    static synchronized String read(InputStream in,File cache,boolean[] match)throws IOException{
        File tmp=File.createTempFile("check-", ".jar",cache);
        try{
            try(OutputStream out=new FileOutputStream(tmp)){copy(in,out,128<<20);}
            if(match!=null)match[0]=Java264.matches(tmp);
            try(ZipFile zip=new ZipFile(tmp)){
                ZipEntry entry=zip.getEntry("version.json");
                if(entry==null||entry.isDirectory())throw new IOException("Missing metadata");
                try(InputStream data=zip.getInputStream(entry)){
                    ByteArrayOutputStream text=new ByteArrayOutputStream();
                    copy(data,text,65536);
                    return text.toString("UTF-8");
                }
            }
        }finally{tmp.delete();}
    }
}
