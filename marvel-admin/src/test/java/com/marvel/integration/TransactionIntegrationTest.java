package com.marvel.integration;

import com.marvel.common.core.constant.HttpStatus;
import com.marvel.common.core.exception.ServiceException;
import com.marvel.common.security.utils.LoginHelper;
import com.marvel.resource.domain.bo.SysOssConfigBo;
import com.marvel.resource.event.OssConfigChangeEvent;
import com.marvel.resource.mapper.AsyncTaskMapper;
import com.marvel.resource.service.AsyncTaskService;
import com.marvel.resource.service.SysOssConfigService;
import com.marvel.resource.service.impl.AsyncTaskServiceImpl;
import com.marvel.system.api.event.OnlineUserCleanEvent;
import com.marvel.system.domain.NoticeScope;
import com.marvel.system.domain.bo.SysNoticeBo;
import com.marvel.system.domain.bo.SysRoleBo;
import com.marvel.system.service.*;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mockStatic;

@SpringJUnitConfig(IsolatedDatabase.class)
@RecordApplicationEvents
@Sql("/management-fixture.sql")
class TransactionIntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired SysOssConfigService storage;
    @Autowired SysNoticeService notices;
    @Autowired SysRoleService roles;
    @Autowired SysMenuService menus;
    @Autowired ApplicationEvents events;

    @Test
    void storageSwitchUsesPersistedKeyAndUpdatesOnlyStatus() {
        SysOssConfigBo request = target(2);
        request.setConfigKey("untrusted");
        storage.updateOssConfigStatus(request);
        assertEquals("new", defaultKey());
        var defaults = events.stream(OssConfigChangeEvent.class).filter(OssConfigChangeEvent::defaultConfig).toList();
        assertEquals(List.of("new"), defaults.stream().map(OssConfigChangeEvent::configKey).toList());
        assertThrows(ServiceException.class, () -> storage.deleteWithValidByIds(List.of(2L), true));
        assertEquals("new", defaultKey());
    }

    @Test
    void storageCannotLoseItsFilesOrPendingDeletions(@Autowired org.mybatis.spring.SqlSessionTemplate sql) {
        jdbc.update("insert into sys_oss values (10, 'new')");
        assertThrows(ServiceException.class, () -> storage.deleteWithValidByIds(List.of(2L), false));
        var update = target(2);
        update.setConfigKey("new");
        update.setBucketName("another");
        assertThrows(ServiceException.class, () -> storage.updateByBo(update));
        assertNull(jdbc.queryForObject("select bucket_name from sys_oss_config where oss_config_id=2", String.class));
        jdbc.update("delete from sys_oss");
        var tasks = new AsyncTaskServiceImpl(sql.getMapper(AsyncTaskMapper.class));
        tasks.enqueue("10", new AsyncTaskService.OssDelete("new", "file", null));
        assertThrows(ServiceException.class, () -> storage.deleteWithValidByIds(List.of(2L), false));
        var task = tasks.candidates().getFirst();
        assertTrue(tasks.claim(task));
        tasks.finish(task, null);
        assertTrue(storage.deleteWithValidByIds(List.of(2L), false));
    }

    @Test
    void missingOrRejectedTargetKeepsPreviousDefault() {
        assertThrows(ServiceException.class, () -> storage.updateOssConfigStatus(target(99)));
        assertEquals("old", defaultKey());
        // 目标行的 CHECK 约束在旧默认项取消后触发。
        assertThrows(DataIntegrityViolationException.class, () -> storage.updateOssConfigStatus(target(3)));
        assertEquals("old", defaultKey());
        assertTrue(events.stream(OssConfigChangeEvent.class).noneMatch(OssConfigChangeEvent::defaultConfig));
    }

    private SysOssConfigBo target(long id) {
        SysOssConfigBo request = new SysOssConfigBo();
        request.setOssConfigId(id);
        request.setStatus("Y");
        return request;
    }

    private String defaultKey() {
        return jdbc.queryForObject("select config_key from sys_oss_config where status = 'Y'", String.class);
    }

    @Test
    void scopedNoticeTargetsActiveMembersOnly() {
        jdbc.update("update sys_dept set status='0'");
        jdbc.update("update sys_role set status='0'");
        jdbc.update("insert into sys_user(user_id,dept_id,status) values (11,42,'0'),(12,43,'0'),(13,42,'1')");
        jdbc.update("insert into sys_user_role values (12,7),(13,7)");
        SysNoticeBo draft = new SysNoticeBo();
        draft.setNoticeTitle("targeted");
        draft.setNoticeType("1");
        draft.setNoticeContent("正文");
        draft.setNoticeScope(NoticeScope.DEPT);
        assertThrows(ServiceException.class, () -> notices.insertNotice(draft));
        draft.setTargetIds("13");
        assertThrows(ServiceException.class, () -> notices.insertNotice(draft));
        draft.setTargetIds("42");
        notices.insertNotice(draft);
        Long id = draft.getNoticeId();
        String active = "select send_user_ids from sys_message where send_user_ids <> '-1'";
        assertEquals("42", notices.selectNoticeById(id).getTargetIds());
        notices.publish(id);
        assertEquals(List.of("11", "12"), Arrays.stream(jdbc.queryForObject(active, String.class).split(",")).sorted().toList());
        notices.unpublish(id);
        draft.setTargetIds("42,43");
        notices.updateNotice(draft);
        jdbc.update("insert into sys_dept(dept_id,parent_id,ancestors,status) values (44,43,'0,42,43','0'),(45,0,'0','0')");
        jdbc.update("insert into sys_user(user_id,dept_id,status) values (14,44,'0'),(15,45,'0')");
        notices.publish(id);
        assertEquals(List.of("11", "12", "14"), Arrays.stream(jdbc.queryForObject(active, String.class).split(",")).sorted().toList());
        notices.unpublish(id);
        draft.setTargetIds("43,45");
        notices.updateNotice(draft);
        notices.publish(id);
        assertEquals(List.of("12", "14", "15"), Arrays.stream(jdbc.queryForObject(active, String.class).split(",")).sorted().toList());
        notices.unpublish(id);
        draft.setNoticeScope(NoticeScope.ROLE);
        draft.setTargetIds("7");
        notices.updateNotice(draft);
        assertEquals(NoticeScope.ROLE, notices.selectNoticeById(id).getNoticeScope());
        notices.publish(id);
        assertEquals("12", jdbc.queryForObject(active, String.class));
        notices.unpublish(id);
        assertTrue(jdbc.queryForList(active).isEmpty());
        draft.setNoticeScope(NoticeScope.ALL);
        draft.setTargetIds("");
        notices.updateNotice(draft);
        assertEquals("", notices.selectNoticeById(id).getTargetIds());
    }

    @Test
    void noticeAndInboxCommitOrRollBackTogether() {
        SysNoticeBo notice = new SysNoticeBo();
        notice.setNoticeType("1");
        notice.setNoticeScope(NoticeScope.ALL);
        notice.setNoticeTitle("rollback");
        notice.setStatus("0");
        notice.setNoticeContent("正文");
        notices.insertNotice(notice);
        Long id = notice.getNoticeId();
        assertThrows(DataIntegrityViolationException.class, () -> notices.publish(id));
        assertEquals("1", jdbc.queryForObject("select status from sys_notice", String.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from sys_message", Integer.class));
        notice.setNoticeTitle("success");
        notice.setStatus("0");
        notices.updateNotice(notice);
        assertEquals(0, jdbc.queryForObject("select count(*) from sys_message", Integer.class));
        notices.publish(id);
        assertThrows(ServiceException.class, () -> notices.publish(id));
        assertThrows(ServiceException.class, () -> notices.updateNotice(notice));
        assertThrows(ServiceException.class, () -> notices.deleteNoticeById(id));
        assertEquals("success", jdbc.queryForObject("select notice_title from sys_notice", String.class));
        assertEquals("/system/notice?noticeId=" + notice.getNoticeId(),
            jdbc.queryForObject("select path from sys_message", String.class));
        notices.unpublish(id);
        assertThrows(ServiceException.class, () -> notices.unpublish(id));
        String broadcasts = "select count(*) from sys_message where send_user_ids='0'";
        assertEquals(0, jdbc.queryForObject(broadcasts, Integer.class));
        notices.publish(id);
        assertEquals(1, jdbc.queryForObject(broadcasts, Integer.class));
    }

    @Test
    void invalidDepartmentGrantRestoresRoleAndBothRelationTables() {
        SysRoleBo edit = new SysRoleBo();
        edit.setRoleId(7L);
        edit.setRoleKey("reader");
        edit.setDataScope("2");
        edit.setMenuIds(new Long[0]);
        try (var login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            edit.setRoleName("Reader");
            edit.setRoleSort(5);
            edit.setRemark("sort only");
            roles.updateRoleBaseInfo(edit);
            assertEquals("1", jdbc.queryForObject("select data_scope from sys_role", String.class));
            assertEquals(0, events.stream(OnlineUserCleanEvent.class).count());
            edit.setRoleName("Unrelated");
            var error = assertThrows(ServiceException.class, () -> roles.updateRolePermission(edit));
            assertEquals("部门授权列表不能为空", error.getMessage());
            assertEquals("1", jdbc.queryForObject("select data_scope from sys_role", String.class));
            assertEquals(11L, jdbc.queryForObject("select menu_id from sys_role_menu", Long.class));
            assertEquals(42L, jdbc.queryForObject("select dept_id from sys_role_dept", Long.class));
            assertEquals(0, events.stream(OnlineUserCleanEvent.class).count());
            edit.setDeptIds(new Long[0]);
            roles.updateRolePermission(edit);
            assertEquals("Reader", jdbc.queryForObject("select role_name from sys_role", String.class));
            assertEquals("2", jdbc.queryForObject("select data_scope from sys_role", String.class));
            assertEquals(1, events.stream(OnlineUserCleanEvent.class).count());
        }
    }

    @Test
    void singleAndCascadeDeletionKeepAssignedAndIncompleteTrees() {
        for (long id : List.of(10L, 11L)) {
            assertEquals(HttpStatus.WARN, assertThrows(ServiceException.class, () -> menus.deleteMenuById(id)).getCode());
            assertEquals(HttpStatus.WARN, assertThrows(ServiceException.class, () -> menus.deleteMenuById(List.of(id))).getCode());
        }
        assertThrows(ServiceException.class, () -> menus.deleteMenuById(List.of(10L, 11L)));
        assertThrows(ServiceException.class, () -> menus.deleteMenuById(List.of(12L, 13L, 404L)));
        assertEquals(4, jdbc.queryForObject("select count(*) from sys_menu", Integer.class));
        menus.deleteMenuById(List.of(12L, 13L));
        assertEquals(2, jdbc.queryForObject("select count(*) from sys_menu", Integer.class));
    }

    @Test
    void queueSharesRollbackAndClaimsEachAttemptOnce(@Autowired org.mybatis.spring.SqlSessionTemplate sql,
            @Autowired PlatformTransactionManager manager) {
        var tasks = new AsyncTaskServiceImpl(
            sql.getMapper(AsyncTaskMapper.class));
        var payload = new AsyncTaskService.OssDelete("store", "object", new AsyncTaskService.Target("host", "bucket", "", "N"));
        new TransactionTemplate(manager).executeWithoutResult(status -> {
            tasks.enqueue("1", payload);
            status.setRollbackOnly();
        });
        assertTrue(tasks.candidates().isEmpty());
        tasks.enqueue("1", payload);
        var first = tasks.candidates().getFirst();
        var duplicate = tasks.candidates().getFirst();
        assertTrue(tasks.claim(first));
        assertFalse(tasks.claim(duplicate));
        tasks.finish(first, "Timeout");
        assertThrows(ServiceException.class, () -> tasks.finish(first, null));
        assertFalse(tasks.claim(first));
        assertTrue(tasks.candidates().isEmpty());
        jdbc.update("update sys_async_task set next_retry_time=0,retry_count=4");
        var last = tasks.candidates().getFirst();
        assertTrue(tasks.claim(last));
        tasks.finish(last, "Timeout");
        tasks.retry(last.getTaskId());
        var manual = tasks.candidates().getFirst();
        assertTrue(tasks.claim(manual));
        tasks.finish(manual, null);
        assertNull(jdbc.queryForObject("select payload from sys_async_task", String.class));
        assertEquals(1, tasks.clean(Long.MAX_VALUE));
        tasks.enqueue("event", new AsyncTaskService.Mail("address", "title", "text"));
        var mail = tasks.candidates().getFirst();
        assertTrue(tasks.claim(mail));
        jdbc.update("update sys_async_task set locked_until=0");
        var expired = tasks.candidates().getFirst();
        assertTrue(tasks.claim(expired));
        tasks.finish(expired, "unknown");
        assertEquals(1, tasks.count("FAILED"));
        assertTrue(tasks.candidates().isEmpty());
    }
}
