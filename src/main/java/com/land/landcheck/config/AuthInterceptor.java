package com.land.landcheck.config;

import com.land.landcheck.common.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 登录与角色鉴权拦截器。
 *
 * <p>拦截所有 /api/** 请求（登录、公共接口除外）：</p>
 * <ol>
 *   <li>从请求头解析 JWT，失败返回 401；</li>
 *   <li>把登录用户写入 {@link AuthContext}，供后续业务读取；</li>
 *   <li>读取方法或类上的 {@link RequireRole}，角色不匹配返回 403；</li>
 *   <li>请求结束后清理线程变量，避免线程复用造成越权。</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 跨域预检请求直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        // 非 Controller 方法（静态资源等）不做鉴权
        if (!(handler instanceof HandlerMethod method)) return true;

        String token = jwtUtil.extract(request);
        if (token == null) throw new BizException(401, "登录已失效，请重新登录");
        LoginUser user;
        try {
            user = jwtUtil.resolve(token);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(401, "登录凭证无效，请重新登录");
        }
        AuthContext.set(user);

        // 方法上的 @RequireRole 优先，其次取类上的注解
        RequireRole rr = method.getMethodAnnotation(RequireRole.class);
        if (rr == null) rr = method.getBeanType().getAnnotation(RequireRole.class);
        if (rr != null && Arrays.stream(rr.value()).noneMatch(r -> r.equals(user.getRole()))) {
            throw new BizException(403, "当前账号无此操作权限");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 请求线程可能被复用，必须清理登录态
        AuthContext.clear();
    }
}
