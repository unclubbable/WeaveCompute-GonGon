package com.zhishuan.user.repo;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class RoleRepository {

    private final JdbcTemplate userJdbcTemplate;

    public RoleRepository(JdbcTemplate userJdbcTemplate) {
        this.userJdbcTemplate = userJdbcTemplate;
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

    public Long findRoleIdByCode(String roleCode) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT id FROM zs_role WHERE role_code = ?",
                    Long.class,
                    roleCode
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public void bindUserRole(long userId, long roleId) {
        Integer exists = userJdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM zs_user_role WHERE user_id = ? AND role_id = ?",
                Integer.class,
                userId,
                roleId
        );
        if (exists != null && exists > 0) {
            return;
        }
        userJdbcTemplate.update(
                "INSERT INTO zs_user_role (user_id, role_id) VALUES (?, ?)",
                userId,
                roleId
        );
    }
}
