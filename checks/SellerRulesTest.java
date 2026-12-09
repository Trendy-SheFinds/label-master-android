package com.trendyshefinds.labelmaster;
import java.io.*;import java.util.*;
public class SellerRulesTest {
    static int n;static void check(boolean condition){if(!condition)throw new AssertionError("Test "+(n+1));n++;}
    static void reject(Runnable task){try{task.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException ok){n++;}}
    public static void main(String[] args)throws Exception{
        check(SellerRules.money("179.50")==17950);check(SellerRules.money("0")==0);check(SellerRules.moneyText(-12345).equals("-123.45"));reject(()->SellerRules.money("-1"));reject(()->SellerRules.money("1.001"));reject(()->SellerRules.money("NaN"));
        check(SellerRules.qty("2",false)==2);check(SellerRules.qty("0",true)==0);reject(()->SellerRules.qty("0",false));reject(()->SellerRules.qty("1.5",false));reject(()->SellerRules.qty("-2",true));
        check(SellerRules.date("2024-02-29").equals("2024-02-29"));reject(()->SellerRules.date("2026-02-29"));reject(()->SellerRules.date("2026-12-99"));check(SellerRules.market("amazon").equals("Amazon"));reject(()->SellerRules.market("Unknown"));
        check(Arrays.equals(SellerRules.range("1-3,5,2",5),new int[]{0,1,2,4}));reject(()->SellerRules.range("0",5));reject(()->SellerRules.range("4-2",5));reject(()->SellerRules.range("6",5));reject(()->SellerRules.range("1,",5));
        List<List<String>> rows=SellerRules.readCsv(new StringReader("\ufeffdate,marketplace,awb,order_id,sku,qty\r\n2026-12-09,Amazon,00123,A1,\"SKU,BLUE\",2\n"),10);check(rows.size()==2);check(rows.get(0).get(0).equals("date"));check(rows.get(1).get(2).equals("00123"));check(rows.get(1).get(4).equals("SKU,BLUE"));check(SellerRules.readCsv(new StringReader("\"x\"\"y\",\"a\nb\""),2).get(0).equals(Arrays.asList("x\"y","a\nb")));check(SellerRules.csv("=1+2").equals("\"'=1+2\""));try{SellerRules.readCsv(new StringReader("\"bad"),2);throw new AssertionError();}catch(IOException ok){n++;}try{SellerRules.readCsv(new StringReader("a\nb\nc"),2);throw new AssertionError();}catch(IOException ok){n++;}
        System.out.println(n+" validation checks passed.");
    }
}
