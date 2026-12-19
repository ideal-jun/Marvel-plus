package com.marvel.architecture;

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
    private static final Pattern MENU = Pattern.compile("(?i)^\\s*insert\\s+(?:into\\s+)?sys_menu\\s+values\\s*\\(");
    private static final Pattern COLUMN = Pattern.compile("\\G\\s*(?:N?'((?:''|[^'])*)'|([^,]+))\\s*,");

    @ParameterizedTest
    @ValueSource(strings = {"mysql", "oracle", "postgres", "sqlserver"})
    void permissionsMatchBootstrapMenus(String dialect) throws IOException {
        Set<String> declared = new TreeSet<>();
        ControllerConventionTest.endpoints().map(ControllerConventionTest::permission)
            .filter(Objects::nonNull).forEach(check -> declared.addAll(Arrays.asList(check.value())));
        assertFalse(declared.isEmpty());
        Path root = Path.of("..", "script", "sql");
        if (!Files.isDirectory(root)) {
            root = Path.of("script", "sql");
        }
        boolean mysql = dialect.equals("mysql");
        Set<String> menus = new TreeSet<>();
        for (String file : new String[]{"marvel_plus.sql", "marvel_workflow.sql"}) {
            Path path = mysql ? root.resolve(file) : root.resolve(dialect).resolve(dialect + "_" + file);
            for (String line : Files.readAllLines(path)) {
                var insert = MENU.matcher(line);
                if (!insert.find()) {
                    continue;
                }
                var column = COLUMN.matcher(line.substring(insert.end()));
                for (int i = 0; i < 13; i++) {
                    assertTrue(column.find(), () -> "无法解析菜单 " + line);
                }
                String value = column.group(1);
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
