package com.itguangtou.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 本地文件上传路径配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "file")
public class FileProperties {

    /**
     * 本地存储目录（默认相对 server/jar 目录指向同级 ../uploads）
     */
    private String uploadDir = "../uploads";

    /**
     * 解析实际存储绝对路径：
     * 优先按配置路径（默认 ../uploads）解析；若以项目根目录为工作目录启动且当前目录存在 uploads/ 而上级不存在，则自动回退到 ./uploads。
     */
    public Path resolveUploadPath() {
        Path configured = Paths.get(uploadDir).toAbsolutePath().normalize();
        if (!Paths.get(uploadDir).isAbsolute() && !Files.isDirectory(configured)) {
            Path sibling = Paths.get("uploads").toAbsolutePath().normalize();
            if (Files.isDirectory(sibling)) {
                return sibling;
            }
        }
        return configured;
    }
}
