package com.land.landcheck.controller;

import com.land.landcheck.common.Result;
import com.land.landcheck.dto.LoginReq;
import com.land.landcheck.dto.PasswordReq;
import com.land.landcheck.dto.ProfileReq;
import com.land.landcheck.service.LogService;
import com.land.landcheck.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserService userService;
    private final LogService logService;

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginReq req) {
        return Result.ok(userService.login(req));
    }

    @GetMapping("/info")
    public Result<Map<String, Object>> info() {
        return Result.ok(userService.current());
    }

    @PutMapping("/profile")
    public Result<Void> profile(@RequestBody ProfileReq req) {
        userService.updateProfile(req);
        return Result.ok();
    }

    @PutMapping("/password")
    public Result<Void> password(@Valid @RequestBody PasswordReq req) {
        userService.changePassword(req);
        return Result.ok();
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        logService.record("系统登录", "退出系统", "POST", null);
        return Result.ok();
    }
}
