package com.zhishuan.model.repo;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
public class UserAdminRepository {

    private final JdbcTemplate userJdbcTemplate;

    public UserAdminRepository(@Qualifier("userJdbcTemplate") JdbcTemplate userJdbcTemplate) {
        this.userJdbcTemplate = userJdbcTemplate;
    }

    /** userId → 展示名（优先 nickname，否则手机号）。 */
    public Map<Long, String> mapDisplayNames(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = userIds.stream().filter(id -> id != null && id > 0).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        String marks = ids.stream().map(id -> "?").collect(Collectors.joining(","));
        List<Map<String, Object>> rows = userJdbcTemplate.queryForList(
                "SELECT id, nickname, phone FROM zs_user WHERE id IN (" + marks + ")",
                ids.toArray()
        );
        Map<Long, String> out = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long id = ((Number) row.get("id")).longValue();
            String nickname = row.get("nickname") == null ? null : String.valueOf(row.get("nickname")).trim();
            String phone = row.get("phone") == null ? null : String.valueOf(row.get("phone")).trim();
            if (StringUtils.hasText(nickname)) {
                out.put(id, nickname);
            } else if (StringUtils.hasText(phone)) {
                out.put(id, phone);
            }
        }
        return out;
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

    /**
     * 用户关键字：ID 精确 / 昵称模糊 / 手机号模糊。返回匹配的用户 id。
     * LIKE 中的 ! % _ 会转义，避免用户输入被当成通配符。
     */
    public List<Long> searchUserIds(String userQ) {
        if (!StringUtils.hasText(userQ)) {
            return Collections.emptyList();
        }
        String q = userQ.trim();
        String like = "%" + escapeLike(q) + "%";
        Long exactId = null;
        try {
            exactId = Long.parseLong(q);
        } catch (NumberFormatException ignored) {
            // 非数字只按昵称/手机号模糊匹配
        }
        if (exactId != null) {
            return userJdbcTemplate.query(
                    "SELECT id FROM zs_user WHERE id = ? "
                            + "OR nickname LIKE ? ESCAPE '!' OR phone LIKE ? ESCAPE '!' ORDER BY id DESC",
                    (rs, rowNum) -> rs.getLong("id"),
                    exactId, like, like
            );
        }
        return userJdbcTemplate.query(
                "SELECT id FROM zs_user WHERE nickname LIKE ? ESCAPE '!' "
                        + "OR phone LIKE ? ESCAPE '!' ORDER BY id DESC",
                (rs, rowNum) -> rs.getLong("id"),
                like, like
        );
    }

    private static String escapeLike(String q) {
        return q.replace("!", "!!").replace("%", "!%").replace("_", "!_");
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
