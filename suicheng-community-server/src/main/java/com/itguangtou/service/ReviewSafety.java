package com.itguangtou.service;

import com.itguangtou.config.FileProperties;
import com.itguangtou.config.WechatProperties;
import com.itguangtou.mapper.ReviewScanMapper;
import com.itguangtou.demo.DemoContext;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.UserMapper;
import com.itguangtou.utils.WechatMiniAppUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewSafety {
    private final FileProperties files;
    private final UserMapper users;
    private final Environment environment;
    private final WechatMiniAppUtils wechat;

    private final WechatProperties properties;
    private final ReviewScanMapper scans;

    private static final Set<String> TAGS = Set.of("口味不佳","分量不足","味道好","分量足","不够新鲜","新鲜",
            "足斤足两","质量欠佳","商品不符","质量好","实用","包装破损","服务待改进","取货不便",
            "配送延迟","包装完好","性价比高","服务好","取货方便","配送及时");

    private boolean localDev() {
        return environment.acceptsProfiles(Profiles.of("dev & !prod & !demo")) && DemoContext.catalog()==null;
    }

    String screenReview(long user, String content, String tags, boolean hasPhotos) {
        if (!tags.isBlank() && !Arrays.stream(tags.split("、",-1)).allMatch(TAGS::contains))
            throw new BusinessException("评价标签无效，请重新选择");
        String status=screen(user,content);
        if (!hasPhotos || localDev() || !"approved".equals(status)) return status;
        if (!environment.acceptsProfiles(Profiles.of("prod")) || DemoContext.catalog()!=null || !properties.reviewPushReady())
            return "pending";
        return "checking";
    }

    void enqueue(String mediaId, int count) {
        for (int i=0; i<count; i++) scans.enqueue(mediaId,i,UUID.randomUUID().toString().replace("-",""));
    }

    String screen(long user, String text) {
        if (text.isBlank() || localDev()) return "approved";
        if (!environment.acceptsProfiles(Profiles.of("prod")) || DemoContext.catalog()!=null) return "pending";
        String suggestion;
        try {
            suggestion = wechat.checkReview(users.selectById(user).getOpenid(),text);
        } catch (RuntimeException unavailable) {
            log.warn("微信评价检测不可用，转人工审核");
            return "pending";
        }
        if ("risky".equals(suggestion)) throw new BusinessException("内容未通过安全检测，请修改后提交");
        return "pass".equals(suggestion) ? "approved" : "pending";
    }

    // 原始文件从不写到静态资源目录。每单仅保留九个位置，重试替换未提交的同位置图片。
    private Path directory(String order) {
        if (order==null || !order.matches("[a-zA-Z0-9_-]{1,32}")) throw new BusinessException("订单无效");
        var catalog=DemoContext.catalog();
        return files.resolveUploadPath().resolveSibling("private-reviews")
                .resolve(catalog==null ? "default" : catalog).resolve(order);
    }

    private static final Set<String> ALLOWED_FORMATS = Set.of("jpeg", "jpg", "png", "webp", "gif", "bmp", "tif", "tiff");

    byte[] normalize(MultipartFile file) {
        if (file.isEmpty() || file.getSize()>5*1024*1024) throw new BusinessException("请上传 5 MB 以内的图片");
        try (var stream=file.getInputStream(); var input=new MemoryCacheImageInputStream(stream)) {
            var readers=ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new BusinessException("仅支持 JPG、PNG、WebP、GIF、BMP 等常见图片格式");
            var reader=readers.next();
            try {
                if (!ALLOWED_FORMATS.contains(reader.getFormatName().toLowerCase(Locale.ROOT)))
                    throw new BusinessException("仅支持 JPG、PNG、WebP、GIF、BMP 等常见图片格式");
                reader.setInput(input);
                int w=reader.getWidth(0),h=reader.getHeight(0);
                if (w<1 || h<1 || (long)w*h>20000000) throw new BusinessException("请压缩图片后再上传");
                double scale=Math.min(1.0,1440.0/Math.max(w,h));
                var image=new BufferedImage(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)),BufferedImage.TYPE_INT_RGB);
                var g=image.createGraphics();
                try {
                    g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(reader.read(0),0,0,image.getWidth(),image.getHeight(),java.awt.Color.WHITE,null);
                } finally { g.dispose(); }
                var out=new ByteArrayOutputStream();
                if (!ImageIO.write(image,"jpg",out)) throw new IOException();
                return out.toByteArray();
            } finally { reader.dispose(); }
        } catch (IOException invalid) { throw new BusinessException("无法读取图片，请重新选择"); }
    }

    String save(String order,int slot,byte[] bytes) {
        if (slot<0 || slot>=9) throw new BusinessException("最多上传 9 张图片");
        var dir=directory(order);
        String key=slot+"-"+UUID.randomUUID().toString().replace("-","");
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(key),bytes,StandardOpenOption.CREATE_NEW);
            try (var previous=Files.newDirectoryStream(dir,slot+"-*")) {
                for (var path:previous) if (!path.equals(dir.resolve(key))) Files.deleteIfExists(path);
            }
            return key;
        } catch(IOException e) { throw new BusinessException("图片保存失败，请重试"); }
    }

    String validate(String order,List<String> keys) {
        if (keys==null || keys.isEmpty()) return null;
        if (keys.size()>9 || new HashSet<>(keys).size()!=keys.size()) throw new BusinessException("请上传最多 9 张不同的图片");
        for (String key:keys) {
            if (key==null || !key.matches("[0-8]-[a-f0-9]{32}") || !Files.isRegularFile(directory(order).resolve(key)))
                throw new BusinessException("评价图片已失效，请重新提交");
        }
        return String.join(",",keys);
    }

    byte[] photo(String order,String photos,int index) {
        var keys=photos==null ? new String[0] : photos.split(",");
        if (index<0 || index>=keys.length || !keys[index].matches("[0-8]-[a-f0-9]{32}"))
            throw new BusinessException("图片不存在");
        try { return Files.readAllBytes(directory(order).resolve(keys[index])); }
        catch(IOException e) { throw new BusinessException("图片读取失败"); }
    }
}
