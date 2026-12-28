package org.community.falcon;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public final class ProfileProvider extends ContentProvider {
    static final Uri URI=Uri.parse("content://org.community.falcon.profile/"+Java264.NAME);
    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri uri){return URI.equals(uri)?"application/zip":null;}
    @Override public Cursor query(Uri uri,String[] cols,String selection,String[] args,String order){
        if(!URI.equals(uri))return null;
        if(cols==null)cols=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor cursor=new MatrixCursor(cols);
        MatrixCursor.RowBuilder row=cursor.newRow();
        for(String col:cols){
            if(OpenableColumns.DISPLAY_NAME.equals(col))row.add(Java264.NAME);
            else if(OpenableColumns.SIZE.equals(col)){try{row.add(Java264.profile().length);}catch(IOException e){row.add(null);}}
            else row.add(null);
        }
        return cursor;
    }
    @Override public synchronized ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(!URI.equals(uri)||!"r".equals(mode))throw new FileNotFoundException();
        File file=new File(getContext().getCacheDir(),Java264.NAME);
        try{
            byte[] bytes=Java264.profile();
            if(!file.exists()||file.length()!=bytes.length)java.nio.file.Files.write(file.toPath(),bytes);
            return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
        }catch(IOException e){throw new FileNotFoundException(e.getMessage());}
    }
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
