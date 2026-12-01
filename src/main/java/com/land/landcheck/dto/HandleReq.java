package com.land.landcheck.dto;

import lombok.Data;

@Data
public class HandleReq {
    private Long handlerId;
    private String status;
    private String result;
}
