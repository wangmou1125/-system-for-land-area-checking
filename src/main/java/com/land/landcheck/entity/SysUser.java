package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统用户实体，对应 sys_user 表，密码使用 BCrypt 存储。
 */
@Data
@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String realName;
    private String phone;
    private String email;
    private String role;
    private String avatar;
    private Integer status;

    /** 连续登录失败次数 */
    private Integer failedAttempts;

    /** 锁定截止时间 */
    private LocalDateTime lockedUntil;

    /** 令牌版本，改密/登出后递增使旧令牌失效 */
    private Integer tokenVersion;

    private LocalDateTime lastLoginTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
