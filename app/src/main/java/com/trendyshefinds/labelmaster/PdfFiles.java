package com.trendyshefinds.labelmaster;

import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.List;

/** Read-only file provider. No exported paths; only explicit URI grants to viewers. */
public final class PdfFiles extends ContentProvider {
    public boolean onCreate(){return true;}
    private File resolve(Uri uri)throws FileNotFoundException{
        List<String> p=uri.getPathSegments();File file;
        if(p.size()==3&&p.get(0).equals("history")){
            try{if(!HistoryStore.LOCAL.equals(p.get(1)))throw new FileNotFoundException("Not a local history record");file=new HistoryStore(getContext()).pdf(p.get(1),p.get(2));}catch(RuntimeException e){throw new FileNotFoundException();}
        }else if(p.size()==2&&p.get(0).equals("cache")&&p.get(1).matches("output-[a-zA-Z0-9_-]+\\.pdf")){
            file=new File(getContext().getCacheDir(),p.get(1));
        }else if(p.size()==2&&p.get(0).equals("download")&&p.get(1).matches("[a-zA-Z0-9_-]+\\.pdf")){
            file=new File(new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"Label Master"),p.get(1));
        }else if(p.size()==3&&p.get(0).equals("media")){file=SellerMedia.resolve(getContext(),p.get(1),p.get(2));}else throw new FileNotFoundException();
        if(!file.isFile())throw new FileNotFoundException();return file;
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new FileNotFoundException();return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);}
    @Override public String getType(Uri uri){List<String> p=uri.getPathSegments();if(p.size()==3&&p.get(0).equals("media"))return SellerMedia.mime(p.get(2));return "application/pdf";}
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){try{File f=resolve(uri);String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;MatrixCursor c=new MatrixCursor(cols);Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]=f.getName();else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();}c.addRow(row);return c;}catch(FileNotFoundException e){return null;}}
    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues values,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String s,String[] a){throw new UnsupportedOperationException();}
}
