package com.marvel.common.json.utils;

import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.StringUtils;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.apache.commons.lang3.ArrayUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 复用 Spring 管理的 JsonMapper，保持工具类与接口的日期、数值等映射规则一致。
 *
 * <p>解析时，null、空串和纯空白文本均视为无输入。对象和树返回 null，
 * 专用集合方法返回可修改的空集合。格式错误或类型不匹配时保留 Jackson 异常，
 * 仅 isJson 系列方法将解析失败视为 false。</p>
 *
 * @author Lion Li
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class JsonUtils {

    /**
     * 全局 JSON 映射器。
     */
    private static final JsonMapper JSON_MAPPER = SpringUtils.getBean(JsonMapper.class);

    /**
     * 获取全局 JsonMapper 实例。
     *
     * @return JsonMapper
     */
    public static JsonMapper getJsonMapper() {
        return JSON_MAPPER;
    }

    /**
     * 序列化对象。Java null 返回 null，避免将其写成字符串 "null"。
     */
    public static String toJsonString(Object object) {
        return object == null ? null : JSON_MAPPER.writeValueAsString(object);
    }

    /**
     * 将 JSON 文本解析为指定类型。无输入时返回 null。
     */
    public static <T> T parseObject(String text, Class<T> clazz) {
        return StringUtils.isBlank(text) ? null : JSON_MAPPER.readValue(text, clazz);
    }

    /**
     * 直接读取 JSON 字节，保留 Jackson 的编码检测。空数组和仅含 JSON 空白符的数组返回 null。
     */
    public static <T> T parseObject(byte[] bytes, Class<T> clazz) {
        if (ArrayUtils.isEmpty(bytes)) {
            return null;
        }
        // JSON 允许的空白符只有空格、制表符、回车和换行，遇到正文后直接交给 Jackson。
        for (byte b : bytes) {
            if (b != ' ' && b != '\t' && b != '\r' && b != '\n') {
                return JSON_MAPPER.readValue(bytes, clazz);
            }
        }
        return null;
    }

    /**
     * 使用完整泛型信息解析 JSON 文本，例如 {@code List<User>}。无输入时返回 null。
     */
    public static <T> T parseObject(String text, TypeReference<T> typeReference) {
        return StringUtils.isBlank(text) ? null : JSON_MAPPER.readValue(text, typeReference);
    }

    /**
     * 将已有对象（如 Map）映射为目标类型，源对象为 null 时返回 null。
     * 字符串按普通值转换，解析 JSON 文本请使用 {@link #parseObject(String, Class)}。
     *
     * @param value 已有的 Java 对象或 JSON 节点
     * @param clazz 目标类型
     * @throws JacksonException 源值无法映射为目标类型
     */
    public static <T> T convertValue(Object value, Class<T> clazz) {
        return value == null ? null : JSON_MAPPER.convertValue(value, clazz);
    }

    /**
     * 将已有对象映射为带泛型的目标类型，保留集合元素和嵌套字段的类型。源对象为 null 时返回 null。
     *
     * @param value 已有的 Java 对象或 JSON 节点
     * @param typeReference 目标类型，例如 {@code new TypeReference<List<User>>() {}}
     * @throws JacksonException 源值无法映射为目标类型
     */
    public static <T> T convertValue(Object value, TypeReference<T> typeReference) {
        return value == null ? null : JSON_MAPPER.convertValue(value, typeReference);
    }

    /**
     * 读取对象、数组或标量节点。无输入时返回 Java null，JSON 字面量 null 对应 NullNode。
     *
     * @param text JSON 文本
     * @return 保留 JSON 节点类型的树根，无输入时返回 null
     * @throws JacksonException 文本格式错误
     */
    public static JsonNode readTree(String text) {
        return StringUtils.isBlank(text) ? null : JSON_MAPPER.readTree(text);
    }

    /**
     * 按字段顺序解析 JSON 对象。无输入或 JSON null 返回可修改的空 Map。
     */
    public static Map<String, Object> parseMap(String text) {
        Map<String, Object> result = parseObject(text, new TypeReference<>() {});
        return result == null ? new LinkedHashMap<>() : result;
    }

    /**
     * 解析由 JSON 对象组成的数组。无输入或 JSON null 返回可修改的空列表。
     */
    public static List<Map<String, Object>> parseArrayMap(String text) {
        List<Map<String, Object>> result = parseObject(text, new TypeReference<>() {});
        return result == null ? new ArrayList<>() : result;
    }

    /**
     * 按指定元素类型解析 JSON 数组。无输入或 JSON null 返回可修改的空列表。
     */
    public static <T> List<T> parseArray(String text, Class<T> clazz) {
        if (StringUtils.isBlank(text)) {
            return new ArrayList<>();
        }
        var type = JSON_MAPPER.getTypeFactory().constructCollectionType(List.class, clazz);
        List<T> result = JSON_MAPPER.readValue(text, type);
        return result == null ? new ArrayList<>() : result;
    }

    /**
     * 将对象转换为 JSON 字符串，并递归移除指定字段。
     *
     * @param object     要转换的对象
     * @param fieldNames 需要移除的字段名
     * @return 移除字段后的 JSON 字符串
     */
    public static String toJsonStringExcludeFields(Object object, String... fieldNames) {
        if (object == null) {
            return null;
        }
        JsonNode node = JSON_MAPPER.valueToTree(object);
        removeFields(node, fieldNames);
        return toJsonString(node);
    }

    /**
     * 从 JSON 树中递归移除指定字段。
     *
     * @param node       JSON 节点
     * @param fieldNames 需要移除的字段名
     * @return 原 JSON 节点
     */
    public static JsonNode removeFields(JsonNode node, String... fieldNames) {
        if (node == null || ArrayUtils.isEmpty(fieldNames)) {
            return node;
        }
        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            for (String fieldName : fieldNames) {
                if (StringUtils.isNotBlank(fieldName)) {
                    objectNode.remove(fieldName);
                }
            }
        }
        for (JsonNode child : node) {
            removeFields(child, fieldNames);
        }
        return node;
    }

    /**
     * 判断字符串是否为合法 JSON（对象或数组）
     *
     * @param str 待校验字符串
     * @return true = 合法 JSON，false = 非法或空
     */
    public static boolean isJson(String str) {
        JsonNode node = readTreeQuietly(str);
        return node != null && (node.isObject() || node.isArray());
    }

    /**
     * 判断字符串是否为 JSON 对象（{}）
     *
     * @param str 待校验字符串
     * @return true = JSON 对象
     */
    public static boolean isJsonObject(String str) {
        JsonNode node = readTreeQuietly(str);
        return node != null && node.isObject();
    }

    /**
     * 判断字符串是否为 JSON 数组（[]）
     *
     * @param str 待校验字符串
     * @return true = JSON 数组
     */
    public static boolean isJsonArray(String str) {
        JsonNode node = readTreeQuietly(str);
        return node != null && node.isArray();
    }

    /**
     * 仅供类型判断使用，避免业务解析时丢失格式错误信息。
     *
     * @param str JSON 字符串
     * @return JSON 节点，解析失败或空字符串时返回 null
     */
    private static JsonNode readTreeQuietly(String str) {
        try {
            return readTree(str);
        } catch (JacksonException e) {
            return null;
        }
    }

}
