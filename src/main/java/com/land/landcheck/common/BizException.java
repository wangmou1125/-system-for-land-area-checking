package com.land.landcheck.common;

/**
 * 业务异常。
 *
 * <p>用于表达可预期的业务失败（参数不合法、数据不存在、无权限等），
 * 由 {@link com.land.landcheck.config.GlobalExceptionHandler} 统一转换为
 * {@link Result}，不会打印堆栈。</p>
 */
public class BizException extends RuntimeException {

    /**
     * 业务错误码，默认 400
     */
    private final int code;

    /**
     * 使用默认错误码 400 构造业务异常。
     *
     * @param message 面向用户的提示信息
     */
    public BizException(String message) {
        this(400, message);
    }

    /**
     * 指定错误码构造业务异常。
     *
     * @param code    错误码，如 401 未登录、403 无权限
     * @param message 面向用户的提示信息
     */
    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
