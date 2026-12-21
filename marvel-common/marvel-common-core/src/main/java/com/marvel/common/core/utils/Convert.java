package com.marvel.common.core.utils;

import org.springframework.core.convert.ConversionException;
import org.springframework.core.convert.support.DefaultConversionService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/** 业务输入的容错转换。严格校验（如 Excel 字段）使用 convert。 */
public final class Convert {
    private Convert() {}

    public static String toStr(Object value) {
        return toStr(value, null);
    }

    public static String toStr(Object value, String fallback) {
        return value == null ? fallback : value.toString();
    }

    public static Long toLong(Object value) {
        return toLong(value, null);
    }

    public static Long toLong(Object value, Long fallback) {
        try {
            return value == null ? fallback : Long.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static Integer toInt(Object value) {
        return toInt(value, null);
    }

    public static Integer toInt(Object value, Integer fallback) {
        try {
            return value == null ? fallback : Integer.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static Boolean toBool(Object value) {
        return toBool(value, null);
    }

    public static Boolean toBool(Object value, Boolean fallback) {
        if (value == null || value.toString().isBlank()) return fallback;
        return Boolean.TRUE.equals(parseBoolean(value));
    }

    /** 严格校验时保留无法识别的状态。 */
    public static Boolean parseBoolean(Object value) {
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.doubleValue() != 0;
        return switch (toStr(value, "").trim().toLowerCase(Locale.ROOT)) {
            case "true", "yes", "y", "on", "1", "是", "对", "真", "正确", "ok" -> Boolean.TRUE;
            case "false", "no", "n", "off", "0", "否", "错", "假", "错误" -> Boolean.FALSE;
            default -> null;
        };
    }

    public static String[] toStrArray(Object value) {
        if (value == null) return null;
        if (value instanceof String s) return Arrays.stream(s.split(",", -1)).map(String::trim).toArray(String[]::new);
        return convert(String[].class, value);
    }

    public static Long[] toLongArray(Object value) {
        return value == null ? null : Arrays.stream(toStrArray(value)).map(Convert::toLong).toArray(Long[]::new);
    }

    public static Date toDate(Object value) {
        if (value == null || value instanceof Date) return (Date) value;
        if (value instanceof Number n) return new Date(n.longValue());
        if (value instanceof LocalDate d) value = d.atStartOfDay();
        if (value instanceof LocalDateTime dt) return Date.from(dt.atZone(ZoneId.systemDefault()).toInstant());
        return DateUtils.parse(value.toString());
    }

    public static <T> T convert(Class<T> type, Object value) {
        return DefaultConversionService.getSharedInstance().convert(value, type);
    }

    public static <T> T tryConvert(Class<T> type, Object value) {
        try {
            return convert(type, value);
        } catch (ConversionException | IllegalArgumentException e) {
            return null;
        }
    }
}
