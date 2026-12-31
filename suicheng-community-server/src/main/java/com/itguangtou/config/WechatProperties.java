package com.itguangtou.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 微信小程序配置属性
 */
@Data
@Component
@ConfigurationProperties(prefix = "wechat.miniapp")
public class WechatProperties {

    /**
     * 小程序 AppID
     */
    private String appId;

    /**
     * 小程序密钥 AppSecret
     */
    private String appSecret;
    private String reviewBaseUrl;
    private String reviewToken;
    private String reviewAesKey;

    public boolean reviewPushReady() {
        return reviewBaseUrl != null && reviewBaseUrl.matches("https://[^?# ]+")
            && reviewToken != null && !reviewToken.isBlank()
            && reviewAesKey != null && reviewAesKey.matches("[a-zA-Z0-9+/]{43}")
            && appId != null && !appId.isBlank();
    }
}
