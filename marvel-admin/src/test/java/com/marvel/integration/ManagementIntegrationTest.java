package com.marvel.integration;

import com.marvel.common.core.constant.SystemConstants;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.system.domain.SysMenu;
import com.marvel.system.domain.bo.SysDeptBo;
import com.marvel.system.domain.bo.SysUserBo;
import com.marvel.system.domain.vo.SysUserImportVo;
import com.marvel.system.listener.SysUserImportListener;
import com.marvel.system.service.SysConfigService;
import com.marvel.system.service.SysDeptService;
import com.marvel.system.service.SysMenuService;
import com.marvel.system.service.SysUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mockStatic;

@SpringJUnitConfig(IsolatedDatabase.class)
@Sql("/management-fixture.sql")
class ManagementIntegrationTest {

    @Autowired SysUserService users;
    @Autowired SysConfigService configs;
    @Autowired SysMenuService menus;
    @Autowired SysDeptService departments;
    @Autowired JdbcTemplate jdbc;

    @Test
    void importAndAdminEditShareUniquenessAndPreservePassword() {
        try (var login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            SysUserImportVo row = row("alice", "Alice", 42L);
            importRow(row, false);
            Long id = jdbc.queryForObject("select user_id from sys_user", Long.class);
            String initial = password();
            assertTrue(BCrypt.checkpw("fixture-only", initial));
            jdbc.update("insert into sys_user_post values (?,9)", id);
            row.setNickName("Updated");
            importRow(row, true);
            assertEquals("Updated", jdbc.queryForObject("select nick_name from sys_user", String.class));
            assertEquals(initial, password());

            SysUserBo other = new SysUserBo();
            other.setUserName("bob");
            other.setNickName("Bob");
            other.setDeptId(42L);
            other.setEmail(row.getEmail());
            other.setPassword("test-only");
            ServiceException duplicate = assertThrows(ServiceException.class, () -> users.insertUser(other));
            assertTrue(duplicate.getMessage().contains("邮箱账号已存在"));
            ServiceException imported = assertThrows(ServiceException.class, () -> importRow(row("bob", "Bob", 42L), false));
            assertTrue(imported.getMessage().contains(duplicate.getMessage()));

            other.setUserId(id);
            other.setUserName("alice");
            users.updateUser(other);
            assertEquals(9L, jdbc.queryForObject("select post_id from sys_user_post", Long.class));
            other.setPostIds(new Long[0]);
            users.updateUser(other);
            assertEquals(0, jdbc.queryForObject("select count(*) from sys_user_post", Integer.class));
            other.setRoleIds(new Long[0]);
            assertThrows(ServiceException.class, () -> users.updateUser(other));
            assertEquals(initial, password());
            users.resetUserPwd(id, "changed-for-test");
            assertTrue(BCrypt.checkpw("changed-for-test", password()));
            assertEquals("alice", users.selectUserNameById(id));
            users.deleteUserById(id);
            assertNull(users.selectUserNameById(id));
            assertEquals("1", jdbc.queryForObject("select del_flag from sys_user", String.class));
        }
    }

    @Test
    void importCannotWriteOutsideDepartmentScope() {
        try (var login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(1L);
            var denied = assertThrows(ServiceException.class, () -> importRow(row("guest", "Guest", 999L), false));
            assertTrue(denied.getMessage().contains("没有权限访问部门数据"), denied::getMessage);
            assertEquals(0, jdbc.queryForObject("select count(*) from sys_user", Integer.class));
        }
    }

    @Test
    void departmentCannotMoveUnderItselfOrItsDescendant() {
        SysDeptBo dept = new SysDeptBo();
        dept.setDeptId(42L);
        dept.setDeptName("root");
        for (Long parent : List.of(42L, 43L)) {
            dept.setParentId(parent);
            var failure = assertThrows(ServiceException.class, () -> departments.updateDept(dept));
            assertTrue(failure.getMessage().contains("上级部门"));
        }
        assertEquals(0L, jdbc.queryForObject("select parent_id from sys_dept where dept_id=42", Long.class));
    }

    @Test
    void protectedConfigAbortsBatchWithoutInvalidatingCache() {
        configs.resetConfigCache();
        assertEquals("cached", configs.selectConfigByKey("sample"));
        jdbc.update("update sys_config set config_value='fresh' where config_id=2");
        assertThrows(ServiceException.class, () -> configs.deleteConfigByIds(List.of(2L, 1L)));
        assertEquals(2, jdbc.queryForObject("select count(*) from sys_config", Integer.class));
        assertEquals("cached", configs.selectConfigByKey("sample"));
        configs.resetConfigCache();
        assertEquals("fresh", configs.selectConfigByKey("sample"));
        configs.deleteConfigByIds(List.of(2L));
        assertEquals("", configs.selectConfigByKey("sample"));
    }

    private String password() {
        return jdbc.queryForObject("select password from sys_user", String.class);
    }

    private SysUserImportVo row(String name, String nickname, Long dept) {
        SysUserImportVo row = new SysUserImportVo();
        row.setUserName(name);
        row.setNickName(nickname);
        row.setEmail("same@example.invalid");
        row.setDeptId(dept);
        return row;
    }

    private void importRow(SysUserImportVo row, boolean overwrite) {
        SysUserImportListener listener = new SysUserImportListener(users, configs, overwrite);
        listener.invoke(row, null);
        listener.getExcelResult().getAnalysis();
    }

    @Test
    void routerTreeRetainsChildPathComponentAndVisibility() {
        SysMenu parent = new SysMenu();
        parent.setMenuId(1L);
        parent.setParentId(0L);
        parent.setMenuType(SystemConstants.TYPE_DIR);
        parent.setPath("system");
        parent.setIsFrame(SystemConstants.NO);
        SysMenu child = new SysMenu();
        child.setMenuId(2L);
        child.setParentId(1L);
        child.setMenuType(SystemConstants.TYPE_MENU);
        child.setPath("user");
        child.setComponent("system/user/index");
        child.setIsFrame(SystemConstants.NO);
        child.setVisible("1");
        parent.setChildren(List.of(child));

        var root = menus.buildMenus(List.of(parent)).getFirst();
        assertEquals("/system", root.getPath());
        assertEquals(1, root.getChildren().size());
        var route = root.getChildren().getFirst();
        assertEquals("user", route.getPath());
        assertEquals(child.getComponent(), route.getComponent());
        assertTrue(route.getHidden());
    }
}
