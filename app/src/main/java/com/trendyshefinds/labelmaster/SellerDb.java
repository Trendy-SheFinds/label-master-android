package com.trendyshefinds.labelmaster;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
import java.util.*;

/** Separate local database. Does not touch marketplace processing or V7 history. */
final class SellerDb extends SQLiteOpenHelper {
    SellerDb(Context c){super(c,"seller-suite.db",null,2);}
    public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
    public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE stock(sku TEXT PRIMARY KEY, name TEXT NOT NULL, qty INTEGER NOT NULL CHECK(qty>=0), low INTEGER NOT NULL CHECK(low>=0), cost INTEGER NOT NULL CHECK(cost>=0))");
        d.execSQL("CREATE TABLE orders(awb TEXT NOT NULL, market TEXT NOT NULL, order_id TEXT NOT NULL, day TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'Pending' CHECK(status IN ('Pending','Packed','Dispatched')), PRIMARY KEY(market,awb))");
        d.execSQL("CREATE TABLE items(market TEXT NOT NULL, awb TEXT NOT NULL, sku TEXT NOT NULL, qty INTEGER NOT NULL CHECK(qty>0), PRIMARY KEY(market,awb,sku), FOREIGN KEY(market,awb) REFERENCES orders(market,awb) ON DELETE CASCADE)");
        d.execSQL("CREATE TABLE returns(id INTEGER PRIMARY KEY, market TEXT NOT NULL, awb TEXT NOT NULL, day TEXT NOT NULL, kind TEXT NOT NULL CHECK(kind IN ('Customer Return','RTO')), state TEXT NOT NULL CHECK(state IN ('Pending','Received','Damaged','Claim Raised')), note TEXT NOT NULL, UNIQUE(market,awb))");
        d.execSQL("CREATE TABLE ledger(id INTEGER PRIMARY KEY, day TEXT NOT NULL, market TEXT NOT NULL, ref TEXT NOT NULL, kind TEXT NOT NULL CHECK(kind IN ('Sale','Purchase Cost','Fees','Ads','Shipping','Packing','Return Cost','Other Expense','Refund','Settlement Received','Settlement Due')), amount INTEGER NOT NULL CHECK(amount>=0))");
        d.execSQL("CREATE TABLE scans(id INTEGER PRIMARY KEY, day TEXT NOT NULL, code TEXT NOT NULL, format TEXT NOT NULL)");
        createMovements(d);
    }
    private void createMovements(SQLiteDatabase d){
        d.execSQL("CREATE TABLE movements(id INTEGER PRIMARY KEY, day TEXT NOT NULL, sku TEXT NOT NULL, delta INTEGER NOT NULL, before_qty INTEGER NOT NULL CHECK(before_qty>=0), after_qty INTEGER NOT NULL CHECK(after_qty>=0), kind TEXT NOT NULL, market TEXT NOT NULL DEFAULT '', awb TEXT NOT NULL DEFAULT '', CHECK(after_qty=before_qty+delta))");
        d.execSQL("CREATE INDEX movements_ref ON movements(market,awb,kind)");
        d.execSQL("CREATE UNIQUE INDEX movements_once ON movements(market,awb,kind,sku) WHERE kind IN ('Dispatch','Sellable return')");
    }
    public void onUpgrade(SQLiteDatabase d,int old,int next){if(old==1&&next==2){createMovements(d);return;}throw new IllegalStateException("Unsupported database upgrade");}
    List<String[]> rows(String sql,String...args){ArrayList<String[]> result=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery(sql,args)){while(c.moveToNext()){String[] r=new String[c.getColumnCount()];for(int i=0;i<r.length;i++)r[i]=c.getString(i);result.add(r);}}return result;}
    long number(String sql,String...args){try(Cursor c=getReadableDatabase().rawQuery(sql,args)){return c.moveToFirst()?c.getLong(0):0;}}
    private void recordMovement(SQLiteDatabase d,String sku,long before,long after,String kind,String market,String awb){
        if(before==after)return;
        ContentValues v=new ContentValues();v.put("day",SellerRules.today());v.put("sku",sku);v.put("delta",after-before);v.put("before_qty",before);v.put("after_qty",after);v.put("kind",kind);v.put("market",market);v.put("awb",awb);d.insertOrThrow("movements",null,v);
    }
    void stock(String sku,String name,int qty,int low,long cost){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
        boolean exists=number("SELECT count(*) FROM stock WHERE sku=?",sku)>0;long before=number("SELECT qty FROM stock WHERE sku=?",sku);
        ContentValues v=new ContentValues();v.put("sku",sku);v.put("name",name);v.put("qty",qty);v.put("low",low);v.put("cost",cost);
        if(d.insertWithOnConflict("stock",null,v,SQLiteDatabase.CONFLICT_REPLACE)==-1)throw new IllegalStateException("Unable to save stock.");
        recordMovement(d,sku,before,qty,exists?"Manual correction":"Opening stock","","");d.setTransactionSuccessful();
    }finally{d.endTransaction();}}
    private void adjust(SQLiteDatabase d,String sku,int change,String kind,String market,String awb){
        if(number("SELECT count(*) FROM stock WHERE sku=?",sku)!=1)throw new IllegalArgumentException("Create inventory SKU first: "+sku);
        long old=number("SELECT qty FROM stock WHERE sku=?",sku),next=old+change;if(next<0||next>1000000)throw new IllegalArgumentException("Insufficient or invalid stock: "+sku);
        ContentValues v=new ContentValues();v.put("qty",next);if(d.update("stock",v,"sku=?",new String[]{sku})!=1)throw new IllegalStateException("Stock changed. Refresh and try again.");
        recordMovement(d,sku,old,next,kind,market,awb);
    }
    void moveStock(String sku,int change){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{adjust(d,sku,change,change>0?"Stock in":"Stock out","","");d.setTransactionSuccessful();}finally{d.endTransaction();}}
    void dispatchWithStock(String market,String awb){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
        if(number("SELECT count(*) FROM orders WHERE market=? AND awb=? AND status='Packed'",market,awb)!=1)throw new IllegalArgumentException("Only a packed order can be dispatched.");
        List<String[]> lines=rows("SELECT sku,qty FROM items WHERE market=? AND awb=?",market,awb);if(lines.isEmpty())throw new IllegalArgumentException("Order has no SKU lines.");
        for(String[] r:lines)adjust(d,r[0],-Integer.parseInt(r[1]),"Dispatch",market,awb);
        transition(market,awb,"Packed","Dispatched");d.setTransactionSuccessful();
    }finally{d.endTransaction();}}
    void restockSellableReturn(String market,String awb){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
        if(number("SELECT count(*) FROM returns WHERE market=? AND awb=? AND state='Received'",market,awb)!=1)throw new IllegalArgumentException("Return must be marked Received first.");
        if(number("SELECT count(*) FROM movements WHERE market=? AND awb=? AND kind='Sellable return'",market,awb)>0)throw new IllegalArgumentException("This return was already restocked.");
        List<String[]> lines=rows("SELECT sku,-delta FROM movements WHERE market=? AND awb=? AND kind='Dispatch' AND delta<0",market,awb);
        if(lines.isEmpty())throw new IllegalArgumentException("No recorded stock deduction for this AWB. Use manual stock movement after checking inventory.");
        for(String[] r:lines)adjust(d,r[0],Integer.parseInt(r[1]),"Sellable return",market,awb);
        d.setTransactionSuccessful();
    }finally{d.endTransaction();}}
    private void orderLine(SQLiteDatabase d,String[] r){String day=SellerRules.date(r[0]),m=SellerRules.market(r[1]),awb=SellerRules.required(r[2],"AWB",100),id=SellerRules.required(r[3],"Order ID",100),sku=SellerRules.required(r[4],"SKU",150);int qty=SellerRules.qty(r[5],false);List<String[]> prev=rows("SELECT order_id,day,status FROM orders WHERE market=? AND awb=?",m,awb);if(prev.isEmpty()){ContentValues o=new ContentValues();o.put("market",m);o.put("awb",awb);o.put("order_id",id);o.put("day",day);d.insertOrThrow("orders",null,o);}else{String[] p=prev.get(0);if(!p[0].equals(id)||!p[1].equals(day)||!p[2].equals("Pending"))throw new IllegalArgumentException("AWB conflicts with an existing or completed order: "+awb);}
        if(number("SELECT count(*) FROM items WHERE market=? AND awb=? AND sku=?",m,awb,sku)>0)throw new IllegalArgumentException("Duplicate AWB + SKU: "+awb+" / "+sku+". Combine quantity before importing.");ContentValues i=new ContentValues();i.put("market",m);i.put("awb",awb);i.put("sku",sku);i.put("qty",qty);d.insertOrThrow("items",null,i);
    }
    void addOrders(List<String[]> lines){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{for(String[] r:lines){if(r.length!=6)throw new IllegalArgumentException("Each order row needs six columns.");orderLine(d,r);}d.setTransactionSuccessful();}finally{d.endTransaction();}}
    void transition(String market,String awb,String from,String to){if(!(from.equals("Pending")&&to.equals("Packed")||from.equals("Packed")&&to.equals("Dispatched")))throw new IllegalArgumentException("Invalid status transition.");ContentValues v=new ContentValues();v.put("status",to);if(getWritableDatabase().update("orders",v,"market=? AND awb=? AND status=?",new String[]{market,awb,from})!=1)throw new IllegalArgumentException("Order state changed. Refresh and try again.");}
    void returnEntry(String market,String awb,String day,String kind,String state,String note){ContentValues v=new ContentValues();v.put("market",market);v.put("awb",awb);v.put("day",day);v.put("kind",kind);v.put("state",state);v.put("note",note);if(getWritableDatabase().insertWithOnConflict("returns",null,v,SQLiteDatabase.CONFLICT_REPLACE)==-1)throw new IllegalStateException("Unable to save return.");}
    void ledger(String day,String market,String ref,String kind,long amount){ContentValues v=new ContentValues();v.put("day",day);v.put("market",market);v.put("ref",ref);v.put("kind",kind);v.put("amount",amount);getWritableDatabase().insertOrThrow("ledger",null,v);}
    void scan(String code,String format){ContentValues v=new ContentValues();v.put("day",SellerRules.today());v.put("code",code);v.put("format",format);getWritableDatabase().insertOrThrow("scans",null,v);}
    static final String[] TABLES={"stock","orders","items","returns","ledger","scans","movements"};
    JSONObject backup()throws Exception{SQLiteDatabase d=getReadableDatabase();JSONObject result=new JSONObject();result.put("format","label-master-seller-v2");d.beginTransaction();try{for(String table:TABLES){JSONArray a=new JSONArray();try(Cursor c=d.query(table,null,null,null,null,null,null)){while(c.moveToNext()){JSONObject o=new JSONObject();for(int i=0;i<c.getColumnCount();i++){if(c.getType(i)==Cursor.FIELD_TYPE_INTEGER)o.put(c.getColumnName(i),c.getLong(i));else o.put(c.getColumnName(i),c.getString(i));}a.put(o);}}result.put(table,a);}d.setTransactionSuccessful();}finally{d.endTransaction();}return result;}
    void restore(JSONObject j)throws Exception{boolean legacy="label-master-seller-v1".equals(j.getString("format"));if(!legacy&&!"label-master-seller-v2".equals(j.getString("format")))throw new IllegalArgumentException("Invalid backup format.");SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{for(int i=TABLES.length-1;i>=0;i--)d.delete(TABLES[i],null,null);for(String table:TABLES){if(legacy&&table.equals("movements"))continue;JSONArray a=j.getJSONArray(table);if(a.length()>50000)throw new IllegalArgumentException("Backup too large.");Set<String> cols=new HashSet<>();try(Cursor c=d.rawQuery("SELECT * FROM "+table+" LIMIT 0",null)){cols.addAll(Arrays.asList(c.getColumnNames()));}for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);ContentValues v=new ContentValues();for(Iterator<String> it=o.keys();it.hasNext();){String k=it.next();if(!cols.contains(k))throw new IllegalArgumentException("Unknown column.");Object val=o.get(k);if(val instanceof Integer||val instanceof Long)v.put(k,((Number)val).longValue());else if(val instanceof String)v.put(k,(String)val);else throw new IllegalArgumentException("Invalid backup field.");}d.insertOrThrow(table,null,v);}}d.setTransactionSuccessful();}finally{d.endTransaction();}}
}
