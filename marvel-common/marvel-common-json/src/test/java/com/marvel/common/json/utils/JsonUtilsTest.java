package com.marvel.common.json.utils;

import com.marvel.common.json.JsonTestContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JsonUtils 单元测试")
class JsonUtilsTest {

    /**
     * 在 JsonUtils 类初始化前注册其依赖的全局 JsonMapper。
     */
    @BeforeAll
    static void initializeJsonMapper() {
        JsonTestContext.initialize();
    }

    /**
     * 验证普通对象能够完成 JSON 往返转换及空输入处理。
     */
    @Test
    @DisplayName("对象可以完成 JSON 序列化和反序列化")
    void shouldSerializeAndDeserializeObject() {
        TestUser user = new TestUser(1L, "admin");

        String json = JsonUtils.toJsonString(user);
        TestUser result = JsonUtils.parseObject(json, TestUser.class);

        assertEquals(user, result);
        assertNull(JsonUtils.toJsonString(null));
        assertNull(JsonUtils.parseObject("", TestUser.class));
    }

    /**
     * 验证对象 Map、Map 列表和指定类型列表的解析结果。
     */
    @Test
    @DisplayName("解析对象 Map 和对象列表")
    void shouldParseMapsAndArrays() {
        Map<String, Object> map = JsonUtils.parseMap("{\"name\":\"admin\",\"enabled\":true}");
        List<Map<String, Object>> maps = JsonUtils.parseArrayMap("[{\"id\":1},{\"id\":2}]");
        List<TestUser> users = JsonUtils.parseArray("[{\"id\":1,\"name\":\"a\"}]", TestUser.class);

        assertEquals("admin", map.get("name"));
        assertEquals(2, maps.size());
        assertEquals(new TestUser(1L, "a"), users.getFirst());
        assertTrue(JsonUtils.parseArray("", TestUser.class).isEmpty());
    }

    /**
     * 验证指定敏感字段会从嵌套对象和数组元素中递归移除。
     */
    @Test
    @DisplayName("递归移除对象和数组中的指定字段")
    void shouldRemoveFieldsRecursively() {
        Map<String, Object> value = Map.of(
            "password", "root-secret",
            "profile", Map.of("name", "admin", "password", "profile-secret"),
            "items", List.of(Map.of("password", "item-secret", "value", 1))
        );

        String json = JsonUtils.toJsonStringExcludeFields(value, "password");
        JsonNode node = JsonUtils.readTree(json);

        assertFalse(node.has("password"));
        assertFalse(node.get("profile").has("password"));
        assertFalse(node.get("items").get(0).has("password"));
        assertEquals("admin", node.get("profile").get("name").asString());
    }

    /**
     * 验证业务 JSON 仅接受对象和数组，不接受 JSON 标量。
     */
    @Test
    @DisplayName("仅将 JSON 对象或数组识别为业务 JSON")
    void shouldRecognizeOnlyObjectOrArrayJson() {
        assertTrue(JsonUtils.isJson("{\"id\":1}"));
        assertTrue(JsonUtils.isJson("[1,2]"));
        assertFalse(JsonUtils.isJson("1"));
        assertFalse(JsonUtils.isJson("\"text\""));
        assertFalse(JsonUtils.isJson("invalid"));
        assertFalse(JsonUtils.isJson(" "));
    }

    /**
     * 验证对象和数组类型判断不会相互混淆。
     */
    @Test
    @DisplayName("区分 JSON 对象和数组")
    void shouldDistinguishObjectAndArray() {
        assertTrue(JsonUtils.isJsonObject("{}"));
        assertFalse(JsonUtils.isJsonObject("[]"));
        assertTrue(JsonUtils.isJsonArray("[]"));
        assertFalse(JsonUtils.isJsonArray("{}"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "\t\r\n"})
    @DisplayName("空输入按返回类型处理，集合可修改且相互独立")
    void shouldHandleBlankInput(String text) {
        assertNull(JsonUtils.parseObject(text, TestUser.class));
        assertNull(JsonUtils.parseObject(text, new TypeReference<List<TestUser>>() {}));
        assertNull(JsonUtils.parseObject(text == null ? null : text.getBytes(StandardCharsets.UTF_8), TestUser.class));
        assertNull(JsonUtils.readTree(text));
        assertFalse(JsonUtils.isJson(text));
        assertFalse(JsonUtils.isJsonObject(text));
        assertFalse(JsonUtils.isJsonArray(text));

        JsonUtils.parseMap(text).put("id", 1);
        JsonUtils.parseArrayMap(text).add(Map.of("id", 1));
        JsonUtils.parseArray(text, String.class).add("id");
        assertTrue(JsonUtils.parseMap(text).isEmpty());
        assertTrue(JsonUtils.parseArrayMap(text).isEmpty());
        assertTrue(JsonUtils.parseArray(text, String.class).isEmpty());
    }

    @Test
    @DisplayName("区分 JSON null、标量和空集合")
    void shouldHandleJsonNullAndScalars() {
        assertTrue(JsonUtils.readTree("null").isNull());
        assertEquals(42, JsonUtils.readTree("42").asInt());
        assertEquals(" ", JsonUtils.readTree("\" \"").asString());
        assertTrue(JsonUtils.parseMap("null").isEmpty());
        assertTrue(JsonUtils.parseArrayMap("null").isEmpty());
        assertTrue(JsonUtils.parseArray("null", String.class).isEmpty());
        assertEquals(List.of("a"), JsonUtils.parseObject(" [\"a\"]", new TypeReference<List<String>>() {}));
        byte[] bytes = " \n{\"id\":1,\"name\":\"测试\"}".getBytes(StandardCharsets.UTF_8);
        assertEquals(new TestUser(1L, "测试"), JsonUtils.parseObject(bytes, TestUser.class));
    }

    @Test
    @DisplayName("对象转换保留嵌套泛型，字符串值不按 JSON 文本解析")
    void shouldConvertValues() {
        var user = new TestUser(1L, "admin");
        var data = Map.of("id", 1, "name", "admin");
        var type = new TypeReference<Map<String, List<TestUser>>>() {};
        assertEquals(user, JsonUtils.convertValue(data, TestUser.class));
        assertEquals(Map.of("users", List.of(user)), JsonUtils.convertValue(Map.of("users", List.of(data)), type));
        assertEquals("{}", JsonUtils.convertValue("{}", String.class));
        assertNull(JsonUtils.convertValue(null, TestUser.class));
        assertNull(JsonUtils.convertValue(null, type));
        assertThrows(JacksonException.class, () -> JsonUtils.convertValue("invalid", Integer.class));
    }

    @Test
    @DisplayName("解析错误向调用方抛出，类型判断返回 false")
    void shouldKeepParsingErrorsVisible() {
        assertThrows(JacksonException.class, () -> JsonUtils.readTree("{"));
        assertThrows(JacksonException.class, () -> JsonUtils.parseObject("{", TestUser.class));
        assertThrows(JacksonException.class, () -> JsonUtils.parseMap("[]"));
        assertThrows(JacksonException.class, () -> JsonUtils.parseArrayMap("{}"));
        assertThrows(JacksonException.class, () -> JsonUtils.parseArray("[", String.class));
        assertFalse(JsonUtils.isJson("{"));
        assertFalse(JsonUtils.isJsonArray("["));
        assertFalse(JsonUtils.isJsonObject("{"));
    }

    private record TestUser(Long id, String name) {
    }

}
