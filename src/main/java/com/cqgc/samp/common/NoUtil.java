package com.cqgc.samp.common;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.ToIntFunction;

/**
 * 业务单号生成：前缀 + 日期 + 3 位序号，遇已存在则顺延。
 * exists 传入 Mapper 的 count 方法（返回行数，0 表示可用），例如 farmMapper::existsPlanNo。
 */
public final class NoUtil {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private NoUtil() {
    }

    public static String next(String prefix, ToIntFunction<String> exists) {
        return nextWithDay(prefix, LocalDate.now().format(DAY), exists);
    }

    public static String nextWithDay(String prefix, String day, ToIntFunction<String> exists) {
        for (int i = 1; i <= 9999; i++) {
            String no = prefix + day + String.format("%03d", i);
            if (exists.applyAsInt(no) == 0) {
                return no;
            }
        }
        throw new BusinessException(ErrorCode.SERVER_ERROR, "单号生成失败，当日序号已用尽");
    }
}
