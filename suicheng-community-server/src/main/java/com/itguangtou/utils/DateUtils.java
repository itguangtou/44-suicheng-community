package com.itguangtou.utils;

import cn.hutool.core.date.DateUtil;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;

/**
 * 日期时间处理工具类
 */
public final class DateUtils {

    private DateUtils() {
    }

    public static final String PATTERN_DATETIME = "yyyy-MM-dd HH:mm:ss";
    public static final String PATTERN_DATE = "yyyy-MM-dd";

    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern(PATTERN_DATETIME);

    public static String nowText() {
        return LocalDateTime.now().format(DATETIME_FORMATTER);
    }

    public static String format(Date date) {
        return date == null ? "" : DateUtil.format(date, PATTERN_DATETIME);
    }

    public static String format(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(DATETIME_FORMATTER);
    }
}
