package com.land.landcheck.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改密码请求参数，包含原密码与新密码。
 */
@Data
public class PasswordReq {
    @NotBlank(message = "请输入原密码")
    private String oldPassword;
    @NotBlank(message = "请输入新密码")
    @Size(min = 6, max = 30, message = "新密码长度需为 6-30 位")
    private String newPassword;
}
