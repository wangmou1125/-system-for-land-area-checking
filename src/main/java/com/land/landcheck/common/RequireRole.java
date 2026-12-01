package com.land.landcheck.common;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口角色限制注解。
 *
 * <p>可标注在 Controller 类或方法上；标注在类上时对该控制器所有接口生效，
 * 方法上的注解优先。{@link com.land.landcheck.config.AuthInterceptor}
 * 会在进入 Controller 前校验当前用户角色，不匹配则返回 403。</p>
 *
 * <pre>{@code
 * @RequireRole({"ADMIN", "INSPECTOR"})
 * }</pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /**
     * 允许访问的角色编码：ADMIN / INSPECTOR / FARMER
     */
    String[] value();
}
