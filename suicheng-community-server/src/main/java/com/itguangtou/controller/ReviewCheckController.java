package com.itguangtou.controller;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.itguangtou.config.WechatProperties;
import com.itguangtou.service.ReviewScanService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import static java.nio.charset.StandardCharsets.UTF_8;

@RestController
@Profile("prod")
@RequestMapping("/public/review-check")
@RequiredArgsConstructor
public class ReviewCheckController {
    private final WechatProperties config;
    private final ReviewScanService scans;

    @GetMapping(value="/{ticket}.jpg",produces="image/jpeg")
    public ResponseEntity<byte[]> photo(@PathVariable String ticket) {
        byte[] image=scans.photo(ticket);
        return image==null ? ResponseEntity.notFound().build()
                : ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(image);
    }

    @GetMapping(value="/callback",produces="text/plain")
    public ResponseEntity<String> verify(@RequestParam String signature,@RequestParam String timestamp,
                                         @RequestParam String nonce,@RequestParam String echostr) {
        return valid(signature,timestamp,nonce,"") ? ResponseEntity.ok(echostr) : denied();
    }

    // 小程序消息推送：JSON、安全模式。仅接受签名覆盖完整密文的回调。
    @PostMapping(value="/callback",produces="text/plain")
    public ResponseEntity<String> callback(@RequestParam("msg_signature") String signature,
            @RequestParam String timestamp,@RequestParam String nonce,@RequestBody Map<String,Object> body) {
        if (!(body.get("Encrypt") instanceof String encrypted) || encrypted.isBlank()
                || !valid(signature,timestamp,nonce,encrypted)) return denied();
        String trace;
        String suggestion;
        try {
            var event=decrypt(encrypted);
            if (!"wxa_media_check".equals(event.getStr("Event"))) return ResponseEntity.ok("success");
            trace=event.getStr("trace_id");
            if (trace==null || trace.isBlank()) return denied();
            var result=event.getJSONObject("result");
            suggestion=result==null || event.getInt("errcode",0)!=0 || event.getInt("status_code",0)!=0
                    ? "review" : result.getStr("suggest","review");
        } catch (RuntimeException | GeneralSecurityException invalid) { return denied(); }
        // 受理响应和首次推送可能交错，此时请微信稍后重试。
        return scans.receive(trace,suggestion) ? ResponseEntity.ok("success") : ResponseEntity.status(503).body("retry");
    }

    private ResponseEntity<String> denied() { return ResponseEntity.status(403).body("invalid"); }

    private boolean valid(String signature,String timestamp,String nonce,String payload) {
        if (!config.reviewPushReady() || !timestamp.matches("[0-9]{10}") || nonce.isBlank()
                || Math.abs(Instant.now().getEpochSecond()-Long.parseLong(timestamp))>300) return false;
        String[] parts={config.getReviewToken(),timestamp,nonce,payload};
        Arrays.sort(parts);
        try {
            byte[] digest=MessageDigest.getInstance("SHA-1").digest(String.join("",parts).getBytes(UTF_8));
            return MessageDigest.isEqual(digest,HexFormat.of().parseHex(signature));
        } catch (GeneralSecurityException | IllegalArgumentException invalid) { return false; }
    }

    private JSONObject decrypt(String encrypted) throws GeneralSecurityException {
        byte[] key=Base64.getDecoder().decode(config.getReviewAesKey()+"=");
        var cipher=Cipher.getInstance("AES/CBC/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new IvParameterSpec(key,0,16));
        byte[] plain=cipher.doFinal(Base64.getDecoder().decode(encrypted));
        int padding=plain[plain.length-1]&255;
        if (padding<1 || padding>32 || plain.length<20+padding) throw new GeneralSecurityException();
        for (int i=plain.length-padding;i<plain.length;i++) if (plain[i]!=padding) throw new GeneralSecurityException();
        int size=ByteBuffer.wrap(plain,16,4).getInt();
        int appSize=plain.length-padding-20-size;
        if (size<1 || appSize<1 || !config.getAppId().equals(new String(plain,20+size,appSize,UTF_8)))
            throw new GeneralSecurityException();
        return JSONUtil.parseObj(new String(plain,20,size,UTF_8));
    }
}
