package com.marvel.common.core.utils;

import org.springframework.core.convert.ConversionException;
import org.springframework.core.convert.support.DefaultConversionService;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/** 业务输入的容错转换。严格校验（如 Excel 字段）使用 convert。 */
public final class Convert {
    private Convert() {}

    /** 转换为字符串，空值返回 null。 */
    public static String toStr(Object value) {
        return toStr(value, null);
    }

    /** 空值使用指定的默认字符串。 */
    public static String toStr(Object value, String fallback) {
        return value == null ? fallback : value.toString();
    }

    /** 解析十进制长整数，格式错误或溢出返回 null。 */
    public static Long toLong(Object value) {
        return toLong(value, null);
    }

    /** 完整解析长整数，避免截断小数或超出范围的 ID。 */
    public static Long toLong(Object value, Long fallback) {
        return parseInteger(value, fallback, Long::valueOf);
    }

    /** 解析十进制整数，转换失败返回 null。 */
    public static Integer toInt(Object value) {
        return toInt(value, null);
    }

    /** 解析整数，空值、格式错误或溢出时使用默认值。 */
    public static Integer toInt(Object value, Integer fallback) {
        return parseInteger(value, fallback, Integer::valueOf);
    }

    /** 解析布尔值，无法识别时返回 null。 */
    public static Boolean toBool(Object value) {
        return toBool(value, null);
    }

    /** 空值、空白及未识别的文本均使用默认值。 */
    public static Boolean toBool(Object value, Boolean fallback) {
        Boolean result = parseBoolean(value);
        return result == null ? fallback : result;
    }

    /** 严格校验时保留无法识别的状态。 */
    /** 支持数字和常见中英文布尔文本，数字零表示假。 */
    public static Boolean parseBoolean(Object value) {
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.doubleValue() != 0;
        return switch (toStr(value, "").trim().toLowerCase(Locale.ROOT)) {
            case "true", "yes", "y", "on", "1", "是", "对", "真", "正确", "ok" -> Boolean.TRUE;
            case "false", "no", "n", "off", "0", "否", "错", "假", "错误" -> Boolean.FALSE;
            default -> null;
        };
    }

    /** 逗号分隔文本逐项去除首尾空白，保留空项。 */
    public static String[] toStrArray(Object value) {
        if (value == null) return null;
        if (value instanceof String s) return Arrays.stream(s.split(",", -1)).map(String::trim).toArray(String[]::new);
        return convert(String[].class, value);
    }

    /** 按原顺序提取有效长整数，跳过空项和非法值，输入为 null 时返回 null。 */
    public static Long[] toLongArray(Object value) {
        return value == null ? null : Arrays.stream(toStrArray(value))
            .map(Convert::toLong)
            .filter(Objects::nonNull)
            .toArray(Long[]::new);
    }

    /** 数字按毫秒时间戳解析，本地日期按系统时区转换，非法日期返回 null。 */
    public static Date toDate(Object value) {
        if (value == null || value instanceof Date) return (Date) value;
        if (value instanceof Number) {
            Long millis = toLong(value);
            return millis == null ? null : new Date(millis);
        }
        try {
            if (value instanceof LocalDate d) value = d.atStartOfDay();
            if (value instanceof LocalDateTime dt) return Date.from(dt.atZone(ZoneId.systemDefault()).toInstant());
            return DateUtils.parse(value.toString());
        } catch (DateTimeException | IllegalArgumentException e) {
            return null;
        }
    }

    /** 使用 Spring 转换服务严格转换，失败时向调用方抛出异常。 */
    public static <T> T convert(Class<T> type, Object value) {
        return DefaultConversionService.getSharedInstance().convert(value, type);
    }

    /** 尝试使用 Spring 转换服务，类型或格式不匹配时返回 null。 */
    public static <T> T tryConvert(Class<T> type, Object value) {
        try {
            return convert(type, value);
        } catch (ConversionException | IllegalArgumentException e) {
            return null;
        }
    }

    private static <T> T parseInteger(Object value, T fallback, Function<String, T> parser) {
        try {
            return value == null ? fallback : parser.apply(value.toString().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
