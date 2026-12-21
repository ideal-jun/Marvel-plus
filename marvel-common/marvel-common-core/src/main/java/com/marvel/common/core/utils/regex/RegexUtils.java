package com.marvel.common.core.utils.regex;

import com.marvel.common.core.constant.RegexConstants;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.regex.Pattern;

/**
 * 正则相关工具类
 *
 * @author AprilWind
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RegexUtils {

    /**
     * 从输入字符串中提取匹配的部分，如果没有匹配则返回默认值
     *
     * @param input        要提取的输入字符串
     * @param regex        用于匹配的正则表达式，可以使用 {@link RegexConstants} 中定义的常量
     * @param defaultInput 如果没有匹配时返回的默认值
     * @return 如果找到匹配的部分，则返回匹配的部分，否则返回默认值
     */
    public static String extractFromString(String input, String regex, String defaultInput) {
        try {
            var matcher = Pattern.compile(regex).matcher(input);
            String str = matcher.find() ? matcher.group(1) : null;
            return str == null ? defaultInput : str;
        } catch (Exception e) {
            return defaultInput;
        }
    }

}
