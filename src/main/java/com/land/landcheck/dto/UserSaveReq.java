package com.land.landcheck.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增或编辑用户的请求参数，按角色附带档案字段。
 */
@Data
public class UserSaveReq {
    private Long id;

    @Size(max = 50, message = "登录账号不能超过 50 个字符")
    private String username;

    @Size(min = 6, max = 30, message = "密码长度需为 6-30 位")
    private String password;

    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String realName;

    @Size(max = 20, message = "联系电话不能超过 20 个字符")
    private String phone;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    private String email;

    @Pattern(regexp = "ADMIN|INSPECTOR|FARMER", message = "用户角色不正确")
    private String role;

    private Integer status;

    @Size(max = 30, message = "身份证号不能超过 30 个字符")
    private String idCard;

    private String gender;

    @Size(max = 100, message = "村组不能超过 100 个字符")
    private String villageGroup;

    private Long regionId;

    @Size(max = 200, message = "地址不能超过 200 个字符")
    private String address;

    @Size(max = 100, message = "单位不能超过 100 个字符")
    private String orgName;

    @Size(max = 50, message = "职务不能超过 50 个字符")
    private String jobTitle;
}
