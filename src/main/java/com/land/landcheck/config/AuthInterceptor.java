package com.land.landcheck.config;

import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.BizException;
import com.land.landcheck.common.JwtUtil;
import com.land.landcheck.common.LoginUser;
import com.land.landcheck.common.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {
    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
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

        RequireRole rr = method.getMethodAnnotation(RequireRole.class);
        if (rr == null) rr = method.getBeanType().getAnnotation(RequireRole.class);
        if (rr != null && Arrays.stream(rr.value()).noneMatch(r -> r.equals(user.getRole()))) {
            throw new BizException(403, "当前账号无此操作权限");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }
}
