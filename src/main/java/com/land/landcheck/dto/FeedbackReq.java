package com.land.landcheck.dto;

import lombok.Data;

import java.util.List;

/**
 * 提交异议反馈的请求参数。
 */
@Data
public class FeedbackReq {
    private Long plotId;
    private String title;
    private String content;
    private String contactPhone;
    private List<String> images;
}
