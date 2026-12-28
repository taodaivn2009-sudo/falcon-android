package org.community.falcon;

import java.io.*;
import java.security.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

final class Java264 {
    static final String NAME="Falcon-Java-26.4.mrpack";
    static final String ZALITH="com.movtery.zalithlauncher.v2";
    // Mojang 26.4 descriptor, SHA-1 939140a66838424aa7b3e2e2457bdfba2577f29c.
    static final long SIZE=42626456;
    static final String CLIENT="4c2bf9e253762186ec9d85a4583ace96caa2a82e";
    static final String INDEX="0ce67b61b37acccf33b9851b92095c2b8343f9a9";

    static String digest(File file)throws IOException{
        MessageDigest md;
        try{md=MessageDigest.getInstance("SHA-1");}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
        try(InputStream in=new FileInputStream(file)){
            byte[] buffer=new byte[65536];
            int n;
            while((n=in.read(buffer))!=-1){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                md.update(buffer,0,n);
            }
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:md.digest())hex.append(Integer.toHexString(256+(b&255)).substring(1));
        return hex.toString();
    }
    static boolean matches(File file)throws IOException{
        return file.length()==SIZE&&CLIENT.equals(digest(file));
    }
    static byte[] profile()throws IOException{
        String manifest="{\"game\":\"minecraft\",\"formatVersion\":1,\"versionId\":\"26.4\","+
            "\"name\":\"Falcon Java 26.4\",\"summary\":\"Vanilla 26.4 profile for Java 25. No mods or game files.\","+
            "\"files\":[],\"dependencies\":{\"minecraft\":\"26.4\"}}";
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            ZipEntry entry=new ZipEntry("modrinth.index.json");
            entry.setTime(946684800000L);
            zip.putNextEntry(entry);
            zip.write(manifest.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }
}
