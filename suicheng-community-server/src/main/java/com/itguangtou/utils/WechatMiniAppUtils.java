package com.itguangtou.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.itguangtou.config.WechatProperties;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 微信小程序服务端接口调用工具（基于 Hutool HttpUtil）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WechatMiniAppUtils {

    private static final String JSCODE_TO_SESSION_URL = "https://api.weixin.qq.com/sns/jscode2session";
    private static final String ACCESS_TOKEN_URL = "https://api.weixin.qq.com/cgi-bin/token";
    private static final String PHONE_NUMBER_URL = "https://api.weixin.qq.com/wxa/business/getuserphonenumber?access_token=";

    private final WechatProperties wechatProperties;

    private volatile String cachedAccessToken;
    private volatile long tokenExpireAtMillis;

    /**
     * 通过 wx.login 临时凭证换取微信 openid
     */
    public String code2Openid(String code) {
        if (StrUtil.isBlank(code)) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        Map<String, Object> params = new HashMap<>(4);
        params.put("appid", wechatProperties.getAppId());
        params.put("secret", wechatProperties.getAppSecret());
        params.put("js_code", code);
        params.put("grant_type", "authorization_code");

        String resp = HttpUtil.get(JSCODE_TO_SESSION_URL, params, 5000);
        log.debug("微信 jscode2session 响应: {}", resp);
        JSONObject json = JSONUtil.parseObj(resp);
        String openid = json.getStr("openid");
        if (StrUtil.isBlank(openid)) {
            String errMsg = json.getStr("errmsg", MessageConstants.WX_LOGIN_FAILED);
            log.warn("微信登录凭证换取失败: errcode={}, errmsg={}", json.getInt("errcode"), errMsg);
            throw new BusinessException(MessageConstants.WX_LOGIN_FAILED + "：" + errMsg);
        }
        return openid;
    }

    /**
     * 通过 getPhoneNumber 返回的 code 换取用户手机号
     */
    public String getPhoneNumber(String phoneCode) {
        if (StrUtil.isBlank(phoneCode)) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        String accessToken = getAccessToken();
        Map<String, Object> body = new HashMap<>(1);
        body.put("code", phoneCode);

        String resp = HttpUtil.post(PHONE_NUMBER_URL + accessToken, JSONUtil.toJsonStr(body), 5000);
        log.debug("微信 getuserphonenumber 响应: {}", resp);
        JSONObject json = JSONUtil.parseObj(resp);
        if (json.getInt("errcode", -1) != 0) {
            throw new BusinessException("获取微信手机号失败：" + json.getStr("errmsg", "未知错误"));
        }
        JSONObject phoneInfo = json.getJSONObject("phone_info");
        if (phoneInfo == null || StrUtil.isBlank(phoneInfo.getStr("purePhoneNumber"))) {
            throw new BusinessException("未获取到有效手机号");
        }
        return phoneInfo.getStr("purePhoneNumber");
    }

    /** 微信小程序内容安全 v2，scene=2 对应评论。非明确通过的结果交人工复核。 */
    public String checkReview(String openid, String content) {
        var body = Map.of("openid",openid,"scene",2,"version",2,"content",content);
        String url = "https://api.weixin.qq.com/wxa/msg_sec_check?access_token=" + getAccessToken();
        JSONObject result = JSONUtil.parseObj(HttpUtil.post(url,JSONUtil.toJsonStr(body),5000));
        if (result.getInt("errcode",-1)==87014) return "risky";
        if (result.getInt("errcode",-1) != 0 || result.getJSONObject("result") == null) return "review";
        return result.getJSONObject("result").getStr("suggest","review");
    }

    public String submitReviewPhoto(String openid, String ticket) {
        String image = wechatProperties.getReviewBaseUrl().replaceAll("/+$","") + "/public/review-check/" + ticket + ".jpg";
        var body = Map.of("openid",openid,"scene",2,"version",2,"media_type",2,"media_url",image);
        String url = "https://api.weixin.qq.com/wxa/media_check_async?access_token=" + getAccessToken();
        var response = JSONUtil.parseObj(HttpUtil.post(url,JSONUtil.toJsonStr(body),5000));
        return response.getInt("errcode",-1)==0 ? response.getStr("trace_id") : null;
    }

    private synchronized String getAccessToken() {
        long now = System.currentTimeMillis();
        if (StrUtil.isNotBlank(cachedAccessToken) && now < tokenExpireAtMillis) {
            return cachedAccessToken;
        }
        Map<String, Object> params = new HashMap<>(3);
        params.put("grant_type", "client_credential");
        params.put("appid", wechatProperties.getAppId());
        params.put("secret", wechatProperties.getAppSecret());

        String resp = HttpUtil.get(ACCESS_TOKEN_URL, params, 5000);
        JSONObject json = JSONUtil.parseObj(resp);
        String token = json.getStr("access_token");
        if (StrUtil.isBlank(token)) {
            throw new BusinessException("获取微信 AccessToken 失败：" + json.getStr("errmsg", "未知错误"));
        }
        int expiresIn = json.getInt("expires_in", 7200);
        cachedAccessToken = token;
        tokenExpireAtMillis = now + Math.max(expiresIn - 300, 60) * 1000L;
        return cachedAccessToken;
    }
}
