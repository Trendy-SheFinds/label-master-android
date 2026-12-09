package com.trendyshefinds.labelmaster;

import android.app.Activity;
import android.content.Intent;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.provider.MediaStore;
import android.os.Environment;
import android.media.MediaScannerConnection;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.text.format.Formatter;
import java.text.SimpleDateFormat;
import java.util.Date;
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
    private static final int PICK = 101, STORAGE = 103;
    private static final long MAX_INPUT = 30L * 1024 * 1024, MAX_OUTPUT = 100L * 1024 * 1024;
    private static final int NAVY = 0xff101b39, BLUE = 0xff4a55e8, INK = 0xff172344, MUTED = 0xff52617a, BG = 0xffeff2fb, GREEN = 0xff087c65, PALE = 0xffe9edff;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout root, panel, credentials;
    private Spinner size;
    private LinearLayout marketGrid;
    private final java.util.ArrayList<View> marketCards = new java.util.ArrayList<>();
    private String marketplace = "amazon";
    private FrameLayout screen;
    private ImageView floatingLabel;
    private android.animation.ObjectAnimator floatingMotion;
    private Button crop, awb, pick, process, save, authToggle;
    private TextView selected, notes, status, serverStatus;
    private LinearLayout resultCard;
    private TextView resultInfo;
    private ScrollView scroll;
    private boolean downloading;
    private EditText username, password;
    private ProgressBar progress;
    private Uri inputUri;
    private File output;
    private String outputName, outputSize, outputMarket, outputMode, mode = "crop";
    private boolean busy, foreground;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView sc = new ScrollView(this); scroll = sc;
        sc.setVerticalScrollBarEnabled(false);
        sc.setFillViewport(true); sc.setBackgroundColor(BG);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else { v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom()); }
            return insets;
        });
        sc.addView(root); screen=new FrameLayout(this); screen.addView(sc,new FrameLayout.LayoutParams(-1,-1)); setContentView(screen); root.requestApplyInsets();
        LinearLayout header = vertical(); header.setBackground(gradient(NAVY,0xff3c43a8,24));
        header.setPadding(dp(22),dp(22),dp(22),dp(22)); header.setElevation(dp(5));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.setMargins(dp(14),dp(12),dp(14),dp(2));root.addView(header,hp);
        LinearLayout brand = new LinearLayout(this);brand.setGravity(Gravity.CENTER_VERTICAL);header.addView(brand);
        LinearLayout heading=vertical();brand.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        TextView eyebrow = text("SELLER WORKSPACE",10,0xffc5d3ff,true);eyebrow.setLetterSpacing(0.13f);heading.addView(eyebrow);
        TextView title = text("Label Master",28,Color.WHITE,true);heading.addView(title);
        floatingLabel=new ImageView(this); floatingLabel.setImageResource(R.drawable.hero_label); floatingLabel.setPadding(dp(6),dp(6),dp(6),dp(6)); floatingLabel.setBackground(gradient(Color.WHITE,0xffbac8ff,15));floatingLabel.setElevation(dp(9));floatingLabel.setRotation(12f);brand.addView(floatingLabel,new LinearLayout.LayoutParams(dp(62),dp(66)));
        floatingMotion=android.animation.ObjectAnimator.ofFloat(floatingLabel,"translationY",0f,-dp(4),0f);floatingMotion.setDuration(2200);floatingMotion.setRepeatCount(android.animation.ValueAnimator.INFINITE);floatingMotion.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        TextView tagline=text("All marketplaces. One label solution.",13,0xffe2e7ff,false);tagline.setPadding(0,dp(12),0,0);header.addView(tagline);
        serverStatus=text("Connecting to server…",12,0xffdce5ff,true);serverStatus.setPadding(0,dp(10),0,0);header.addView(serverStatus);
        panel = vertical(); panel.setPadding(dp(18),dp(18),dp(18),dp(18)); panel.setBackground(round(Color.WHITE,24));panel.setElevation(dp(4));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1,-2); pl.setMargins(dp(14),dp(16),dp(14),dp(10)); root.addView(panel,pl);
        LinearLayout tabs = new LinearLayout(this); tabs.setOrientation(LinearLayout.HORIZONTAL); tabs.setBackground(round(0xffeef1fa,16));tabs.setPadding(dp(4),dp(4),dp(4),dp(4));panel.addView(tabs);
        crop = button("Label Cropper",BLUE); awb = button("AWB Paste",BLUE);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0,dp(48),1); tl.setMargins(0,0,dp(4),0); tabs.addView(crop,tl);
        LinearLayout.LayoutParams tr = new LinearLayout.LayoutParams(0,dp(48),1); tr.setMargins(dp(4),0,0,0); tabs.addView(awb,tr);
        crop.setOnClickListener(v -> setMode("crop")); awb.setOnClickListener(v -> setMode("awb"));
        label("01   Select marketplace"); marketGrid=vertical(); panel.addView(marketGrid,new LinearLayout.LayoutParams(-1,-2));
        label("02   Output size"); size = new Spinner(this,Spinner.MODE_DROPDOWN); size.setBackgroundTintList(ColorStateList.valueOf(0xff8291c9));size.setPadding(dp(10),0,dp(10),0);panel.addView(size,new LinearLayout.LayoutParams(-1,dp(50)));
        label("03   Original shipping label PDF"); pick = button("↑   Choose PDF",PALE); GradientDrawable upload=round(0xfff7f8ff,16);upload.setStroke(dp(1),0xff8595dc,dp(5),dp(4));pick.setBackground(upload); panel.addView(pick,new LinearLayout.LayoutParams(-1,dp(72))); pick.setOnClickListener(v -> pickPdf());
        selected = text("No PDF selected",13,MUTED,false); selected.setPadding(0,dp(8),0,dp(6)); panel.addView(selected);
        notes = text("",13,INK,false); notes.setBackground(round(0xfff0f3ff,12)); notes.setPadding(dp(12),dp(12),dp(12),dp(12)); panel.addView(notes);
        authToggle = button("Server login (if required)",PALE); panel.addView(authToggle,new LinearLayout.LayoutParams(-1,dp(45)));
        credentials = vertical(); panel.addView(credentials); credentials.setVisibility(View.GONE);
        username = new EditText(this); username.setSingleLine(); username.setText("seller"); username.setHint("Username"); username.setInputType(InputType.TYPE_CLASS_TEXT); username.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL)); credentials.addView(username);
        password = new EditText(this); password.setSingleLine(); password.setHint("Render app password"); password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); password.setSaveEnabled(false); password.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL)); credentials.addView(password);
        authToggle.setOnClickListener(v -> credentials.setVisibility(credentials.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        process = button("Process PDF",BLUE); LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1,dp(54)); pp.topMargin=dp(12); panel.addView(process,pp); process.setOnClickListener(v -> startProcessing());
        progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); progress.setIndeterminate(true); progress.setIndeterminateTintList(ColorStateList.valueOf(BLUE)); progress.setVisibility(View.GONE); panel.addView(progress,new LinearLayout.LayoutParams(-1,dp(12)));
        status = text("",14,MUTED,false); status.setPadding(0,dp(8),0,dp(6)); panel.addView(status); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        resultCard=vertical();resultCard.setPadding(dp(14),dp(14),dp(14),dp(14));resultCard.setBackground(gradient(0xffe6f8f0,0xfff1fff9,17));resultCard.setElevation(dp(2));
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(8);panel.addView(resultCard,rp);
        resultCard.addView(text("PDF ready",19,GREEN,true));resultInfo=text("",13,MUTED,false);resultInfo.setPadding(0,dp(5),0,dp(8));resultCard.addView(resultInfo);
        save = button("Download PDF",GREEN); resultCard.addView(save,new LinearLayout.LayoutParams(-1,dp(54)));resultCard.setVisibility(View.GONE);save.setOnClickListener(v -> downloadPdf());
        TextView footer = text("Downloads / Label Master  •  Internet required. Print at actual size and verify barcodes before dispatch.",12,MUTED,false); footer.setPadding(dp(20),dp(8),dp(20),dp(20)); root.addView(footer);
        setMode("crop");
        size.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){} public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(!busy&&output!=null&&!selectedSize().equals(outputSize))clearOutput();}});
        panel.setAlpha(0f);panel.setTranslationY(dp(10));panel.animate().alpha(1f).translationY(0).setDuration(240).start();
        warmServer();
        if(state==null) showBrandSplash();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private GradientDrawable gradient(int a,int b,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
    private void skin(Button b,int color){boolean light=color==PALE;int end=color==BLUE?0xff3040bb:color==GREEN?0xff05604e:color;StateListDrawable states=new StateListDrawable();states.addState(new int[]{-android.R.attr.state_enabled},round(0xffb7bfd0,14));states.addState(new int[]{},gradient(color,end,14));b.setBackgroundTintList(null);b.setBackground(new RippleDrawable(ColorStateList.valueOf(light?0x244a55e8:0x30ffffff),states,round(Color.WHITE,14)));b.setTextColor(light?INK:Color.WHITE);b.setElevation(dp(light?1:4));}
    private TextView text(String s,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));return t;}
    private Button button(String s,int color){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setPadding(dp(10),0,dp(10),0);skin(b,color);return b;}
    private void label(String s){TextView t=text(s,14,INK,true);t.setPadding(0,dp(12),0,0);panel.addView(t);}
    private void options(Spinner s,String[] values){ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,values){
        @Override public View getView(int pos,View convert,android.view.ViewGroup parent){TextView t=(TextView)super.getView(pos,convert,parent);t.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));t.setTextColor(INK);return t;}
        @Override public View getDropDownView(int pos,View convert,android.view.ViewGroup parent){TextView t=(TextView)super.getDropDownView(pos,convert,parent);t.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));t.setTextColor(INK);return t;}
        };a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
    private String selectedMarket(){return marketplace;}
    private void setMode(String next){if(busy)return;if(!next.equals(mode))clearOutput();mode=next;if(mode.equals("awb")&&(marketplace.equals("amazon")||marketplace.equals("flipkart")))marketplace="meesho";skin(crop,mode.equals("crop")?BLUE:PALE);skin(awb,mode.equals("awb")?BLUE:PALE);renderMarketCards();updateMarket();}
    private void renderMarketCards(){
        marketGrid.removeAllViews();marketCards.clear();
        String[] names={"Amazon","Flipkart","Meesho","Snapdeal"};String[] keys={"amazon","flipkart","meesho","snapdeal"};
        int[] logos={R.drawable.amazon_logo,R.drawable.flipkart_logo,R.drawable.meesho_logo,R.drawable.snapdeal_logo};
        int[] colors={0xffe88b14,0xff1876d2,0xffdf168b,0xffe22b53};int[] tints={0xfffff3dd,0xffeaf4ff,0xffffeaf6,0xffffeaf0};
        int start=mode.equals("awb")?2:0;
        for(int i=start;i<4;i+=2){LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setClipChildren(false);row.setClipToPadding(false);marketGrid.addView(row,new LinearLayout.LayoutParams(-1,-2));
            for(int j=i;j<i+2;j++){final String key=keys[j];boolean active=key.equals(marketplace);
                LinearLayout card=vertical();card.setGravity(Gravity.CENTER);card.setPadding(dp(8),dp(7),dp(8),dp(7));
                GradientDrawable bg=gradient(active?tints[j]:Color.WHITE,active?0xffffffff:0xfff5f7fc,15);bg.setStroke(dp(active?2:1),active?colors[j]:0xffe0e5f0);
                card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22505be8),bg,null));card.setElevation(dp(active?5:2));
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(82),1);cp.setMargins(dp(3),dp(5),dp(3),dp(5));row.addView(card,cp);
                ImageView image=new ImageView(this);image.setImageResource(logos[j]);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setBackground(round(Color.WHITE,6));image.setPadding(dp(5),dp(2),dp(5),dp(2));card.addView(image,new LinearLayout.LayoutParams(-1,dp(40)));image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                TextView name=text(names[j]+(active?"  ✓":""),12,active?colors[j]:INK,true);name.setGravity(Gravity.CENTER);card.addView(name,new LinearLayout.LayoutParams(-1,-2));name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                card.setContentDescription(names[j]+(active?", selected":""));card.setSelected(active);card.setFocusable(true);card.setEnabled(!busy);marketCards.add(card);
                card.setOnClickListener(v->{if(busy||key.equals(marketplace))return;marketplace=key;clearOutput();renderMarketCards();updateMarket();for(View c:marketCards)if(c.isSelected()){c.setScaleX(.95f);c.setScaleY(.95f);c.animate().scaleX(1f).scaleY(1f).setDuration(180).start();}});
            }
        }
    }
    private void showBrandSplash(){
        final FrameLayout overlay=new FrameLayout(this);overlay.setBackground(gradient(0xfffff6f4,0xffe9e6ff,0));overlay.setClickable(true);overlay.setFocusable(true);screen.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout brand=vertical();brand.setGravity(Gravity.CENTER);brand.setPadding(dp(20),dp(20),dp(20),dp(20));brand.setBackground(gradient(Color.WHITE,0xfffff7fb,30));brand.setElevation(dp(12));
        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(Math.min(dp(300),getResources().getDisplayMetrics().widthPixels-dp(48)),-2,Gravity.CENTER);overlay.addView(brand,bp);
        ImageView original=new ImageView(this);original.setImageResource(R.drawable.trendy_brand);original.setScaleType(ImageView.ScaleType.FIT_CENTER);original.setContentDescription("Trendy SheFinds");brand.addView(original,new LinearLayout.LayoutParams(-1,dp(252)));
        TextView by=text("By Bharti Fashion",17,INK,true);by.setGravity(Gravity.CENTER);by.setPadding(0,dp(12),0,dp(8));brand.addView(by,new LinearLayout.LayoutParams(-1,-2));
        brand.setAlpha(0f);brand.setScaleX(.72f);brand.setScaleY(.72f);brand.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        scroll.setScaleX(.98f);scroll.setScaleY(.98f);
        overlay.postDelayed(()->{if(isFinishing()||isDestroyed())return;brand.animate().scaleX(1.08f).scaleY(1.08f).setDuration(280).start();scroll.animate().scaleX(1f).scaleY(1f).setDuration(280).start();overlay.animate().alpha(0f).setDuration(280).withEndAction(()->{screen.removeView(overlay);root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);if(foreground)floatingMotion.start();}).start();},1100);
    }
    private void updateMarket(){String m=selectedMarket();if(output!=null&&(!m.equals(outputMarket)||!mode.equals(outputMode)))clearOutput();if(m.equals("snapdeal")){options(size,new String[]{"4 × 6 inch","Original label size","A4 size"});size.setEnabled(!busy);}else if(m.equals("meesho")&&mode.equals("awb")){options(size,new String[]{"4 × 6 inch"});size.setEnabled(false);}else{options(size,new String[]{"Original label size"});size.setEnabled(false);}String n;switch(m){case "amazon":n="Extract SKU + Qty from invoice. Add bold text in safe blank space; remove invoice. Keep original label details.";break;case "flipkart":n="Accurately crop the shipping label; remove the invoice without changing original label details.";break;case "meesho":n=mode.equals("awb")?"Keep label and invoice. Add a medium enlarged AWB barcode below the invoice.":"Remove unnecessary exterior white space; keep label and invoice.";break;default:n=mode.equals("awb")?"Remove invoice and add an enlarged original courier AWB barcode.":"Crop the original shipping label and remove invoice pages.";}notes.setText(n);process.setText(mode.equals("awb")?"Paste AWB + Process PDF":m.equals("amazon")?"Add SKU + Qty & Process PDF":"Crop + Process PDF");}
    private String selectedSize(){Object o=size.getSelectedItem();String s=o==null?"":o.toString();return s.startsWith("4")?"4x6":s.startsWith("A4")?"a4":"original";}
    private void pickPdf(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/pdf");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(Exception e){message("No PDF file picker is available on this phone.",true);}}
    private String displayName(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String name=c.getString(0);if(name!=null)return name;}}catch(Exception ignored){}return "Shipping label.pdf";}
    private void message(String s,boolean error){status.setText(s);status.setTextColor(error?0xffa12b2b:MUTED);}
    private void setBusy(boolean b){busy=b;for(View v:new View[]{crop,awb,pick,process,save,authToggle,username,password})v.setEnabled(!b);for(View v:marketCards)v.setEnabled(!b);size.setEnabled(!b&&selectedMarket().equals("snapdeal"));progress.setVisibility(b?View.VISIBLE:View.GONE);}
    private void clearOutput(){if(output!=null)output.delete();output=null;resultCard.setVisibility(View.GONE);}
    private void startProcessing(){if(busy)return;if(inputUri==null){message("Choose an original shipping label PDF first.",true);return;}clearOutput();final Uri uri=inputUri;final String m=selectedMarket(), md=mode, sz=selectedSize(), user=username.getText().toString(), pass=password.getText().toString();setBusy(true);message("Preparing PDF…",false);worker.execute(()->{File local=null;File result=null;try{local=File.createTempFile("input-",".pdf",getCacheDir());try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(local)){if(in==null)throw new IOException("Unable to open selected PDF.");copyLimited(in,out,MAX_INPUT,"PDF exceeds 30 MB.");}result=send(local,m,md,sz,user,pass);final File completed=result;runOnUiThread(()->{if(isFinishing()||isDestroyed()){completed.delete();return;}output=completed;outputName=m+"_"+md+"_labels_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.ROOT).format(new Date())+".pdf";outputMarket=m;outputMode=md;outputSize=sz;setBusy(false);serverStatus.setText("●  Server connected");resultInfo.setText(outputName+"\n"+Formatter.formatFileSize(this,completed.length()));save.setText("Download PDF");resultCard.setVisibility(View.VISIBLE);resultCard.setAlpha(0f);resultCard.setTranslationY(dp(8));resultCard.animate().alpha(1f).translationY(0).setDuration(200).start();message("Processing complete. Tap Download PDF.",false);scroll.post(()->scroll.smoothScrollTo(0,resultCard.getBottom()+panel.getTop()));});}catch(Exception ex){if(result!=null)result.delete();final String msg=ex instanceof java.net.SocketTimeoutException?"Server timed out. Try again after the Render service wakes up.":ex.getMessage();runOnUiThread(()->{if(isFinishing()||isDestroyed())return;setBusy(false);message(msg==null?"Processing failed. Try again.":msg,true);});}finally{if(local!=null)local.delete();}});}
    private File send(File local,String m,String md,String sz,String user,String pass)throws IOException{
        String boundary="LabelMaster"+UUID.randomUUID().toString().replace("-","");
        String fields=field(boundary,"marketplace",m)+field(boundary,"mode",md)+field(boundary,"size",sz)+"--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"shipping-label.pdf\"\r\nContent-Type: application/pdf\r\n\r\n";
        byte[] prefix=fields.getBytes(StandardCharsets.UTF_8),suffix=("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8);
        HttpURLConnection conn=(HttpURLConnection)new URL(SERVER+"/api/process").openConnection();File result=null;boolean success=false;
        try{conn.setConnectTimeout(30000);conn.setReadTimeout(240000);conn.setInstanceFollowRedirects(false);conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);conn.setRequestProperty("Accept","application/pdf, application/json");if(!pass.isEmpty())conn.setRequestProperty("Authorization","Basic "+Base64.encodeToString((user+":"+pass).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));conn.setFixedLengthStreamingMode(prefix.length+local.length()+suffix.length);
            stage("Uploading PDF…");try(OutputStream out=conn.getOutputStream();InputStream in=new FileInputStream(local)){out.write(prefix);copyLimited(in,out,MAX_INPUT,"PDF exceeds 30 MB.");out.write(suffix);}
            stage("Processing on server…");int code=conn.getResponseCode();if(code==401)throw new IOException("Login required. Open Server login and enter your existing username and password.");if(code!=200){String msg="Server error ("+code+").";try(InputStream err=conn.getErrorStream()){if(err!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[1024];int n;while(b.size()<16384&&(n=err.read(buf))!=-1)b.write(buf,0,n);JSONObject json=new JSONObject(b.toString("UTF-8"));msg=json.optString("error",msg);}}catch(Exception ignored){}throw new IOException(msg);}
            String type=conn.getContentType();if(type==null||!type.toLowerCase(Locale.ROOT).contains("application/pdf"))throw new IOException("Server did not return a PDF.");stage("Receiving processed PDF…");result=File.createTempFile("output-",".pdf",getCacheDir());try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(result)){copyLimited(in,out,MAX_OUTPUT,"Output exceeds the app's 100 MB limit.");}try(InputStream in=new FileInputStream(result)){byte[] signature=new byte[5];int off=0,n;while(off<5&&(n=in.read(signature,off,5-off))>0)off+=n;if(off!=5||!new String(signature,StandardCharsets.US_ASCII).equals("%PDF-"))throw new IOException("Invalid PDF response.");}success=true;return result;
        }finally{conn.disconnect();if(!success&&result!=null)result.delete();}
    }
    private static String field(String b,String key,String value){return "--"+b+"\r\nContent-Disposition: form-data; name=\""+key+"\"\r\n\r\n"+value+"\r\n";}
    private static void copyLimited(InputStream in,OutputStream out,long limit,String msg)throws IOException{byte[] buffer=new byte[65536];long total=0;int n;while((n=in.read(buffer))!=-1){total+=n;if(total>limit)throw new IOException(msg);out.write(buffer,0,n);}}
    private void stage(String label){runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()&&busy)message(label,false);});}
    // One health request at launch, not a periodic keep-alive. Never sends credentials or PDFs.
    private void warmServer(){new Thread(()->{HttpURLConnection c=null;boolean ok=false;try{c=(HttpURLConnection)new URL(SERVER+"/health").openConnection();c.setConnectTimeout(15000);c.setReadTimeout(90000);c.setInstanceFollowRedirects(false);c.setRequestMethod("GET");c.setUseCaches(false);if(c.getResponseCode()==200){String type=c.getContentType();if(type!=null&&type.contains("application/json")){try(InputStream in=c.getInputStream()){ByteArrayOutputStream buf=new ByteArrayOutputStream();copyLimited(in,buf,4096,"Unexpected health response");ok="ok".equals(new JSONObject(buf.toString("UTF-8")).optString("status"));}}}}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}final boolean ready=ok;runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()&&!serverStatus.getText().toString().equals("●  Server connected"))serverStatus.setText(ready?"●  Server connected":"Server may be waking up");});},"label-server-warmup").start();}
    private void downloadPdf(){
        if(output==null||busy||downloading)return;
        if(Build.VERSION.SDK_INT<29&&checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},STORAGE);return;}
        final File source=output;final String name=outputName;downloading=true;setBusy(true);message("Downloading to your phone…",false);
        worker.execute(()->{try{writeDownload(source,name);runOnUiThread(()->{if(isDestroyed()||isFinishing())return;downloading=false;setBusy(false);clearOutput();message("Downloaded successfully • Downloads / Label Master / "+name,false);});}catch(Exception e){runOnUiThread(()->{if(isDestroyed()||isFinishing())return;downloading=false;setBusy(false);message("Download failed. Check available storage and tap Download PDF to retry.",true);});}});
    }
    private void writeDownload(File source,String name)throws IOException{
        if(Build.VERSION.SDK_INT>=29){
            ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);values.put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf");values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Label Master");values.put(MediaStore.MediaColumns.IS_PENDING,1);
            Uri dest=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);if(dest==null)throw new IOException("Cannot create download.");boolean published=false;
            try{try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(dest,"w")){if(out==null)throw new IOException("Cannot open download.");copyLimited(in,out,MAX_OUTPUT,"Output too large.");}ContentValues done=new ContentValues();done.put(MediaStore.MediaColumns.IS_PENDING,0);if(getContentResolver().update(dest,done,null,null)!=1)throw new IOException("Cannot publish download.");published=true;}finally{if(!published)getContentResolver().delete(dest,null,null);}
        }else{
            File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"Label Master");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create Downloads folder.");File dest=new File(dir,name);if(!dest.createNewFile())throw new IOException("File already exists.");boolean ok=false;try{try(InputStream in=new FileInputStream(source);OutputStream out=new FileOutputStream(dest)){copyLimited(in,out,MAX_OUTPUT,"Output too large.");}ok=true;}finally{if(!ok)dest.delete();}MediaScannerConnection.scanFile(this,new String[]{dest.getAbsolutePath()},new String[]{"application/pdf"},null);
        }
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==STORAGE){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)downloadPdf();else message("Allow storage permission to download the PDF on this Android version.",true);}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=PICK||result!=RESULT_OK||data==null||data.getData()==null)return;clearOutput();inputUri=data.getData();selected.setText(displayName(inputUri));message("Ready to process.",false);}
    @Override protected void onStop(){foreground=false;if(floatingMotion!=null)floatingMotion.cancel();super.onStop();}
    @Override protected void onStart(){super.onStart();foreground=true;if(floatingMotion!=null&&screen!=null&&screen.getChildCount()==1)floatingMotion.start();}
    @Override protected void onDestroy(){if(floatingMotion!=null)floatingMotion.cancel();if(downloading&&output!=null){final File pending=output;worker.execute(()->pending.delete());}else clearOutput();worker.shutdown();super.onDestroy();}
}
