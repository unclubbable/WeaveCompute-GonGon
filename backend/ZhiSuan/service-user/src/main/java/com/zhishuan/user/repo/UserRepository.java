package com.zhishuan.user.repo;

import com.zhishuan.user.domain.UserRow;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

@Repository
public class UserRepository {

    private static final RowMapper<UserRow> MAPPER = (rs, rowNum) -> {
        UserRow row = new UserRow();
        row.setId(rs.getLong("id"));
        row.setPhone(rs.getString("phone"));
        row.setPasswordHash(rs.getString("password_hash"));
        row.setNickname(rs.getString("nickname"));
        row.setStatus(rs.getInt("status"));
        return row;
    };

    private final JdbcTemplate userJdbcTemplate;

    public UserRepository(JdbcTemplate userJdbcTemplate) {
        this.userJdbcTemplate = userJdbcTemplate;
    }

    public UserRow findByPhone(String phone) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT id, phone, password_hash, nickname, status FROM zs_user WHERE phone = ?",
                    MAPPER,
                    phone
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public UserRow findById(long userId) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT id, phone, password_hash, nickname, status FROM zs_user WHERE id = ?",
                    MAPPER,
                    userId
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public List<UserRow> listUsers(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return userJdbcTemplate.query(
                "SELECT id, phone, password_hash, nickname, status FROM zs_user ORDER BY id DESC LIMIT ?",
                MAPPER,
                safeLimit
        );
    }

    public long insert(String phone, String passwordHash, String nickname) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        userJdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO zs_user (phone, password_hash, nickname, status) VALUES (?, ?, ?, 1)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, phone);
            ps.setString(2, passwordHash);
            ps.setString(3, nickname);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("insert zs_user 未返回主键");
        }
        return key.longValue();
    }

    public void deleteById(long userId) {
        userJdbcTemplate.update("DELETE FROM zs_user WHERE id = ?", userId);
    }
}
