package com.bankand.controller;

import com.bankand.common.Result;
import com.bankand.service.BoxImageService;
import com.bankand.service.BoxPushService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** 前端小盒子设备上报端点：只接收和应答，存储逻辑在 BoxPushService.store。 */
@RestController
@RequestMapping("/api/box")
@Tag(name = "小盒子设备上报", description = "前端小盒子设备的报文与图片上报。所有接口统一 HMAC-SHA256 签名鉴权；报文按 box.<设备ID>.<上报类型> 发布到 RabbitMQ，图片保存到服务器 /opt/aqyun/images。")
public class BoxPushController {

    private final BoxPushService service;
    private final BoxImageService imageService;

    public BoxPushController(BoxPushService service, BoxImageService imageService) {
        this.service = service;
        this.imageService = imageService;
    }

    /** 设备名取 X-Device-Id 头，未传记为 unknown。 */
    @Operation(summary = "设备报文上报（设备名在请求头）", description = "X-Device-Id 指定设备；JSON 与文本报文均可，原样记录到 box-received.log。")
    @PostMapping(value = "/push", consumes = MediaType.ALL_VALUE)
    public Map<String, Object> push(@Parameter(hidden = true) @RequestHeader Map<String, String> headers,
                                    @Parameter(hidden = true) @RequestParam Map<String, String> params,
                                    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "设备上报文，JSON 或文本", required = true)
                                    @RequestBody(required = false) String body) {
        return accept(deviceIdFrom(headers), headers, params, body);
    }

    /** 设备名在路径上的写法。 */
    @Operation(summary = "设备报文上报（设备名在路径）", description = "例如 /api/box/push/BOX001。")
    @PostMapping(value = "/push/{deviceId}", consumes = MediaType.ALL_VALUE)
    public Map<String, Object> push(
                                    @Parameter(description = "设备编号", example = "BOX001") @PathVariable String deviceId,
                                    @Parameter(hidden = true) @RequestHeader Map<String, String> headers,
                                    @Parameter(hidden = true) @RequestParam Map<String, String> params,
                                    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "设备上报文，JSON 或文本", required = true)
                                    @RequestBody(required = false) String body) {
        return accept(deviceId, headers, params, body);
    }

    /** multipart 上传，表单字段名为 file。 */
    @Operation(summary = "图片上传（multipart）", description = "表单字段名 file，支持 jpg/png/gif/webp/bmp，单张最大 10MB。返回 url 可直接通过 /uploads/** 访问。")
    @PostMapping(value = "/upload/{deviceId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> upload(
                                      @Parameter(description = "设备编号", example = "BOX001") @PathVariable String deviceId,
                                      @Parameter(description = "图片文件") @RequestParam("file") MultipartFile file) {
        try {
            return Result.ok("图片已接收", imageService.save(deviceId, file.getOriginalFilename(),
                    file.getContentType(), file.getBytes()));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "图片保存失败", e);
        }
    }

    /** 原始二进制上传：Content-Type 为 image/jpeg、image/png 等，body 直接是图片字节。 */
    @Operation(summary = "图片上传（原始二进制）", description = "Content-Type 设为 image/jpeg、image/png 等，body 直接是图片字节。适合不能发 multipart 的设备。")
    @PostMapping(value = "/image/{deviceId}", consumes = MediaType.ALL_VALUE)
    public Map<String, Object> uploadRaw(
                                         @Parameter(description = "设备编号", example = "BOX001") @PathVariable String deviceId,
                                         @Parameter(hidden = true) @RequestHeader Map<String, String> headers,
                                         @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "图片二进制内容", required = true)
                                         @RequestBody(required = false) byte[] body) {
        String contentType = headers.entrySet().stream()
                .filter(e -> "content-type".equalsIgnoreCase(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        try {
            return Result.ok("图片已接收", imageService.save(deviceId, null, contentType, body));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "图片保存失败", e);
        }
    }

    @Operation(summary = "查看最近设备上报记录", description = "最近 200 条，仅内存保存。")
    @GetMapping("/recent")
    public Map<String, Object> recent() {
        return Result.ok("最近设备上报记录", Map.of("items", service.recent()));
    }

    private Map<String, Object> accept(String deviceId, Map<String, String> headers,
                                       Map<String, String> params, String body) {
        String contentType = headers.entrySet().stream()
                .filter(e -> "content-type".equalsIgnoreCase(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        Map<String, String> safeHeaders = new LinkedHashMap<>(headers);
        safeHeaders.remove("authorization");
        String id = service.receive(deviceId, contentType, safeHeaders, params, body);
        return Result.ok("已接收", Map.of("id", id));
    }

    private static String deviceIdFrom(Map<String, String> headers) {
        String deviceId = headers.get("x-device-id");
        if (deviceId == null) {
            deviceId = headers.get("device-id");
        }
        return deviceId == null || deviceId.isBlank() ? "unknown" : deviceId;
    }
}
