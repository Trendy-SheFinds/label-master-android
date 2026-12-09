package com.trendyshefinds.labelmaster;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.OpenableColumns;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Private, original-byte product photos and return evidence. No marketplace upload. */
final class SellerMedia {
    static final long PHOTO_MAX=15L*1024*1024, VIDEO_MAX=60L*1024*1024, TOTAL_MAX=200L*1024*1024;
    private final Context context;
    SellerMedia(Context c){context=c.getApplicationContext();}
    File root(){return new File(context.getFilesDir(),"seller-media-v1");}
    static String owner(String type,String key1,String key2){
        try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest((type+"\u0000"+key1+"\u0000"+key2).getBytes(StandardCharsets.UTF_8));StringBuilder hex=new StringBuilder();for(byte x:bytes)hex.append(String.format(Locale.ROOT,"%02x",x&255));return hex.toString();}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    static String mime(String filename){
        String n=filename.toLowerCase(Locale.ROOT);
        if(n.endsWith(".jpg"))return "image/jpeg";if(n.endsWith(".png"))return "image/png";if(n.endsWith(".webp"))return "image/webp";if(n.endsWith(".gif"))return "image/gif";
        if(n.endsWith(".mp4"))return "video/mp4";if(n.endsWith(".mov"))return "video/quicktime";if(n.endsWith(".webm"))return "video/webm";if(n.endsWith(".3gp"))return "video/3gpp";
        return null;
    }
    private static String extension(String mime){switch(mime){case "image/jpeg":return ".jpg";case "image/png":return ".png";case "image/webp":return ".webp";case "image/gif":return ".gif";case "video/mp4":return ".mp4";case "video/quicktime":return ".mov";case "video/webm":return ".webm";case "video/3gpp":return ".3gp";default:throw new IllegalArgumentException("Unsupported photo or video format.");}}
    static final class Entry {
        final String id,filename,mime,name,type,key1,key2,owner;final long bytes,time;
        Entry(JSONObject j)throws Exception{id=j.getString("id");filename=j.getString("filename");mime=j.getString("mime");name=j.getString("name");type=j.getString("type");key1=j.getString("key1");key2=j.getString("key2");bytes=j.getLong("bytes");time=j.getLong("time");owner=SellerMedia.owner(type,key1,key2);
            if(!id.matches("[a-f0-9-]{36}")||!filename.equals(id+extension(mime))||bytes<=0||bytes>(mime.startsWith("image/")?PHOTO_MAX:VIDEO_MAX)||name.length()>180||key1.isEmpty()||key1.length()>150||key2.length()>150||!(type.equals("product")&&key2.isEmpty()&&mime.startsWith("image/")||type.equals("return")&&!key2.isEmpty()))throw new IOException("Invalid media metadata.");
        }
    }
    static File resolve(Context c,String owner,String filename)throws FileNotFoundException{
        if(!owner.matches("[a-f0-9]{64}")||!filename.matches("[a-f0-9-]{36}\\.(jpg|png|webp|gif|mp4|mov|webm|3gp)"))throw new FileNotFoundException();
        File f=new File(new File(new SellerMedia(c).root(),owner),filename);if(!f.isFile())throw new FileNotFoundException();return f;
    }
    File file(Entry e)throws FileNotFoundException{return resolve(context,e.owner,e.filename);}
    Uri uri(Entry e){return new Uri.Builder().scheme("content").authority(context.getPackageName()+".pdfs").appendPath("media").appendPath(e.owner).appendPath(e.filename).build();}
    static Entry readMeta(File meta)throws Exception{try(InputStream in=new FileInputStream(meta);ByteArrayOutputStream out=new ByteArrayOutputStream()){HistoryStore.copy(in,out,16384);return new Entry(new JSONObject(out.toString("UTF-8")));}}
    List<Entry> list(String type,String key1,String key2){
        List<Entry> result=new ArrayList<>();File dir=new File(root(),owner(type,key1,key2));File[] files=dir.listFiles((d,n)->n.endsWith(".json"));if(files==null)return result;
        for(File f:files)try{Entry e=readMeta(f);if(e.type.equals(type)&&e.key1.equals(key1)&&e.key2.equals(key2)&&f.getName().equals(e.id+".json")&&file(e).length()==e.bytes)result.add(e);}catch(Exception ignored){}
        result.sort((x,y)->Long.compare(y.time,x.time));return result;
    }
    List<Entry> all(){List<Entry> out=new ArrayList<>();File[] dirs=root().listFiles();if(dirs==null)return out;for(File dir:dirs)if(dir.isDirectory()&&dir.getName().matches("[a-f0-9]{64}")){File[] metas=dir.listFiles((d,n)->n.endsWith(".json"));if(metas!=null)for(File meta:metas)try{Entry e=readMeta(meta);if(dir.getName().equals(e.owner)&&meta.getName().equals(e.id+".json")&&file(e).length()==e.bytes)out.add(e);}catch(Exception ignored){}}return out;}
    private long storedBytes(){long n=0;File[] dirs=root().listFiles();if(dirs!=null)for(File dir:dirs){File[] files=dir.listFiles();if(files!=null)for(File f:files)if(f.isFile()&&!f.getName().endsWith(".json"))n+=f.length();}return n;}
    private String displayName(Uri u,String fallback){try(Cursor c=context.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String name=c.getString(0);if(name!=null&&!name.trim().isEmpty())return name.substring(0,Math.min(180,name.length())).replaceAll("[\\p{Cntrl}/\\\\]","_");}}catch(Exception ignored){}return fallback;}
    private static String imageType(File f)throws IOException{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getAbsolutePath(),o);if(o.outWidth<1||o.outHeight<1||o.outWidth>30000||o.outHeight>30000||o.outMimeType==null||!Arrays.asList("image/jpeg","image/png","image/webp","image/gif").contains(o.outMimeType))throw new IOException("Choose a valid JPG, PNG, WEBP or GIF image.");return o.outMimeType;}
    private static String videoType(File f,String proposed)throws IOException{
        if(proposed==null||!Arrays.asList("video/mp4","video/quicktime","video/webm","video/3gpp").contains(proposed))throw new IOException("Choose an MP4, MOV, WEBM or 3GP video.");
        MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(f.getAbsolutePath());String width=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);if(width==null||Integer.parseInt(width)<=0)throw new IOException("Selected file is not a readable video.");return proposed;}catch(RuntimeException e){throw new IOException("Unable to read video",e);}finally{try{r.release();}catch(Exception ignored){}}
    }
    Entry add(String type,String key1,String key2,Uri uri,boolean video)throws Exception{
        if(!type.equals("product")&&!type.equals("return")||type.equals("product")&&(video||!key2.isEmpty())||key1.isEmpty())throw new IllegalArgumentException("Invalid attachment owner.");
        List<Entry> previous=list(type,key1,key2);if(type.equals("return")&&previous.size()>=20)throw new IOException("Maximum 20 attachments per return.");
        File dir=new File(root(),owner(type,key1,key2));if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Unable to create attachment folder.");
        String id=UUID.randomUUID().toString();File temp=new File(dir,id+".tmp"),meta=new File(dir,id+".json"),mt=new File(dir,id+".meta.tmp"),dest=null;boolean ok=false;
        try{
            long limit=Math.min(video?VIDEO_MAX:PHOTO_MAX,TOTAL_MAX-storedBytes());if(limit<=0)throw new IOException("Media storage limit reached. Export and remove unneeded attachments.");
            try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){if(in==null)throw new IOException("Unable to open attachment.");HistoryStore.copy(in,out,limit);}
            String mime=video?videoType(temp,context.getContentResolver().getType(uri)):imageType(temp),name=id+extension(mime);dest=new File(dir,name);if(!temp.renameTo(dest))throw new IOException("Unable to save attachment.");
            JSONObject j=new JSONObject();j.put("id",id);j.put("filename",name);j.put("mime",mime);j.put("name",displayName(uri,"attachment"+extension(mime)));j.put("type",type);j.put("key1",key1);j.put("key2",key2);j.put("bytes",dest.length());j.put("time",System.currentTimeMillis());Entry e=new Entry(j);
            try(OutputStream out=new FileOutputStream(mt)){out.write(j.toString().getBytes(StandardCharsets.UTF_8));}if(!mt.renameTo(meta))throw new IOException("Unable to save attachment details.");ok=true;
            if(type.equals("product"))for(Entry prior:previous)remove(prior);return e;
        }finally{temp.delete();mt.delete();if(!ok){if(dest!=null)dest.delete();meta.delete();}}
    }
    void remove(Entry e){File dir=new File(root(),e.owner);File f=new File(dir,e.filename);if(f.delete()||!f.exists())new File(dir,e.id+".json").delete();}
    Bitmap thumbnail(String sku){try{List<Entry> entries=list("product",sku,"");if(entries.isEmpty())return null;File f=file(entries.get(0));BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getAbsolutePath(),o);if(o.outWidth<1||o.outHeight<1)return null;int sample=1;while(o.outWidth/sample>320||o.outHeight/sample>320)sample*=2;o.inJustDecodeBounds=false;o.inSampleSize=sample;return BitmapFactory.decodeFile(f.getAbsolutePath(),o);}catch(Exception ignored){return null;}}
}
