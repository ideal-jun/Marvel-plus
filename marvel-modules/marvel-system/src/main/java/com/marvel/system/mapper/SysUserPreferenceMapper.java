package com.marvel.system.mapper;

import com.marvel.system.domain.SysUserPreference;
import org.apache.ibatis.annotations.*;

public interface SysUserPreferenceMapper {

    @Select("""
        select preference_value from sys_user_preference
        where user_id = #{userId} and preference_key = #{key}
        """)
    String findValue(@Param("userId") Long userId, @Param("key") String key);

    @Insert("""
        insert into sys_user_preference(user_id, preference_key, preference_value, create_time, update_time)
        values (#{userId}, #{preferenceKey}, #{preferenceValue}, current_timestamp, current_timestamp)
        """)
    void insert(SysUserPreference preference);

    @Update("""
        update sys_user_preference set preference_value = #{preferenceValue}, update_time = current_timestamp
        where user_id = #{userId} and preference_key = #{preferenceKey}
        """)
    int update(SysUserPreference preference);

    @Delete("delete from sys_user_preference where user_id = #{userId} and preference_key = #{key}")
    void remove(@Param("userId") Long userId, @Param("key") String key);
}
