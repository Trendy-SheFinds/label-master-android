package com.trendyshefinds.labelmaster;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.*;
import java.io.*;

/** Shared validation, independent of Android. Monetary values are stored as integer paise. */
final class SellerRules {
    static String required(String value,String field,int max) {
        String s=value==null?"":value.trim();
        if(s.isEmpty()||s.length()>max||s.indexOf('\u0000')>=0)throw new IllegalArgumentException(field+" is required (max "+max+" characters).");return s;
    }
    static int qty(String s,boolean zero) {try{int n=Integer.parseInt(s.trim());if(n<(zero?0:1)||n>1000000)throw new Exception();return n;}catch(Exception e){throw new IllegalArgumentException("Enter a valid whole quantity ("+(zero?0:1)+"–1,000,000).");}}
    static long money(String s){try{BigDecimal n=new BigDecimal(s.trim());if(n.signum()<0||n.compareTo(new BigDecimal("1000000000"))>0||n.scale()>2)throw new Exception();return n.movePointRight(2).longValueExact();}catch(Exception e){throw new IllegalArgumentException("Enter a nonnegative amount with up to two decimal places.");}}
    static String moneyText(long n){return BigDecimal.valueOf(n,2).toPlainString();}
    static String date(String s){try{if(!s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new Exception();SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);f.setLenient(false);f.parse(s);return s;}catch(Exception e){throw new IllegalArgumentException("Use a valid date YYYY-MM-DD.");}}
    static String today(){return new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date());}
    static String market(String s){for(String m:new String[]{"Amazon","Flipkart","Meesho","Snapdeal","Other"})if(m.equalsIgnoreCase(s.trim()))return m;throw new IllegalArgumentException("Unknown marketplace: "+s);}
    static int[] range(String s,int count){if(count<1)throw new IllegalArgumentException("PDF has no pages.");java.util.LinkedHashSet<Integer> result=new java.util.LinkedHashSet<>();for(String token:s.split(",",-1)){String[] p=token.trim().split("-",-1);try{if(p.length>2)throw new Exception();int a=Integer.parseInt(p[0].trim()),b=p.length==2?Integer.parseInt(p[1].trim()):a;if(a<1||b<a||b>count)throw new Exception();for(int i=a;i<=b;i++)result.add(i-1);}catch(Exception e){throw new IllegalArgumentException("Invalid page range: "+token+" (1–"+count+")");}}int[] out=new int[result.size()];int i=0;for(int n:result)out[i++]=n;return out;}
    static String csv(String s){if(s==null)s="";if(s.matches("(?s)^[=+@\\-\\t\\r].*"))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
    /** RFC-style quoting, including commas and newlines inside quoted cells. */
    static List<List<String>> readCsv(Reader reader,int maxRows)throws IOException{PushbackReader in=new PushbackReader(reader,1);List<List<String>> rows=new ArrayList<>();List<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();boolean quoted=false,closed=false;int n,total=0;while((n=in.read())!=-1){if(++total>5000000)throw new IOException("CSV is too large.");char c=(char)n;if(quoted){if(c=='"'){int next=in.read();if(next=='"')cell.append('"');else{quoted=false;closed=true;if(next!=-1)in.unread(next);}}else cell.append(c);continue;}if(c=='"'&&cell.length()==0&&!closed){quoted=true;continue;}if(c==','||c=='\n'||c=='\r'){row.add(cell.toString());cell.setLength(0);closed=false;if(c!=','){if(c=='\r'){int next=in.read();if(next!=-1&&next!='\n')in.unread(next);}rows.add(row);row=new ArrayList<>();if(rows.size()>maxRows)throw new IOException("Too many CSV rows.");}}else{if(closed||c=='"')throw new IOException("Malformed CSV quotes.");cell.append(c);}}if(quoted)throw new IOException("Unclosed CSV quote.");if(cell.length()>0||closed||!row.isEmpty()){row.add(cell.toString());rows.add(row);}if(rows.size()>maxRows)throw new IOException("Too many CSV rows.");if(!rows.isEmpty()&&!rows.get(0).isEmpty())rows.get(0).set(0,rows.get(0).get(0).replaceFirst("^\uFEFF",""));return rows;}
}
