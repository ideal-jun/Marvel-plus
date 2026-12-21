package com.marvel.common.core.factory;

import com.marvel.common.core.constant.RegexConstants;

import java.util.regex.Pattern;

/**
 * 正则表达式模式池工厂
 * <p>初始化的时候将正则表达式加入缓存池当中</p>
 * <p>提高正则表达式的性能，避免重复编译相同的正则表达式</p>
 *
 * @author 21001
 */
public class RegexPatternPoolFactory {

    /**
     * 字典类型必须以字母开头，且只能为（小写字母，数字，下滑线）
     */
    public static final Pattern DICTIONARY_TYPE = Pattern.compile(RegexConstants.DICTIONARY_TYPE);

    /**
     * 身份证号码（后6位）
     */
    public static final Pattern ID_CARD_LAST_6 = Pattern.compile(RegexConstants.ID_CARD_LAST_6);

    /**
     * QQ号码
     */
    public static final Pattern QQ_NUMBER = Pattern.compile(RegexConstants.QQ_NUMBER);

    /**
     * 邮政编码
     */
    public static final Pattern POSTAL_CODE = Pattern.compile(RegexConstants.POSTAL_CODE);

    /**
     * 注册账号
     */
    public static final Pattern ACCOUNT = Pattern.compile(RegexConstants.ACCOUNT);

    /**
     * 密码：包含至少8个字符，包括大写字母、小写字母、数字和特殊字符
     */
    public static final Pattern PASSWORD = Pattern.compile(RegexConstants.PASSWORD);

    /**
     * 通用状态（0表示正常，1表示停用）
     */
    public static final Pattern STATUS = Pattern.compile(RegexConstants.STATUS);

}
