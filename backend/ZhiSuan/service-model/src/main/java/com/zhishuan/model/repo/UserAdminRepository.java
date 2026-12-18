package com.zhishuan.model.repo;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class UserAdminRepository {

    private final JdbcTemplate userJdbcTemplate;

    public UserAdminRepository(@Qualifier("userJdbcTemplate") JdbcTemplate userJdbcTemplate) {
        this.userJdbcTemplate = userJdbcTemplate;
    }

    public Integer findUserStatus(long userId) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT status FROM zs_user WHERE id = ?",
                    Integer.class,
                    userId
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public String findPhone(long userId) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT phone FROM zs_user WHERE id = ?",
                    String.class,
                    userId
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public boolean hasAdminRole(long userId) {
        Integer count = userJdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM zs_user_role WHERE user_id = ?",
                Integer.class,
                userId
        );
        return count != null && count > 0;
    }
}
