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

    /** 权限不存在则插入，返回 perm_id */
    public long ensurePermission(String permCode, String permName, String permType, String parentCode) {
        Long id = findPermIdByCode(permCode);
        if (id != null) {
            return id;
        }
        userJdbcTemplate.update(
                "INSERT INTO zs_permission (perm_code, perm_name, perm_type, parent_code) VALUES (?,?,?,?)",
                permCode, permName, permType, parentCode
        );
        id = findPermIdByCode(permCode);
        if (id == null) {
            throw new IllegalStateException("写入权限失败: " + permCode);
        }
        return id;
    }

    public Long findPermIdByCode(String permCode) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT id FROM zs_permission WHERE perm_code = ?",
                    Long.class,
                    permCode
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public void bindRolePerm(long roleId, long permId) {
        Integer exists = userJdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM zs_role_permission WHERE role_id = ? AND perm_id = ?",
                Integer.class,
                roleId,
                permId
        );
        if (exists != null && exists > 0) {
            return;
        }
        userJdbcTemplate.update(
                "INSERT INTO zs_role_permission (role_id, perm_id) VALUES (?, ?)",
                roleId,
                permId
        );
    }

    public List<String> listMenuPermCodes(long userId) {
        return userJdbcTemplate.query(
                "SELECT DISTINCT p.perm_code FROM zs_user_role ur "
                        + "INNER JOIN zs_role_permission rp ON rp.role_id = ur.role_id "
                        + "INNER JOIN zs_permission p ON p.id = rp.perm_id "
                        + "WHERE ur.user_id = ? AND p.perm_type = 'MENU' ORDER BY p.perm_code",
                (rs, rowNum) -> rs.getString("perm_code"),
                userId
        );
    }
}
