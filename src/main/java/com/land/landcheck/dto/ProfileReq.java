package com.land.landcheck.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改个人资料的请求参数。
 */
@Data
public class ProfileReq {
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String realName;

    @Size(max = 20, message = "联系电话不能超过 20 个字符")
    private String phone;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    private String email;
}
