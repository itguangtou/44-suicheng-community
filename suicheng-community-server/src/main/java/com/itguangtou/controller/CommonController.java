package com.itguangtou.controller;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.itguangtou.config.FileProperties;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.Result;
import com.itguangtou.interceptor.RequireLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 公共基础能力控制器（本地文件上传，替代OSS）
 *
 * 接口清单:
 * POST /api/common/upload 本地上传证件/头像/报修图片并返回访问路径
 */
@Slf4j
@RestController
@RequestMapping("/common")
@RequiredArgsConstructor
public class CommonController {

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp");
    private static final DateTimeFormatter DATE_DIR_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final FileProperties fileProperties;

    @RequireLogin
    @PostMapping("/upload")
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择需要上传的文件");
        }
        String ext = FileUtil.extName(file.getOriginalFilename()).toLowerCase();
        if (StrUtil.isBlank(ext) || !ALLOWED_EXT.contains(ext)) {
            ext = extFromContentType(file.getContentType());
        }
        if (StrUtil.isBlank(ext) || !ALLOWED_EXT.contains(ext)) {
            throw new BusinessException("仅支持 jpg / jpeg / png / webp 格式图片");
        }

        if (com.itguangtou.demo.DemoContext.catalog() != null) ext = "jpg";
        String dateDir = LocalDate.now().format(DATE_DIR_FORMAT);
        String filename = IdUtil.fastSimpleUUID() + "." + ext;
        Path dir = fileProperties.resolveUploadPath().resolve(dateDir).normalize();
        try {
            Files.createDirectories(dir);
            Path target = dir.resolve(filename);
            if (com.itguangtou.demo.DemoContext.catalog() != null) {
                // 演示库只保留通用样图，避免材料、头像或凭证在公开图片地址泄露。
                Files.copy(fileProperties.resolveUploadPath().resolve("banners/banner_market.jpg"), target);
            } else {
                file.transferTo(target);
            }
        } catch (IOException e) {
            log.error("本地文件保存失败", e);
            throw new BusinessException("文件上传保存失败");
        }

        String url = "/api/uploads/" + dateDir + "/" + filename;
        log.info("本地文件上传成功, url={}", url);
        Map<String, String> data = new HashMap<>(2);
        data.put("url", url);
        data.put("filename", filename);
        return Result.ok(data);
    }

    private String extFromContentType(String contentType) {
        if (StrUtil.isBlank(contentType)) {
            return "";
        }
        String ct = contentType.toLowerCase();
        if (ct.contains("jpeg") || ct.contains("jpg")) {
            return "jpg";
        }
        if (ct.contains("png")) {
            return "png";
        }
        if (ct.contains("webp")) {
            return "webp";
        }
        return "";
    }
}
