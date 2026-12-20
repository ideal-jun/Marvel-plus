package com.marvel.resource.mapper;

import com.marvel.common.mybatis.core.mapper.BaseMapperPlus;
import com.marvel.resource.domain.SysMessage;
import com.marvel.resource.domain.vo.SysMessageVo;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 消息记录Mapper接口
 *
 * @author Lion Li
 */
public interface SysMessageMapper extends BaseMapperPlus<SysMessage, SysMessageVo> {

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
