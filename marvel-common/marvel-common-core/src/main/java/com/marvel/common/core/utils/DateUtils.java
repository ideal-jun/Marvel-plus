package com.marvel.common.core.utils;

import com.marvel.common.core.exception.ServiceException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.util.Assert;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * 时间工具类
 *
 * @author AprilWind
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class DateUtils {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static LocalDateTime local(Date date) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(date.getTime()), ZoneId.systemDefault());
    }

    public static String format(Date date, String pattern) {
        return date == null ? null : local(date).format(DateTimeFormatter.ofPattern(pattern));
    }

    public static String formatDateTime(Date date) {
        return date == null ? null : formatLocalDateTime(local(date));
    }

    public static String formatLocalDateTime(LocalDateTime date) {
        return date == null ? null : date.format(DATE_TIME);
    }

    /**
     * 解析毫秒时间戳、紧凑日期和 ISO 日期时间，未指定偏移量时使用系统时区。
     * 空白返回 null，格式错误抛出日期解析异常；需要容错时使用 {@link Convert#toDate(Object)}。
     */
    public static Date parse(String source) {
        if (source == null || source.isBlank()) return null;
        String value = source.trim();
        ZoneId zone = ZoneId.systemDefault();
        if (value.matches("[0-9]{13}")) return new Date(Long.parseLong(value));
        if (value.matches("[0-9]{8}")) {
            return Date.from(LocalDate.parse(value, DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay(zone).toInstant());
        }
        value = value.replace('/', '-').replace(' ', 'T');
        if (!value.contains("T")) return Date.from(LocalDate.parse(value).atStartOfDay(zone).toInstant());
        var parsed = DateTimeFormatter.ISO_DATE_TIME.parseBest(value, OffsetDateTime::from, LocalDateTime::from);
        if (parsed instanceof OffsetDateTime offset) return Date.from(offset.toInstant());
        return Date.from(LocalDateTime.from(parsed).atZone(zone).toInstant());
    }

    /**
     * 计算时间差并格式化（精确到秒）
     *
     * @param startDate 开始时间(支持 Date/LocalDateTime)
     * @param endDate   结束时间(支持 Date/LocalDateTime)
     * @return 时分秒格式时间差
     */
    public static String formatBetweenBySecond(Object startDate, Object endDate) {
        Assert.notNull(startDate, "开始时间不能为空");
        Assert.notNull(endDate, "结束时间不能为空");

        // 统一转为Date并校验格式合法性
        Date start = Convert.toDate(startDate);
        Date end = Convert.toDate(endDate);
        Assert.notNull(start, "开始时间格式错误，无法解析为时间");
        Assert.notNull(end, "结束时间格式错误，无法解析为时间");

        Duration diff = between(start, end).abs();
        StringBuilder result = new StringBuilder();
        if (diff.toDaysPart() > 0) result.append(diff.toDaysPart()).append("天");
        if (diff.toHoursPart() > 0) result.append(diff.toHoursPart()).append("小时");
        if (diff.toMinutesPart() > 0) result.append(diff.toMinutesPart()).append("分");
        if (diff.toSecondsPart() > 0 || result.isEmpty()) result.append(diff.toSecondsPart()).append("秒");
        return result.toString();
    }

    /**
     * 校验日期范围及最大时间跨度
     *
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @param maxValue  最大时间跨度限制值
     * @param unit      时间单位
     */
    public static void validateDateRange(Object startDate, Object endDate, int maxValue, TimeUnit unit) {
        // 基础非空校验
        Assert.notNull(startDate, "开始日期不能为空");
        Assert.notNull(endDate, "结束日期不能为空");
        Assert.notNull(unit, "时间单位不能为空");

        // 统一转换并校验时间合法性
        Date start = Convert.toDate(startDate);
        Date end = Convert.toDate(endDate);
        Assert.notNull(start, "开始日期格式错误，无法解析为时间");
        Assert.notNull(end, "结束日期格式错误，无法解析为时间");

        // 校验结束时间不能早于开始时间
        if (end.before(start)) {
            throw new ServiceException("结束日期不能早于开始日期");
        }

        // 直接比较完整时长，避免先换算成整天、整小时或整分钟后丢失余量。
        Assert.isTrue(maxValue >= 0, "最大时间跨度不能为负数");
        Duration limit = switch (unit) {
            case DAYS -> Duration.ofDays(maxValue);
            case HOURS -> Duration.ofHours(maxValue);
            case MINUTES -> Duration.ofMinutes(maxValue);
            default -> throw new IllegalArgumentException("不支持的时间单位：" + unit.name());
        };

        if (between(start, end).compareTo(limit) > 0) {
            String msg = String.format("最大时间跨度为 %d %s", maxValue, unit.name().toLowerCase(Locale.ROOT));
            throw new ServiceException(msg);
        }
    }

    /**
     * 根据指定日期时间获取时间段（凌晨 / 上午 / 中午 / 下午 / 晚上）
     *
     * @param date 日期时间
     * @return 时间段描述
     */
    public static String getTodayHour(Date date) {
        int hour = local(date).getHour();
        if (hour <= 6) {
            return "凌晨";
        } else if (hour < 12) {
            return "上午";
        } else if (hour == 12) {
            return "中午";
        } else if (hour <= 18) {
            return "下午";
        } else {
            return "晚上";
        }
    }

    /**
     * 将日期格式化为仿微信的友好时间
     * <p>
     * 规则说明：
     * 1. 未来时间：yyyy-MM-dd HH:mm
     * 2. 今天：
     * - 1 分钟内：刚刚
     * - 1 小时内：X 分钟前
     * - 超过 1 小时：凌晨/上午/中午/下午/晚上 HH:mm
     * 3. 昨天：昨天 HH:mm
     * 4. 本周：周X HH:mm
     * 5. 今年内：MM-dd HH:mm
     * 6. 非今年：yyyy-MM-dd HH:mm
     *
     * @param date 日期时间
     * @return 格式化后的时间描述
     */
    public static String formatFriendlyTime(Date date) {
        return formatFriendlyTime(date, new Date());
    }

    static String formatFriendlyTime(Date date, Date now) {
        if (date == null) {
            return "";
        }

        // 未来时间或非今年
        if (date.after(now) || local(date).getYear() != local(now).getYear()) {
            return formatDateTime(date);
        }

        // 今天
        LocalDate day = local(date).toLocalDate();
        LocalDate today = local(now).toLocalDate();
        if (day.equals(today)) {
            long minutes = TimeUnit.MILLISECONDS.toMinutes(now.getTime() - date.getTime());
            if (minutes < 1) {
                return "刚刚";
            }
            if (minutes < 60) {
                return minutes + "分钟前";
            }
            return getTodayHour(date) + " " + format(date, "HH:mm");
        }

        // 昨天
        if (day.equals(today.minusDays(1))) {
            return "昨天 " + format(date, "HH:mm");
        }

        // 本周
        if (!day.isBefore(today.with(DayOfWeek.MONDAY))) {
            return day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.CHINA) + " " + format(date, "HH:mm");
        }

        // 今年内其它时间
        return format(date, "MM-dd HH:mm");
    }

    /** 分别转换起止时间，避免直接相减导致毫秒数溢出，同时兼容 java.sql.Date。 */
    private static Duration between(Date start, Date end) {
        return Duration.between(Instant.ofEpochMilli(start.getTime()), Instant.ofEpochMilli(end.getTime()));
    }
}
