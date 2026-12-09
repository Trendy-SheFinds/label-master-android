package com.trendyshefinds.labelmaster;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

/** Notification opens exactly the already downloaded file. */
public final class OpenPdfActivity extends Activity {
    @Override public void onCreate(Bundle saved){super.onCreate(saved);open(this,getIntent().getData());finish();}
    static void open(Context c,Uri uri){if(uri==null)return;try{
        Intent view=new Intent(Intent.ACTION_VIEW);view.setDataAndType(uri,"application/pdf");view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);view.setClipData(ClipData.newRawUri("PDF",uri));
        c.startActivity(view);
    }catch(ActivityNotFoundException e){Toast.makeText(c,"Install a PDF viewer to open this file. Your file is still saved.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(c,"Could not open the PDF. Check Downloads or History.",Toast.LENGTH_LONG).show();}}
}
