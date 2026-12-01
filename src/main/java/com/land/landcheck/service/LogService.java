package com.land.landcheck.service;

import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.LoginUser;
import com.land.landcheck.entity.SysLog;
import com.land.landcheck.mapper.SysLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 操作日志服务。
 *
 * <p>把关键业务动作写入 sys_log，记录操作人、模块、动作、请求方式、参数与客户端 IP。
 * 目前由业务代码显式调用，后续可用 AOP 注解自动采集，减少遗漏。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogService {
    private final SysLogMapper logMapper;

    /**
     * 记录一条操作日志；日志写入失败只告警，不影响主业务。
     */
    public void record(String module, String action, String method, String params) {
        try {
            LoginUser user = AuthContext.get();
            SysLog log = new SysLog();
            if (user != null) {
                log.setUserId(user.getId());
                log.setUsername(user.getUsername());
            }
            log.setModule(module);
            log.setAction(action);
            log.setMethod(method);
            log.setParams(params != null && params.length() > 900 ? params.substring(0, 900) : params);
            log.setIp(clientIp());
            logMapper.insert(log);
        } catch (Exception e) {
            log.warn("操作日志记录失败: {}", e.getMessage());
        }
    }

    private String clientIp() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) return "127.0.0.1";
        HttpServletRequest req = attrs.getRequest();
        // 反向代理场景优先取 X-Forwarded-For 的第一个地址
        String ip = req.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) return ip.split(",")[0].trim();
        return req.getRemoteAddr();
    }
}
