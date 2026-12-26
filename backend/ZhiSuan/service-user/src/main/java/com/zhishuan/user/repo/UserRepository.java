package com.zhishuan.user.repo;

import com.zhishuan.user.domain.UserRow;
import com.zhishuan.user.web.dto.UserOptionItem;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class UserRepository {

    private static final RowMapper<UserRow> MAPPER = (rs, rowNum) -> {
        UserRow row = new UserRow();
        row.setId(rs.getLong("id"));
        row.setPhone(rs.getString("phone"));
        row.setPasswordHash(rs.getString("password_hash"));
        row.setNickname(rs.getString("nickname"));
        row.setStatus(rs.getInt("status"));
        java.sql.Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            row.setCreatedAt(created.toLocalDateTime());
        }
        return row;
    };

    /** 新版查询不取 password_hash，避免敏感字段进入响应对象。 */
    private static final RowMapper<UserRow> BASIC_MAPPER = (rs, rowNum) -> {
        UserRow row = new UserRow();
        row.setId(rs.getLong("id"));
        row.setPhone(rs.getString("phone"));
        row.setNickname(rs.getString("nickname"));
        row.setStatus(rs.getInt("status"));
        java.sql.Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            row.setCreatedAt(created.toLocalDateTime());
        }
        return row;
    };

    private static final class FilterSql {
        private final StringBuilder where = new StringBuilder();
        private final List<Object> args = new ArrayList<>();

        void and(String condition, Object... values) {
            where.append(where.length() == 0 ? " WHERE " : " AND ").append(condition);
            for (Object value : values) {
                args.add(value);
            }
        }

        String whereClause() {
            return where.toString();
        }
    }

    private final JdbcTemplate userJdbcTemplate;

    public UserRepository(JdbcTemplate userJdbcTemplate) {
        this.userJdbcTemplate = userJdbcTemplate;
    }

    public UserRow findByPhone(String phone) {
        try {
            return userJdbcTemplate.queryForObject(
                    "SELECT id, phone, password_hash, nickname, status, created_at FROM zs_user WHERE phone = ?",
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
                    "SELECT id, phone, password_hash, nickname, status, created_at FROM zs_user WHERE id = ?",
                    MAPPER,
                    userId
            );
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public List<UserRow> listUsers(int limit) {
        return listUsersByKind(limit, "all");
    }

    /**
     * @param kind all | admin（至少绑一个管理角色）| client（无管理角色，纯用户端）
     */
    public List<UserRow> listUsersByKind(int limit, String kind) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        String k = kind == null ? "all" : kind.trim().toLowerCase();
        if ("admin".equals(k)) {
            return userJdbcTemplate.query(
                    "SELECT u.id, u.phone, u.password_hash, u.nickname, u.status, u.created_at "
                            + "FROM zs_user u WHERE EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id) "
                            + "ORDER BY u.id DESC LIMIT ?",
                    MAPPER,
                    safeLimit
            );
        }
        if ("client".equals(k)) {
            return userJdbcTemplate.query(
                    "SELECT u.id, u.phone, u.password_hash, u.nickname, u.status, u.created_at "
                            + "FROM zs_user u WHERE NOT EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id) "
                            + "ORDER BY u.id DESC LIMIT ?",
                    MAPPER,
                    safeLimit
            );
        }
        return userJdbcTemplate.query(
                "SELECT id, phone, password_hash, nickname, status, created_at FROM zs_user ORDER BY id DESC LIMIT ?",
                MAPPER,
                safeLimit
        );
    }

    public int updateStatus(long userId, int status) {
        return userJdbcTemplate.update("UPDATE zs_user SET status=? WHERE id=?", status, userId);
    }

    /**
     * 管理端用户选择器：只取 ID/昵称/手机号后四位/状态。
     * q 为空返回最近创建的用户；数字 q 精确命中 ID 的排在前面，其余按昵称/手机号模糊匹配。
     */
    public List<UserOptionItem> listUserOptions(String q, String kind, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        String keyword = q == null ? "" : q.trim();
        String normalizedKind = kind == null ? "all" : kind.trim().toLowerCase();
        Long idMatch = keyword.isEmpty() ? null : parseUserIdKeyword(keyword);
        StringBuilder sql = new StringBuilder("SELECT u.id, u.nickname, u.phone, u.status FROM zs_user u WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if ("admin".equals(normalizedKind)) {
            sql.append(" AND EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id)");
        } else if ("client".equals(normalizedKind)) {
            sql.append(" AND NOT EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id)");
        }
        if (!keyword.isEmpty()) {
            String like = likePattern(keyword);
            if (idMatch != null) {
                sql.append(" AND (u.id = ? OR u.nickname LIKE ? ESCAPE '!' OR u.phone LIKE ? ESCAPE '!')");
                args.add(idMatch);
            } else {
                sql.append(" AND (u.nickname LIKE ? ESCAPE '!' OR u.phone LIKE ? ESCAPE '!')");
            }
            args.add(like);
            args.add(like);
        }
        if (idMatch != null) {
            sql.append(" ORDER BY CASE WHEN u.id = ? THEN 0 ELSE 1 END, u.id DESC");
            args.add(idMatch);
        } else {
            sql.append(" ORDER BY u.id DESC");
        }
        sql.append(" LIMIT ?");
        args.add(safeLimit);
        return userJdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            UserOptionItem item = new UserOptionItem();
            item.setUserId(rs.getLong("id"));
            item.setNickname(rs.getString("nickname"));
            String phone = rs.getString("phone");
            if (phone != null && phone.length() >= 4) {
                item.setPhoneLast4(phone.substring(phone.length() - 4));
            }
            item.setStatus(rs.getInt("status"));
            return item;
        }, args.toArray());
    }

    /** 新版用户列表查询：服务端筛选 + 排序（id DESC）+ 分页。 */
    public List<UserRow> searchUsers(String kind, Integer status, String roleCode, String q, Long userId,
                                     int page, int pageSize) {
        FilterSql f = buildUserFilter(kind, status, roleCode, q, userId);
        StringBuilder sql = new StringBuilder("SELECT u.id, u.phone, u.nickname, u.status, u.created_at FROM zs_user u");
        sql.append(f.whereClause()).append(" ORDER BY u.id DESC LIMIT ? OFFSET ?");
        List<Object> args = new ArrayList<>(f.args);
        args.add(pageSize);
        args.add((long) (page - 1) * pageSize);
        return userJdbcTemplate.query(sql.toString(), BASIC_MAPPER, args.toArray());
    }

    public long countUsers(String kind, Integer status, String roleCode, String q, Long userId) {
        FilterSql f = buildUserFilter(kind, status, roleCode, q, userId);
        Long count = userJdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM zs_user u" + f.whereClause(), Long.class, f.args.toArray());
        return count == null ? 0L : count;
    }

    /** stats：只按 kind 范围统计（忽略其余筛选）。 */
    public Map<String, Long> userStats(String kind) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) AS total, ")
                .append("COALESCE(SUM(CASE WHEN u.status = 1 THEN 1 ELSE 0 END), 0) AS enabled, ")
                .append("COALESCE(SUM(CASE WHEN u.status = 0 THEN 1 ELSE 0 END), 0) AS disabled, ")
                .append("COALESCE(SUM(CASE WHEN EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id) ")
                .append("THEN 1 ELSE 0 END), 0) AS with_admin_role FROM zs_user u");
        if ("admin".equals(kind)) {
            sql.append(" WHERE EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id)");
        } else if ("client".equals(kind)) {
            sql.append(" WHERE NOT EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id)");
        }
        return userJdbcTemplate.queryForObject(sql.toString(), (rs, rowNum) -> {
            Map<String, Long> stats = new LinkedHashMap<>();
            stats.put("total", rs.getLong("total"));
            stats.put("enabled", rs.getLong("enabled"));
            stats.put("disabled", rs.getLong("disabled"));
            stats.put("withAdminRole", rs.getLong("with_admin_role"));
            return stats;
        });
    }

    /** statusCounts：应用 kind + q + roleCode + userId、不含 status 的计数。 */
    public Map<String, Long> userStatusCounts(String kind, String roleCode, String q, Long userId) {
        FilterSql f = buildUserFilter(kind, null, roleCode, q, userId);
        String sql = "SELECT COUNT(*) AS all_count, "
                + "COALESCE(SUM(CASE WHEN u.status = 1 THEN 1 ELSE 0 END), 0) AS enabled, "
                + "COALESCE(SUM(CASE WHEN u.status = 0 THEN 1 ELSE 0 END), 0) AS disabled "
                + "FROM zs_user u" + f.whereClause();
        return userJdbcTemplate.queryForObject(sql, (rs, rowNum) -> {
            Map<String, Long> counts = new LinkedHashMap<>();
            counts.put("all", rs.getLong("all_count"));
            counts.put("enabled", rs.getLong("enabled"));
            counts.put("disabled", rs.getLong("disabled"));
            return counts;
        }, f.args.toArray());
    }

    private static FilterSql buildUserFilter(String kind, Integer status, String roleCode, String q, Long userId) {
        FilterSql f = new FilterSql();
        if ("admin".equals(kind)) {
            f.and("EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id)");
        } else if ("client".equals(kind)) {
            f.and("NOT EXISTS (SELECT 1 FROM zs_user_role ur WHERE ur.user_id = u.id)");
        }
        if (status != null) {
            f.and("u.status = ?", status);
        }
        if (roleCode != null && !roleCode.trim().isEmpty()) {
            f.and("EXISTS (SELECT 1 FROM zs_user_role ur_role INNER JOIN zs_role r_role ON r_role.id = ur_role.role_id "
                    + "WHERE ur_role.user_id = u.id AND r_role.role_code = ?)", roleCode.trim());
        }
        String keyword = q == null ? "" : q.trim();
        if (!keyword.isEmpty()) {
            Long idMatch = parseUserIdKeyword(keyword);
            String like = likePattern(keyword);
            if (idMatch != null) {
                f.and("(u.id = ? OR u.nickname LIKE ? ESCAPE '!' OR u.phone LIKE ? ESCAPE '!')", idMatch, like, like);
            } else {
                f.and("(u.nickname LIKE ? ESCAPE '!' OR u.phone LIKE ? ESCAPE '!')", like, like);
            }
        }
        if (userId != null) {
            f.and("u.id = ?", userId);
        }
        return f;
    }

    private static Long parseUserIdKeyword(String keyword) {
        if (keyword == null || keyword.isEmpty() || keyword.length() > 18) {
            return null;
        }
        for (int i = 0; i < keyword.length(); i++) {
            char c = keyword.charAt(i);
            if (c < '0' || c > '9') {
                return null;
            }
        }
        try {
            return Long.parseLong(keyword);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** 转义 LIKE 通配符：% / _ / 转义符 ! 本身。 */
    private static String escapeLike(String raw) {
        return raw.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static String likePattern(String keyword) {
        return "%" + escapeLike(keyword) + "%";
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
