package com.itguangtou.service;

import java.math.BigDecimal;
import java.util.regex.Pattern;

// 只接受可精确计价的规则。折扣按千分比，金额为分。
record CampaignRule(long minimum,long off,int percent,boolean gift) {
    private static final String PRICE="([0-9]{1,7}(?:[.][0-9]{1,2})?)";
    private static final Pattern CUT=Pattern.compile("满"+PRICE+"元?减"+PRICE+"元?");
    private static final Pattern GIFT=Pattern.compile("满"+PRICE+"元?赠.{1,36}");
    private static final Pattern RATE=Pattern.compile("([1-9](?:[.][0-9]{1,2})?)折");
    private static int fen(String text){return new BigDecimal(text).movePointRight(2).intValueExact();}
    static CampaignRule parse(String type,String text) {
        String rule=text.replace(" ","");
        var cut=CUT.matcher(rule);
        if(("满减".equals(type)||"新客专享".equals(type)) && cut.matches() && fen(cut.group(2))>0)
            return new CampaignRule(fen(cut.group(1)),fen(cut.group(2)),0,false);
        var rate=RATE.matcher(rule);
        if("限时折扣".equals(type)&&rate.matches()) return new CampaignRule(0,0,1000-fen(rate.group(1)),false);
        var gift=GIFT.matcher(rule);
        if("满赠".equals(type)&&gift.matches()) return new CampaignRule(fen(gift.group(1)),0,0,true);
        return null;
    }
}
