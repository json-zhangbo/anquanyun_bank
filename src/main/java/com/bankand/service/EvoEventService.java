package com.bankand.service;

import com.bankand.config.EvoEventProperties;
import com.bankand.config.EvoProperties;
import com.bankand.util.EvoHttpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 大华 EVO 事件中心订阅：调用 /evo-apigw/evo-event/1.0.0/subscribe/mqinfo。
 * 请求体严格按文档：子系统（subsystemType=0）name=子系统名称、magic=ip_port；
 * subscribeAll 仅限 web/client/app 使用，子系统不传；authorities 按大类支持过滤。
 */
@Service
public class EvoEventService {

    private static final String SUBSCRIBE_PATH = "/evo-apigw/evo-event/1.0.0/subscribe/mqinfo";

    private final EvoProperties apiProps;
    private final EvoEventProperties eventProps;
    private final EvoAuthService authService;
    private final EvoHttpUtil httpUtil;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EvoEventService(EvoProperties apiProps, EvoEventProperties eventProps,
                           EvoAuthService authService, EvoHttpUtil httpUtil) {
        this.apiProps = apiProps;
        this.eventProps = eventProps;
        this.authService = authService;
        this.httpUtil = httpUtil;
    }

    /**
     * 订阅事件。
     * @param categories 事件大类，空则默认 alarm + state
     * @param authorities 权限组过滤（Map：types/orgs/nodeCodes 列表），传 null 表示不按权限过滤（订阅所有）
     * @param domainSubscribe 级联订阅：0 本级 / 1 下级 / 2 本级+下级，null 用配置默认
     * @param scheme 是否过预案：1 需要 / 0 不需要，null 用配置默认
     */
    public Map<String, Object> subscribe(String[] categories, Map<String, Object> authorities,
                                         Integer domainSubscribe, Integer scheme) {
        try {
            String base = apiProps.getBaseUrl().replaceAll("/+$", "");
            String monitor = eventProps.getMonitorBaseUrl().replaceAll("/+$", "") + eventProps.getMonitorPath();
            String magic = magicOf(eventProps.getMonitorBaseUrl());

            List<Map<String, Object>> events = new ArrayList<>();
            String[] cats = (categories != null && categories.length > 0) ? categories : new String[]{"alarm", "state"};
            for (String category : cats) {
                Map<String, Object> ev = new LinkedHashMap<>();
                ev.put("category", category);

                Map<String, Object> auth = filterAuthorities(category, authorities);
                if (auth != null) ev.put("authorities", List.of(auth));

                if ("alarm".equals(category)) {
                    ev.put("eventType", 0);      // 0=报警和事件
                    ev.put("grades", List.of(1, 2, 3));
                }
                ev.put("domainSubscribe", domainSubscribe != null ? domainSubscribe : 0);
                ev.put("scheme", scheme != null ? scheme : 0);
                events.add(ev);
            }

            Map<String, Object> monitorObj = new LinkedHashMap<>();
            monitorObj.put("monitor", monitor);
            monitorObj.put("monitorType", "url");
            monitorObj.put("events", events);

            Map<String, Object> subsystem = new LinkedHashMap<>();
            subsystem.put("subsystemType", 0);
            subsystem.put("name", eventProps.getSubsystemName());
            subsystem.put("magic", magic);

            Map<String, Object> param = new LinkedHashMap<>();
            param.put("monitors", List.of(monitorObj));
            param.put("subsystem", subsystem);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("param", param);

            String text = httpUtil.request(base + SUBSCRIBE_PATH, "POST",
                    objectMapper.writeValueAsString(body), authService.authHeaders());
            return parse(text);
        } catch (Exception e) {
            throw new RuntimeException("事件订阅失败：" + e.getMessage(), e);
        }
    }

    /** 兼容旧调用 */
    public Map<String, Object> subscribe(String[] categories) {
        return subscribe(categories, null, null, null);
    }

    /** 按事件大类裁剪 authorities：alarm 支持 types/orgs/nodeCodes；state 只支持 orgs/nodeCodes；business/perception 只支持 types */
    private Map<String, Object> filterAuthorities(String category, Map<String, Object> src) {
        if (src == null || src.isEmpty()) return null;
        Map<String, Object> dst = new LinkedHashMap<>();
        switch (category) {
            case "alarm":
                putIfPresent(dst, src, "types");
                putIfPresent(dst, src, "orgs");
                putIfPresent(dst, src, "nodeCodes");
                break;
            case "state":
                putIfPresent(dst, src, "orgs");
                putIfPresent(dst, src, "nodeCodes");
                break;
            case "business":
            case "perception":
                putIfPresent(dst, src, "types");
                break;
            default:
                return null;
        }
        return dst.isEmpty() ? null : dst;
    }

    private void putIfPresent(Map<String, Object> dst, Map<String, Object> src, String key) {
        if (src.get(key) != null) dst.put(key, src.get(key));
    }

    /** 取消订阅：按订阅者名称删除 */
    public Map<String, Object> unsubscribe() {
        try {
            String base = apiProps.getBaseUrl().replaceAll("/+$", "");
            String name = URLEncoder.encode(eventProps.getSubsystemName(), StandardCharsets.UTF_8.name());
            String text = httpUtil.request(base + SUBSCRIBE_PATH + "?name=" + name,
                    "DELETE", null, authService.authHeaders());
            return parse(text);
        } catch (Exception e) {
            throw new RuntimeException("取消事件订阅失败：" + e.getMessage(), e);
        }
    }

    private Map<String, Object> parse(String text) throws Exception {
        JsonNode j = objectMapper.readTree(text);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", j.path("success").asBoolean(false));
        result.put("code", j.path("code").asText(""));
        result.put("errMsg", j.path("errMsg").asText(""));
        result.put("raw", text);
        return result;
    }

    /** 订阅者 magic 约定为 ip_port，与 monitor 中的 IP、端口一致 */
    private String magicOf(String monitorBaseUrl) {
        try {
            URI u = URI.create(monitorBaseUrl);
            int port = u.getPort() > 0 ? u.getPort() : ("https".equalsIgnoreCase(u.getScheme()) ? 443 : 80);
            return u.getHost() + "_" + port;
        } catch (Exception e) {
            return "127.0.0.1_8090";
        }
    }
}
