package com.land.landcheck.dto;

import lombok.Data;

/**
 * 修改个人资料的请求参数。
 */
@Data
public class ProfileReq {
    private String realName;
    private String phone;
    private String email;
}
