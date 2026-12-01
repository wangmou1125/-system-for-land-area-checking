package com.land.landcheck.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

public final class CodeUtil {
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private CodeUtil() {
    }

    public static String next(String prefix) {
        return prefix + LocalDateTime.now().format(F) + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
