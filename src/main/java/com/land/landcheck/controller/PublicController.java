package com.land.landcheck.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.Notice;
import com.land.landcheck.entity.SysConfig;
import com.land.landcheck.mapper.NoticeMapper;
import com.land.landcheck.service.ConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 免登录公共接口：系统配置、公告与健康检查，供登录页使用。
 */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicController {
    private final ConfigService configService;
    private final NoticeMapper noticeMapper;

    @GetMapping("/configs")
    public Result<Map<String, String>> configs() {
        Map<String, String> map = configService.list().stream()
                .collect(Collectors.toMap(SysConfig::getConfigKey, c -> c.getConfigValue() == null ? "" : c.getConfigValue(), (a, b) -> a, LinkedHashMap::new));
        return Result.ok(map);
    }

    @GetMapping("/notices")
    public Result<List<Notice>> notices() {
        return Result.ok(noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .eq(Notice::getStatus, 1).orderByDesc(Notice::getPublishTime).last("limit 8")));
    }

    @GetMapping("/health")
    public Result<String> health() {
        return Result.ok("ok");
    }
}
