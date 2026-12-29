package com.itguangtou.service;

import java.util.Map;

/** 渠道负责生成申请编号、验证及签约结果。正式渠道必须以微信查询结果为准。 */
public interface ShopApplymentProvider {
    String submit(long shop, String subject, Map<String,String> materials);
    String review(String applyNo, Map<String,String> materials);
    String sign(long shop, String applyNo);
}
