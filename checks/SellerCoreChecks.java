package com.trendyshefinds.labelmaster;
import java.io.StringReader;
import java.util.*;

public final class SellerCoreChecks {
    private static int checks=0;
    private static void ok(boolean value,String name){if(!value)throw new AssertionError(name);checks++;}
    private static void rejects(Runnable code,String name){boolean failed=false;try{code.run();}catch(IllegalArgumentException e){failed=true;}ok(failed,name);}
    public static void main(String[] args)throws Exception{
        ok(SellerRules.money("1.23")==123,"paise conversion");
        ok(SellerRules.money("0.01")==1,"one paisa");
        ok(SellerRules.moneyText(-123).equals("-1.23"),"negative profit");
        rejects(()->SellerRules.money("-1"),"negative transaction amount");
        rejects(()->SellerRules.money("1.001"),"sub-paisa amount");
        rejects(()->SellerRules.money("1000000001"),"amount limit");
        ok(SellerRules.qty("3",false)==3,"integer quantity");
        rejects(()->SellerRules.qty("1.5",false),"fractional quantity");
        rejects(()->SellerRules.qty("0",false),"zero order quantity");
        ok(SellerRules.qty("0",true)==0,"zero stock quantity");
        rejects(()->SellerRules.qty("1000001",true),"quantity limit");
        ok(SellerRules.date("2024-02-29").equals("2024-02-29"),"leap date");
        rejects(()->SellerRules.date("2026-02-29"),"invalid date");
        rejects(()->SellerRules.date("2026-13-01"),"invalid month");
        ok(Arrays.equals(SellerRules.range("1-3,2,5",5),new int[]{0,1,2,4}),"ordered unique PDF range");
        rejects(()->SellerRules.range("2-1",5),"inverted PDF range");
        rejects(()->SellerRules.range("6",5),"out-of-range PDF page");
        List<List<String>> csv=SellerRules.readCsv(new StringReader("\uFEFFsku,qty\r\n\"SKU,BLUE\",2\r\n\"A\"\"B\",1"),5);
        ok(csv.size()==3&&csv.get(0).get(0).equals("sku")&&csv.get(1).get(0).equals("SKU,BLUE")&&csv.get(2).get(0).equals("A\"B"),"CSV BOM, comma, CRLF, escaped quote");
        boolean malformed=false;try{SellerRules.readCsv(new StringReader("a,b\n\"unfinished"),5);}catch(java.io.IOException e){malformed=true;}ok(malformed,"malformed CSV rejected");
        ok(SellerRules.csv("=1+1").startsWith("\"'="),"CSV formula protection");
        ok("Amazon".equals(SellerRules.market(" amazon ")),"marketplace canonicalization");
        rejects(()->SellerRules.market("unknown"),"unknown marketplace");
        ok("amazon".equals(MarketHint.suggest("Amazon Seller\nTax Invoice/Bill of Supply/Cash Memo")),"Amazon hint");
        ok("flipkart".equals(MarketHint.suggest("E-Kart Logistics\nOrdered through\nShipping/Customer address:")),"Flipkart hint");
        ok("meesho".equals(MarketHint.suggest("Customer Address Product Details SKU Size Qty Color Order No. Purchase Order No. BILL TO / SHIP TO")),"Meesho hint");
        ok("snapdeal".equals(MarketHint.suggest("Snapdeal DELIVERY ADDRESS SELLER PRODUCT NAME")),"Snapdeal hint");
        ok(MarketHint.suggest("Tax invoice order number SKU qty")==null,"generic invoice is unknown");
        ok(MarketHint.suggest("Amazon Seller Tax Invoice Snapdeal DELIVERY ADDRESS SELLER")==null,"ambiguous document is unknown");
        ok(MarketHint.suggest("")==null,"blank PDF is unknown");
        System.out.println("Passed "+checks+" validation and marketplace-hint checks.");
    }
}
