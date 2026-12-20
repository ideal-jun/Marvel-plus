package com.marvel.auth.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class SessionRevocationMapper {
    private final JdbcTemplate jdbc;

    public record Pending(String id, Long userId, long cutoff) {}

    public void save(Collection<Long> users, long cutoff) {
        jdbc.batchUpdate("insert into sys_session_revocation(event_id,user_id,cutoff_ms) values (?,?,?)",
            users, 200, (stmt, user) -> {
                stmt.setString(1, UUID.randomUUID().toString());
                stmt.setLong(2, user);
                stmt.setLong(3, cutoff);
            });
    }

    public List<Pending> pending(long before) {
        return jdbc.query(connection -> {
            var stmt = connection.prepareStatement(
                "select event_id,user_id,cutoff_ms from sys_session_revocation where cutoff_ms < ? order by cutoff_ms,event_id");
            stmt.setLong(1, before);
            stmt.setMaxRows(200);
            return stmt;
        }, (rs, n) -> new Pending(rs.getString(1), rs.getLong(2), rs.getLong(3)));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(Collection<Long> users, long cutoff) {
        jdbc.batchUpdate("delete from sys_session_revocation where user_id=? and cutoff_ms<=?",
            users, 200, (stmt, user) -> {
                stmt.setLong(1, user);
                stmt.setLong(2, cutoff);
            });
    }
}
