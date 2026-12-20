package com.marvel.architecture;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class PermissionContractTest {
    // 四种初始化脚本都在 sys_menu 第 13 列保存 perms，SQL Server 允许省略 INTO。
    private static final Pattern MENU = Pattern.compile("(?i)^\\s*insert\\s+(?:into\\s+)?sys_menu\\b");
    private static final Pattern COLUMN = Pattern.compile("\\G\\s*(?:N?'((?:''|[^'])*)'|([^,]+))\\s*,");

    private static Set<String> permissions() {
        Set<String> declared = new TreeSet<>();
        ControllerConventionTest.endpoints().map(ControllerConventionTest::permission)
            .filter(Objects::nonNull).forEach(check -> declared.addAll(Arrays.asList(check.value())));
        assertFalse(declared.isEmpty());
        return declared;
    }

    @Test
    void exportPermissionsForDatabaseVerification() throws IOException {
        Path out = Path.of("target", "controller-permissions.txt");
        Files.createDirectories(out.getParent());
        Files.write(out, permissions());
    }

    // 每条 INSERT 占一行，perms 是第 13 个值。遇到显式列名等新格式时必须更新校验。
    private static String permission(String line) {
        var insert = MENU.matcher(line);
        if (!insert.find()) {
            return null;
        }
        String rest = line.substring(insert.end()).stripLeading();
        assertTrue(rest.matches("(?i)values\\s*\\(.*"), () -> "不支持的菜单 INSERT 格式 " + line);
        String values = rest.substring(rest.indexOf('(') + 1);
        assertTrue(values.matches("(?s).*\\)\\s*;?\\s*$") && !values.matches(".*\\)\\s*,\\s*\\(.*"),
            () -> "不支持的菜单 INSERT 格式 " + line);
        var column = COLUMN.matcher(values);
        for (int i = 0; i < 13; i++) {
            assertTrue(column.find(), () -> "无法解析菜单 " + line);
        }
        String value = column.group(1);
        assertTrue(value != null || "null".equalsIgnoreCase(column.group(2).trim()), line);
        return value;
    }

    @Test
    void acceptsEscapesAndRejectsUnrecognizedMenuInserts() {
        assertEquals("system:role:list", permission(
            "INSERT sys_menu VALUES (1,N'role, it''s',3,4,5,6,7,8,9,10,11,12,N'system:role:list',14);"));
        assertThrows(AssertionError.class, () -> permission("insert into sys_menu (id, perms) values (1, 'x')"));
        assertThrows(AssertionError.class, () -> permission("insert into sys_menu values ("));
        assertNull(permission("insert into sys_user values (1)"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"mysql", "oracle", "postgres", "sqlserver"})
    void permissionsMatchBootstrapMenus(String dialect) throws IOException {
        Set<String> declared = permissions();
        Path root = Path.of("..", "script", "sql");
        if (!Files.isDirectory(root)) {
            root = Path.of("script", "sql");
        }
        boolean mysql = dialect.equals("mysql");
        Set<String> menus = new TreeSet<>();
        for (String file : new String[]{"marvel_plus.sql", "marvel_workflow.sql"}) {
            Path path = mysql ? root.resolve(file) : root.resolve(dialect).resolve(dialect + "_" + file);
            for (String line : Files.readAllLines(path)) {
                String value = permission(line);
                if (value != null && !value.isBlank()) {
                    menus.add(value);
                }
            }
        }
        Set<String> missing = new TreeSet<>(declared);
        missing.removeAll(menus);
        menus.removeAll(declared);
        assertTrue(missing.isEmpty() && menus.isEmpty(),
            () -> dialect + " 菜单缺少 " + missing + "，接口缺少 " + menus);
    }
}
