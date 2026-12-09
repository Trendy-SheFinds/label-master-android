package com.trendyshefinds.labelmaster;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Portable, bounded full snapshot. Full restore is intentionally restricted to an empty app. */
final class SuiteArchive {
    static final long LIMIT=350L*1024*1024, ZIP_LIMIT=355L*1024*1024;
    private static final long JSON_LIMIT=20L*1024*1024;
    private static final String FORMAT="label-master-suite-v1";
    private final Context context;private final SellerDb db;private final SellerMedia media;private final HistoryStore history;private final SharedPreferences prefs;
    SuiteArchive(Context c,SellerDb d,SellerMedia m){context=c.getApplicationContext();db=d;media=m;history=new HistoryStore(context);prefs=context.getSharedPreferences("label_master_v7",Context.MODE_PRIVATE);}
    private static boolean isCounter(String key){return Arrays.asList("processed","awb","downloads","pages").contains(key)||key.matches("day_[0-9]{4}-[0-9]{2}-[0-9]{2}");}
    private static boolean isSetting(String key){return key.equals("rose")||key.equals("notify");}
    private JSONObject readPrefs()throws Exception{JSONObject j=new JSONObject();for(Map.Entry<String,?> e:prefs.getAll().entrySet()){if(isCounter(e.getKey())&&e.getValue() instanceof Long||isSetting(e.getKey())&&e.getValue() instanceof Boolean)j.put(e.getKey(),e.getValue());}return j;}
    private static void validatePrefs(JSONObject j)throws Exception{for(Iterator<String> it=j.keys();it.hasNext();){String key=it.next();Object val=j.get(key);if(isCounter(key)){if(!(val instanceof Integer||val instanceof Long)||((Number)val).longValue()<0)throw new IOException("Invalid dashboard counter.");if(key.startsWith("day_"))SellerRules.date(key.substring(4));}else if(!isSetting(key)||!(val instanceof Boolean))throw new IOException("Invalid backup preference.");}}
    private void applyPrefs(JSONObject j)throws Exception{validatePrefs(j);SharedPreferences.Editor editor=prefs.edit();for(String key:prefs.getAll().keySet())if(isCounter(key)||isSetting(key))editor.remove(key);for(Iterator<String> it=j.keys();it.hasNext();){String key=it.next();if(isCounter(key))editor.putLong(key,j.getLong(key));else editor.putBoolean(key,j.getBoolean(key));}if(!editor.commit())throw new IOException("Unable to save restored preferences.");}
    private static JSONObject json(File f,long limit)throws Exception{if(!f.isFile())throw new IOException("Missing backup file: "+f.getName());try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){HistoryStore.copy(in,out,limit);return new JSONObject(out.toString("UTF-8"));}}
    private static boolean hasFiles(File f){if(!f.exists())return false;if(!f.isDirectory())return true;File[] children=f.listFiles();if(children==null)return true;for(File c:children)if(hasFiles(c))return true;return false;}
    private static void deleteTree(File f){if(f.isDirectory()){File[] files=f.listFiles();if(files!=null)for(File c:files)deleteTree(c);}f.delete();}
    private void requireEmpty()throws Exception{for(String t:SellerDb.TABLES)if(db.number("SELECT count(*) FROM "+t)>0)throw new IOException("Full restore is only allowed on an empty app. Export your existing data first.");if(hasFiles(history.folder(HistoryStore.LOCAL))||hasFiles(media.root()))throw new IOException("Existing PDFs or attachments are present. Full restore will not overwrite them.");for(Iterator<String> it=readPrefs().keys();it.hasNext();){String k=it.next();if(isCounter(k)&&prefs.getLong(k,0)!=0)throw new IOException("Existing activity counters are present. Use an empty app to restore a full archive.");}}
    private static long entryLimit(String path)throws IOException{
        if(path.equals("manifest.json")||path.equals("preferences.json"))return 1024*1024;
        if(path.equals("business.json"))return JSON_LIMIT;
        if(path.matches("history/[a-f0-9-]{36}\\.json")||path.matches("media/[a-f0-9]{64}/[a-f0-9-]{36}\\.json"))return 16384;
        if(path.matches("history/[a-f0-9-]{36}\\.pdf"))return HistoryStore.MAX_BYTES;
        if(path.matches("media/[a-f0-9]{64}/[a-f0-9-]{36}\\.(jpg|png|webp|gif)"))return SellerMedia.PHOTO_MAX;
        if(path.matches("media/[a-f0-9]{64}/[a-f0-9-]{36}\\.(mp4|mov|webm|3gp)"))return SellerMedia.VIDEO_MAX;
        throw new IOException("Unsupported archive path: "+path);
    }
    private static final class Writer implements Closeable{
        final ZipOutputStream out;long total;int count;final Set<String> names=new HashSet<>();
        Writer(File dest)throws Exception{out=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(dest)));out.setLevel(Deflater.BEST_SPEED);}
        void add(String name,InputStream in,long bytes)throws Exception{
            if(!names.add(name)||++count>20000||bytes<0||bytes>entryLimit(name)||total+bytes>LIMIT)throw new IOException("Backup exceeds the safe 350 MB or record limit.");
            out.putNextEntry(new ZipEntry(name));HistoryStore.copy(in,out,bytes);out.closeEntry();total+=bytes;
        }
        void add(String name,byte[] data)throws Exception{try(InputStream in=new ByteArrayInputStream(data)){add(name,in,data.length);}}
        void add(String name,File f)throws Exception{if(!f.isFile())throw new IOException("File missing during backup.");try(InputStream in=new FileInputStream(f)){add(name,in,f.length());}}
        public void close()throws IOException{out.close();}
    }
    File export()throws Exception{
        File dest=File.createTempFile("suite-backup-",".zip",context.getCacheDir());boolean ok=false;
        try{
            List<HistoryStore.Entry> pdfs=history.entries(HistoryStore.LOCAL);List<SellerMedia.Entry> attachments=media.all();
            JSONObject manifest=new JSONObject();manifest.put("format",FORMAT);manifest.put("created",System.currentTimeMillis());manifest.put("pdfs",pdfs.size());manifest.put("attachments",attachments.size());
            try(Writer w=new Writer(dest)){
                w.add("manifest.json",manifest.toString().getBytes(StandardCharsets.UTF_8));w.add("business.json",db.backup().toString().getBytes(StandardCharsets.UTF_8));w.add("preferences.json",readPrefs().toString().getBytes(StandardCharsets.UTF_8));
                for(HistoryStore.Entry e:pdfs){File dir=history.folder(HistoryStore.LOCAL);File pdf=history.pdf(HistoryStore.LOCAL,e.id);if(pdf.length()!=e.bytes)throw new IOException("A history PDF changed; verify it first.");w.add("history/"+e.id+".json",new File(dir,e.id+".json"));w.add("history/"+e.id+".pdf",pdf);}
                for(SellerMedia.Entry e:attachments){File dir=new File(media.root(),e.owner);w.add("media/"+e.owner+"/"+e.id+".json",new File(dir,e.id+".json"));w.add("media/"+e.owner+"/"+e.filename,media.file(e));}
            }
            if(dest.length()==0||dest.length()>ZIP_LIMIT)throw new IOException("Backup output size exceeds safe limit.");
            ok=true;return dest;
        }finally{if(!ok)dest.delete();}
    }
    private static boolean pdfSignature(File f)throws IOException{try(InputStream in=new FileInputStream(f)){byte[] sig=new byte[5];int n=0,k;while(n<5&&(k=in.read(sig,n,5-n))>0)n+=k;return n==5&&"%PDF-".equals(new String(sig,StandardCharsets.US_ASCII));}}
    private static int validateHistory(File dir)throws Exception{File[] files=dir.listFiles();if(files==null)throw new IOException("Cannot read history staging.");int count=0;Set<String> expected=new HashSet<>();for(File f:files)if(f.getName().endsWith(".json")){HistoryStore.Entry e=new HistoryStore.Entry(json(f,16384));if(!e.id.matches("[a-f0-9-]{36}")||!f.getName().equals(e.id+".json")||e.name.isEmpty()||e.name.length()>300||e.time<0||e.pages< -1||!Arrays.asList("amazon","flipkart","meesho","snapdeal").contains(e.market)||!Arrays.asList("crop","awb").contains(e.mode))throw new IOException("Invalid history record.");File pdf=new File(dir,e.id+".pdf");if(!pdf.isFile()||pdf.length()!=e.bytes||e.bytes<=0||e.bytes>HistoryStore.MAX_BYTES||!pdfSignature(pdf))throw new IOException("Missing or invalid history PDF.");expected.add(f.getName());expected.add(pdf.getName());count++;}for(File f:files)if(!expected.contains(f.getName()))throw new IOException("Unpaired history file.");return count;}
    private static int validateMedia(File root)throws Exception{File[] dirs=root.listFiles();if(dirs==null)throw new IOException("Cannot read media staging.");int count=0;for(File dir:dirs){if(!dir.isDirectory()||!dir.getName().matches("[a-f0-9]{64}"))throw new IOException("Invalid media folder.");File[] files=dir.listFiles();if(files==null)throw new IOException("Unable to read attachments.");Set<String> expected=new HashSet<>();for(File f:files)if(f.getName().endsWith(".json")){SellerMedia.Entry e=SellerMedia.readMeta(f);if(!dir.getName().equals(e.owner)||!f.getName().equals(e.id+".json"))throw new IOException("Invalid media owner.");File data=new File(dir,e.filename);if(!data.isFile()||data.length()!=e.bytes||!e.mime.equals(SellerMedia.mime(data.getName())))throw new IOException("Invalid or missing attachment.");expected.add(f.getName());expected.add(data.getName());count++;}for(File f:files)if(!expected.contains(f.getName()))throw new IOException("Unpaired media attachment.");}return count;}
    void restore(Uri uri)throws Exception{
        requireEmpty();File stage=new File(context.getFilesDir(),"suite-restore-"+UUID.randomUUID()),stagedHistory=new File(stage,"history"),stagedMedia=new File(stage,"media");if(!stagedHistory.mkdirs()||!stagedMedia.mkdirs()){deleteTree(stage);throw new IOException("Unable to prepare restore.");}
        boolean historyMoved=false,mediaMoved=false,prefsChanged=false,success=false;JSONObject oldPrefs=readPrefs();File liveHistory=history.folder(HistoryStore.LOCAL),liveMedia=media.root();
        try{
            long total=0;Set<String> names=new HashSet<>();try(InputStream raw=context.getContentResolver().openInputStream(uri)){if(raw==null)throw new IOException("Unable to open backup.");try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(raw))){ZipEntry e;while((e=zip.getNextEntry())!=null){String name=e.getName();long cap=entryLimit(name);if(e.isDirectory()||!names.add(name)||names.size()>20000||total>=LIMIT)throw new IOException("Duplicate, oversized or invalid backup entry.");File out=new File(stage,name);File parent=out.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Unable to create staging folder.");try(OutputStream os=new FileOutputStream(out)){HistoryStore.copy(zip,os,Math.min(cap,LIMIT-total));}total+=out.length();zip.closeEntry();}}}
            JSONObject manifest=json(new File(stage,"manifest.json"),1024*1024);if(!FORMAT.equals(manifest.getString("format")))throw new IOException("Unsupported full backup format.");JSONObject business=json(new File(stage,"business.json"),JSON_LIMIT),settings=json(new File(stage,"preferences.json"),1024*1024);validatePrefs(settings);
            if(validateHistory(stagedHistory)!=manifest.getInt("pdfs")||validateMedia(stagedMedia)!=manifest.getInt("attachments"))throw new IOException("Backup record counts do not match.");
            requireEmpty();
            // Empty destination only: no existing user files are replaced or deleted.
            if(liveHistory.exists())deleteTree(liveHistory);if(liveMedia.exists())deleteTree(liveMedia);
            if(!stagedHistory.renameTo(liveHistory))throw new IOException("Unable to restore PDF history.");historyMoved=true;
            if(!stagedMedia.renameTo(liveMedia))throw new IOException("Unable to restore attachments.");mediaMoved=true;
            prefsChanged=true;applyPrefs(settings);db.restore(business);success=true;
        }finally{
            if(!success){if(historyMoved&&!liveHistory.renameTo(stagedHistory))deleteTree(liveHistory);if(mediaMoved&&!liveMedia.renameTo(stagedMedia))deleteTree(liveMedia);if(prefsChanged)try{applyPrefs(oldPrefs);}catch(Exception ignored){}}
            deleteTree(stage);
        }
    }
}
