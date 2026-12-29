package com.itguangtou.service;

import com.itguangtou.config.FileProperties;
import com.itguangtou.demo.DemoContext;
import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/** 本地进件数据保护。密钥不进仓库和业务库，开发库迁移时需要一同保管。 */
@Component
@RequiredArgsConstructor
public class ApplymentStorage {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String PREFIX = "v1:";
    private final FileProperties files;

    private synchronized SecretKeySpec key(boolean create) throws IOException {
        Path dir = files.resolveUploadPath().resolveSibling("private-applyment");
        Path path = dir.resolve(".material-key");
        if (create && Files.notExists(path)) {
            Files.createDirectories(dir);
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            if (dir.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.createFile(path,PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            } else Files.createFile(path);
            Files.write(path,bytes,StandardOpenOption.WRITE);
        }
        byte[] bytes = Files.readAllBytes(path);
        if (bytes.length != 32) throw new IOException("进件密钥不可用");
        return new SecretKeySpec(bytes,"AES");
    }

    private Cipher cipher(int mode, long shop, byte[] nonce) throws GeneralSecurityException, IOException {
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode,key(mode==Cipher.ENCRYPT_MODE),new GCMParameterSpec(128,nonce));
        cipher.updateAAD((DemoContext.catalog()+":"+shop).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    public String seal(long shop, String json) {
        try {
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE,shop,nonce).doFinal(json.getBytes(StandardCharsets.UTF_8));
            return PREFIX+Base64.getEncoder().encodeToString(ByteBuffer.allocate(12+encrypted.length).put(nonce).put(encrypted).array());
        } catch (GeneralSecurityException | IOException e) {
            throw new BusinessException("无法安全保存收款资料，请联系管理员");
        }
    }

    public String open(long shop, String payload) {
        if (payload.startsWith("{")) return payload; // 已存的旧版 JSON，下次保存自动升级
        try {
            if (!payload.startsWith(PREFIX)) throw new GeneralSecurityException();
            byte[] data = Base64.getDecoder().decode(payload.substring(PREFIX.length()));
            if (data.length < 28) throw new GeneralSecurityException();
            byte[] nonce = java.util.Arrays.copyOf(data,12);
            return new String(cipher(Cipher.DECRYPT_MODE,shop,nonce).doFinal(data,12,data.length-12),StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IOException | IllegalArgumentException e) {
            throw new BusinessException("收款资料读取失败，请联系管理员核对进件密钥");
        }
    }
}
