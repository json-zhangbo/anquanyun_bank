package com.bankand.service;

import com.bankand.config.BoxUploadProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** 小盒子设备图片接收：校验后落盘并返回可访问 URL。业务存储入口在 afterSave(...)。 */
@Service
public class BoxImageService {

    private static final Logger log = LoggerFactory.getLogger(BoxImageService.class);

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/jpg", "jpg",
            "image/png", "png",
            "image/gif", "gif",
            "image/webp", "webp",
            "image/bmp", "bmp");

    private final BoxUploadProperties props;

    public BoxImageService(BoxUploadProperties props) {
        this.props = props;
    }

    public Map<String, Object> save(String deviceId, String originalName, String contentType, byte[] bytes) {
        String extension = EXTENSIONS.get(contentType == null ? "" : contentType.toLowerCase(Locale.ROOT).split(";")[0].trim());
        if (extension == null) {
            throw new IllegalArgumentException("不支持的图片类型: " + contentType);
        }
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("图片内容为空");
        }
        if (bytes.length > props.getMaxSizeMb() * 1024L * 1024L) {
            throw new IllegalArgumentException("图片超过大小限制 " + props.getMaxSizeMb() + "MB");
        }

        String safeDevice = (deviceId == null || deviceId.isBlank() ? "unknown" : deviceId)
                .replaceAll("[^A-Za-z0-9_-]", "_");
        String date = LocalDate.now().toString();
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path directory = Paths.get(props.getDir(), safeDevice, date);
        Path file = directory.resolve(fileName);

        try {
            Files.createDirectories(directory);
            Files.write(file, bytes);
        } catch (IOException e) {
            throw new IllegalStateException("图片写入失败", e);
        }

        String relative = safeDevice + "/" + date + "/" + fileName;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", UUID.randomUUID().toString());
        result.put("deviceId", safeDevice);
        result.put("originalName", originalName);
        result.put("contentType", contentType);
        result.put("size", bytes.length);
        result.put("path", file.toString());
        result.put("url", props.getUrlPrefix() + relative);
        log.info("[BoxImage] deviceId={} size={} path={}", safeDevice, bytes.length, file);

        afterSave(result);
        return result;
    }

    /** 业务存储入口：入库、同步对象存储、关联设备档案等逻辑写在这里。 */
    private void afterSave(Map<String, Object> image) {
        // TODO: 存储逻辑写在这里
    }
}
