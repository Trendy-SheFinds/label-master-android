package com.trendyshefinds.labelmaster;
import java.util.*;

/** Conservative text-only suggestion. Never silently picks a marketplace or crops a PDF. */
final class MarketHint {
    private static boolean all(String s,String... tokens){for(String token:tokens)if(!s.contains(token))return false;return true;}
    static String suggest(String text){
        if(text==null||text.trim().isEmpty())return null;
        String s=text.toLowerCase(Locale.ROOT).replace('\u00a0',' ').replaceAll("\\s+"," ").replaceAll("\\s*/\\s*","/");
        List<String> hits=new ArrayList<>();
        if((s.contains("amazon seller")||s.contains("amazon.in"))&&(s.contains("tax invoice")||s.contains("order number")))hits.add("amazon");
        if(s.contains("flipkart")&&(s.contains("order id")||s.contains("tax invoice"))||(s.contains("e-kart logistics")||s.contains("ekart logistics"))&&all(s,"ordered through","shipping/customer address"))hits.add("flipkart");
        if(s.contains("meesho")&&(s.contains("product details")||s.contains("tax invoice"))||all(s,"customer address","product details","sku","size","qty","color","order no","purchase order no","bill to/ship to"))hits.add("meesho");
        if(all(s,"snapdeal","delivery address")&&(s.contains("seller")||s.contains("product name")||s.contains("tax invoice")))hits.add("snapdeal");
        return hits.size()==1?hits.get(0):null;
    }
}
