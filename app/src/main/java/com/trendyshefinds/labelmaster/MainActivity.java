package com.trendyshefinds.labelmaster;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String SERVER = "https://label-master.onrender.com";
    private static final int PICK = 101, SAVE = 102;
    private static final long MAX_INPUT = 30L * 1024 * 1024, MAX_OUTPUT = 100L * 1024 * 1024;
    private static final int NAVY = 0xff172840, BLUE = 0xff2458a6, INK = 0xff192b40, MUTED = 0xff536780, BG = 0xffeef2f7;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout root, panel, credentials;
    private Spinner market, size;
    private Button crop, awb, pick, process, save, authToggle;
    private TextView selected, notes, status;
    private EditText username, password;
    private ProgressBar progress;
    private Uri inputUri;
    private File output;
    private String outputName, mode = "crop";
    private boolean busy, changing;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true); sc.setBackgroundColor(BG);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else { v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom()); }
            return insets;
        });
        sc.addView(root); setContentView(sc); root.requestApplyInsets();
        LinearLayout header = vertical(); header.setBackgroundColor(NAVY); header.setPadding(dp(22),dp(24),dp(22),dp(24)); root.addView(header);
        TextView eyebrow = text("MARKETPLACE SELLER TOOLS",11,0xffc2d3e9,true); header.addView(eyebrow);
        TextView title = text("Label Master",30,Color.WHITE,true); header.addView(title);
        header.addView(text("Amazon · Flipkart · Meesho · Snapdeal",13,0xffd5deed,false));
        panel = vertical(); panel.setPadding(dp(18),dp(18),dp(18),dp(18)); panel.setBackground(round(Color.WHITE,16));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1,-2); pl.setMargins(dp(14),dp(16),dp(14),dp(10)); root.addView(panel,pl);
        LinearLayout tabs = new LinearLayout(this); tabs.setOrientation(LinearLayout.HORIZONTAL); panel.addView(tabs);
        crop = button("Label Cropper",BLUE); awb = button("AWB Paste",BLUE);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0,dp(48),1); tl.setMargins(0,0,dp(4),0); tabs.addView(crop,tl);
        LinearLayout.LayoutParams tr = new LinearLayout.LayoutParams(0,dp(48),1); tr.setMargins(dp(4),0,0,0); tabs.addView(awb,tr);
        crop.setOnClickListener(v -> setMode("crop")); awb.setOnClickListener(v -> setMode("awb"));
        label("Marketplace"); market = new Spinner(this,Spinner.MODE_DROPDOWN); panel.addView(market,new LinearLayout.LayoutParams(-1,dp(48)));
        label("Output size"); size = new Spinner(this,Spinner.MODE_DROPDOWN); panel.addView(size,new LinearLayout.LayoutParams(-1,dp(48)));
        label("Original shipping label PDF"); pick = button("Choose PDF",BLUE); panel.addView(pick,new LinearLayout.LayoutParams(-1,dp(48))); pick.setOnClickListener(v -> pickPdf());
        selected = text("No PDF selected",13,MUTED,false); selected.setPadding(0,dp(8),0,dp(6)); panel.addView(selected);
        notes = text("",13,INK,false); notes.setBackground(round(0xffedf3fc,10)); notes.setPadding(dp(12),dp(12),dp(12),dp(12)); panel.addView(notes);
        authToggle = button("Server login (if required)",MUTED); panel.addView(authToggle,new LinearLayout.LayoutParams(-1,dp(45)));
        credentials = vertical(); panel.addView(credentials); credentials.setVisibility(View.GONE);
        username = new EditText(this); username.setSingleLine(); username.setText("seller"); username.setHint("Username"); username.setInputType(InputType.TYPE_CLASS_TEXT); credentials.addView(username);
        password = new EditText(this); password.setSingleLine(); password.setHint("Render app password"); password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); password.setSaveEnabled(false); credentials.addView(password);
        authToggle.setOnClickListener(v -> credentials.setVisibility(credentials.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        process = button("Process PDF",BLUE); LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1,dp(54)); pp.topMargin=dp(12); panel.addView(process,pp); process.setOnClickListener(v -> startProcessing());
        progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); progress.setIndeterminate(true); progress.setVisibility(View.GONE); panel.addView(progress,new LinearLayout.LayoutParams(-1,dp(12)));
        status = text("",14,MUTED,false); status.setPadding(0,dp(8),0,dp(6)); panel.addView(status); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        save = button("Save processed PDF",BLUE); panel.addView(save,new LinearLayout.LayoutParams(-1,dp(48))); save.setVisibility(View.GONE); save.setOnClickListener(v -> savePdf());
        TextView footer = text("PDFs are processed by your existing Label Master server. Internet required. No customer PDFs are included in the app. Print at actual size and verify barcodes before dispatch.",12,MUTED,false); footer.setPadding(dp(20),dp(8),dp(20),dp(20)); root.addView(footer);
        market.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> p){} public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){if(!changing) updateMarket();}});
        setMode("crop");
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private Button button(String s,int color){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setTextColor(Color.WHITE);b.setBackgroundTintList(ColorStateList.valueOf(color));return b;}
    private void label(String s){TextView t=text(s,14,INK,true);t.setPadding(0,dp(12),0,0);panel.addView(t);}
    private void options(Spinner s,String[] values){ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
    private String selectedMarket(){Object o=market.getSelectedItem();return o==null?"amazon":o.toString().toLowerCase(Locale.ROOT);}
    private void setMode(String next){if(busy)return;String prev=selectedMarket();mode=next;changing=true;String[] choices=mode.equals("awb")?new String[]{"Meesho","Snapdeal"}:new String[]{"Amazon","Flipkart","Meesho","Snapdeal"};options(market,choices);for(int i=0;i<choices.length;i++)if(choices[i].equalsIgnoreCase(prev)){market.setSelection(i);break;}changing=false;crop.setBackgroundTintList(ColorStateList.valueOf(mode.equals("crop")?BLUE:MUTED));awb.setBackgroundTintList(ColorStateList.valueOf(mode.equals("awb")?BLUE:MUTED));updateMarket();}
    private void updateMarket(){String m=selectedMarket();if(m.equals("snapdeal")){options(size,new String[]{"4 × 6 inch","Original label size","A4 size"});size.setEnabled(!busy);}else if(m.equals("meesho")&&mode.equals("awb")){options(size,new String[]{"4 × 6 inch"});size.setEnabled(false);}else{options(size,new String[]{"Original label size"});size.setEnabled(false);}String n;switch(m){case "amazon":n="Extract SKU + Qty from invoice. Add bold text in safe blank space; remove invoice. Keep original label details.";break;case "flipkart":n="Accurately crop the shipping label; remove the invoice without changing original label details.";break;case "meesho":n=mode.equals("awb")?"Keep label and invoice. Add a medium enlarged AWB barcode below the invoice.":"Remove unnecessary exterior white space; keep label and invoice.";break;default:n=mode.equals("awb")?"Remove invoice and add an enlarged original courier AWB barcode.":"Crop the original shipping label and remove invoice pages.";}notes.setText(n);process.setText(mode.equals("awb")?"Paste AWB + Process PDF":m.equals("amazon")?"Add SKU + Qty & Process PDF":"Crop + Process PDF");}
    private String selectedSize(){Object o=size.getSelectedItem();String s=o==null?"":o.toString();return s.startsWith("4")?"4x6":s.startsWith("A4")?"a4":"original";}
    private void pickPdf(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/pdf");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(Exception e){message("No PDF file picker is available on this phone.",true);}}
    private String displayName(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String name=c.getString(0);if(name!=null)return name;}}catch(Exception ignored){}return "Shipping label.pdf";}
    private void message(String s,boolean error){status.setText(s);status.setTextColor(error?0xffa12b2b:MUTED);}
    private void setBusy(boolean b){busy=b;for(View v:new View[]{crop,awb,market,pick,process,save,authToggle,username,password})v.setEnabled(!b);size.setEnabled(!b&&selectedMarket().equals("snapdeal"));progress.setVisibility(b?View.VISIBLE:View.GONE);}
    private void clearOutput(){if(output!=null)output.delete();output=null;save.setVisibility(View.GONE);}
    private void startProcessing(){if(busy)return;if(inputUri==null){message("Choose an original shipping label PDF first.",true);return;}clearOutput();final Uri uri=inputUri;final String m=selectedMarket(), md=mode, sz=selectedSize(), user=username.getText().toString(), pass=password.getText().toString();setBusy(true);message("Uploading and processing PDF…",false);worker.execute(()->{File local=null;File result=null;try{local=File.createTempFile("input-",".pdf",getCacheDir());try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(local)){if(in==null)throw new IOException("Unable to open selected PDF.");copyLimited(in,out,MAX_INPUT,"PDF exceeds 30 MB.");}result=send(local,m,md,sz,user,pass);final File completed=result;runOnUiThread(()->{if(isFinishing()||isDestroyed()){completed.delete();return;}output=completed;outputName=m+"_"+md+"_labels.pdf";setBusy(false);save.setVisibility(View.VISIBLE);message("PDF ready. Choose where to save it.",false);savePdf();});}catch(Exception ex){if(result!=null)result.delete();final String msg=ex instanceof java.net.SocketTimeoutException?"Server timed out. Try again after the Render service wakes up.":ex.getMessage();runOnUiThread(()->{if(isFinishing()||isDestroyed())return;setBusy(false);message(msg==null?"Processing failed. Try again.":msg,true);});}finally{if(local!=null)local.delete();}});}
    private File send(File local,String m,String md,String sz,String user,String pass)throws IOException{
        String boundary="LabelMaster"+UUID.randomUUID().toString().replace("-","");
        String fields=field(boundary,"marketplace",m)+field(boundary,"mode",md)+field(boundary,"size",sz)+"--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"shipping-label.pdf\"\r\nContent-Type: application/pdf\r\n\r\n";
        byte[] prefix=fields.getBytes(StandardCharsets.UTF_8),suffix=("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8);
        HttpURLConnection conn=(HttpURLConnection)new URL(SERVER+"/api/process").openConnection();File result=null;boolean success=false;
        try{conn.setConnectTimeout(30000);conn.setReadTimeout(240000);conn.setInstanceFollowRedirects(false);conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);conn.setRequestProperty("Accept","application/pdf, application/json");if(!pass.isEmpty())conn.setRequestProperty("Authorization","Basic "+Base64.encodeToString((user+":"+pass).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));conn.setFixedLengthStreamingMode(prefix.length+local.length()+suffix.length);
            try(OutputStream out=conn.getOutputStream();InputStream in=new FileInputStream(local)){out.write(prefix);copyLimited(in,out,MAX_INPUT,"PDF exceeds 30 MB.");out.write(suffix);}
            int code=conn.getResponseCode();if(code==401)throw new IOException("Login required. Open Server login and enter your existing username and password.");if(code!=200){String msg="Server error ("+code+").";try(InputStream err=conn.getErrorStream()){if(err!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[1024];int n;while(b.size()<16384&&(n=err.read(buf))!=-1)b.write(buf,0,n);JSONObject json=new JSONObject(b.toString("UTF-8"));msg=json.optString("error",msg);}}catch(Exception ignored){}throw new IOException(msg);}
            String type=conn.getContentType();if(type==null||!type.toLowerCase(Locale.ROOT).contains("application/pdf"))throw new IOException("Server did not return a PDF.");result=File.createTempFile("output-",".pdf",getCacheDir());try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(result)){copyLimited(in,out,MAX_OUTPUT,"Output exceeds the app's 100 MB limit.");}try(InputStream in=new FileInputStream(result)){byte[] signature=new byte[5];int off=0,n;while(off<5&&(n=in.read(signature,off,5-off))>0)off+=n;if(off!=5||!new String(signature,StandardCharsets.US_ASCII).equals("%PDF-"))throw new IOException("Invalid PDF response.");}success=true;return result;
        }finally{conn.disconnect();if(!success&&result!=null)result.delete();}
    }
    private static String field(String b,String key,String value){return "--"+b+"\r\nContent-Disposition: form-data; name=\""+key+"\"\r\n\r\n"+value+"\r\n";}
    private static void copyLimited(InputStream in,OutputStream out,long limit,String msg)throws IOException{byte[] buffer=new byte[32768];long total=0;int n;while((n=in.read(buffer))!=-1){total+=n;if(total>limit)throw new IOException(msg);out.write(buffer,0,n);}}
    private void savePdf(){if(output==null||busy)return;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/pdf");i.putExtra(Intent.EXTRA_TITLE,outputName);i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);try{startActivityForResult(i,SAVE);}catch(Exception e){message("No file saving app is available on this phone.",true);}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();if(req==PICK){clearOutput();inputUri=uri;selected.setText(displayName(uri));message("Ready to process.",false);}else if(req==SAVE&&output!=null&&!busy){final File source=output;setBusy(true);message("Saving PDF…",false);worker.execute(()->{try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("Cannot save to selected location.");copyLimited(in,out,MAX_OUTPUT,"Output too large.");out.flush();runOnUiThread(()->{if(isDestroyed())return;setBusy(false);clearOutput();message("PDF saved successfully. Open it from your Files app to print or share.",false);});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;setBusy(false);message("Unable to save PDF. Tap Save processed PDF to retry.",true);});}});}}
    @Override protected void onDestroy(){clearOutput();worker.shutdown();super.onDestroy();}
}
