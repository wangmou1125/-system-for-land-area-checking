package com.land.landcheck.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 登录用户快照。
 *
 * <p>由 JWT 解析后组装，随请求存入 {@link AuthContext}。除账号基础信息外，
 * 还携带农户/核查员档案主键，便于业务层按数据归属过滤（农户只看本人地块）。</p>
 */
@Data
public class LoginUser implements Serializable {

    /**
     * 用户主键
     */
    private Long id;

    /** 登录账号 */
    private String username;

    /** 真实姓名 */
    private String realName;

    /** 角色：ADMIN / INSPECTOR / FARMER */
    private String role;

    /** 联系电话 */
    private String phone;

    /** 农户档案主键，仅 FARMER 角色有值 */
    private Long farmerId;

    /** 核查员档案主键，仅 INSPECTOR 角色有值 */
    private Long inspectorId;
}
