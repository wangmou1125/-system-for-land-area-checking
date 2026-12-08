package com.land.landcheck.controller;

import com.land.landcheck.common.Result;
import com.land.landcheck.dto.LoginReq;
import com.land.landcheck.dto.PasswordReq;
import com.land.landcheck.dto.ProfileReq;
import com.land.landcheck.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 登录与个人中心接口。
 *
 * <p>登录接口在拦截器中放行，其余接口需要携带 JWT；
 * 退出登录目前只记录日志，令牌到期前仍然有效（无状态注销）。</p>
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    /**
     * 账号密码登录，成功返回 token 与用户信息。
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginReq req) {
        return Result.ok(userService.login(req));
    }

    /**
     * 获取当前登录用户信息。
     */
    @GetMapping("/info")
    public Result<Map<String, Object>> info() {
        return Result.ok(userService.current());
    }

    /**
     * 修改个人资料。
     */
    @PutMapping("/profile")
    public Result<Void> profile(@Valid @RequestBody ProfileReq req) {
        userService.updateProfile(req);
        return Result.ok();
    }

    /**
     * 修改登录密码，需要校验原密码。
     */
    @PutMapping("/password")
    public Result<Void> password(@Valid @RequestBody PasswordReq req) {
        userService.changePassword(req);
        return Result.ok();
    }

    /**
     * 退出登录：递增令牌版本，旧令牌立即失效。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        userService.logout();
        return Result.ok();
    }
}
