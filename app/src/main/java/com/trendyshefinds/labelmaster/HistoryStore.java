package com.trendyshefinds.labelmaster;

import android.content.Context;
import android.net.Uri;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Processed outputs only, separated by authenticated username, in private app storage. */
final class HistoryStore {
    static final long MAX_BYTES=100L*1024*1024;
    static final String LOCAL="local-v7";
    private final Context context;
    HistoryStore(Context c){context=c;}
    static final class Entry {
        final String id, name, market, mode; final long time, bytes; final int pages;
        Entry(JSONObject j)throws Exception{id=j.getString("id");name=j.getString("name");market=j.getString("market");mode=j.getString("mode");time=j.getLong("time");bytes=j.getLong("bytes");pages=j.optInt("pages",-1);}
    }
    File folder(String account){if(LOCAL.equals(account))return new File(context.getFilesDir(),"history-v7");if(!account.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid account");return new File(new File(context.getFilesDir(),"history-v4"),account);}
    File pdf(String account,String id){if(!id.matches("[a-f0-9-]{36}"))throw new IllegalArgumentException("Invalid record");return new File(folder(account),id+".pdf");}
    Uri uri(String account,String id){return new Uri.Builder().scheme("content").authority(context.getPackageName()+".pdfs").appendPath("history").appendPath(account).appendPath(id).build();}
    Uri localUri(String id){return uri(LOCAL,id);}
    String recordLocal(File source,String name,String market,String mode,long time,int pages)throws Exception{return record(LOCAL,source,name,market,mode,time,pages);}
    String record(String account, File source,String name,String market,String mode,long time,int pages)throws Exception{
        File dir=folder(account);if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create history");
        String id=UUID.randomUUID().toString();File dest=pdf(account,id), temp=new File(dir,id+".tmp"), meta=new File(dir,id+".json"), mt=new File(dir,id+".meta.tmp");boolean ok=false;
        try{try(InputStream in=new FileInputStream(source);OutputStream out=new FileOutputStream(temp)){copy(in,out,MAX_BYTES);}
            if(!temp.renameTo(dest))throw new IOException("Cannot save history PDF");
            JSONObject j=new JSONObject();j.put("id",id);j.put("name",name);j.put("market",market);j.put("mode",mode);j.put("time",time);j.put("bytes",dest.length());j.put("pages",pages);
            try(FileOutputStream out=new FileOutputStream(mt)){out.write(j.toString().getBytes(StandardCharsets.UTF_8));}
            if(!mt.renameTo(meta))throw new IOException("Cannot save history details");ok=true;
        }finally{temp.delete();mt.delete();if(!ok){dest.delete();meta.delete();}}
        return id;
    }
    List<Entry> entries(String account){List<Entry> list=new ArrayList<>();File[] all=folder(account).listFiles((d,n)->n.endsWith(".json"));if(all==null)return list;for(File f:all){try(FileInputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){copy(in,out,16384);Entry e=new Entry(new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)));if(pdf(account,e.id).isFile())list.add(e);}catch(Exception ignored){}}list.sort((a,b)->Long.compare(b.time,a.time));return list;}
    void delete(String account,String id){pdf(account,id).delete();new File(folder(account),id+".json").delete();}
    static void copy(InputStream in,OutputStream out,long limit)throws IOException{byte[] b=new byte[65536];int n;long total=0;while((n=in.read(b))!=-1){total+=n;if(total>limit)throw new IOException("File too large");out.write(b,0,n);}}
}
