package com.land.landcheck.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.dto.UserSaveReq;
import com.land.landcheck.entity.Farmer;
import com.land.landcheck.entity.Inspector;
import com.land.landcheck.entity.SysUser;
import com.land.landcheck.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 用户、农户与核查员管理接口，仅管理员可访问。
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @GetMapping("/users")
    @RequireRole("ADMIN")
    public Result<Page<SysUser>> page(@RequestParam(defaultValue = "1") int pageNum,
                                      @RequestParam(defaultValue = "10") int pageSize,
                                      @RequestParam(required = false) String role,
                                      @RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) Integer status) {
        return Result.ok(userService.page(pageNum, pageSize, role, keyword, status));
    }

    @GetMapping("/users/{id}")
    @RequireRole("ADMIN")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(userService.detail(id));
    }

    @PostMapping("/users")
    @RequireRole("ADMIN")
    public Result<SysUser> create(@Valid @RequestBody UserSaveReq req) {
        return Result.ok(userService.create(req));
    }

    @PutMapping("/users/{id}")
    @RequireRole("ADMIN")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody UserSaveReq req) {
        userService.update(id, req);
        return Result.ok();
    }

    @DeleteMapping("/users/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return Result.ok();
    }

    @PutMapping("/users/{id}/password/reset")
    @RequireRole("ADMIN")
    public Result<Void> resetPassword(@PathVariable Long id) {
        userService.resetPassword(id);
        return Result.ok();
    }

    @PutMapping("/users/{id}/status")
    @RequireRole("ADMIN")
    public Result<Void> toggleStatus(@PathVariable Long id, @RequestParam Integer status) {
        userService.toggleStatus(id, status);
        return Result.ok();
    }

    @GetMapping("/farmers")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<List<Farmer>> farmers() {
        return Result.ok(userService.farmers());
    }

    @GetMapping("/inspectors")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<List<Inspector>> inspectors() {
        return Result.ok(userService.inspectors());
    }
}
