package com.trendyshefinds.labelmaster;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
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
    private static final int PICK = 101, STORAGE = 103, NOTIFICATIONS = 104;
    private static final String CHANNEL = "label_downloads_v7";
    private static final long MAX_INPUT = 30L * 1024 * 1024, MAX_OUTPUT = 100L * 1024 * 1024;
    private static final int NAVY = 0xff101b39, BLUE = 0xff6742d7, INK = 0xff28203c, MUTED = 0xff625b74, BG = 0xfff5f1fb, GREEN = 0xff087c65, PALE = 0xffe9edff;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout root, panel;
    private Spinner size;
    private LinearLayout marketGrid;
    private final java.util.ArrayList<View> marketCards = new java.util.ArrayList<>();
    private String marketplace = "amazon";
    private FrameLayout screen;
    private ImageView floatingLabel;
    private android.animation.ObjectAnimator floatingMotion;
    private Button crop, awb, pick, process, save;
    private TextView selected, notes, status, serverStatus;
    private LinearLayout resultCard;
    private TextView resultInfo;
    private ScrollView scroll;
    private boolean downloading;
    private LinearLayout shell, navigation, otherPage;
    private final java.util.ArrayList<TextView> navItems=new java.util.ArrayList<>();
    private String activePage="home", historyDate=null, historyMarket="all";
    private int historyRequest=0;
    private android.content.SharedPreferences prefs;
    private Uri resultUri;
    private HistoryStore.Entry pendingHistoryDownload;
    private int outputPages;
    private Button previewButton, printButton, shareButton;
    private HistoryStore historyStore;
    private Uri pendingNotification, lastDownload;
    private String pendingNotificationName;
    private Button openDownload;
    private ProgressBar progress;
    private final java.util.ArrayList<Uri> inputUris=new java.util.ArrayList<>();
    private volatile String batchPrefix="";private Button detectMarket;
    private File output;
    private String outputName, outputSize, outputMarket, outputMode, mode = "crop";
    private boolean busy, foreground;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("label_master_v7",MODE_PRIVATE);historyStore=new HistoryStore(this);createDownloadChannel();
        ScrollView sc = new ScrollView(this); scroll = sc;
        sc.setVerticalScrollBarEnabled(false);
        sc.setFillViewport(true); sc.setBackgroundColor(pageColor());
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        shell=vertical();shell.setBackgroundColor(pageColor());
        shell.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else { v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom()); }
            return insets;
        });
        sc.addView(root); shell.addView(sc,new LinearLayout.LayoutParams(-1,0,1)); screen=new FrameLayout(this); screen.addView(shell,new FrameLayout.LayoutParams(-1,-1)); setContentView(screen); shell.requestApplyInsets();
        // Compact brand header: centered title and original transparent, animated logo.
        LinearLayout header = vertical(); header.setBackground(gradient(0xfffff0ef,0xffe8e5ff,22));
        header.setPadding(dp(10),dp(12),dp(10),dp(10)); header.setElevation(dp(3));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.setMargins(dp(14),dp(10),dp(14),dp(2));root.addView(header,hp);
        LinearLayout brand=new LinearLayout(this);brand.setGravity(Gravity.CENTER_VERTICAL);brand.setClipChildren(false);brand.setClipToPadding(false);
        header.addView(brand,new LinearLayout.LayoutParams(-1,-2));
        // Equal side widths keep the heading geometrically centered, not merely left-aligned.
        int side=dp(64); View balance=new View(this);brand.addView(balance,new LinearLayout.LayoutParams(side,1));
        LinearLayout heading=vertical();heading.setGravity(Gravity.CENTER);brand.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        TextView eyebrow=text("TRENDY SHEFINDS",10,0xff6750a4,true);eyebrow.setGravity(Gravity.CENTER);eyebrow.setLetterSpacing(.08f);heading.addView(eyebrow,new LinearLayout.LayoutParams(-1,-2));
        TextView title=text("Label Master",25,0xff201c49,true);title.setGravity(Gravity.CENTER);title.setPadding(0,dp(3),0,dp(2));heading.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView tagline=text("By Bharti Fashion",12,0xff62557e,false);tagline.setGravity(Gravity.CENTER);heading.addView(tagline,new LinearLayout.LayoutParams(-1,-2));
        FrameLayout logoWrap=new FrameLayout(this);logoWrap.setClipChildren(false);logoWrap.setClipToPadding(false);brand.addView(logoWrap,new LinearLayout.LayoutParams(side,dp(80)));
        floatingLabel=new ImageView(this);floatingLabel.setImageResource(R.drawable.trendy_brand);floatingLabel.setScaleType(ImageView.ScaleType.FIT_CENTER);floatingLabel.setContentDescription("Trendy SheFinds original brand logo");
        FrameLayout.LayoutParams flp=new FrameLayout.LayoutParams(dp(62),dp(74),Gravity.CENTER);logoWrap.addView(floatingLabel,flp);
        floatingMotion=android.animation.ObjectAnimator.ofPropertyValuesHolder(floatingLabel,
                android.animation.PropertyValuesHolder.ofFloat("translationY",0f,-dp(3),0f,dp(3),0f),
                android.animation.PropertyValuesHolder.ofFloat("rotation",0f,-3f,0f,3f,0f));
        floatingMotion.setDuration(3000);floatingMotion.setRepeatCount(android.animation.ValueAnimator.INFINITE);floatingMotion.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        serverStatus=text("Connecting to server…",11,0xff087c65,true);serverStatus.setGravity(Gravity.CENTER);serverStatus.setPadding(0,dp(4),0,0);header.addView(serverStatus,new LinearLayout.LayoutParams(-1,-2));
        panel = vertical(); panel.setPadding(dp(18),dp(18),dp(18),dp(18)); panel.setBackground(round(Color.WHITE,24));panel.setElevation(dp(4));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1,-2); pl.setMargins(dp(14),dp(16),dp(14),dp(10)); root.addView(panel,pl);
        LinearLayout tabs = new LinearLayout(this); tabs.setOrientation(LinearLayout.HORIZONTAL); tabs.setBackground(round(0xffeef1fa,16));tabs.setPadding(dp(4),dp(4),dp(4),dp(4));panel.addView(tabs);
        crop = button("Label Cropper",BLUE); awb = button("AWB Paste",BLUE);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0,dp(48),1); tl.setMargins(0,0,dp(4),0); tabs.addView(crop,tl);
        LinearLayout.LayoutParams tr = new LinearLayout.LayoutParams(0,dp(48),1); tr.setMargins(dp(4),0,0,0); tabs.addView(awb,tr);
        crop.setOnClickListener(v -> setMode("crop")); awb.setOnClickListener(v -> setMode("awb"));
        label("01   Select marketplace"); marketGrid=vertical(); panel.addView(marketGrid,new LinearLayout.LayoutParams(-1,-2));
        label("02   Output size"); size = new Spinner(this,Spinner.MODE_DROPDOWN); size.setBackgroundTintList(ColorStateList.valueOf(0xff8291c9));size.setPadding(dp(10),0,dp(10),0);panel.addView(size,new LinearLayout.LayoutParams(-1,dp(50)));
        label("03   Original shipping label PDFs"); pick = button("↑   Choose PDF(s)",PALE); GradientDrawable upload=round(0xfff7f8ff,16);upload.setStroke(dp(1),0xff8595dc,dp(5),dp(4));pick.setBackground(upload); panel.addView(pick,new LinearLayout.LayoutParams(-1,dp(72))); pick.setOnClickListener(v -> pickPdf());
        selected = text("No PDF selected",13,MUTED,false); selected.setPadding(0,dp(8),0,dp(6)); panel.addView(selected);detectMarket=button("Suggest marketplace from PDF",PALE);panel.addView(detectMarket,new LinearLayout.LayoutParams(-1,dp(46)));detectMarket.setOnClickListener(v->suggestMarket());
        notes = text("",13,INK,false); notes.setBackground(round(0xfff0f3ff,12)); notes.setPadding(dp(12),dp(12),dp(12),dp(12)); panel.addView(notes);
        process = button("Process PDF",BLUE); LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1,dp(54)); pp.topMargin=dp(12); panel.addView(process,pp); process.setOnClickListener(v -> startProcessing());
        progress = new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); progress.setIndeterminate(true); progress.setIndeterminateTintList(ColorStateList.valueOf(BLUE)); progress.setVisibility(View.GONE); panel.addView(progress,new LinearLayout.LayoutParams(-1,dp(12)));
        status = text("",14,MUTED,false); status.setPadding(0,dp(8),0,dp(6)); panel.addView(status); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        resultCard=vertical();resultCard.setPadding(dp(14),dp(14),dp(14),dp(14));resultCard.setBackground(gradient(0xffe6f8f0,0xfff1fff9,17));resultCard.setElevation(dp(2));
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(8);panel.addView(resultCard,rp);
        TextView success=text("✓  Processing Successful!",19,GREEN,true);success.setGravity(Gravity.CENTER);resultCard.addView(success);resultInfo=text("",13,MUTED,false);resultInfo.setPadding(0,dp(5),0,dp(8));resultCard.addView(resultInfo);
        save = button("Download PDF",GREEN); resultCard.addView(save,new LinearLayout.LayoutParams(-1,dp(54)));resultCard.setVisibility(View.GONE);save.setOnClickListener(v -> downloadPdf());
        openDownload=button("Open PDF",PALE);resultCard.addView(openDownload,new LinearLayout.LayoutParams(-1,dp(48)));openDownload.setVisibility(View.GONE);openDownload.setOnClickListener(v->OpenPdfActivity.open(this,lastDownload));
        LinearLayout resultActions=new LinearLayout(this);resultCard.addView(resultActions,new LinearLayout.LayoutParams(-1,-2));
        previewButton=smallAction(resultActions,"Preview",()->OpenPdfActivity.open(this,resultUri));
        printButton=smallAction(resultActions,"Print",()->printPdf(resultUri,outputName));
        shareButton=smallAction(resultActions,"Share",()->sharePdf(resultUri));
        otherPage=vertical();LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-1,-2);op.setMargins(dp(14),dp(12),dp(14),dp(8));root.addView(otherPage,op);
        TextView footer = text("Downloads / Label Master  •  Download, tap notification, and open instantly.",12,MUTED,false); footer.setPadding(dp(20),dp(8),dp(20),dp(20)); root.addView(footer);
        setMode("crop");
        size.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){} public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(!busy&&output!=null&&!selectedSize().equals(outputSize))clearOutput();}});
        panel.setAlpha(0f);panel.setTranslationY(dp(10));panel.animate().alpha(1f).translationY(0).setDuration(240).start();
        makeNavigation();switchPage("home");
        warmServer();
        if(state==null) showBrandSplash();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private GradientDrawable gradient(int a,int b,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
    private void skin(Button b,int color){boolean light=color==PALE;int end=color==BLUE?0xff5730b7:color==GREEN?0xff05604e:color==0xffa53d87?0xff842d82:color;StateListDrawable states=new StateListDrawable();states.addState(new int[]{-android.R.attr.state_enabled},round(0xffb7bfd0,14));states.addState(new int[]{},gradient(color,end,14));b.setBackgroundTintList(null);b.setBackground(new RippleDrawable(ColorStateList.valueOf(light?0x244a55e8:0x30ffffff),states,round(Color.WHITE,14)));b.setTextColor(light?INK:Color.WHITE);b.setElevation(dp(light?1:4));}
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
        shell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout brand=vertical();brand.setGravity(Gravity.CENTER);brand.setPadding(dp(20),dp(20),dp(20),dp(20));brand.setBackground(gradient(Color.WHITE,0xfffff7fb,30));brand.setElevation(dp(12));
        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(Math.min(dp(300),getResources().getDisplayMetrics().widthPixels-dp(48)),-2,Gravity.CENTER);overlay.addView(brand,bp);
        ImageView original=new ImageView(this);original.setImageResource(R.drawable.trendy_brand);original.setScaleType(ImageView.ScaleType.FIT_CENTER);original.setContentDescription("Trendy SheFinds");brand.addView(original,new LinearLayout.LayoutParams(-1,dp(252)));
        TextView by=text("By Bharti Fashion",17,INK,true);by.setGravity(Gravity.CENTER);by.setPadding(0,dp(12),0,dp(8));brand.addView(by,new LinearLayout.LayoutParams(-1,-2));
        brand.setAlpha(0f);brand.setScaleX(.72f);brand.setScaleY(.72f);brand.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        scroll.setScaleX(.98f);scroll.setScaleY(.98f);
        overlay.postDelayed(()->{if(isFinishing()||isDestroyed())return;brand.animate().scaleX(1.08f).scaleY(1.08f).setDuration(280).start();scroll.animate().scaleX(1f).scaleY(1f).setDuration(280).start();overlay.animate().alpha(0f).setDuration(280).withEndAction(()->{screen.removeView(overlay);shell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);if(foreground)floatingMotion.start();}).start();},1100);
    }
    private void updateMarket(){String m=selectedMarket();if(output!=null&&(!m.equals(outputMarket)||!mode.equals(outputMode)))clearOutput();if(m.equals("snapdeal")){options(size,new String[]{"4 × 6 inch","Original label size","A4 size"});size.setEnabled(!busy);}else if(m.equals("meesho")&&mode.equals("awb")){options(size,new String[]{"4 × 6 inch"});size.setEnabled(false);}else{options(size,new String[]{"Original label size"});size.setEnabled(false);}String n;switch(m){case "amazon":n="Extract SKU + Qty from invoice. Add bold text in safe blank space; remove invoice. Keep original label details.";break;case "flipkart":n="Accurately crop the shipping label; remove the invoice without changing original label details.";break;case "meesho":n=mode.equals("awb")?"Keep label and invoice. Add a medium enlarged AWB barcode below the invoice.":"Remove unnecessary exterior white space; keep label and invoice.";break;default:n=mode.equals("awb")?"Remove invoice and add an enlarged original courier AWB barcode.":"Crop the original shipping label and remove invoice pages.";}notes.setText(n);process.setText(mode.equals("awb")?"Paste AWB + Process PDF":m.equals("amazon")?"Add SKU + Qty & Process PDF":"Crop + Process PDF");}
    private String selectedSize(){Object o=size.getSelectedItem();String s=o==null?"":o.toString();return s.startsWith("4")?"4x6":s.startsWith("A4")?"a4":"original";}
    private void pickPdf(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/pdf");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(Exception e){message("No PDF file picker is available on this phone.",true);}}
    private String displayName(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String name=c.getString(0);if(name!=null)return name;}}catch(Exception ignored){}return "Shipping label.pdf";}
    private void message(String s,boolean error){status.setText(s);status.setTextColor(error?0xffa12b2b:MUTED);}
    private void setBusy(boolean b){busy=b;for(View v:new View[]{crop,awb,pick,detectMarket,process,save,openDownload,previewButton,printButton,shareButton})v.setEnabled(!b);for(View v:marketCards)v.setEnabled(!b);size.setEnabled(!b&&selectedMarket().equals("snapdeal"));progress.setVisibility(b?View.VISIBLE:View.GONE);}
    private void clearOutput(){if(output!=null)output.delete();output=null;lastDownload=null;resultUri=null;outputPages=0;openDownload.setVisibility(View.GONE);resultCard.setVisibility(View.GONE);}
    private String dateKey(long time){return new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date(time));}
    private String marketName(String value){return value.length()==0?value:value.substring(0,1).toUpperCase(Locale.ROOT)+value.substring(1);}
    private void animateIn(View v){v.setAlpha(0f);v.setTranslationY(dp(8));v.animate().alpha(1f).translationY(0).setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}
    private void suggestMarket(){
        if(busy)return;if(inputUris.isEmpty()){message("Choose original label PDF(s) first.",true);return;}
        final java.util.ArrayList<Uri> uris=new java.util.ArrayList<>(inputUris);setBusy(true);message("Checking marketplace text locally…",false);
        worker.execute(()->{String guess=null,problem=null;try{
            long total=0;com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(getApplicationContext());
            for(int i=0;i<uris.size();i++){
                File local=File.createTempFile("detect-",".pdf",getCacheDir());try{
                    try(InputStream in=getContentResolver().openInputStream(uris.get(i));OutputStream out=new FileOutputStream(local)){if(in==null)throw new IOException("Unable to open PDF");copyLimited(in,out,Math.min(MAX_INPUT,MAX_OUTPUT-total),"PDF selection exceeds size limits.");}
                    total+=local.length();
                    String found;try(com.tom_roush.pdfbox.pdmodel.PDDocument doc=com.tom_roush.pdfbox.pdmodel.PDDocument.load(local,com.tom_roush.pdfbox.io.MemoryUsageSetting.setupTempFileOnly())){
                        if(doc.isEncrypted()||doc.getNumberOfPages()==0)throw new IOException("Cannot inspect encrypted or empty PDF.");
                        com.tom_roush.pdfbox.text.PDFTextStripper reader=new com.tom_roush.pdfbox.text.PDFTextStripper();reader.setStartPage(1);reader.setEndPage(Math.min(3,doc.getNumberOfPages()));found=MarketHint.suggest(reader.getText(doc));
                    }
                    if(found==null){problem="No reliable marketplace hint for file "+(i+1)+". Select manually.";break;}
                    if(guess!=null&&!guess.equals(found)){problem="Different marketplaces detected. Process each marketplace separately.";break;}guess=found;
                }finally{local.delete();}
            }
        }catch(Exception e){problem=e.getMessage()==null?"Unable to detect marketplace. Select manually.":e.getMessage();}
        final String match=problem==null?guess:null,reason=problem;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;setBusy(false);if(match==null){message(reason==null?"No reliable marketplace hint. Select manually.":reason,true);return;}
            message("Suggested: "+marketName(match)+". Confirm the marketplace before processing.",false);
            boolean cropOnly=match.equals("amazon")||match.equals("flipkart");
            new AlertDialog.Builder(this).setTitle("Suggested marketplace: "+marketName(match)).setMessage("This is a text-based hint from the first three pages, not a guarantee. Confirm it matches the original labels."+(cropOnly&&mode.equals("awb")?" Selecting this marketplace switches to Label Cropper.":"")).setNegativeButton("Keep manual selection",null).setPositiveButton("Use "+marketName(match),(d,w)->{if(cropOnly&&mode.equals("awb"))setMode("crop");if(!marketplace.equals(match))clearOutput();marketplace=match;renderMarketCards();updateMarket();message("Marketplace selected. Review the mode and process the PDFs.",false);}).show();
        });});
    }
    private void startProcessing(){
        if(busy)return;
        if(inputUris.isEmpty()){message("Choose an original shipping label PDF first.",true);return;}
        if(inputUris.size()>1){new AlertDialog.Builder(this).setTitle("Confirm bulk processing").setMessage("Process "+inputUris.size()+" PDFs as "+marketName(selectedMarket())+" ("+mode+"). All files must be from the selected marketplace and use the same processing mode. Results will be merged into one PDF in the displayed file order. If any file fails, no combined output is saved.").setNegativeButton("Cancel",null).setPositiveButton("Process all",(d,w)->beginProcessing()).show();return;}
        beginProcessing();
    }
    private void beginProcessing(){
        if(busy||inputUris.isEmpty())return;
        clearOutput();final java.util.ArrayList<Uri> uris=new java.util.ArrayList<>(inputUris);final String m=selectedMarket(),md=mode,sz=selectedSize();
        setBusy(true);message("Preparing PDF…",false);final long started=android.os.SystemClock.elapsedRealtime();
        worker.execute(()->{File local=null,result=null;try{
            if(uris.size()==1){local=File.createTempFile("input-",".pdf",getCacheDir());
            try(InputStream in=getContentResolver().openInputStream(uris.get(0));OutputStream out=new FileOutputStream(local)){if(in==null)throw new IOException("Unable to open selected PDF.");copyLimited(in,out,MAX_INPUT,"PDF exceeds 30 MB.");}
            result=send(local,m,md,sz,"","");}
            else result=processBatch(uris,m,md,sz);
            final File completed=result;final long timestamp=System.currentTimeMillis();
            final String filename=m+"_"+md+(uris.size()>1?"_bulk":"")+"_labels_"+new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.ROOT).format(new Date(timestamp))+".pdf";
            int pages=pageCount(completed);final int countedPages=pages;
            String record=null;try{record=historyStore.recordLocal(completed,filename,m,md,timestamp,pages);}catch(Exception ignored){}
            final String recordId=record;final long elapsed=android.os.SystemClock.elapsedRealtime()-started;
            bumpProcessed(md,timestamp,pages);
            runOnUiThread(()->{if(isFinishing()||isDestroyed()){completed.delete();return;}
                outputPages=countedPages;resultUri=recordId!=null?historyStore.localUri(recordId):cachePdfUri(completed);
                output=completed;outputName=filename;outputMarket=m;outputMode=md;outputSize=sz;
                setBusy(false);serverStatus.setText("●  Server connected");resultInfo.setText(outputName+"\n"+Formatter.formatFileSize(this,completed.length())+" • "+(countedPages<0?"Page count unavailable":countedPages+" PDF pages")+"\nTime: "+String.format(Locale.ROOT,"%.1f s",elapsed/1000.0)+" • Completed"+(recordId==null?"\nHistory copy could not be saved; download now.":"\nSaved in local history"));
                save.setText("Download PDF");resultCard.setVisibility(View.VISIBLE);resultCard.setAlpha(0f);resultCard.setTranslationY(dp(8));resultCard.animate().alpha(1f).translationY(0).setDuration(220).start();message(uris.size()>1?"All "+uris.size()+" files processed. Download the combined PDF.":"Processing complete. Tap Download PDF.",false);switchPage("labels");scroll.post(()->scroll.smoothScrollTo(0,resultCard.getBottom()+panel.getTop()));
            });
        }catch(Exception ex){if(result!=null)result.delete();final String msg=ex instanceof java.net.SocketTimeoutException?"Server timed out. Try again after the Render service wakes up.":ex.getMessage();runOnUiThread(()->{if(isFinishing()||isDestroyed())return;setBusy(false);message(msg==null?"Processing failed. Try again.":msg,true);});}
        finally{if(local!=null)local.delete();}});
    }
    private File processBatch(java.util.List<Uri> uris,String m,String md,String sz)throws Exception{
        java.util.ArrayList<File> completed=new java.util.ArrayList<>();File combined=null;boolean ok=false;long inputTotal=0,outputTotal=0;int totalPages=0;
        try{
            for(int i=0;i<uris.size();i++){
                if(isDestroyed()||isFinishing())throw new IOException("Processing canceled because the app screen closed.");
                batchPrefix="File "+(i+1)+"/"+uris.size()+" • ";stage("Preparing PDF…");
                File local=File.createTempFile("bulk-input-",".pdf",getCacheDir());
                try{
                    try(InputStream in=getContentResolver().openInputStream(uris.get(i));OutputStream out=new FileOutputStream(local)){if(in==null)throw new IOException("Unable to open selected PDF.");copyLimited(in,out,Math.min(MAX_INPUT,MAX_OUTPUT-inputTotal),"Input exceeds 30 MB per file or 100 MB combined.");}
                    inputTotal+=local.length();File part=send(local,m,md,sz,"","");completed.add(part);outputTotal+=part.length();if(outputTotal>MAX_OUTPUT)throw new IOException("Combined processed files exceed 100 MB.");
                    int pages=pageCount(part);if(pages<=0)throw new IOException("Server output is not a readable nonempty PDF.");totalPages+=pages;
                }catch(Exception e){throw new IOException("File "+(i+1)+" ("+displayName(uris.get(i))+"): "+(e.getMessage()==null?"Processing failed":e.getMessage()),e);}
                finally{local.delete();}
            }
            batchPrefix="";stage("Combining processed labels…");
            com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(getApplicationContext());
            com.tom_roush.pdfbox.multipdf.PDFMergerUtility merge=new com.tom_roush.pdfbox.multipdf.PDFMergerUtility();
            for(File f:completed)merge.addSource(f);combined=File.createTempFile("output-bulk-",".pdf",getCacheDir());merge.setDestinationFileName(combined.getAbsolutePath());merge.mergeDocuments(com.tom_roush.pdfbox.io.MemoryUsageSetting.setupTempFileOnly());
            if(combined.length()==0||combined.length()>MAX_OUTPUT||pageCount(combined)!=totalPages)throw new IOException("Combined PDF failed size or page-count verification.");
            ok=true;return combined;
        }finally{batchPrefix="";for(File f:completed)f.delete();if(!ok&&combined!=null)combined.delete();}
    }
    private File send(File local,String m,String md,String sz,String user,String pass)throws IOException{
        String boundary="LabelMaster"+UUID.randomUUID().toString().replace("-","");
        String fields=field(boundary,"marketplace",m)+field(boundary,"mode",md)+field(boundary,"size",sz)+"--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"shipping-label.pdf\"\r\nContent-Type: application/pdf\r\n\r\n";
        byte[] prefix=fields.getBytes(StandardCharsets.UTF_8),suffix=("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8);
        HttpURLConnection conn=(HttpURLConnection)new URL(SERVER+"/api/process").openConnection();File result=null;boolean success=false;
        try{conn.setConnectTimeout(30000);conn.setReadTimeout(240000);conn.setInstanceFollowRedirects(false);conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);conn.setRequestProperty("Accept","application/pdf, application/json");if(!pass.isEmpty())conn.setRequestProperty("Authorization","Basic "+Base64.encodeToString((user+":"+pass).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));conn.setFixedLengthStreamingMode(prefix.length+local.length()+suffix.length);
            stage("Uploading PDF…");try(OutputStream out=conn.getOutputStream();InputStream in=new FileInputStream(local)){out.write(prefix);copyLimited(in,out,MAX_INPUT,"PDF exceeds 30 MB.");out.write(suffix);}
            stage("Processing on server…");int code=conn.getResponseCode();if(code!=200){String msg="Server error ("+code+").";try(InputStream err=conn.getErrorStream()){if(err!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[1024];int n;while(b.size()<16384&&(n=err.read(buf))!=-1)b.write(buf,0,n);JSONObject json=new JSONObject(b.toString("UTF-8"));msg=json.optString("error",msg);}}catch(Exception ignored){}throw new IOException(msg);}
            String type=conn.getContentType();if(type==null||!type.toLowerCase(Locale.ROOT).contains("application/pdf"))throw new IOException("Server did not return a PDF.");stage("Receiving processed PDF…");result=File.createTempFile("output-",".pdf",getCacheDir());try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(result)){copyLimited(in,out,MAX_OUTPUT,"Output exceeds the app's 100 MB limit.");}try(InputStream in=new FileInputStream(result)){byte[] signature=new byte[5];int off=0,n;while(off<5&&(n=in.read(signature,off,5-off))>0)off+=n;if(off!=5||!new String(signature,StandardCharsets.US_ASCII).equals("%PDF-"))throw new IOException("Invalid PDF response.");}success=true;return result;
        }finally{conn.disconnect();if(!success&&result!=null)result.delete();}
    }
    private static String field(String b,String key,String value){return "--"+b+"\r\nContent-Disposition: form-data; name=\""+key+"\"\r\n\r\n"+value+"\r\n";}
    private static void copyLimited(InputStream in,OutputStream out,long limit,String msg)throws IOException{byte[] buffer=new byte[65536];long total=0;int n;while((n=in.read(buffer))!=-1){total+=n;if(total>limit)throw new IOException(msg);out.write(buffer,0,n);}}
    private void stage(String label){final String visible=batchPrefix+label;runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()&&busy)message(visible,false);});}
    // One health request at launch, not a periodic keep-alive. Never sends credentials or PDFs.
    private void warmServer(){new Thread(()->{HttpURLConnection c=null;boolean ok=false;try{c=(HttpURLConnection)new URL(SERVER+"/health").openConnection();c.setConnectTimeout(15000);c.setReadTimeout(90000);c.setInstanceFollowRedirects(false);c.setRequestMethod("GET");c.setUseCaches(false);if(c.getResponseCode()==200){String type=c.getContentType();if(type!=null&&type.contains("application/json")){try(InputStream in=c.getInputStream()){ByteArrayOutputStream buf=new ByteArrayOutputStream();copyLimited(in,buf,4096,"Unexpected health response");ok="ok".equals(new JSONObject(buf.toString("UTF-8")).optString("status"));}}}}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}final boolean ready=ok;runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()&&!serverStatus.getText().toString().equals("●  Server connected"))serverStatus.setText(ready?"●  Server connected":"Server may be waking up");});},"label-server-warmup").start();}
    private void downloadPdf(){
        if(output==null||busy||downloading)return;
        if(Build.VERSION.SDK_INT<29&&checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},STORAGE);return;}
        final File source=output;final String name=lastDownload==null?outputName:outputName.replace(".pdf","_"+System.currentTimeMillis()+".pdf");downloading=true;setBusy(true);message("Downloading to your phone…",false);
        worker.execute(()->{try{Uri uri=writeDownload(source,name);bumpDownloads();runOnUiThread(()->{if(isDestroyed()||isFinishing())return;downloading=false;setBusy(false);lastDownload=uri;openDownload.setVisibility(View.VISIBLE);openDownload.setAlpha(0f);openDownload.animate().alpha(1f).setDuration(220).start();save.setText("Download again");message("Downloaded successfully • Downloads / Label Master",false);announceDownload(uri,name);});}catch(Exception e){runOnUiThread(()->{if(isDestroyed()||isFinishing())return;downloading=false;setBusy(false);message("Download failed. Check available storage and tap Download PDF to retry.",true);});}});
    }
    private void createDownloadChannel(){if(Build.VERSION.SDK_INT>=26){NotificationManager nm=getSystemService(NotificationManager.class);NotificationChannel c=new NotificationChannel(CHANNEL,"PDF downloads",NotificationManager.IMPORTANCE_HIGH);c.setDescription("Tap to open your completed label PDFs");c.enableVibration(true);c.enableLights(true);c.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);nm.createNotificationChannel(c);}}
    private void announceDownload(Uri uri,String name){
        if(!prefs.getBoolean("notify",true))return;
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            pendingNotification=uri;pendingNotificationName=name;
            if(!getPreferences(MODE_PRIVATE).getBoolean("notification_asked",false)||shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)){
                getPreferences(MODE_PRIVATE).edit().putBoolean("notification_asked",true).apply();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},NOTIFICATIONS);
            }else {message("PDF saved. Enable app notifications in Settings for download pop-ups, or tap Open PDF.",false);toast("Enable notifications in Settings for download alerts.");}
            return;
        }
        postDownloadNotification(uri,name);
    }
    private void postDownloadNotification(Uri uri,String name){try{
        NotificationManager nm=getSystemService(NotificationManager.class);if(Build.VERSION.SDK_INT>=24&&!nm.areNotificationsEnabled()){message("PDF saved. Enable notifications in phone Settings for download alerts.",false);return;}
        Intent open=new Intent(this,OpenPdfActivity.class);open.setData(uri);open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);open.setClipData(android.content.ClipData.newRawUri("PDF",uri));
        PendingIntent pi=PendingIntent.getActivity(this,uri.toString().hashCode(),open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder n=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        n.setSmallIcon(R.drawable.ic_download_notification)
                .setContentTitle("PDF downloaded successfully")
                .setContentText("Tap to open your processed label PDF")
                .setSubText("Label Master")
                .setStyle(new Notification.BigTextStyle().bigText("Your processed label PDF is ready. Tap this notification to open it instantly."))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setPriority(Notification.PRIORITY_MAX)
                .setDefaults(Notification.DEFAULT_ALL)
                .setOnlyAlertOnce(false)
                .addAction(0,"Open PDF",pi);
        nm.notify(uri.toString().hashCode(),n.build());
    }catch(Exception e){message("PDF saved. Download notification unavailable; tap Open downloaded PDF.",false);}}
    private Uri writeDownload(File source,String name)throws IOException{
        if(Build.VERSION.SDK_INT>=29){
            ContentValues values=new ContentValues();values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);values.put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf");values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Label Master");values.put(MediaStore.MediaColumns.IS_PENDING,1);
            Uri dest=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);if(dest==null)throw new IOException("Cannot create download.");boolean published=false;
            try{try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(dest,"w")){if(out==null)throw new IOException("Cannot open download.");copyLimited(in,out,MAX_OUTPUT,"Output too large.");}ContentValues done=new ContentValues();done.put(MediaStore.MediaColumns.IS_PENDING,0);if(getContentResolver().update(dest,done,null,null)!=1)throw new IOException("Cannot publish download.");published=true;}finally{if(!published)getContentResolver().delete(dest,null,null);}
            return dest;
        }else{
            File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"Label Master");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create Downloads folder.");File dest=new File(dir,name);if(!dest.createNewFile())throw new IOException("File already exists.");boolean ok=false;try{try(InputStream in=new FileInputStream(source);OutputStream out=new FileOutputStream(dest)){copyLimited(in,out,MAX_OUTPUT,"Output too large.");}ok=true;}finally{if(!ok)dest.delete();}MediaScannerConnection.scanFile(this,new String[]{dest.getAbsolutePath()},new String[]{"application/pdf"},null);
            return new Uri.Builder().scheme("content").authority(getPackageName()+".pdfs").appendPath("download").appendPath(name).build();
        }
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);
        if(request==STORAGE){HistoryStore.Entry e=pendingHistoryDownload;pendingHistoryDownload=null;if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED){if(e!=null)downloadHistory(e);else downloadPdf();}else toast("Storage permission is required to save a PDF on this Android version.");}
        if(request==NOTIFICATIONS){Uri uri=pendingNotification;String name=pendingNotificationName;pendingNotification=null;pendingNotificationName=null;if(uri!=null&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)postDownloadNotification(uri,name);else message("PDF saved. Notifications are off; tap Open downloaded PDF.",false);}
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=PICK||result!=RESULT_OK||data==null)return;java.util.LinkedHashSet<Uri> picked=new java.util.LinkedHashSet<>();if(data.getClipData()!=null){if(data.getClipData().getItemCount()>5){message("Select up to 5 PDFs per batch.",true);return;}for(int i=0;i<data.getClipData().getItemCount();i++){Uri u=data.getClipData().getItemAt(i).getUri();if(u!=null)picked.add(u);}}else if(data.getData()!=null)picked.add(data.getData());if(picked.isEmpty())return;clearOutput();inputUris.clear();inputUris.addAll(picked);StringBuilder names=new StringBuilder();if(inputUris.size()>1)names.append(inputUris.size()).append(" PDFs (selected order)\n");for(int i=0;i<inputUris.size();i++){if(i>0)names.append("\n");if(inputUris.size()>1)names.append(i+1).append(". ");names.append(displayName(inputUris.get(i)));}selected.setText(names.toString());message(inputUris.size()>1?"All selected files must use the same marketplace and mode.":"Ready to process.",false);}
    @Override protected void onStop(){foreground=false;if(floatingMotion!=null)floatingMotion.cancel();super.onStop();}
    @Override protected void onStart(){super.onStart();foreground=true;if(floatingMotion!=null&&screen!=null&&screen.getChildCount()==1)floatingMotion.start();}
    @Override protected void onDestroy(){if(floatingMotion!=null)floatingMotion.cancel();if(downloading&&output!=null){final File pending=output;worker.execute(()->pending.delete());}else clearOutput();worker.shutdown();super.onDestroy();}
    private int pageColor(){return prefs.getBoolean("rose",false)?0xfffff0f6:BG;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void bumpProcessed(String md,long timestamp,int pages){synchronized(prefs){String key="day_"+dateKey(timestamp);android.content.SharedPreferences.Editor e=prefs.edit().putLong("processed",prefs.getLong("processed",0)+1).putLong(key,prefs.getLong(key,0)+1);if(md.equals("awb"))e.putLong("awb",prefs.getLong("awb",0)+1);if(pages>=0)e.putLong("pages",prefs.getLong("pages",0)+pages);e.apply();}}
    private void bumpDownloads(){synchronized(prefs){prefs.edit().putLong("downloads",prefs.getLong("downloads",0)+1).apply();}}
    private int pageCount(File f){try(android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(f,android.os.ParcelFileDescriptor.MODE_READ_ONLY))){return renderer.getPageCount();}catch(Exception e){return -1;}}
    private Uri cachePdfUri(File f){return new Uri.Builder().scheme("content").authority(getPackageName()+".pdfs").appendPath("cache").appendPath(f.getName()).build();}
    private void makeNavigation(){
        navigation=new LinearLayout(this);navigation.setGravity(Gravity.CENTER);navigation.setPadding(dp(4),dp(6),dp(4),dp(6));navigation.setBackground(round(Color.WHITE,18));navigation.setElevation(dp(6));shell.addView(navigation,new LinearLayout.LayoutParams(-1,dp(70)));
        String[] keys={"home","labels","history","tools","settings"};String[] names={"Home","Labels","History","Tools","Settings"};int[] icons={R.drawable.nav_home,R.drawable.nav_labels,R.drawable.nav_history,R.drawable.nav_tools,R.drawable.nav_settings};
        for(int i=0;i<keys.length;i++){final String key=keys[i];TextView n=text(names[i],11,MUTED,true);n.setGravity(Gravity.CENTER);android.graphics.drawable.Drawable icon=getDrawable(icons[i]).mutate();icon.setBounds(0,0,dp(23),dp(23));icon.setTint(MUTED);n.setCompoundDrawables(null,icon,null,null);n.setCompoundDrawablePadding(dp(3));n.setPadding(0,dp(6),0,dp(6));n.setContentDescription(names[i]);n.setClickable(true);n.setFocusable(true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(2),0,dp(2),0);navigation.addView(n,lp);navItems.add(n);n.setOnClickListener(v->switchPage(key));}
    }
    private void switchPage(String page){
        if(busy&&!page.equals("labels")){toast("Please finish processing or downloading first.");return;}
        activePage=page;String[] keys={"home","labels","history","tools","settings"};for(int i=0;i<navItems.size();i++){TextView n=navItems.get(i);boolean on=page.equals(keys[i]);n.setBackground(round(on?0xffe9ddff:Color.WHITE,13));n.setTextColor(on?BLUE:MUTED);android.graphics.drawable.Drawable icon=n.getCompoundDrawables()[1];if(icon!=null)icon.setTint(on?BLUE:MUTED);n.setSelected(on);}
        historyRequest++;boolean labels=page.equals("labels");panel.setVisibility(labels?View.VISIBLE:View.GONE);otherPage.setVisibility(labels?View.GONE:View.VISIBLE);otherPage.removeAllViews();
        switch(page){case "home":renderHome();break;case "history":renderHistory();break;case "tools":renderTools();break;case "settings":renderSettings();break;default:break;}
        scroll.scrollTo(0,0);animateIn(labels?panel:otherPage);
    }
    private void heading(LinearLayout parent,String title,String sub){TextView h=text(title,21,INK,true);h.setPadding(0,dp(4),0,dp(4));parent.addView(h);TextView t=text(sub,13,MUTED,false);t.setPadding(0,0,0,dp(9));parent.addView(t);}
    private LinearLayout section(LinearLayout parent,int color){LinearLayout c=vertical();c.setBackground(round(color,17));c.setElevation(dp(2));c.setPadding(dp(14),dp(12),dp(14),dp(12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(dp(2),dp(5),dp(2),dp(5));parent.addView(c,lp);return c;}
    private Button smallAction(LinearLayout row,String title,Runnable task){Button b=button(title,PALE);b.setTextSize(12);b.setPadding(dp(3),0,dp(3),0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);lp.setMargins(dp(2),dp(4),dp(2),0);row.addView(b,lp);b.setOnClickListener(v->task.run());return b;}
    private void action(LinearLayout parent,String title,Runnable r){Button b=button(title,PALE);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.setMargins(0,dp(4),0,dp(4));parent.addView(b,lp);b.setOnClickListener(v->r.run());}
    private void renderHome(){
        heading(otherPage,"Seller Dashboard","Your activity on this phone • since V7");
        String[] titles={"PDFs processed","Today's PDFs","AWB PDFs","PDF downloads"};long[] values={prefs.getLong("processed",0),prefs.getLong("day_"+dateKey(System.currentTimeMillis()),0),prefs.getLong("awb",0),prefs.getLong("downloads",0)};int[] colors={0xffeee5ff,0xffdef6ec,0xffffecd9,0xfffce4f0};
        for(int i=0;i<4;i+=2){LinearLayout row=new LinearLayout(this);otherPage.addView(row);for(int j=i;j<i+2;j++){LinearLayout c=vertical();c.setBackground(round(colors[j],16));c.setPadding(dp(14),dp(12),dp(12),dp(12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(c,lp);c.addView(text(String.valueOf(values[j]),25,INK,true));c.addView(text(titles[j],12,MUTED,false));}}
        LinearLayout detail=section(otherPage,Color.WHITE);detail.addView(text(prefs.getLong("pages",0)+" output PDF pages",16,BLUE,true));detail.addView(text("Page count includes any retained invoice pages; it is not an order count.",12,MUTED,false));
        heading(otherPage,"Quick actions","Choose a tool to start processing");LinearLayout row=new LinearLayout(this);otherPage.addView(row);Button a=button("Label Cropper",BLUE),b=button("AWB Paste",0xffa53d87);for(Button x:new Button[]{a,b}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(62),1);lp.setMargins(dp(3),0,dp(3),0);row.addView(x,lp);}a.setOnClickListener(v->{setMode("crop");switchPage("labels");});b.setOnClickListener(v->{setMode("awb");switchPage("labels");});
        heading(otherPage,"Seller Workspace","Manage imported orders and business records");String[][] work={{"Orders","orders"},{"Smart Packing","packing"},{"Pick List","picklist"},{"Inventory","inventory"},{"Dispatch","dispatch"},{"Returns","returns"},{"Business Reports","finance"},{"Sticker Maker","sticker"}};for(int i=0;i<work.length;i+=2){LinearLayout rr=new LinearLayout(this);otherPage.addView(rr);for(int j=i;j<i+2;j++){final String key=work[j][1];smallAction(rr,work[j][0],()->openSeller(key));}}action(otherPage,"All seller tools",()->openSeller("menu"));
        heading(otherPage,"Supported marketplaces", "Tap to open label processing");int[] logos={R.drawable.amazon_logo,R.drawable.flipkart_logo,R.drawable.meesho_logo,R.drawable.snapdeal_logo};String[] markets={"amazon","flipkart","meesho","snapdeal"};for(int i=0;i<4;i+=2){LinearLayout rr=new LinearLayout(this);otherPage.addView(rr);for(int j=i;j<i+2;j++){final String m=markets[j];ImageView im=new ImageView(this);im.setImageResource(logos[j]);im.setScaleType(ImageView.ScaleType.FIT_CENTER);im.setPadding(dp(9),dp(8),dp(9),dp(8));im.setBackground(round(Color.WHITE,13));im.setContentDescription(marketName(m));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(58),1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));rr.addView(im,lp);im.setOnClickListener(v->{marketplace=m;setMode("crop");updateMarket();switchPage("labels");});}}
    }
    private void renderHistory(){
        heading(otherPage,"Label History","Processed PDFs stored privately on this phone.");
        LinearLayout dates=new LinearLayout(this);otherPage.addView(dates);smallAction(dates,historyDate==null?"All dates ✓":"All dates",()->{historyDate=null;switchPage("history");});smallAction(dates,"Today",()->{historyDate=dateKey(System.currentTimeMillis());switchPage("history");});smallAction(dates,"Choose date",()->{java.util.Calendar c=java.util.Calendar.getInstance();new DatePickerDialog(this,(v,y,m,day)->{historyDate=String.format(Locale.ROOT,"%04d-%02d-%02d",y,m+1,day);switchPage("history");},c.get(java.util.Calendar.YEAR),c.get(java.util.Calendar.MONTH),c.get(java.util.Calendar.DAY_OF_MONTH)).show();});
        if(historyDate!=null)otherPage.addView(text("Date: "+historyDate,13,BLUE,true));Spinner filter=new Spinner(this);String[] markets={"all","amazon","flipkart","meesho","snapdeal"};options(filter,new String[]{"All marketplaces","Amazon","Flipkart","Meesho","Snapdeal"});for(int i=0;i<markets.length;i++)if(markets[i].equals(historyMarket))filter.setSelection(i);otherPage.addView(filter,new LinearLayout.LayoutParams(-1,dp(48)));filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(!historyMarket.equals(markets[pos])){historyMarket=markets[pos];switchPage("history");}}});
        final LinearLayout list=vertical();otherPage.addView(list);list.addView(text("Loading history…",14,MUTED,false));final int request=++historyRequest;final String day=historyDate,market=historyMarket;
        worker.execute(()->{java.util.List<HistoryStore.Entry> rows=historyStore.entries(HistoryStore.LOCAL);runOnUiThread(()->{if(isDestroyed()||isFinishing()||request!=historyRequest||!activePage.equals("history"))return;list.removeAllViews();String prev="";int count=0;for(HistoryStore.Entry e:rows){String d=dateKey(e.time);if(day!=null&&!day.equals(d)||!market.equals("all")&&!market.equals(e.market))continue;count++;if(!d.equals(prev)){list.addView(text(d,14,BLUE,true));prev=d;}LinearLayout c=section(list,Color.WHITE);c.addView(text(marketName(e.market)+" • "+(e.mode.equals("awb")?"AWB Paste":"Label Cropper"),15,INK,true));c.addView(text(e.name,12,MUTED,false));c.addView(text((e.pages>=0?e.pages+" pages • ":"")+Formatter.formatFileSize(this,e.bytes)+" • "+new SimpleDateFormat("hh:mm a",Locale.getDefault()).format(new Date(e.time)),12,MUTED,false));Uri uri=historyStore.localUri(e.id);LinearLayout r=new LinearLayout(this);c.addView(r);smallAction(r,"Open PDF",()->OpenPdfActivity.open(this,uri));smallAction(r,"Share",()->sharePdf(uri));LinearLayout r2=new LinearLayout(this);c.addView(r2);smallAction(r2,"Download",()->downloadHistory(e));smallAction(r2,"Delete",()->new AlertDialog.Builder(this).setTitle("Delete history copy?").setMessage("Files in Downloads are not deleted.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(a,b)->{worker.execute(()->{historyStore.delete(HistoryStore.LOCAL,e.id);runOnUiThread(()->{if(isDestroyed())return;if(uri.equals(resultUri)&&output!=null)resultUri=cachePdfUri(output);if(activePage.equals("history"))switchPage("history");});});}).show());}if(count==0)list.addView(text("No matching PDFs yet. Process a PDF in Labels to get started.",14,MUTED,false));});});
    }
    private void downloadHistory(HistoryStore.Entry e){if(busy)return;if(Build.VERSION.SDK_INT<29&&checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){pendingHistoryDownload=e;requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},STORAGE);return;}setBusy(true);toast("Saving PDF…");worker.execute(()->{try{String name=e.name.replace(".pdf","_"+System.currentTimeMillis()+".pdf");Uri uri=writeDownload(historyStore.pdf(HistoryStore.LOCAL,e.id),name);bumpDownloads();runOnUiThread(()->{if(isDestroyed())return;setBusy(false);toast("PDF saved in Downloads / Label Master");announceDownload(uri,name);});}catch(Exception ex){runOnUiThread(()->{if(!isDestroyed()){setBusy(false);toast("Download failed. Check storage or the history file.");}});}});}
    private void sharePdf(Uri uri){if(uri==null)return;try{Intent i=new Intent(Intent.ACTION_SEND);i.setType("application/pdf");i.putExtra(Intent.EXTRA_STREAM,uri);i.setClipData(android.content.ClipData.newRawUri("PDF",uri));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Share PDF"));}catch(Exception e){toast("Unable to share this PDF.");}}
    private void printPdf(Uri uri,String name){if(uri==null)return;try{android.print.PrintManager pm=(android.print.PrintManager)getSystemService(PRINT_SERVICE);if(pm==null){toast("No Android print service available.");return;}pm.print(name,new android.print.PrintDocumentAdapter(){@Override public void onLayout(android.print.PrintAttributes oldA,android.print.PrintAttributes newA,android.os.CancellationSignal c,LayoutResultCallback cb,Bundle extras){if(c.isCanceled()){cb.onLayoutCancelled();return;}cb.onLayoutFinished(new android.print.PrintDocumentInfo.Builder(name).setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(),!newA.equals(oldA));}@Override public void onWrite(android.print.PageRange[] requested,android.os.ParcelFileDescriptor dest,android.os.CancellationSignal c,WriteResultCallback cb){new Thread(()->{try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new android.os.ParcelFileDescriptor.AutoCloseOutputStream(dest)){if(in==null)throw new IOException();byte[] buf=new byte[65536];int n;while(!c.isCanceled()&&(n=in.read(buf))!=-1)out.write(buf,0,n);if(c.isCanceled())cb.onWriteCancelled();else cb.onWriteFinished(new android.print.PageRange[]{android.print.PageRange.ALL_PAGES});}catch(Exception e){cb.onWriteFailed("Unable to read PDF");}},"label-print").start();}},new android.print.PrintAttributes.Builder().build());}catch(Exception e){toast("Print unavailable. Check your Android print service.");}}
    private void openSeller(String page){Intent i=new Intent(this,SellerActivity.class);i.putExtra("page",page);startActivity(i);}
    private void renderTools(){heading(otherPage,"Seller Tools","Your tools and business workspace");LinearLayout c=section(otherPage,0xffeee5ff);action(c,"Open Seller Workspace",()->openSeller("menu"));action(c,"SKU Generator",()->skuTool());action(c,"Profit Calculator",()->profitTool());String[][] items={{"Barcode Scanner","scanner"},{"Barcode / QR Maker","barcode"},{"PDF Merger","merge"},{"PDF Splitter","split"},{"PDF Optimizer","compress"},{"Duplicate AWB Checker","duplicate"},{"GST Calculator","gst"},{"Product Sticker Designer","sticker"},{"Backup & Restore","backup"}};for(int i=0;i<items.length;i+=2){LinearLayout r=new LinearLayout(this);otherPage.addView(r);for(int j=i;j<Math.min(i+2,items.length);j++){final String key=items[j][1];smallAction(r,items[j][0],()->openSeller(key));}}}
    private EditText fieldInput(LinearLayout form,String hint,boolean number){EditText e=new EditText(this);e.setHint(hint);e.setSingleLine(true);e.setTextSize(14);e.setTypeface(Typeface.DEFAULT);if(number)e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);form.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;}
    private void skuTool(){LinearLayout f=vertical();f.setPadding(dp(18),dp(8),dp(18),dp(8));EditText prefix=fieldInput(f,"Product prefix (e.g. WN_SP_ALS)",false),pack=fieldInput(f,"Pack quantity (e.g. 1)",true),color=fieldInput(f,"Color code (e.g. SB)",false);TextView result=text("",15,BLUE,true);f.addView(result);action(f,"Generate SKU",()->{String p=prefix.getText().toString().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+","_").replaceAll("^_+|_+$","");String c=color.getText().toString().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+","_").replaceAll("^_+|_+$","");try{int q=Integer.parseInt(pack.getText().toString());if(p.isEmpty()||c.isEmpty()||q<=0)throw new Exception();result.setText(p+"_P"+q+"_"+c);}catch(Exception e){result.setText("Enter prefix, positive whole pack quantity and color.");}});action(f,"Copy SKU",()->{String r=result.getText().toString();if(r.matches("[A-Z0-9_]+")){android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cb.setPrimaryClip(android.content.ClipData.newPlainText("SKU",r));toast("SKU copied");}});new AlertDialog.Builder(this).setTitle("SKU Generator").setView(f).setPositiveButton("Close",null).show();}
    private void profitTool(){LinearLayout f=vertical();f.setPadding(dp(18),dp(8),dp(18),dp(8));EditText[] vals=new EditText[7];String[] names={"Sale revenue (₹)","Purchase cost (₹)","Marketplace fees (₹)","Ads cost (₹)","Shipping cost (₹)","Packing cost (₹)","Return / other cost (₹)"};for(int i=0;i<vals.length;i++)vals[i]=fieldInput(f,names[i],true);TextView res=text("Enter amounts on a consistent tax basis.",14,MUTED,false);f.addView(res);action(f,"Calculate",()->{try{java.math.BigDecimal sale=new java.math.BigDecimal(vals[0].getText().toString());if(sale.signum()<0)throw new Exception();java.math.BigDecimal profit=sale;for(int i=1;i<vals.length;i++){String a=vals[i].getText().toString();java.math.BigDecimal n=a.isEmpty()?java.math.BigDecimal.ZERO:new java.math.BigDecimal(a);if(n.signum()<0)throw new Exception();profit=profit.subtract(n);}String margin=sale.signum()==0?"N/A":profit.multiply(java.math.BigDecimal.valueOf(100)).divide(sale,2,java.math.RoundingMode.HALF_UP)+"%";res.setText("Net "+(profit.signum()<0?"loss":"profit")+": ₹"+profit.setScale(2,java.math.RoundingMode.HALF_UP)+"\nMargin: "+margin+"\nEstimate from entered costs only.");}catch(Exception e){res.setText("Enter valid nonnegative amounts; sale revenue is required.");}});ScrollView sc=new ScrollView(this);sc.addView(f);new AlertDialog.Builder(this).setTitle("Profit Calculator").setView(sc).setPositiveButton("Close",null).show();}
    private void renderSettings(){heading(otherPage,"Settings","Customize Label Master");LinearLayout c=section(otherPage,Color.WHITE);Switch rose=new Switch(this);rose.setText("Rose background (pastel)");rose.setTextColor(INK);rose.setChecked(prefs.getBoolean("rose",false));c.addView(rose);rose.setOnCheckedChangeListener((b,on)->{prefs.edit().putBoolean("rose",on).apply();scroll.setBackgroundColor(pageColor());shell.setBackgroundColor(pageColor());});Switch notify=new Switch(this);notify.setText("Download notifications");notify.setTextColor(INK);notify.setChecked(prefs.getBoolean("notify",true));c.addView(notify);notify.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("notify",on).apply());action(c,"Android notification settings",()->{try{Intent i=new Intent(Build.VERSION.SDK_INT>=26?android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS:android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);if(Build.VERSION.SDK_INT>=26)i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());else i.setData(Uri.parse("package:"+getPackageName()));startActivity(i);}catch(Exception e){toast("Open phone Settings → Apps → Label Master.");}});action(c,"Download settings",()->new AlertDialog.Builder(this).setTitle("Download location").setMessage("PDFs save to Downloads / Label Master. History copies are separate and private to the app.").setPositiveButton("OK",null).show());action(c,"Printer settings",()->{try{startActivity(new Intent(android.provider.Settings.ACTION_PRINT_SETTINGS));}catch(Exception e){toast("Open Android Settings and search for Printing.");}});action(c,"Business backup & restore",()->openSeller("backup"));action(c,"About Label Master",()->new AlertDialog.Builder(this).setTitle("Label Master 13.0 beta").setMessage("Trendy SheFinds\nBy Bharti Fashion\n\nUses your existing Render label server. No login. Local history is removed when app data is cleared or the app is uninstalled. Download important PDFs first. Full archive and business-only backup are available in Settings. Marketplace labels still require internet.").setPositiveButton("OK",null).show());}
    @Override public void onBackPressed(){if(!activePage.equals("home")&&!busy){switchPage("home");}else super.onBackPressed();}
}
