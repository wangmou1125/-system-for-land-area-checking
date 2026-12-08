package com.land.landcheck.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * GeoJSON 异步导入任务状态。
 *
 * <p>任务提交后进入 PENDING/RUNNING，完成后为 SUCCESS 或 FAILED；
 * 结果字段与同步导入接口保持一致，便于前端复用展示逻辑。</p>
 */
@Data
public class ImportTaskState {

    /** 任务 id（UUID，无连字符） */
    private final String taskId;

    /** 原始文件名 */
    private final String fileName;

    /** 提交人 id，用于任务归属校验 */
    private final Long ownerId;

    /** 提交时间 */
    private final LocalDateTime createTime;

    /** PENDING / RUNNING / SUCCESS / FAILED */
    private volatile String status;

    /** 面向用户的进度提示 */
    private volatile String message;

    /** 导入结果，结构同同步导入接口 */
    private volatile Map<String, Object> result;

    /** 失败原因 */
    private volatile String error;

    /** 完成时间 */
    private volatile LocalDateTime finishTime;
}
