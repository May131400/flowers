package com.flower.shop.utils;

import java.util.HashMap;
import java.util.Map;

public class Result extends HashMap<String, Object> {
    private static final long serialVersionUID = 1L;

    public Result() {
        put("success", true);
        put("code", 200);
        put("message", "操作成功");
    }

    public static Result error() {
        return error(500, "未知异常，请联系管理员");
    }

    public static Result error(String msg) {
        return error(500, msg);
    }

    public static Result error(int code, String msg) {
        Result r = new Result();
        r.put("success", false);
        r.put("code", code);
        r.put("message", msg);
        return r;
    }

    public static Result success(String msg) {
        Result r = new Result();
        r.put("message", msg);
        return r;
    }

    public static Result success(Object data) {
        Result r = new Result();
        r.put("data", data);
        return r;
    }

    public static Result success(String msg, Object data) {
        Result r = new Result();
        r.put("message", msg);
        r.put("data", data);
        return r;
    }

    public static Result success() {
        return new Result();
    }

    @Override
    public Result put(String key, Object value) {
        super.put(key, value);
        return this;
    }
}