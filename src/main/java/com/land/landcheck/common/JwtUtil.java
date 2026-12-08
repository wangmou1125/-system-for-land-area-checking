package com.land.landcheck.common;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.entity.Farmer;
import com.land.landcheck.entity.Inspector;
import com.land.landcheck.entity.SysUser;
import com.land.landcheck.mapper.FarmerMapper;
import com.land.landcheck.mapper.InspectorMapper;
import com.land.landcheck.mapper.SysUserMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

/**
 * JWT 令牌工具。
 *
 * <p>登录成功后签发 HS256 令牌，载荷包含用户 id、用户名与角色；
 * 每次请求由拦截器解析令牌并回查数据库，确保账号被禁用后立即失效。
 * 令牌有效期由 {@code app.jwt-expire-hours} 配置，默认 168 小时。</p>
 */
@Component
@RequiredArgsConstructor
public class JwtUtil {

    /**
     * 签名密钥，生产环境应通过环境变量注入
     */
    @Value("${app.jwt-secret}")
    private String secret;

    /** 令牌有效期（小时） */
    @Value("${app.jwt-expire-hours:168}")
    private long expireHours;

    private final SysUserMapper userMapper;
    private final FarmerMapper farmerMapper;
    private final InspectorMapper inspectorMapper;

    /**
     * 由字符串密钥构造 HMAC-SHA 密钥。
     */
    private Key key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 为登录用户签发 JWT。
     *
     * @param user 已通过密码校验的用户
     * @return 紧凑格式的令牌字符串
     */
    public String createToken(SysUser user) {
        return Jwts.builder()
                .setSubject(user.getUsername())
                .claim("uid", user.getId())
                .claim("role", user.getRole())
                .claim("ver", user.getTokenVersion() == null ? 0 : user.getTokenVersion())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expireHours * 3600_000L))
                .signWith(key(), SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 解析并校验令牌签名与有效期，失败时抛出 JWT 运行时异常。
     */
    public Claims parse(String token) {
        return Jwts.parserBuilder().setSigningKey(key()).build().parseClaimsJws(token).getBody();
    }

    /**
     * 将令牌还原为登录用户。
     *
     * <p>除解析载荷外还会回查用户表，账号不存在或被禁用时抛出 401；
     * 农户/核查员会额外带出各自档案主键，供数据权限过滤使用。</p>
     *
     * @param token 请求携带的 JWT
     * @return 当前登录用户快照
     */
    public LoginUser resolve(String token) {
        Claims claims = parse(token);
        Long uid = claims.get("uid", Number.class).longValue();
        SysUser user = userMapper.selectById(uid);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(401, "账号不存在或已被禁用");
        }
        Number ver = claims.get("ver", Number.class);
        int tokenVersion = ver == null ? 0 : ver.intValue();
        int currentVersion = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        if (tokenVersion != currentVersion) {
            throw new BizException(401, "登录已失效，请重新登录");
        }
        LoginUser lu = new LoginUser();
        lu.setId(user.getId());
        lu.setUsername(user.getUsername());
        lu.setRealName(user.getRealName());
        lu.setRole(user.getRole());
        lu.setPhone(user.getPhone());
        if ("FARMER".equals(user.getRole())) {
            Farmer f = farmerMapper.selectOne(new LambdaQueryWrapper<Farmer>().eq(Farmer::getUserId, user.getId()).last("limit 1"));
            if (f != null) lu.setFarmerId(f.getId());
        } else if ("INSPECTOR".equals(user.getRole())) {
            Inspector i = inspectorMapper.selectOne(new LambdaQueryWrapper<Inspector>().eq(Inspector::getUserId, user.getId()).last("limit 1"));
            if (i != null) lu.setInspectorId(i.getId());
        }
        return lu;
    }

    /**
     * 从请求中提取令牌：优先读取 {@code Authorization: Bearer xxx}，
     * 兼容通过 {@code ?token=} 传递（便于图片/下载等无法设置请求头的场景）。
     */
    public String extract(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) return header.substring(7);
        String token = request.getParameter("token");
        return token != null && !token.isBlank() ? token : null;
    }
}
