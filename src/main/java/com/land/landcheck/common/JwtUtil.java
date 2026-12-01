package com.land.landcheck.common;

import com.land.landcheck.entity.SysUser;
import com.land.landcheck.mapper.FarmerMapper;
import com.land.landcheck.mapper.InspectorMapper;
import com.land.landcheck.mapper.SysUserMapper;
import com.land.landcheck.entity.Farmer;
import com.land.landcheck.entity.Inspector;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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

@Component
@RequiredArgsConstructor
public class JwtUtil {
    @Value("${app.jwt-secret}")
    private String secret;
    @Value("${app.jwt-expire-hours:168}")
    private long expireHours;

    private final SysUserMapper userMapper;
    private final FarmerMapper farmerMapper;
    private final InspectorMapper inspectorMapper;

    private Key key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String createToken(SysUser user) {
        return Jwts.builder()
                .setSubject(user.getUsername())
                .claim("uid", user.getId())
                .claim("role", user.getRole())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expireHours * 3600_000L))
                .signWith(key(), SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parserBuilder().setSigningKey(key()).build().parseClaimsJws(token).getBody();
    }

    public LoginUser resolve(String token) {
        Claims claims = parse(token);
        Long uid = claims.get("uid", Number.class).longValue();
        SysUser user = userMapper.selectById(uid);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(401, "账号不存在或已被禁用");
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

    public String extract(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) return header.substring(7);
        String token = request.getParameter("token");
        return token != null && !token.isBlank() ? token : null;
    }
}
