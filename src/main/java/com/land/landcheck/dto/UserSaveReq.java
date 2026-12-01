package com.land.landcheck.dto;

import lombok.Data;

/**
 * 新增或编辑用户的请求参数，按角色附带档案字段。
 */
@Data
public class UserSaveReq {
    private Long id;
    private String username;
    private String password;
    private String realName;
    private String phone;
    private String email;
    private String role;
    private Integer status;
    private String idCard;
    private String gender;
    private String villageGroup;
    private Long regionId;
    private String address;
    private String orgName;
    private String jobTitle;
}
