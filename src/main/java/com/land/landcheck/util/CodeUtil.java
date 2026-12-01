package com.land.landcheck.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 业务编号生成工具。
 *
 * <p>格式：前缀 + yyyyMMddHHmmss + 3 位随机数，例如 {@code TK20261202103015123}。
 * 该编号可读性好，但在高并发下存在极小概率重复，数据库侧仍依赖唯一索引兜底。</p>
 */
public final class CodeUtil {

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private CodeUtil() {
    }

    /**
     * 生成业务编号。
     *
     * @param prefix 业务前缀，如 TK=任务、FB=反馈工单、B=导入批次
     * @return 时间戳 + 随机数组成的编号
     */
    public static String next(String prefix) {
        return prefix + LocalDateTime.now().format(F) + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
