package com.land.landcheck.dto;

import lombok.Data;

import java.util.List;

@Data
public class FeedbackReq {
    private Long plotId;
    private String title;
    private String content;
    private String contactPhone;
    private List<String> images;
}
