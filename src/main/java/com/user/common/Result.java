package com.user.common;

import java.util.Map;

/** 统一接口返回 */
public class Result {

    public static Map<String, Object> ok(Object data) {
        return Map.of("ok", true, "data", data == null ? "" : data);
    }

    public static Map<String, Object> ok(String msg, Object data) {
        return Map.of("ok", true, "msg", msg, "data", data == null ? "" : data);
    }

    public static Map<String, Object> fail(String msg) {
        return Map.of("ok", false, "msg", msg == null ? "操作失败" : msg);
    }
}
