package com.land.landcheck.dto;

import lombok.Data;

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
