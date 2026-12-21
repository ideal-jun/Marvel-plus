package com.marvel.common.core.utils;

/** 登录审计使用的浏览器及系统名称，仅作展示。匹配时先判断含有其他产品标记的浏览器。 */
public record ClientInfo(String browser, String os) {
    public static ClientInfo parse(String header) {
        String ua = header == null ? "" : header;
        return new ClientInfo(browserName(ua), osName(ua));
    }

    private static String browserName(String ua) {
        if (ua.contains("MicroMessenger/")) return "WeChat";
        if (ua.contains("Edg/") || ua.contains("Edge/") || ua.contains("EdgA/") || ua.contains("EdgiOS/")) return "Edge";
        if (ua.contains("OPR/")) return "Opera";
        if (ua.contains("Firefox/") || ua.contains("FxiOS/")) return "Firefox";
        if (ua.contains("Chrome/") || ua.contains("CriOS/")) return "Chrome";
        if (ua.contains("Safari/")) return "Safari";
        if (ua.contains("MSIE") || ua.contains("Trident/")) return "IE";
        return "Unknown";
    }

    private static String osName(String ua) {
        if (ua.contains("Android")) return "Android";
        if (ua.contains("iPhone") || ua.contains("iPad") || ua.contains("iPod")) return "iOS";
        if (ua.contains("Windows NT 10")) return "Windows 10 or Windows 11";
        if (ua.contains("Windows")) return "Windows";
        if (ua.contains("Mac OS")) return "Mac OS X";
        if (ua.contains("Linux")) return "Linux";
        return "Unknown";
    }
}
