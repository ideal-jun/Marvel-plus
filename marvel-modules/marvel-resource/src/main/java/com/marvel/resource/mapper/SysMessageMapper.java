package com.marvel.resource.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.marvel.common.mybatis.core.mapper.BaseMapperPlus;
import com.marvel.resource.domain.SysMessage;
import com.marvel.resource.domain.vo.SysMessageCountVo;
import com.marvel.resource.domain.vo.SysMessageVo;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 消息记录Mapper接口
 *
 * @author Lion Li
 */
public interface SysMessageMapper extends BaseMapperPlus<SysMessage, SysMessageVo> {

    record UnreadCount(String category, long amount) {}

    @Select("""
        select category, count(*) as amount from sys_message
        ${ew.customSqlSegment} group by category
        """)
    List<UnreadCount> countUnreadByCategory(@Param(Constants.WRAPPER) Wrapper<SysMessage> query);

    @Select("""
        select category, count(*) as total, count(*) - count(ms.message_id) as unread,
               max(sys_message.message_id) as last_id
        from sys_message
        left join sys_message_state ms on ms.message_id=sys_message.message_id and ms.user_id=#{userId}
        ${ew.customSqlSegment} group by category
        """)
    List<SysMessageCountVo> summary(@Param("userId") Long userId, @Param(Constants.WRAPPER) Wrapper<SysMessage> query);

    @Insert("""
        insert into sys_message_state(user_id,message_id,hidden)
        values(#{userId},#{messageId},#{hidden})
        """)
    void mark(Long userId, Long messageId, int hidden);

    @Update("""
        update sys_message_state set hidden=1 where user_id=#{userId} and message_id=#{messageId}
        """)
    int hide(Long userId, Long messageId);

    @Select("""
        <script>
        select message_id from sys_message_state where user_id=#{userId} and message_id in
        <foreach collection="ids" item="id" open="(" close=")" separator=",">#{id}</foreach>
        </script>
        """)
    Set<Long> readIds(Long userId, List<Long> ids);
}
