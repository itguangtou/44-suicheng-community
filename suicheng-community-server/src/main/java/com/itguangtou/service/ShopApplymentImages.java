package com.itguangtou.service;

import com.itguangtou.config.FileProperties;
import com.itguangtou.demo.DemoContext;
import com.itguangtou.exception.BusinessException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/** 开发进件专用。存放在公开 uploads 目录之外，按演示库、账号、门店和材料类型隔离。 */
@Component
@RequiredArgsConstructor
public class ShopApplymentImages {
    static final String NAME = "(?:small-)?[a-f0-9]{32}[.](?:jpg|png)";
    static final Set<String> SLOTS = Set.of("license","front","back","permit");
    private final FileProperties files;

    private Path directory(long shop, long user, String slot) {
        if (!SLOTS.contains(slot)) throw new BusinessException("资料类型无效");
        var catalog = DemoContext.catalog();
        return files.resolveUploadPath().resolveSibling("private-applyment")
                .resolve(catalog == null ? "dev" : catalog).resolve(String.valueOf(user))
                .resolve(String.valueOf(shop)).resolve(slot);
    }

    private static final Set<String> ALLOWED_FORMATS = Set.of("jpeg", "jpg", "png", "webp", "gif", "bmp", "tif", "tiff");

    String save(long shop, long user, String slot, MultipartFile file) {
        Path dir = directory(shop,user,slot);
        if (file.isEmpty() || file.getSize() > 5 * 1024 * 1024) throw new BusinessException("请上传 5 MB 以内的图片");
        try (var stream = file.getInputStream(); var input = new MemoryCacheImageInputStream(stream)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new BusinessException("仅支持 JPG、PNG、WebP、GIF、BMP 等常见图片格式");
            var reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                if (!ALLOWED_FORMATS.contains(format)) throw new BusinessException("仅支持 JPG、PNG、WebP、GIF、BMP 等常见图片格式");
                reader.setInput(input);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long)width*height > 20000000)
                    throw new BusinessException("图片尺寸不合适，请压缩后重新上传");
                boolean keepPng = "png".equals(format);
                String outFormat = keepPng ? "png" : "jpg";
                String name = (Math.min(width,height)<300 ? "small-" : "") +
                        UUID.randomUUID().toString().replace("-","") + "." + outFormat;
                var raw = reader.read(0);
                var image = raw;
                if (!keepPng && raw.getType() != java.awt.image.BufferedImage.TYPE_INT_RGB) {
                    image = new java.awt.image.BufferedImage(raw.getWidth(), raw.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
                    var g = image.createGraphics();
                    try {
                        g.drawImage(raw, 0, 0, java.awt.Color.WHITE, null);
                    } finally { g.dispose(); }
                }
                Files.createDirectories(dir);
                try (var out = Files.newOutputStream(dir.resolve(name), StandardOpenOption.CREATE_NEW)) {
                    if (!ImageIO.write(image, outFormat, out)) throw new IOException();
                }
                return name;
            } finally { reader.dispose(); }
        } catch (IOException e) {
            throw new BusinessException("图片读取或保存失败，请重新选择");
        }
    }

    Path resolve(long shop, long user, String slot, String name) {
        if (!name.matches(NAME)) throw new BusinessException("图片编号无效");
        var path = directory(shop,user,slot).resolve(name);
        if (!Files.isRegularFile(path)) throw new BusinessException("资料图片不存在，请重新上传");
        return path;
    }
}
