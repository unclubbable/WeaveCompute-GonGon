package com.zhishuan.user.repo;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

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

    public List<Map<String, Object>> listAllRoles() {
        return userJdbcTemplate.query(
                "SELECT id, role_code, role_name, created_at FROM zs_role ORDER BY id ASC",
                (rs, rowNum) -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("roleCode", rs.getString("role_code"));
                    m.put("roleName", rs.getString("role_name"));
                    java.sql.Timestamp created = rs.getTimestamp("created_at");
                    if (created != null) {
                        m.put("createdAt", created.toLocalDateTime()
                                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                    }
                    return m;
                }
        );
    }

    public Map<String, Object> findRoleById(long roleId) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT id, role_code, role_name FROM zs_role WHERE id = ?",
                    (rs, rowNum) -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("id", rs.getLong("id"));
                        m.put("roleCode", rs.getString("role_code"));
                        m.put("roleName", rs.getString("role_name"));
                        return m;
                    },
                    roleId
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public long insertRole(String roleCode, String roleName) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        userJdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO zs_role (role_code, role_name) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, roleCode);
            ps.setString(2, roleName);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("insert zs_role 未返回主键");
        }
        return key.longValue();
    }

    public int updateRoleName(long roleId, String roleName) {
        return userJdbcTemplate.update("UPDATE zs_role SET role_name=? WHERE id=?", roleName, roleId);
    }

    public List<String> listPermCodesByRoleId(long roleId) {
        return userJdbcTemplate.query(
                "SELECT p.perm_code FROM zs_role_permission rp "
                        + "INNER JOIN zs_permission p ON p.id = rp.perm_id "
                        + "WHERE rp.role_id = ? ORDER BY p.perm_code",
                (rs, rowNum) -> rs.getString("perm_code"),
                roleId
        );
    }

    public int countUsersByRoleId(long roleId) {
        Integer count = userJdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM zs_user_role WHERE role_id = ?",
                Integer.class,
                roleId
        );
        return count == null ? 0 : count;
    }

    public void clearRolePerms(long roleId) {
        userJdbcTemplate.update("DELETE FROM zs_role_permission WHERE role_id = ?", roleId);
    }

    public void deleteRole(long roleId) {
        userJdbcTemplate.update("DELETE FROM zs_role_permission WHERE role_id = ?", roleId);
        userJdbcTemplate.update("DELETE FROM zs_user_role WHERE role_id = ?", roleId);
        userJdbcTemplate.update("DELETE FROM zs_role WHERE id = ?", roleId);
    }

    public List<Map<String, Object>> listAllPermissions() {
        return userJdbcTemplate.query(
                "SELECT id, perm_code, perm_name, perm_type, parent_code FROM zs_permission ORDER BY "
                        + "CASE WHEN parent_code IS NULL THEN 0 ELSE 1 END, parent_code, perm_type DESC, id",
                (rs, rowNum) -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("permCode", rs.getString("perm_code"));
                    m.put("permName", rs.getString("perm_name"));
                    m.put("permType", rs.getString("perm_type"));
                    m.put("parentCode", rs.getString("parent_code"));
                    return m;
                }
        );
    }

    public String findParentCode(String permCode) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT parent_code FROM zs_permission WHERE perm_code = ?",
                    String.class,
                    permCode
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public void clearUserRoles(long userId) {
        userJdbcTemplate.update("DELETE FROM zs_user_role WHERE user_id = ?", userId);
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

    /** 权限不存在则插入；已存在则对齐显示名/类型/父码，返回 perm_id */
    public long ensurePermission(String permCode, String permName, String permType, String parentCode) {
        Long id = findPermIdByCode(permCode);
        if (id != null) {
            userJdbcTemplate.update(
                    "UPDATE zs_permission SET perm_name=?, perm_type=?, parent_code=? WHERE id=?",
                    permName, permType, parentCode, id
            );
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

    /** 绑定了某个权限码的全部角色（用于旧权限码 → 规范码的启动迁移）。 */
    public List<Long> listRoleIdsByPermCode(String permCode) {
        return userJdbcTemplate.query(
                "SELECT DISTINCT rp.role_id FROM zs_role_permission rp "
                        + "INNER JOIN zs_permission p ON p.id = rp.perm_id "
                        + "WHERE p.perm_code = ? ORDER BY rp.role_id",
                (rs, rowNum) -> rs.getLong("role_id"),
                permCode
        );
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
