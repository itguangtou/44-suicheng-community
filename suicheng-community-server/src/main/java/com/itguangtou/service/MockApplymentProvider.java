package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("dev & !prod")
public class MockApplymentProvider implements ShopApplymentProvider {
    @Override
    public String submit(long shop, String subject, Map<String,String> materials) {
        return "DEV-" + UUID.randomUUID().toString().replace("-", "");
    }

    @Override
    public String review(String applyNo, Map<String,String> materials) {
        if (!applyNo.startsWith("DEV-")) throw new BusinessException("申请编号无效");
        var names = Map.of("front","身份证人像面","back","身份证国徽面","license","营业执照","permit","经营资质");
        for (String key : List.of("front","back","license","permit")) {
            String image = materials.getOrDefault(key,"");
            if (image.startsWith("small-") || image.equals("blur"))
                return names.get(key)+"分辨率过低，请上传短边至少 300 像素的图片";
        }
        return "";
    }

    @Override
    public String sign(long shop, String applyNo) {
        if (!applyNo.startsWith("DEV-")) throw new BusinessException("申请编号无效");
        return "TEST-" + shop;
    }
}
