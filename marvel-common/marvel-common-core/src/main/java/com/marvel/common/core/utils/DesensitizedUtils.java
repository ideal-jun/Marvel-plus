package com.marvel.common.core.utils;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 脱敏工具类
 *
 * @author AprilWind
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class DesensitizedUtils {

    /**
     * 灵活脱敏方法
     *
     * @param value         原始字符串
     * @param prefixVisible 前面可见长度
     * @param suffixVisible 后面可见长度
     * @param maskLength    中间掩码长度（固定显示多少 *，如果总长度不足则自动缩减）
     * @return 脱敏后字符串
     */
    public static String mask(String value, int prefixVisible, int suffixVisible, int maskLength) {
        if (StringUtils.isBlank(value)) {
            return value;
        }

        int len = value.length();
        int prefixMaskLimit = prefixVisible + maskLength;
        int fullLimit = prefixMaskLimit + suffixVisible;

        // 规则 1：长度 <= 中间掩码长度 → 全掩码
        if (len <= maskLength) {
            return StringUtils.repeat('*', len);
        }
        String mask = StringUtils.repeat('*', maskLength);

        // 规则 2：长度 <= 前缀 + 中间掩码
        if (len <= prefixMaskLimit) {
            return value.substring(0, len - maskLength) + mask;
        }

        String prefix = value.substring(0, prefixVisible);

        // 规则 3：长度 <= 前缀 + 中间掩码 + 后缀
        if (len <= fullLimit) {
            int suffixLen = len - prefixMaskLimit;
            return prefix + mask + value.substring(len - suffixLen);
        }

        // 规则 4：标准形态
        return prefix + mask + value.substring(len - suffixVisible);
    }

    /**
     * 高安全级别脱敏方法（Token / 私钥）
     *
     * @param value         原始字符串
     * @param prefixVisible 前面可见长度（推荐0~4）
     * @param suffixVisible 后面可见长度（推荐0~4）
     * @return 脱敏后字符串
     */
    public static String maskHighSecurity(String value, int prefixVisible, int suffixVisible) {
        if (StringUtils.isBlank(value)) {
            return value;
        }
        int len = value.length();

        // 规则1：长度 <= 前缀可见长度 → 全部掩码
        if (len <= prefixVisible) {
            return StringUtils.repeat('*', len);
        }

        // 规则2：长度 <= 前缀 + 后缀可见长度 → 优先掩码后面
        if (len <= prefixVisible + suffixVisible) {
            return value.substring(0, len - prefixVisible) + StringUtils.repeat('*', prefixVisible);
        }

        // 规则3：标准形态 → 前后可见，中间全部掩码
        return value.substring(0, prefixVisible)
            + StringUtils.repeat('*', len - prefixVisible - suffixVisible)
            + value.substring(len - suffixVisible);
    }


    private static String hide(String value, int left, int right) {
        if (value == null || value.isEmpty()) return value;
        if (value.length() <= left + right) return "*".repeat(value.length());
        return value.substring(0, left) + "*".repeat(value.length() - left - right)
            + value.substring(value.length() - right);
    }

    public static String mobilePhone(String value) { return hide(value, 3, 4); }
    public static String fixedPhone(String value) { return hide(value, 4, 2); }
    public static String firstMask(String value) { return hide(value, 1, 0); }
    public static String chineseName(String value) { return firstMask(value); }
    public static String password(String value) { return hide(value, 0, 0); }
    public static String idCardNum(String value, int left, int right) { return hide(value, left, right); }

    public static String address(String value, int hidden) {
        return value == null ? null : hide(value, Math.max(0, value.length() - hidden), 0);
    }

    public static String email(String value) {
        if (value == null) return null;
        int at = value.indexOf('@');
        return at < 1 ? password(value) : firstMask(value.substring(0, at)) + value.substring(at);
    }

    public static String carLicense(String value) {
        return hide(value, 3, 1);
    }

    public static String bankCard(String value) {
        if (value == null) return null;
        String card = value.replace(" ", "");
        if (card.length() <= 8) return password(card);
        return card.substring(0, 4) + " " + "*".repeat(card.length() - 8).replaceAll("(.{4})(?=.)", "$1 ")
            + " " + card.substring(card.length() - 4);
    }

    public static String ipv4(String value) {
        return StringUtils.substringBefore(value, ".") + ".*.*.*";
    }

    public static String ipv6(String value) {
        return StringUtils.substringBefore(value, ":") + ":*:*:*:*:*:*:*";
    }
}
