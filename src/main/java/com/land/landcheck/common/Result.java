package com.land.landcheck.common;

import lombok.Data;

/**
 * 统一响应结构。
 *
 * <p>所有 /api 接口都返回该对象，前端 Axios 拦截器根据 {@code code} 统一处理
 * 登录失效、业务错误与成功数据，避免每个接口各自定义返回格式。</p>
 *
 * @param <T> 业务数据类型
 */
@Data
public class Result<T> {

    /**
     * 状态码：200 成功；400 参数或业务错误；401 未登录；403 无权限；500 系统异常
     */
    private int code;

    /** 提示信息，成功时为 success */
    private String msg;

    /** 业务数据，失败时为 null */
    private T data;

    /**
     * 构造成功响应。
     *
     * @param data 业务数据
     */
    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = 200;
        r.msg = "success";
        r.data = data;
        return r;
    }

    /**
     * 构造无业务数据的成功响应（如删除、状态更新）。
     */
    public static Result<Void> ok() {
        return ok(null);
    }

    /**
     * 构造失败响应，通常由全局异常处理器调用。
     *
     * @param code 错误码
     * @param msg  提示信息
     */
    public static <T> Result<T> error(int code, String msg) {
        Result<T> r = new Result<>();
        r.code = code;
        r.msg = msg;
        return r;
    }
}
