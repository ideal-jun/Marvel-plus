package com.marvel.common.json.handler;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.annotation.JacksonStdImpl;
import tools.jackson.databind.ser.jdk.NumberSerializer;

import java.math.BigInteger;

/**
 * 将超出 JavaScript 安全整数范围的整数序列化为十进制字符串。
 *
 * @author Lion Li
 */
@JacksonStdImpl
public class BigNumberSerializer extends NumberSerializer {

    /** Long、long 和 BigInteger 共用的无状态序列化器。 */
    public static final BigNumberSerializer INSTANCE = new BigNumberSerializer(Number.class);

    /** JavaScript 安全整数的绝对值上限为 2^53 - 1，包含边界。 */
    private static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;
    private static final BigInteger BIG_MAX_SAFE_INTEGER = BigInteger.valueOf(MAX_SAFE_INTEGER);

    /**
     * 构造大数字序列化器。
     *
     * @param rawType 数字类型
     */
    public BigNumberSerializer(Class<? extends Number> rawType) {
        super(rawType);
    }

    /**
     * 序列化数字，超出 JS 安全整数范围时输出字符串。
     *
     * @param value    数字值
     * @param gen      JSON 生成器
     * @param provider 序列化上下文
     */
    @Override
    public void serialize(Number value, JsonGenerator gen, SerializationContext provider) {
        // BigInteger 转 long 会截断高位，例如 2^64 会变成 0。普通 long 直接比较，避免对最小值取绝对值溢出。
        boolean safe = value instanceof BigInteger integer
            ? integer.abs().compareTo(BIG_MAX_SAFE_INTEGER) <= 0
            : value.longValue() >= -MAX_SAFE_INTEGER && value.longValue() <= MAX_SAFE_INTEGER;
        if (safe) {
            super.serialize(value, gen, provider);
        } else {
            gen.writeString(value.toString());
        }
    }
}
