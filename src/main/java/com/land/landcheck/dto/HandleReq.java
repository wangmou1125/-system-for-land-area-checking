package com.land.landcheck.dto;

import lombok.Data;

/**
 * 办结异议工单的请求参数，包含处理状态与处理结果。
 */
@Data
public class HandleReq {
    private Long handlerId;
    private String status;
    private String result;
}
