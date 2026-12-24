package com.zhishuan.model.repo;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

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

    public List<String> listRoleCodes(long userId) {
        return userJdbcTemplate.query(
                "SELECT r.role_code FROM zs_user_role ur "
                        + "INNER JOIN zs_role r ON r.id = ur.role_id "
                        + "WHERE ur.user_id = ? ORDER BY r.id",
                (rs, rowNum) -> rs.getString("role_code"),
                userId
        );
    }

    public List<String> listPermCodes(long userId) {
        return userJdbcTemplate.query(
                "SELECT DISTINCT p.perm_code FROM zs_user_role ur "
                        + "INNER JOIN zs_role_permission rp ON rp.role_id = ur.role_id "
                        + "INNER JOIN zs_permission p ON p.id = rp.perm_id "
                        + "WHERE ur.user_id = ? ORDER BY p.perm_code",
                (rs, rowNum) -> rs.getString("perm_code"),
                userId
        );
    }
}
