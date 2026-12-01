package com.land.landcheck.common;

public class AuthContext {
    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) throw new BizException(401, "请先登录");
        return user;
    }

    public static Long userId() {
        return require().getId();
    }

    public static boolean isAdmin() {
        return "ADMIN".equals(require().getRole());
    }

    public static boolean isInspector() {
        return "INSPECTOR".equals(require().getRole());
    }

    public static boolean isFarmer() {
        return "FARMER".equals(require().getRole());
    }

    public static void clear() {
        HOLDER.remove();
    }
}
