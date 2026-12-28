package org.community.falcon;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.*;

final class ScenePack {
    static final String[] COLORS={"sky","horizon","water","shore","low","high","stone","cliff"};
    final String name;
    final int[] words=new int[16];
    final String json;

    private static byte[] read(InputStream in,int limit) throws IOException {
        if(in==null)throw new IOException("Missing stream");
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[4096];
        int n;
        while((n=in.read(buffer))!=-1){
            if(out.size()+n>limit)throw new IOException("Too large");
            out.write(buffer,0,n);
        }
        return out.toByteArray();
    }

    static ScenePack load(InputStream in) throws IOException,JSONException {
        byte[] bytes=read(in,65536);
        if(bytes.length>=2&&bytes[0]=='P'&&bytes[1]=='K'){
            // Never unpack entries onto disk or follow paths from the archive.
            try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))){
                ZipEntry entry=zip.getNextEntry();
                if(entry==null||!"falcon.json".equals(entry.getName()))throw new IOException("Expected falcon.json");
                bytes=read(zip,16384);
                if(zip.getNextEntry()!=null)throw new IOException("Unexpected entry");
            }
        }
        if(bytes.length>16384)throw new IOException("Manifest too large");
        return new ScenePack(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
    }

    ScenePack(String text) throws JSONException {
        JSONTokener tok=new JSONTokener(text);
        JSONObject obj=new JSONObject(tok);
        if(tok.nextClean()!=0||!Integer.valueOf(1).equals(obj.get("format")))
            throw new JSONException("Unsupported format");
        Object title=obj.get("name");
        if(!(title instanceof String))throw new JSONException("Missing name");
        name=((String)title).trim();
        if(name.isEmpty()||name.length()>40||name.matches("(?s).*[\\p{Cc}\\p{Cf}].*"))
            throw new JSONException("Invalid name");
        JSONObject clean=new JSONObject().put("format",1).put("name",name);
        for(int i=0;i<COLORS.length;i++){
            String color=obj.getString(COLORS[i]);
            if(!color.matches("#[0-9A-Fa-f]{6}"))throw new JSONException("Invalid color");
            words[i]=Integer.parseInt(color.substring(1),16);
            clean.put(COLORS[i],color);
        }
        JSONArray tile=obj.getJSONArray("tile");
        if(tile.length()!=8)throw new JSONException("Expected 8 rows");
        JSONArray rows=new JSONArray();
        for(int y=0;y<8;y++){
            String row=tile.getString(y);
            if(!row.matches("[a-fA-F0-9]{8}"))throw new JSONException("Invalid tile");
            for(int x=0;x<8;x++)words[8+y]|=Character.digit(row.charAt(x),16)<<(4*x);
            rows.put(row);
        }
        json=clean.put("tile",rows).toString();
    }
}
