package com.land.landcheck.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class VerifyReq {
    private Long taskId;
    private Long plotId;
    private BigDecimal measuredArea;
    private String conclusion;
    private LocalDate verifyDate;
    private String remark;
}
