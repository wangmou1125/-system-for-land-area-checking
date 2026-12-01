package com.land.landcheck.common;

/**
 * 当前登录用户上下文。
 *
 * <p>基于 {@link ThreadLocal} 在一次请求线程内保存 {@link LoginUser}：
 * {@link com.land.landcheck.config.AuthInterceptor} 在 preHandle 中写入，
 * 请求结束时在 afterCompletion 中调用 {@link #clear()} 释放，防止线程池复用导致串号。</p>
 */
public class AuthContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    /**
     * 绑定当前线程的登录用户，仅由鉴权拦截器调用
     */
    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    /** 获取登录用户，未登录时返回 null */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /**
     * 获取登录用户，未登录直接抛出 401，业务代码应优先使用该方法。
     */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) throw new BizException(401, "请先登录");
        return user;
    }

    /** 当前用户主键 */
    public static Long userId() {
        return require().getId();
    }

    /** 当前用户是否为管理员 */
    public static boolean isAdmin() {
        return "ADMIN".equals(require().getRole());
    }

    /** 当前用户是否为核查员 */
    public static boolean isInspector() {
        return "INSPECTOR".equals(require().getRole());
    }

    /** 当前用户是否为农户 */
    public static boolean isFarmer() {
        return "FARMER".equals(require().getRole());
    }

    /** 清理线程变量，必须在请求结束时调用 */
    public static void clear() {
        HOLDER.remove();
    }
}
