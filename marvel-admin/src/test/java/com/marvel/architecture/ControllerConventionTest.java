package com.marvel.architecture;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ControllerConventionTest {

    static Stream<Method> endpoints() {
        return ProductionClasses.ALL.stream()
            .filter(type -> type.isAnnotatedWith(RestController.class))
            .map(JavaClass::reflect)
            .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
            .filter(method -> !method.isSynthetic() && AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class));
    }

    static SaCheckPermission permission(Method method) {
        SaCheckPermission check = method.getAnnotation(SaCheckPermission.class);
        return check != null ? check : method.getDeclaringClass().getAnnotation(SaCheckPermission.class);
    }

    @Test
    void endpointsWithoutMenuPermissionsMustBeExplicit() {
        // 登录、当前用户、通用选项、个人任务由各自的认证和数据范围规则控制。
        Set<String> expected = Set.of(
            "IndexController.index", "AuthController.login", "AuthController.logout", "CaptchaController.getCode",
            "OnlineUserController.getInfo", "OnlineUserController.remove", "SysMessageController.getBox",
            "SysMessageController.inbox", "SysMessageController.unread", "SysMessageController.unreadByCategory",
            "SysMessageController.mark", "SysMessageController.readAll", "SysMessageController.summary", "SysMessageController.clear",
            "SseController.connect", "SseController.close", "SysConfigController.getConfigKey",
            "SysDictDataController.dictType", "SysDictTypeController.optionselect", "SysMenuController.getRouters",
            "SysProfileController.profile", "SysProfileController.updateProfile", "SysProfileController.updatePwd",
            "SysProfileController.shortcuts", "SysProfileController.saveShortcuts", "SysProfileController.resetShortcuts",
            "SysUserController.importTemplate", "SysUserController.getInfo", "FlwCategoryController.categoryTree",
            "FlwTaskController.startWorkFlow", "FlwTaskController.completeTask", "FlwTaskController.pageByTaskWait",
            "FlwTaskController.pageByTaskFinish", "FlwTaskController.pageByTaskCopy", "FlwTaskController.getTask",
            "FlwTaskController.getNextNodeList", "FlwTaskController.terminationTask", "FlwTaskController.taskOperation",
            "FlwTaskController.backProcess", "FlwTaskController.getBackTaskNode", "FlwTaskController.currentTaskAllUser"
        );
        Set<String> actual = new TreeSet<>();
        endpoints().filter(method -> permission(method) == null).forEach(method -> {
            String key = method.getDeclaringClass().getSimpleName() + "." + method.getName();
            assertTrue(actual.add(key), method.toString());
            if (key.equals("SysUserController.getInfo")) {
                assertEquals(0, method.getParameterCount(), "仅当前用户信息免菜单授权");
            }
        });
        assertEquals(new TreeSet<>(expected), actual);
    }
}
